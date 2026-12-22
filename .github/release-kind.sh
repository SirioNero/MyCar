#!/usr/bin/env bash
# Which kind of release a tag asks for: for the Release workflow, and run by hand to try a tag
# (bash .github/release-kind.sh v0.8.3-beta1).
#
# myCar comes out in two kinds of release, both built from the same commit:
#   v0.8.3-alpha   the normal one, named as app/build.gradle.kts names it.
#   v0.8.3-beta1   an experimental one, out first for whoever wants to try it: named after its tag.
#
# Prints the step's outputs: beta=false, or beta=true and version=<the name to build the app under>.
# A tag with "beta" in it that isn't written v<numbers>-beta<count>, or whose numbers aren't the ones
# of the version in build.gradle.kts, stops the run: better no APK than one under a wrong name, since
# the app tells which version is newer by the name.
set -euo pipefail

tag=${1:-${GITHUB_REF_NAME:?no tag}}
gradle=${2:-app/build.gradle.kts}

case "${tag,,}" in
    *beta*) ;;
    *) echo "beta=false"; exit 0 ;;
esac

if ! [[ $tag =~ ^v([0-9]+(\.[0-9]+)*)-beta([1-9][0-9]*)$ ]]; then
    echo "The tag $tag has \"beta\" in it, but a beta's tag is written like v0.8.3-beta1." >&2
    exit 1
fi
numbers=${BASH_REMATCH[1]}

# The version this commit is, as its normal release is named: "0.8.3-alpha" gives 0.8.3.
ours=$(sed -nE 's/.*versionName = .*\?: "([0-9]+(\.[0-9]+)*)[^"]*".*/\1/p' "$gradle" | head -1)
if [ -z "$ours" ]; then
    echo "No version found in $gradle." >&2
    exit 1
fi
if [ "$numbers" != "$ours" ]; then
    echo "The tag $tag is a beta of $numbers, but this commit is $ours: a beta has the numbers of the release it leads to." >&2
    exit 1
fi

echo "beta=true"
echo "version=${tag#v}"
