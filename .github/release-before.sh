#!/usr/bin/env bash
# The tag of the normal release before the one a tag makes: where GitHub's own list of changes, under
# a release's notes, should start. For the Release workflow.
#
# Left to GitHub, the list starts from the release before, whatever its kind: for the normal release
# that follows an experimental one built from the same commit that is the experimental one, and the
# list comes out empty. So: the newest release that is neither a draft nor a pre-release (every
# experimental release is one, .github/release-prerelease.sh), and that came out before this tag's
# own release (when that one is there already). Prints nothing when there is none.
#
#   bash .github/release-before.sh                        asks GitHub (GH_TOKEN, GITHUB_REPOSITORY, GITHUB_REF_NAME)
#   bash .github/release-before.sh v0.8.3-beta list.json  the same on a saved answer of GitHub's releases API
set -euo pipefail

tag=${1:-${GITHUB_REF_NAME:?no tag}}
if [ -n "${2:-}" ]; then
    json=$(cat "$2")
else
    json=$(gh api "repos/${GITHUB_REPOSITORY:?no repository}/releases?per_page=30")
fi
jq -r --arg tag "$tag" '
    . as $all
    | ([$all[] | select(.tag_name == $tag)] | first) as $me
    | [ $all[]
        | select((.draft | not) and (.prerelease | not))
        | select(.tag_name != $tag)
        | select($me == null or $me.published_at == null or .published_at < $me.published_at) ]
    | first | .tag_name // ""' <<< "$json"
