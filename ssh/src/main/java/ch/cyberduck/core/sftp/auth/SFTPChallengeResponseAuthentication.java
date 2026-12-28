package ch.cyberduck.core.sftp.auth;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.BookmarkNameProvider;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.sftp.SFTPExceptionMappingService;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.Service;
import net.schmizz.sshj.common.Buffer;
import net.schmizz.sshj.common.Message;
import net.schmizz.sshj.common.SSHPacket;
import net.schmizz.sshj.transport.TransportException;
import net.schmizz.sshj.userauth.UserAuthException;
import net.schmizz.sshj.userauth.method.AuthKeyboardInteractive;
import net.schmizz.sshj.userauth.method.ChallengeResponseProvider;
import net.schmizz.sshj.userauth.password.Resource;

public class SFTPChallengeResponseAuthentication implements IdentityAuthenticationProvider {
    private static final Logger log = LogManager.getLogger(SFTPChallengeResponseAuthentication.class);

    private static final Pattern DEFAULT_PROMPT_PATTERN = Pattern.compile(".*[pP]assword.*", Pattern.DOTALL);

    private final SSHClient client;

    public SFTPChallengeResponseAuthentication(final SSHClient client) {
        this.client = client;
    }

    @Override
    public Boolean authenticate(final Host bookmark, final LoginCallback callback, final CancelCallback cancel) throws BackgroundException {
        log.debug("Login using challenge response authentication for {}", bookmark);
        final AtomicBoolean canceled = new AtomicBoolean();
        final AtomicBoolean publickey = new AtomicBoolean();
        try {
            final Credentials credentials = bookmark.getCredentials();
            final AuthKeyboardInteractive method = new AuthKeyboardInteractive(new ChallengeResponseProvider() {
                private String name = StringUtils.EMPTY;
                private String instruction = StringUtils.EMPTY;

                /**
                 * Reply for default password prompt challenge sent
                 */
                private final AtomicBoolean flag = new AtomicBoolean(false);

                @Override
                public List<String> getSubmethods() {
                    return Collections.emptyList();
                }

                @Override
                public void init(final Resource resource, final String name, final String instruction) {
                    log.debug("Initialize with name '{}' and instruction '{}'", name, instruction);
                    // Values are specific to a single information request
                    this.instruction = StringUtils.trimToEmpty(instruction);
                    this.name = StringUtils.trimToEmpty(name);
                }

                @Override
                public char[] getResponse(final String prompt, final boolean echo) {
                    log.debug("Reply to challenge name '{}' with instruction '{}' and prompt '{}'", name, instruction, prompt);
                    if(!flag.get() && DEFAULT_PROMPT_PATTERN.matcher(prompt).matches()) {
                        log.debug("Prompt '{}' matches {}", prompt, DEFAULT_PROMPT_PATTERN);
                        if(StringUtils.isNotBlank(credentials.getPassword())) {
                            flag.set(true);
                            return credentials.getPassword().toCharArray();
                        }
                        log.debug("Prompt for password input with {}", callback);
                        try {
                            final Credentials input = callback.prompt(bookmark, credentials.getUsername(),
                                    String.format("%s %s", LocaleFactory.localizedString("Login", "Login"), bookmark.getHostname()),
                                    MessageFormat.format(LocaleFactory.localizedString(
                                            "Login {0} with username and password", "Credentials"), BookmarkNameProvider.toString(bookmark)),
                                    // Change of username or service not allowed
                                    new LoginOptions(bookmark.getProtocol()).user(false));
                            if(input.isPublicKeyAuthentication()) {
                                credentials.setIdentity(input.getIdentity());
                                if(!input.isPasswordAuthentication()) {
                                    publickey.set(true);
                                    // Return null to cancel if user wants to use public key auth
                                    return StringUtils.EMPTY.toCharArray();
                                }
                                // Both password and key are required when the server is configured with
                                // AuthenticationMethods publickey,keyboard-interactive. Reply with password and
                                // attempt public key authentication later
                            }
                            flag.set(true);
                            return credentials
                                    .setPassword(input.getPassword())
                                    .setSaved(input.isSaved()).getPassword().toCharArray();
                        }
                        catch(LoginCanceledException e) {
                            canceled.set(true);
                            // Return null if user cancels
                            return StringUtils.EMPTY.toCharArray();
                        }
                    }
                    else {
                        log.debug("Prompt for additional credentials with prompt {}", prompt);
                        final StringAppender message = new StringAppender().append(instruction).append(prompt);
                        // Properly handle an instruction field with embedded newlines.  They should also
                        // be able to display at least 30 characters for the name and prompts.
                        final Credentials additional;
                        try {
                            final StringAppender title = new StringAppender().append(
                                    LocaleFactory.localizedString("Provide additional login credentials", "Credentials")
                            ).append(name);
                            additional = callback.prompt(bookmark, title.toString(),
                                    message.toString(), new LoginOptions()
                                            .icon(bookmark.getProtocol().disk())
                                            .password(true)
                                            .user(false)
                                            .keychain(false)
                                            .anonymous(true)
                            );
                        }
                        catch(LoginCanceledException e) {
                            canceled.set(true);
                            // Return null if user cancels
                            return StringUtils.EMPTY.toCharArray();
                        }
                        // Responses are encoded in ISO-10646 UTF-8.
                        return additional.getPassword().toCharArray();
                    }
                }

                @Override
                public boolean shouldRetry() {
                    return false;
                }
            }) {
                @Override
                public void handle(final Message cmd, final SSHPacket buf) throws UserAuthException, TransportException {
                    if(cmd == Message.USERAUTH_60) {
                        final InformationRequest request = InformationRequest.parse(buf);
                        if(request.isInformational()) {
                            // Information request without prompts must still display name and instruction to the user
                            log.debug("Display name '{}' and instruction '{}' for information request without prompts", request.name, request.instruction);
                            try {
                                callback.warn(bookmark,
                                        LocaleFactory.localizedString("Provide additional login credentials", "Credentials"),
                                        new StringAppender().append(request.name).append(request.instruction).toString(),
                                        LocaleFactory.localizedString("Continue", "Credentials"),
                                        LocaleFactory.localizedString("Cancel", "Localizable"),
                                        null);
                            }
                            catch(ConnectionCanceledException e) {
                                canceled.set(true);
                                throw new UserAuthException(e);
                            }
                        }
                    }
                    super.handle(cmd, buf);
                }
            };
            // Await authentication result without timeout as prompts for responses to challenges are answered by the
            // user. Unresponsive server is still detected with socket read timeout set for the connection.
            if(!client.getUserAuth().authenticate(credentials.getUsername(), (Service) client.getConnection(), method, 0)) {
                throw new UserAuthException("Exhausted available authentication methods");
            }
        }
        catch(IOException e) {
            if(publickey.get()) {
                // Selected key is attempted with public key authentication in next pass over authentication methods
                return false;
            }
            if(canceled.get()) {
                throw new LoginCanceledException();
            }
            throw new SFTPExceptionMappingService().map(e);
        }
        return client.isAuthenticated();
    }

