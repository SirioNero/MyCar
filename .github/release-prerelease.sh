#!/usr/bin/env bash
# Marks a tag's release as a pre-release, and never GitHub's latest, unless the tag is written as a
# normal release (.github/release-kind.sh). For the Release workflow, as its first step.
#
# The release made on GitHub's "new release" page is there already when the workflow starts, and may
# have been published without "pre-release" ticked. From this step on it is a pre-release: minutes
# before the build is done and the APK attached, so the app's Stable channel and Obtainium never see
# an experimental release as the newest one. A tag written like neither kind is marked too, and the
# next step then stops the run: a mistake in a name stays on the safe side.
#
#   bash .github/release-prerelease.sh [tag]     (GH_TOKEN, GITHUB_REPOSITORY, GITHUB_REF_NAME)
set -euo pipefail

tag=${1:-${GITHUB_REF_NAME:?no tag}}
repo=${GITHUB_REPOSITORY:?no repository}

if bash "$(dirname "$0")/release-kind.sh" --normal "$tag"; then
    echo "$tag is written as a normal release: left as GitHub has it"
    exit 0
fi

id=$(gh api "repos/$repo/releases/tags/$tag" --jq .id 2>/dev/null || true)
if [ -z "$id" ]; then
    echo "no release for $tag yet: the last step makes it, as a pre-release"
    exit 0
fi
gh api -X PATCH "repos/$repo/releases/$id" -F prerelease=true -f make_latest=false \
    --jq '"release \(.id) of \(.tag_name): pre-release \(.prerelease)"' \
    || echo "could not mark $tag as a pre-release yet: the last step does"
