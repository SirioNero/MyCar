#!/usr/bin/env bash
# The notes of an experimental release on GitHub: what it is and how to try it, then the notes of the
# version it leads to (.github/release-notes.md). For the Release workflow.
#
#   bash .github/release-experimental-notes.sh [tag] [notes]
set -euo pipefail

tag=${1:-${GITHUB_REF_NAME:?no tag}}
notes=${2:-.github/release-notes.md}
cat <<HEAD
> **This is an experimental release: myCar ${tag#v}, a test build out before the normal release.** Expect bugs.
>
> To try it, download \`myCar-release.apk\` below and open it: Android installs it over your myCar and keeps your settings. From then on myCar offers the next test builds by itself, and the normal release when it is out: that one installs over this the same way. On a normal release, Settings > General > Updates > Experimental offers the test builds as they come out.

HEAD
cat "$notes"
