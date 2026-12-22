#!/usr/bin/env bash
# Updates the metadata of the YUM repository https://repo.cyberduck.io (S3 bucket behind CloudFront) for
# new RPM packages. The packages have to be uploaded to <codename>/<arch>/ before.
#
#   publish-rpm.sh <bucket> <codename> <package directory> [<days to keep>]
#
# The packages already in the bucket are not downloaded: the current metadata is reused for them
# (createrepo_c --update --skip-stat with empty placeholder files). Packages older than <days to keep>
# are removed from the metadata and the bucket. Needs createrepo_c and the AWS CLI.
set -euo pipefail
export TZ=UTC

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

# Names of the metadata files a repomd.xml refers to
referenced() {
  grep -oE 'href="repodata/[^"]+"' "$1" | sed -E 's#^href="repodata/(.*)"$#\1#'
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
  echo "Adding ${#new[@]} package(s) to the metadata of s3://$bucket/$prefix/"

  aws s3 sync --only-show-errors "s3://$bucket/$prefix/repodata/" "$repo/repodata/"
  # Lines with date, time, size and name. Not with "aws s3api", which fails with Python 3.14 in the
  # package of Ubuntu 26.04 ("badly formed help string")
  aws s3 ls "s3://$bucket/$prefix/" > "$work/packages.txt"
  aws s3 ls "s3://$bucket/$prefix/repodata/" > "$work/repodata.txt"

  for package in "${new[@]}"; do
    name=$(basename "$package")
    size=$(awk -v n="$name" '$4 == n { print $3 }' "$work/packages.txt")
    if [ "$size" != "$(stat -c %s "$package")" ]; then
      echo "::error::$prefix/$name is not uploaded completely (${size:-0} bytes)"
      exit 1
    fi
  done

  expired=()
  while read -r day time _ name; do
    if [[ $name != *.rpm ]]; then
      continue
    elif [ -e "$packages/$name" ]; then
      continue # replaced by the new package below
    elif [ -n "$keep_days" ] && [ $(($(date +%s) - $(date -d "$day $time" +%s))) -gt $((keep_days * 86400)) ]; then
      expired+=("$name")
    else
      : > "$repo/$name"
    fi
  done < "$work/packages.txt"

  # First run without the new packages, so an upload with an existing file name gets fresh metadata
  : > "$work/previous.txt"
  if [ -f "$repo/repodata/repomd.xml" ]; then
    referenced "$repo/repodata/repomd.xml" > "$work/previous.txt"
    metadata "$repo"
  fi
  cp "${new[@]}" "$repo/"
  metadata "$repo"
  referenced "$repo/repodata/repomd.xml" > "$work/current.txt"

  # A placeholder without existing metadata would be missing in the repository
  files=("$repo"/*.rpm)
  # (repodata/ also contains files of earlier runs, repomd.xml names the current ones)
  primary=$(grep -oE 'repodata/[^"]+-primary\.xml\.gz' "$repo/repodata/repomd.xml")
  listed=$(gzip -dc "$repo/$primary" | grep -c '<package type="rpm">' || true)
  if [ "$listed" -ne ${#files[@]} ]; then
    echo "::error::$prefix: $listed packages in the metadata, but ${#files[@]} in the repository"
    exit 1
  fi

  # repomd.xml last, so clients never see metadata that refers to missing files
  while read -r name; do
    aws s3 cp --only-show-errors --cache-control 'public, max-age=31536000, immutable' \
      "$repo/repodata/$name" "s3://$bucket/$prefix/repodata/$name" < /dev/null
  done < "$work/current.txt"
  aws s3 cp --only-show-errors --content-type text/xml --cache-control 'public, max-age=60' \
    "$repo/repodata/repomd.xml" "s3://$bucket/$prefix/repodata/repomd.xml"

  for name in "${expired[@]}"; do
    aws s3 rm --only-show-errors "s3://$bucket/$prefix/$name"
  done

  # Clients may still have the previous repomd.xml: its metadata always stays until the next run,
  # metadata of earlier runs for at least two days after its upload
  while read -r day time _ name; do
    if [ -n "$name" ] && [ "$name" != repomd.xml ] &&
      ! grep -qxF -- "$name" "$work/current.txt" "$work/previous.txt" &&
      [ $(($(date +%s) - $(date -d "$day $time" +%s))) -gt 172800 ]; then
      aws s3 rm --only-show-errors "s3://$bucket/$prefix/repodata/$name" < /dev/null
    fi
  done < "$work/repodata.txt"

  echo "$prefix: $listed packages, ${#expired[@]} removed"
done
