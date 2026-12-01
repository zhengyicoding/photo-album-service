#!/bin/bash
# Creates the S3 bucket and SQS queue + DLQ used by the album store.
# Runs inside LocalStack as a ready.d init hook (docker compose and Testcontainers).
set -euo pipefail

BUCKET="${PHOTOS_BUCKET:-album-photos}"
QUEUE="${UPLOAD_QUEUE_NAME:-photo-uploads}"
DLQ="${QUEUE}-dlq"
MAX_RECEIVE_COUNT=5
VISIBILITY_TIMEOUT_SECONDS=120

if ! awslocal s3api head-bucket --bucket "$BUCKET" 2>/dev/null; then
  awslocal s3api create-bucket --bucket "$BUCKET" >/dev/null
fi

DLQ_URL=$(awslocal sqs create-queue --queue-name "$DLQ" --query QueueUrl --output text)
DLQ_ARN=$(awslocal sqs get-queue-attributes --queue-url "$DLQ_URL" \
  --attribute-names QueueArn --query Attributes.QueueArn --output text)

REDRIVE=$(printf '{\\"deadLetterTargetArn\\":\\"%s\\",\\"maxReceiveCount\\":\\"%s\\"}' "$DLQ_ARN" "$MAX_RECEIVE_COUNT")
ATTRS=$(printf '{"VisibilityTimeout":"%s","ReceiveMessageWaitTimeSeconds":"20","RedrivePolicy":"%s"}' \
  "$VISIBILITY_TIMEOUT_SECONDS" "$REDRIVE")
awslocal sqs create-queue --queue-name "$QUEUE" --attributes "$ATTRS" >/dev/null

echo "album-store init: bucket=$BUCKET queue=$QUEUE dlq=$DLQ (maxReceiveCount=$MAX_RECEIVE_COUNT)"
