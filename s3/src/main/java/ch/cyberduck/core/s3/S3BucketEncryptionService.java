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

import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.cache.LRUCache;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;
import ch.cyberduck.core.features.Encryption;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jets3t.service.ServiceException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;

/**
 * Lookup default encryption configured for a bucket. Objects uploaded with an explicit
 * <code>x-amz-server-side-encryption: aws:kms</code> header but no key ID are encrypted with the AWS managed key
 * instead of the customer managed key configured as the bucket default. Bucket policies may also deny uploads
 * without explicit encryption headers. The S3 Bucket Key setting of the bucket applies to objects uploaded with
 * SSE-KMS when the request omits <code>x-amz-server-side-encryption-bucket-key-enabled</code>.
 */
public class S3BucketEncryptionService {
    private static final Logger log = LogManager.getLogger(S3BucketEncryptionService.class);

    private final S3Session session;
    private final PathContainerService containerService;
    private final XmlMapper mapper = new XmlMapper();

    private final LRUCache<Path, Optional<Encryption.Algorithm>> cache
            = LRUCache.build(10);

    public S3BucketEncryptionService(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    /**
     * @param file File or bucket
     * @return Default encryption configured for bucket or empty if not configured or cannot be determined
     */
    public Optional<Encryption.Algorithm> getDefault(final Path file) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        if(bucket.isRoot()) {
            if(StringUtils.isEmpty(RequestEntityRestStorageService.findBucketInHostname(session.getHost()))) {
                // Account root with no bucket
                return Optional.empty();
            }
            // Bucket name in hostname
        }
        final Optional<Encryption.Algorithm> cached = cache.get(bucket);
        if(null != cached) {
            return cached;
        }
        final Optional<Encryption.Algorithm> configuration = this.lookup(bucket);
        cache.put(bucket, configuration);
        return configuration;
    }

    /**
     * @param bucket Bucket or root when bucket name is in hostname
     * @return Default encryption configured for bucket or empty if not configured or cannot be determined
     */
    protected Optional<Encryption.Algorithm> lookup(final Path bucket) throws BackgroundException {
        try {
            final HttpResponse response = this.request(bucket);
            try (final InputStream in = response.getEntity().getContent()) {
                return this.parse(in);
            }
            catch(JsonProcessingException e) {
                log.warn("Failure parsing encryption configuration for {} {}", bucket.getName(), e.getMessage());
                return Optional.empty();
            }
            catch(IOException e) {
                throw new DefaultIOExceptionMappingService().map(e);
            }
            finally {
                EntityUtils.consumeQuietly(response.getEntity());
            }
        }
        catch(ServiceException e) {
            try {
                throw new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, bucket);
            }
            catch(NotfoundException n) {
                // ServerSideEncryptionConfigurationNotFoundError
                log.debug("No default encryption configuration for bucket {}", bucket);
                return Optional.empty();
            }
            catch(RetriableAccessDeniedException r) {
                // Server error must not be cached as missing configuration
                throw r;
            }
            catch(AccessDeniedException | InteroperabilityException l) {
                log.warn("Missing permission to read bucket encryption configuration for {} {}", bucket.getName(), e.getMessage());
                return Optional.empty();
            }
        }
    }

    /**
     * GET Bucket encryption
     *
     * @param bucket Bucket or root when bucket name is in hostname
     */
    protected HttpResponse request(final Path bucket) throws ServiceException {
        return session.getClient().performRestGet(bucket.isRoot() ? StringUtils.EMPTY : bucket.getName(), null,
                Collections.singletonMap("encryption", StringUtils.EMPTY), null, new int[]{HttpStatus.SC_OK});
    }

    protected Optional<Encryption.Algorithm> parse(final InputStream in) throws IOException {
        final ServerSideEncryptionConfiguration configuration = mapper.readValue(in, ServerSideEncryptionConfiguration.class);
        if(null == configuration.rules) {
            return Optional.empty();
        }
        for(Rule rule : configuration.rules) {
            if(null == rule.defaults) {
                continue;
            }
            if(StringUtils.isBlank(rule.defaults.algorithm)) {
                continue;
            }
            return Optional.of(new BucketDefaultAlgorithm(StringUtils.trim(rule.defaults.algorithm),
                    StringUtils.trimToNull(rule.defaults.key)));
        }
        return Optional.empty();
    }

    /**
     * @param algorithm Server side encryption algorithm
     * @return True for SSE-KMS or DSSE-KMS
     */
    public static boolean isKms(final Encryption.Algorithm algorithm) {
        return StringUtils.startsWith(algorithm.algorithm, "aws:kms");
    }

    /**
     * Server side encryption algorithm from bucket default encryption configuration
     */
    private static final class BucketDefaultAlgorithm extends Encryption.Algorithm {
        public BucketDefaultAlgorithm(final String algorithm, final String key) {
            super(algorithm, key);
        }

        @Override
        public String getDescription() {
            if(isKms(this)) {
                if(null == key) {
                    return "SSE-KMS";
                }
                return String.format("SSE-KMS (%s)", key);
            }
            return S3EncryptionFeature.SSE_AES256.getDescription();
        }
    }

    /**
     * Response of GET Bucket encryption
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private static final class ServerSideEncryptionConfiguration {
        @JsonProperty("Rule")
        @JacksonXmlElementWrapper(useWrapping = false)
        public List<Rule> rules;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static final class Rule {
        @JsonProperty("ApplyServerSideEncryptionByDefault")
        public ApplyServerSideEncryptionByDefault defaults;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static final class ApplyServerSideEncryptionByDefault {
        @JsonProperty("SSEAlgorithm")
        public String algorithm;
        @JsonProperty("KMSMasterKeyID")
        public String key;
    }
}
