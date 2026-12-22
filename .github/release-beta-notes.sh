#!/usr/bin/env bash
# The notes of a beta's release on GitHub: what a beta is and how to try it, then the notes of the
# version it leads to (.github/release-notes.md). For the Release workflow.
set -euo pipefail

tag=${1:-${GITHUB_REF_NAME:?no tag}}
notes=${2:-.github/release-notes.md}
cat <<HEAD
> **This is a beta: a test build of myCar ${tag#v}, out before the normal release.** Expect bugs.
>
> To try it, download \`myCar-release.apk\` below and open it: Android installs it over your myCar and keeps your settings. The normal release installs over it the same way, and myCar offers it by itself when it is out. In myCar, from 0.8.3 on, Settings > General > Updates > Beta offers the test builds as they come out.

HEAD
cat "$notes"
