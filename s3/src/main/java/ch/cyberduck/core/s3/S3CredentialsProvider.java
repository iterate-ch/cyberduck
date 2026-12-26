package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.TemporaryAccessTokens;
import ch.cyberduck.core.exception.BackgroundException;

import org.apache.commons.lang3.StringUtils;

import java.util.function.Supplier;

import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.core.exception.SdkClientException;

/**
 * Obtain credentials for every request to allow to refresh temporary credentials
 */
public class S3CredentialsProvider implements AwsCredentialsProvider {

    private final Supplier<S3CredentialsStrategy> strategy;

    public S3CredentialsProvider(final Supplier<S3CredentialsStrategy> strategy) {
        this.strategy = strategy;
    }

    @Override
    public AwsCredentials resolveCredentials() {
        try {
            return toCredentials(strategy.get().get());
        }
        catch(BackgroundException e) {
            throw SdkClientException.create(e.getDetail(), e);
        }
    }

    public static AwsCredentials toCredentials(final Credentials credentials) {
        if(credentials.isAnonymousLogin()) {
            return AnonymousCredentialsProvider.create().resolveCredentials();
        }
        final TemporaryAccessTokens tokens = credentials.getTokens();
        if(StringUtils.isBlank(tokens.getAccessKeyId()) || StringUtils.isBlank(tokens.getSecretAccessKey())) {
            if(StringUtils.isBlank(credentials.getUsername()) || StringUtils.isBlank(credentials.getPassword())) {
                // Request rejected by server
                return AnonymousCredentialsProvider.create().resolveCredentials();
            }
            return AwsBasicCredentials.create(credentials.getUsername(), credentials.getPassword());
        }
        final String token = StringUtils.isNotBlank(credentials.getToken()) ? credentials.getToken() : tokens.getSessionToken();
        if(StringUtils.isNotBlank(token)) {
            return AwsSessionCredentials.create(tokens.getAccessKeyId(), tokens.getSecretAccessKey(), token);
        }
        return AwsBasicCredentials.create(tokens.getAccessKeyId(), tokens.getSecretAccessKey());
    }
}