    /**
     * Name, instruction and number of prompts of SSH_MSG_USERAUTH_INFO_REQUEST
     */
    static final class InformationRequest {
        final String name;
        final String instruction;
        final int prompts;

        private InformationRequest(final String name, final String instruction, final int prompts) {
            this.name = name;
            this.instruction = instruction;
            this.prompts = prompts;
        }

        /**
         * @return True if request has no prompts but name or instruction to display to the user
         */
        boolean isInformational() {
            return 0 == prompts && (StringUtils.isNotBlank(name) || StringUtils.isNotBlank(instruction));
        }

        /**
         * Read header of information request without consuming buffer
         */
        static InformationRequest parse(final Buffer<?> buf) throws UserAuthException {
            final int rpos = buf.rpos();
            try {
                final String name = buf.readString();
                final String instruction = buf.readString();
                buf.readString(); // lang-tag
                return new InformationRequest(name, instruction, buf.readUInt32AsInt());
            }
            catch(Buffer.BufferException e) {
                throw new UserAuthException(e);
            }
            finally {
                buf.rpos(rpos);
            }
        }
    }

    @Override
    public boolean accepts(final Host bookmark, final Local identity) {
        // Authenticate with password. Selected private key is used with public key authentication
        return false;
    }

    @Override
    public String getMethod() {
        return "keyboard-interactive";
    }
}
