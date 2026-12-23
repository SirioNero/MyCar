#!/usr/bin/env python3
"""Every inline script of the workflows must parse as bash.

A workflow that runs only from a tag (Release) can't be tried before the tag is there: a quote out
of place in the "run:" of one step stopped the release of v0.8.3-alpha after the build, with no APK
attached. This reads .github/workflows/*.yml without a YAML library (the runners' Python has none
for sure), takes each "run:" (one line, or a "|" block), puts a plain word where GitHub fills in
an expression (${{ ... }}) and has bash parse it (bash -n: nothing runs). The Build workflow runs
it at every push.

    python3 tools/check_workflows.py              every workflow of .github/workflows
    python3 tools/check_workflows.py a.yml b.yml  these files
"""
import pathlib
import re
import subprocess
import sys

RUN = re.compile(r"^(\s*)(- )?run:\s*(.*)$")
EXPRESSION = re.compile(r"\$\{\{.*?\}\}", re.S)


def scripts(text):
    """The "run:" scripts of a workflow, each with the line it starts on."""
    lines = text.split("\n")
    found = []
    i = 0
    while i < len(lines):
        match = RUN.match(lines[i])
        if not match:
            i += 1
            continue
        column = len(match.group(1)) + (2 if match.group(2) else 0)
        rest = match.group(3).strip()
        start = i + 1
        i += 1
        if rest[:1] in ("|", ">"):
            # A block: every line under it that is blank or sits further in than "run".
            block = []
            while i < len(lines) and (not lines[i].strip() or len(lines[i]) - len(lines[i].lstrip()) > column):
                block.append(lines[i])
                i += 1
            indents = [len(line) - len(line.lstrip()) for line in block if line.strip()]
            cut = min(indents) if indents else 0
            found.append((start, "\n".join(line[cut:] for line in block)))
        elif rest:
            if len(rest) > 1 and rest[0] == rest[-1] and rest[0] in "'\"":
                rest = rest[1:-1]
            found.append((start, rest))
    return found


def check(path):
    bad = 0
    found = scripts(path.read_text(encoding="utf-8"))
    for line, script in found:
        # GitHub fills an expression in before bash sees the script: a plain word stands for it.
        result = subprocess.run(
            ["bash", "-n"], input=EXPRESSION.sub("EXPRESSION", script), capture_output=True, text=True
        )
        if result.returncode != 0:
            bad += 1
            said = result.stderr.strip().replace("\n", " | ")
            print(f"{path}:{line}: this step's script doesn't parse: {said}")
    return len(found), bad


def main():
    paths = [pathlib.Path(p) for p in sys.argv[1:]] or sorted(pathlib.Path(".github/workflows").glob("*.yml"))
    if not paths:
        print("no workflows found")
        return 1
    total = bad = 0
    for path in paths:
        n, b = check(path)
        total += n
        bad += b
    print(f"{len(paths)} workflows, {total} scripts: " + ("all parse" if not bad else f"{bad} don't parse"))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
