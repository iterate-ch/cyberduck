//
// Copyright (c) 2010-2014 Yves Langisch. All rights reserved.
// http://cyberduck.ch/
//
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation; either version 2 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
// GNU General Public License for more details.
//
// Bug fixes, suggestions and comments should be sent to:
// yves@cyberduck.ch
//

using System;
using System.Collections.Generic;
using System.Linq;
using System.Threading.Tasks;
using ch.cyberduck.core.bonjour;
using org.apache.logging.log4j;
using Windows.Devices.Enumeration;

namespace Ch.Cyberduck.Core.Bonjour
{
    /// <summary>
    /// Service discovery using the DNS-SD client of Windows 10.
    /// </summary>
    public class Rendezvous : AbstractRendezvous
    {
        private static readonly Logger Log = LogManager.getLogger(typeof(Rendezvous).FullName);

        private const string DnssdProtocolId = "{4526e8c1-8aac-4153-9b16-55e86ada0e54}";
        private const string Domain = "local.";

        /// <summary>
        /// Delay before restarting an aborted watcher.
        /// </summary>
        private static readonly TimeSpan RestartDelay = TimeSpan.FromSeconds(10);

        private static readonly string[] Properties =
        [
            "System.Devices.Dnssd.HostName",
            "System.Devices.Dnssd.PortNumber",
            "System.Devices.Dnssd.TextAttributes",
            "System.Devices.Dnssd.InstanceName",
            "System.Devices.Dnssd.ServiceName"
        ];

        /// <summary>
        /// Device information by identifier. A service is reported once for every network adapter it is found on.
        /// </summary>
        private readonly Dictionary<string, DeviceInformation> _devices = [];

        /// <summary>
        /// Serializes handling of watcher events.
        /// </summary>
        private readonly object _events = new();

        /// <summary>
        /// Device identifiers by full service name.
        /// </summary>
        private readonly Dictionary<string, HashSet<string>> _identifiers = [];

        /// <summary>
        /// Full service name by device identifier.
        /// </summary>
        private readonly Dictionary<string, string> _names = [];

        /// <summary>
        /// Guards watcher lifecycle. Never held while notifying listeners.
        /// </summary>
        private readonly object _state = new();
        private volatile bool _stopped;
        private volatile DeviceWatcher _watcher;

        public override void init()
        {
            base.init();
            try
            {
                Start();
            }
            catch (Exception e)
            {
                Log.error("Failure browsing for services", e);
            }
        }

        public override void quit()
        {
            lock (_state)
            {
                _stopped = true;
                DeviceWatcher watcher = _watcher;
                _watcher = null;
                if (null != watcher)
                {
                    Log.info("Removing service listener");
                    Detach(watcher);
                    try
                    {
                        if (watcher.Status is DeviceWatcherStatus.Started or DeviceWatcherStatus.EnumerationCompleted)
                        {
                            watcher.Stop();
                        }
                    }
                    catch (Exception e)
                    {
                        Log.warn("Failure stopping service listener", e);
                    }
                }
            }

            base.quit();
        }

        private static string GetAttribute(string[] attributes, string key)
        {
            if (null == attributes)
            {
                return null;
            }

            foreach (string attribute in attributes)
            {
                int separator = attribute.IndexOf('=');
                if (separator > 0 && attribute.AsSpan(0, separator).Equals(key.AsSpan(), StringComparison.OrdinalIgnoreCase))
                {
                    return attribute.Substring(separator + 1);
                }
            }

            return null;
        }

        private static bool TryGetProperty<T>(DeviceInformation device, string key, out T value)
        {
            if (device.Properties.TryGetValue(key, out object property) && property is T result)
            {
                value = result;
                return true;
            }

            value = default;
            return false;
        }

        private void Detach(DeviceWatcher watcher)
        {
            watcher.Added -= OnAdded;
            watcher.Updated -= OnUpdated;
            watcher.Removed -= OnRemoved;
            watcher.Stopped -= OnStopped;
        }

        private string Filter()
        {
            string types = string.Join(" OR ", getServiceTypes().Select(type => $"System.Devices.Dnssd.ServiceName:=\"{type.TrimEnd('.')}\""));
            return $"System.Devices.AepService.ProtocolId:=\"{DnssdProtocolId}\" AND System.Devices.Dnssd.Domain:=\"{Domain.TrimEnd('.')}\" AND ({types})";
        }

