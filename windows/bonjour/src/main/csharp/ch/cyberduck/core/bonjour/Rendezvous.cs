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
        {
            "System.Devices.Dnssd.HostName",
            "System.Devices.Dnssd.PortNumber",
            "System.Devices.Dnssd.TextAttributes",
            "System.Devices.Dnssd.InstanceName",
            "System.Devices.Dnssd.ServiceName"
        };

        private readonly object _lock = new object();
        private readonly List<Browser> _browsers = new List<Browser>();
        private bool _quit;

        public override void init()
        {
            base.init();
            foreach (string type in getServiceTypes())
            {
                Browser browser = new Browser(this, type.TrimEnd('.'));
                lock (_lock)
                {
                    if (_quit)
                    {
                        return;
                    }
                    _browsers.Add(browser);
                }
                try
                {
                    browser.Start();
                }
                catch (Exception e)
                {
                    Log.error("Failure browsing for service type {}", type, e);
                }
            }
        }

        public override void quit()
        {
            List<Browser> browsers;
            lock (_lock)
            {
                _quit = true;
                browsers = new List<Browser>(_browsers);
                _browsers.Clear();
            }
            foreach (Browser browser in browsers)
            {
                browser.Stop();
            }
            base.quit();
        }

        private static string GetAttribute(IEnumerable<string> attributes, string key)
        {
            if (null == attributes)
            {
                return null;
            }
            foreach (string attribute in attributes)
            {
                int separator = attribute.IndexOf('=');
                if (separator > 0 && string.Equals(attribute.Substring(0, separator), key, StringComparison.OrdinalIgnoreCase))
                {
                    return attribute.Substring(separator + 1);
                }
            }
            return null;
        }

        /// <summary>
        /// Watch for instances of a single service type.
        /// </summary>
        private sealed class Browser
        {
            private readonly Rendezvous _rendezvous;
            private readonly string _type;
            private readonly string _filter;

            /// <summary>
            /// Guards watcher lifecycle. Never held while notifying listeners.
            /// </summary>
            private readonly object _state = new object();

            /// <summary>
            /// Serializes handling of watcher events.
            /// </summary>
            private readonly object _events = new object();

            private volatile DeviceWatcher _watcher;
            private volatile bool _stopped;

            /// <summary>
            /// Device information by identifier. A service is reported once for every network adapter it is found on.
            /// </summary>
            private readonly Dictionary<string, DeviceInformation> _devices = new Dictionary<string, DeviceInformation>();

            /// <summary>
            /// Full service name by device identifier.
            /// </summary>
            private readonly Dictionary<string, string> _names = new Dictionary<string, string>();

            /// <summary>
            /// Device identifiers by full service name.
            /// </summary>
            private readonly Dictionary<string, HashSet<string>> _identifiers = new Dictionary<string, HashSet<string>>();

            public Browser(Rendezvous rendezvous, string type)
            {
                _rendezvous = rendezvous;
                _type = type;
                _filter = string.Format(
                    "System.Devices.AepService.ProtocolId:=\"{0}\" AND System.Devices.Dnssd.Domain:=\"{1}\" AND System.Devices.Dnssd.ServiceName:=\"{2}\"",
                    DnssdProtocolId, Domain.TrimEnd('.'), type);
            }

            public void Start()
            {
                lock (_state)
                {
                    if (_stopped || null != _watcher)
                    {
                        return;
                    }
                    Log.info("Adding service listener for {}", _type);
                    DeviceWatcher watcher = DeviceInformation.CreateWatcher(_filter, Properties, DeviceInformationKind.AssociationEndpointService);
                    watcher.Added += OnAdded;
                    watcher.Updated += OnUpdated;
                    watcher.Removed += OnRemoved;
                    watcher.Stopped += OnStopped;
                    _watcher = watcher;
                    watcher.Start();
                }
            }

            public void Stop()
            {
                lock (_state)
                {
                    _stopped = true;
                    DeviceWatcher watcher = _watcher;
                    _watcher = null;
                    if (null == watcher)
                    {
                        return;
                    }
                    Log.info("Removing service listener for {}", _type);
                    Detach(watcher);
                    try
                    {
                        if (watcher.Status == DeviceWatcherStatus.Started ||
                            watcher.Status == DeviceWatcherStatus.EnumerationCompleted)
                        {
                            watcher.Stop();
                        }
                    }
                    catch (Exception e)
                    {
                        Log.warn("Failure stopping service listener for {}", _type, e);
                    }
                }
            }

            private void Detach(DeviceWatcher watcher)
            {
                watcher.Added -= OnAdded;
                watcher.Updated -= OnUpdated;
                watcher.Removed -= OnRemoved;
                watcher.Stopped -= OnStopped;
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
                Log.warn("Service listener for {} aborted", _type);
                lock (_events)
                {
                    // Services are reported again by the new watcher
                    foreach (string name in _identifiers.Keys)
                    {
                        _rendezvous.remove(name);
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
                        Log.error("Failure restarting service listener for {}", _type, e);
                    }
                });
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

            private void OnUpdated(DeviceWatcher sender, DeviceInformationUpdate update)
            {
                lock (_events)
                {
                    if (!IsCurrent(sender))
                    {
                        return;
                    }
                    DeviceInformation device;
                    if (_devices.TryGetValue(update.Id, out device))
                    {
                        device.Update(update);
                        Resolve(device);
                    }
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

            private void Resolve(DeviceInformation device)
            {
                try
                {
                    string host = Property<string>(device, "System.Devices.Dnssd.HostName");
                    object port = Property<object>(device, "System.Devices.Dnssd.PortNumber");
                    if (string.IsNullOrEmpty(host) || null == port)
                    {
                        Log.debug("Service {} not yet resolved", device.Name);
                        return;
                    }
                    string instance = Property<string>(device, "System.Devices.Dnssd.InstanceName") ?? device.Name;
                    // Must contain the service type to identify the protocol
                    string name = string.Format("{0}.{1}.{2}", instance, _type, Domain);
                    string previous;
                    if (_names.TryGetValue(device.Id, out previous) && previous != name)
                    {
                        Release(device.Id);
                    }
                    _names[device.Id] = name;
                    HashSet<string> identifiers;
                    if (!_identifiers.TryGetValue(name, out identifiers))
                    {
                        _identifiers[name] = identifiers = new HashSet<string>();
                    }
                    identifiers.Add(device.Id);
                    string[] attributes = Property<string[]>(device, "System.Devices.Dnssd.TextAttributes");
                    _rendezvous.add(name, host.TrimEnd('.'), Convert.ToInt32(port),
                        GetAttribute(attributes, "u"), GetAttribute(attributes, "p"), GetAttribute(attributes, "path"));
                }
                catch (Exception e)
                {
                    Log.error("Failure resolving service {}", device.Name, e);
                }
            }

            /// <summary>
            /// Remove service when it is no longer found on any network adapter.
            /// </summary>
            private void Release(string id)
            {
                string name;
                if (!_names.TryGetValue(id, out name))
                {
                    return;
                }
                _names.Remove(id);
                HashSet<string> identifiers;
                if (_identifiers.TryGetValue(name, out identifiers))
                {
                    identifiers.Remove(id);
                    if (identifiers.Count > 0)
                    {
                        return;
                    }
                    _identifiers.Remove(name);
                }
                _rendezvous.remove(name);
            }

            private static T Property<T>(DeviceInformation device, string key) where T : class
            {
                object value;
                return device.Properties.TryGetValue(key, out value) ? value as T : null;
            }
        }
    }
}
