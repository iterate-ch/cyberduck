package ch.cyberduck.core.cloudfront;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CloudFrontS3EndpointTest {

    @Test
    public void testGlobalEndpoint() {
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("media.example.com.s3.amazonaws.com", "media.example.com"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("Media.Example.com.S3.amazonaws.com", "media.example.com"));
    }

    @Test
    public void testRegionalEndpoint() {
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("media.example.com.s3.eu-south-1.amazonaws.com", "media.example.com"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3-eu-west-1.amazonaws.com", "b"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3.us-gov-west-1.amazonaws.com", "b"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3.ap-southeast-2.amazonaws.com", "b"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3.dualstack.us-east-1.amazonaws.com", "b"));
    }

    @Test
    public void testOtherBucket() {
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("a.b.s3.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("a.b.s3.eu-south-1.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("b.other.s3.eu-south-1.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("bb.s3.amazonaws.com", "b"));
        // Bucket with same prefix containing a label starting with s3
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3assets.s3.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("media.s3-assets.s3.eu-west-1.amazonaws.com", "media"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3.s3.amazonaws.com", "b"));
        assertTrue(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3.s3.amazonaws.com", "b.s3"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("bxs3.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("b.s3-website-eu-west-1.amazonaws.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint("b.example.com", "b"));
        assertFalse(CloudFrontDistributionConfiguration.isS3Endpoint(null, "b"));
    }
}