        private bool IsCurrent(DeviceWatcher sender)
        {
            return !_stopped && sender == _watcher;
        }

        private void OnAdded(DeviceWatcher sender, DeviceInformation device)
        {
            lock (_events)
            {
                if (!IsCurrent(sender))
                {
                    return;
                }

                _devices[device.Id] = device;
                Resolve(device);
            }
        }

        private void OnRemoved(DeviceWatcher sender, DeviceInformationUpdate update)
        {
            lock (_events)
            {
                if (!IsCurrent(sender))
                {
                    return;
                }

                _devices.Remove(update.Id);
                Release(update.Id);
            }
        }

        /// <summary>
        /// Restart watcher aborted by the system, e.g. after resume from sleep or a network change.
        /// </summary>
        private void OnStopped(DeviceWatcher sender, object args)
        {
            if (sender.Status != DeviceWatcherStatus.Aborted)
            {
                return;
            }

            lock (_state)
            {
                if (_stopped || sender != _watcher)
                {
                    return;
                }
                Detach(sender);
                _watcher = null;
            }

            Log.warn("Service listener aborted");
            lock (_events)
            {
                // Services are reported again by the new watcher
                foreach (string name in _identifiers.Keys)
                {
                    remove(name);
                }
                _identifiers.Clear();
                _names.Clear();
                _devices.Clear();
            }

            Task.Delay(RestartDelay).ContinueWith(task =>
            {
                try
                {
                    Start();
                }
                catch (Exception e)
                {
                    Log.error("Failure restarting service listener", e);
                }
            });
        }

        private void OnUpdated(DeviceWatcher sender, DeviceInformationUpdate update)
        {
            lock (_events)
            {
                if (!IsCurrent(sender))
                {
                    return;
                }

                if (_devices.TryGetValue(update.Id, out DeviceInformation device))
                {
                    device.Update(update);
                    Resolve(device);
                }
            }
        }

        /// <summary>
        /// Remove service when it is no longer found on any network adapter.
        /// </summary>
        private void Release(string id)
        {
            if (!_names.TryGetValue(id, out string name))
            {
                return;
            }

            _names.Remove(id);
            if (_identifiers.TryGetValue(name, out HashSet<string> identifiers))
            {
                identifiers.Remove(id);
                if (identifiers.Count > 0)
                {
                    return;
                }

                _identifiers.Remove(name);
            }

            remove(name);
        }

        private void Resolve(DeviceInformation device)
        {
            try
            {
                if (!TryGetProperty(device, "System.Devices.Dnssd.HostName", out string host)
                    || string.IsNullOrWhiteSpace(host)
                    || !TryGetProperty(device, "System.Devices.Dnssd.PortNumber", out ushort port)
                    || !TryGetProperty(device, "System.Devices.Dnssd.ServiceName", out string type))
                {
                    Log.debug("Service {} not yet resolved", device.Name);
                    return;
                }

                if (!TryGetProperty(device, "System.Devices.Dnssd.InstanceName", out string instance))
                {
                    instance = device.Name;
                }

                // Must contain the service type to identify the protocol
                string name = $"{instance}.{type}.{Domain}";
                if (_names.TryGetValue(device.Id, out string previous) && previous != name)
                {
                    Release(device.Id);
                }

                _names[device.Id] = name;
                if (!_identifiers.TryGetValue(name, out HashSet<string> identifiers))
                {
                    _identifiers[name] = identifiers = new HashSet<string>();
                }

                identifiers.Add(device.Id);
                TryGetProperty(device, "System.Devices.Dnssd.TextAttributes", out string[] attributes);
                add(name, host.TrimEnd('.'), port,
                    GetAttribute(attributes, "u"), GetAttribute(attributes, "p"), GetAttribute(attributes, "path"));
            }
            catch (Exception e)
            {
                Log.error("Failure resolving service {}", device.Name, e);
            }
        }

        private void Start()
        {
            lock (_state)
            {
                if (_stopped || null != _watcher)
                {
                    return;
                }

                Log.info("Adding service listener");
                DeviceWatcher watcher = DeviceInformation.CreateWatcher(Filter(), Properties, DeviceInformationKind.AssociationEndpointService);
                watcher.Added += OnAdded;
                watcher.Updated += OnUpdated;
                watcher.Removed += OnRemoved;
                watcher.Stopped += OnStopped;
                _watcher = watcher;
                watcher.Start();
            }
        }
    }
}
