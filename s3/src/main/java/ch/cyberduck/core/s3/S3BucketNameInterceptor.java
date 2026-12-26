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

import software.amazon.awssdk.core.SdkRequest;
import software.amazon.awssdk.core.interceptor.Context;
import software.amazon.awssdk.core.interceptor.ExecutionAttribute;
import software.amazon.awssdk.core.interceptor.ExecutionAttributes;
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

/**
 * Allow to create a bucket with a name that is not DNS compatible for third party providers. Such names are rejected in the
 * default interceptor of the SDK which runs prior to this one.
 */
public class S3BucketNameInterceptor implements ExecutionInterceptor {

    /**
     * Name of bucket to create
     */
    public static final ExecutionAttribute<String> BUCKET_NAME = new ExecutionAttribute<>("CyberduckBucketName");

    /**
     * Valid name to set in request
     */
    public static final String PLACEHOLDER = "bucket";

    @Override
    public SdkRequest modifyRequest(final Context.ModifyRequest context, final ExecutionAttributes attributes) {
        final String name = attributes.getAttribute(BUCKET_NAME);
        if(null != name && context.request() instanceof CreateBucketRequest) {
            return ((CreateBucketRequest) context.request()).toBuilder().bucket(name).build();
        }
        return context.request();
    }
}
