#!/usr/bin/env bash
# Publishes RPM packages to the YUM repository https://repo.cyberduck.io (S3 bucket behind CloudFront).
#
#   publish-rpm.sh <bucket> <codename> <package directory> [<days to keep>]
#
# The packages already in the bucket are not downloaded: the current metadata is reused for them
# (createrepo_c --update --skip-stat with empty placeholder files). Packages older than <days to keep>
# are removed from the metadata and the bucket. Needs createrepo_c, the AWS CLI and jq.
set -euo pipefail

bucket=$1
codename=$2
packages=$3
keep_days=${4:-}

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
shopt -s nullglob

# Metadata readable for the yum of RHEL 7 (no zstd)
metadata() {
  createrepo_c --quiet --update --skip-stat --database --compress-type gz --general-compress-type gz "$1"
}

for arch in aarch64 x86_64; do
  new=("$packages"/duck-*."$arch".rpm)
  if [ ${#new[@]} -eq 0 ]; then
    echo "::warning::No $arch packages found in $packages; skipping"
    continue
  fi
  prefix="$codename/$arch"
  repo="$work/$arch"
  mkdir -p "$repo"
  echo "Publishing ${#new[@]} package(s) to s3://$bucket/$prefix/"

  aws s3 sync --only-show-errors "s3://$bucket/$prefix/repodata/" "$repo/repodata/"
  aws s3api list-objects-v2 --bucket "$bucket" --prefix "$prefix/" --output json > "$work/objects.json"

  expired=()
  while IFS=$'\t' read -r name modified; do
    if [ -e "$packages/$name" ]; then
      continue # replaced by the new package below
    elif [ -n "$keep_days" ] && [ $(($(date +%s) - $(date -d "$modified" +%s))) -gt $((keep_days * 86400)) ]; then
      expired+=("$name")
    else
      : > "$repo/$name"
    fi
  done < <(jq -r --arg p "$prefix/" '.Contents[]? | (.Key | ltrimstr($p)) as $n
    | select($n | test("^[^/]+\\.rpm$")) | [$n, .LastModified] | @tsv' "$work/objects.json")

  # First run without the new packages, so an upload with an existing file name gets fresh metadata
  if [ -f "$repo/repodata/repomd.xml" ]; then
    metadata "$repo"
  fi
  cp "${new[@]}" "$repo/"
  metadata "$repo"

  # A placeholder without existing metadata would be missing in the repository
  files=("$repo"/*.rpm)
  # (repodata/ also contains files of earlier runs, repomd.xml names the current ones)
  primary=$(grep -oE 'repodata/[^"]+-primary\.xml\.gz' "$repo/repodata/repomd.xml")
  listed=$(gzip -dc "$repo/$primary" | grep -c '<package type="rpm">' || true)
  if [ "$listed" -ne ${#files[@]} ]; then
    echo "::error::$prefix: $listed packages in the metadata, but ${#files[@]} in the repository"
    exit 1
  fi

  # Packages first and repomd.xml last, so clients never see metadata that refers to missing files
  for package in "${new[@]}"; do
    aws s3 cp --only-show-errors --content-type application/x-rpm "$package" "s3://$bucket/$prefix/"
  done
  aws s3 cp --only-show-errors --recursive --exclude repomd.xml --cache-control 'public, max-age=31536000, immutable' \
    "$repo/repodata/" "s3://$bucket/$prefix/repodata/"
  aws s3 cp --only-show-errors --content-type text/xml --cache-control 'public, max-age=60' \
    "$repo/repodata/repomd.xml" "s3://$bucket/$prefix/repodata/repomd.xml"

  for name in "${expired[@]}"; do
    aws s3 rm --only-show-errors "s3://$bucket/$prefix/$name"
  done

  # Metadata of earlier runs stays for two days for clients with a cached repomd.xml
  while IFS=$'\t' read -r name modified; do
    if [ ! -e "$repo/repodata/$name" ] && [ $(($(date +%s) - $(date -d "$modified" +%s))) -gt 172800 ]; then
      aws s3 rm --only-show-errors "s3://$bucket/$prefix/repodata/$name"
    fi
  done < <(jq -r --arg p "$prefix/repodata/" '.Contents[]? | select(.Key | startswith($p))
    | [(.Key | ltrimstr($p)), .LastModified] | @tsv' "$work/objects.json")

  echo "$prefix: $listed packages, ${#expired[@]} removed"
done
