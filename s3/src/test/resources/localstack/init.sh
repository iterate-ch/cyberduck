#!/bin/sh
# Create buckets expected by tests. Executed by LocalStack when ready.
set -e
create() {
    if [ "$2" = "us-east-1" ]; then
        awslocal s3api create-bucket --bucket "$1" --region us-east-1 $3
    else
        awslocal s3api create-bucket --bucket "$1" --region "$2" --create-bucket-configuration "LocationConstraint=$2" $3
    fi
}
create test-eu-central-1-cyberduck eu-central-1
create versioning-test-eu-central-1-cyberduck eu-central-1
awslocal s3api put-bucket-versioning --bucket versioning-test-eu-central-1-cyberduck --versioning-configuration Status=Enabled
create test-eu-central-1-objectlock eu-central-1 --object-lock-enabled-for-bucket
create test-us-east-1-cyberduck us-east-1
create sse-test-us-east-1-cyberduck us-east-1
create test-eu-west-1-cyberduck eu-west-1
create test-ap-southeast-2-cyberduck ap-southeast-2
create test-acl-us-east-1-cyberduck us-east-1
create test-lifecycle-us-east-1-cyberduck us-east-1
create test-eu-central-1-cyberduck-unsupportedprefix eu-central-1
create test-eu-central-1-cyberduck-ownerenforced eu-central-1 "--object-ownership BucketOwnerEnforced"
create test-eu-central-1-acl-disabled eu-central-1 "--object-ownership BucketOwnerEnforced"
# Buckets with SSE-KMS default encryption using a customer managed key
KEY_ARN=$(awslocal kms create-key --region eu-central-1 --description "cyberduck test" --query KeyMetadata.Arn --output text)
encryption() {
    awslocal s3api put-bucket-encryption --region eu-central-1 --bucket "$1" --server-side-encryption-configuration "$2"
}
create test-eu-central-1-sse-kms-cyberduck eu-central-1
encryption test-eu-central-1-sse-kms-cyberduck '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"aws:kms","KMSMasterKeyID":"'"$KEY_ARN"'"},"BucketKeyEnabled":true}]}'
create test-eu-central-1-sse-kms-managed-cyberduck eu-central-1
encryption test-eu-central-1-sse-kms-managed-cyberduck '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"aws:kms"}}]}'
echo "localstack init done"
