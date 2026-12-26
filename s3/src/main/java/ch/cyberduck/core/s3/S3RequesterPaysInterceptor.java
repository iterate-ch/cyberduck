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

import software.amazon.awssdk.core.interceptor.Context;
import software.amazon.awssdk.core.interceptor.ExecutionAttributes;
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor;
import software.amazon.awssdk.http.SdkHttpRequest;

/**
 * Downloading objects in requester pays buckets
 */
public class S3RequesterPaysInterceptor implements ExecutionInterceptor {

    public static final String REQUESTER_PAYS_HEADER = "x-amz-request-payer";

    @Override
    public SdkHttpRequest modifyHttpRequest(final Context.ModifyHttpRequest context, final ExecutionAttributes attributes) {
        switch(context.httpRequest().method()) {
            case GET:
            case POST:
                // For GET and POST requests, include x-amz-request-payer: requester in the header
                return context.httpRequest().toBuilder().putHeader(REQUESTER_PAYS_HEADER, "requester").build();
        }
        return context.httpRequest();
    }
}
