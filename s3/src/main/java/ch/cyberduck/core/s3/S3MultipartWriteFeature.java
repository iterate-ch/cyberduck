package ch.cyberduck.core.s3;

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.MultipartWrite;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.ChecksumComputeFactory;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.MemorySegementingOutputStream;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.BackgroundActionState;
import ch.cyberduck.core.threading.BackgroundExceptionCallable;
import ch.cyberduck.core.threading.DefaultRetryCallable;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class S3MultipartWriteFeature implements MultipartWrite<HeadObjectResponse> {
    private static final Logger log = LogManager.getLogger(S3MultipartWriteFeature.class);

    private final PathContainerService containerService;
    private final S3Session session;
    private final S3AccessControlListFeature acl;

    public S3MultipartWriteFeature(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
        this.acl = acl;
    }

    @Override
    public HttpResponseOutputStream<HeadObjectResponse> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        final PutObjectRequest object = new S3WriteFeature(session, acl).getDetails(file, status);
        // ID for the initiated multipart upload.
        final String multipart;
        try {
            multipart = session.getClient().createMultipartUpload(S3RequestMapper.toMultipartUpload(object)).uploadId();
            log.debug("Multipart upload started for {} with ID {}", object.key(), multipart);
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Upload {0} failed", e, file);
        }
        final MultipartOutputStream proxy = new MultipartOutputStream(multipart, file, status);
        return new HttpResponseOutputStream<HeadObjectResponse>(new MemorySegementingOutputStream(proxy,
                HostPreferencesFactory.get(session.getHost()).getInteger("s3.upload.multipart.size")),
                new S3AttributesAdapter(session.getHost()), status) {
            @Override
            public HeadObjectResponse getStatus() {
                final HeadObjectResponse.Builder reply = S3RequestMapper.toReply(object);
                if(proxy.getResponse() != null) {
                    log.debug("Received response {}", proxy.getResponse());
                    reply.contentLength(proxy.getOffset())
                            .eTag(proxy.getResponse().eTag())
                            .versionId(proxy.getResponse().versionId());
                }
                return reply.build();
            }
        };
    }

    private final class MultipartOutputStream extends OutputStream {
        /**
         * Completed parts
         */
        private final List<CompletedPart> completed
                = new ArrayList<>();

        private final String multipart;
        private final Path file;
        private final TransferStatus overall;
        private final AtomicBoolean close = new AtomicBoolean();
        private final AtomicReference<SdkException> canceled = new AtomicReference<>();
        private final AtomicReference<CompleteMultipartUploadResponse> response = new AtomicReference<>();

        private Long offset = 0L;
        private int partNumber;

        public MultipartOutputStream(final String multipart, final Path file, final TransferStatus status) {
            this.multipart = multipart;
            this.file = file;
            this.overall = status;
        }

        @Override
        public void write(final int value) throws IOException {
            throw new IOException(new UnsupportedOperationException());
        }

        @Override
        public void write(final byte[] content, final int off, final int len) throws IOException {
            try {
                completed.add(new DefaultRetryCallable<CompletedPart>(session.getHost(), new BackgroundExceptionCallable<CompletedPart>() {
                    @Override
                    public CompletedPart call() throws BackgroundException {
                        final Map<String, String> parameters = new HashMap<>();
                        parameters.put("uploadId", multipart);
                        parameters.put("partNumber", String.valueOf(++partNumber));
                        final TransferStatus status = new TransferStatus().setParameters(parameters).setLength(len);
                        status.setParent(overall);
                        status.setSegment(true);
                        final S3WriteFeature writer = new S3WriteFeature(session, acl);
                        final PutObjectRequest part = writer.getDetails(file, status).toBuilder()
                                .contentMD5(ChecksumComputeFactory.get(HashAlgorithm.md5).compute(new ByteArrayInputStream(content, off, len), status).base64).build();
                        final HeadObjectResponse response;
                        try {
                            response = writer.write(part, new ByteArrayEntity(content, off, len), status);
                        }
                        catch(SdkException e) {
                            canceled.set(e);
                            throw new S3ExceptionMappingService().map("Upload {0} failed", e, file);
                        }
                        log.debug("Saved object {} with checksum {}", file, response.eTag());
                        return CompletedPart.builder().partNumber(partNumber).eTag(StringUtils.defaultString(response.eTag())).build();
                    }
                }, overall) {
                    @Override
                    public boolean retry(final BackgroundException failure, final ProgressListener progress, final BackgroundActionState cancel) {
                        if(super.retry(failure, progress, cancel)) {
                            canceled.set(null);
                            return true;
                        }
                        return false;
                    }
                }.call());
                offset += len;
            }
            catch(BackgroundException e) {
                throw new IOException(e.getMessage(), e);
            }
        }

        @Override
        public void close() throws IOException {
            try {
                if(close.get()) {
                    log.warn("Skip double close of stream {}", this);
                    return;
                }
                if(null != canceled.get()) {
                    log.warn("Skip closing with previous failure {}", canceled.get().getMessage());
                    return;
                }
                if(completed.isEmpty()) {
                    this.write(new byte[0]);
                }
                final Path bucket = containerService.getContainer(file);
                final CompleteMultipartUploadResponse complete = session.getClient().completeMultipartUpload(CompleteMultipartUploadRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .key(containerService.getKey(file))
                        .uploadId(multipart)
                        .multipartUpload(CompletedMultipartUpload.builder().parts(completed).build()).build());
                log.debug("Completed multipart upload for {} with checksum {}", complete.key(), complete.eTag());
                response.set(complete);
            }
            catch(SdkException e) {
                final BackgroundException failure = new S3ExceptionMappingService().map(e);
                throw new IOException(failure.getDetail(), failure);
            }
            finally {
                close.set(true);
            }
        }

        public CompleteMultipartUploadResponse getResponse() {
            return response.get();
        }

        public Long getOffset() {
            return offset;
        }

        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("MultipartOutputStream{");
            sb.append("multipart=").append(multipart);
            sb.append(", file=").append(file);
            sb.append('}');
            return sb.toString();
        }
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.timestamp, Flags.metadata);
    }
}
