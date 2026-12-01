#!/usr/bin/env bash
# The check of a release tag (TASK-132, DEC-162, rule 2; TASK-136, F7 of the review of TASK-132; TASK-139, F1 of the
# review of TASK-137). A version is published only for a tag vMAJOR.MINOR.PATCH on a commit that lies in the history of
# the fixed reference commit of main. Prints "VERSION COMMIT" (version without "v", the commit the tag names) when both
# hold and refuses otherwise; publishes nothing itself and runs no code of the tagged commit.
#
#   check-tag.sh TAG REFERENCE
#
# TAG must be fetched as refs/tags/TAG. REFERENCE is the full hash of the commit of main the workflow "Release" runs on
# (its GITHUB_SHA when started on main): the reference point is fixed at the start of the run, a commit that reaches main
# later is refused, and a moving name such as origin/main is not accepted. The workflow and this script come from that
# commit of main, never from the tag. tests/test_release_tools.py proves allowed and refused cases without a release.
# The protection against a tag or a run that is not Holger's is not here: the tag ruleset and the environment "release"
# with Holger as required reviewer (docs/INSTALL.md, "Veröffentlichen einer Version").
#
# The earliest releasable state (TASK-140, finding N1 of the review of TASK-139): older commits of main still carry a
# release workflow that reacts to pushed tags, and GitHub runs the workflow of the tagged commit for such a push. A tag is
# therefore accepted only on tools/release/first-releasable (read from the reference commit, not from the tag) or a later
# commit, and only when the workflows of the tagged commit pass the structural check below (TASK-146, F3).
set -euo pipefail
tag=${1:?tag}
reference=${2:?full hash of the reference commit of main}
if ! [[ "$tag" =~ ^v(0|[1-9][0-9]{0,5})\.(0|[1-9][0-9]{0,5})\.(0|[1-9][0-9]{0,5})$ ]]; then
  echo "Refused: the tag is not a version vMAJOR.MINOR.PATCH; nothing is published." >&2
  exit 1
fi
if ! [[ "$reference" =~ ^[0-9a-f]{40}$ ]] || ! git cat-file -e "$reference^{commit}" 2>/dev/null; then
  echo "Refused: the reference must be the full hash of a known commit of main; nothing is published." >&2
  exit 1
fi
if ! commit=$(git rev-parse --verify --quiet "refs/tags/$tag^{commit}"); then
  echo "Refused: the tag $tag is not known; nothing is published." >&2
  exit 1
fi
if ! git merge-base --is-ancestor "$commit" "$reference"; then
  echo "Refused: the tag $tag is not on main at the reference commit; nothing is published." >&2
  exit 1
fi
if ! first=$(git show "$reference:tools/release/first-releasable" 2>/dev/null) || ! [[ "$first" =~ ^[0-9a-f]{40}$ ]] \
    || ! git cat-file -e "$first^{commit}" 2>/dev/null; then
  echo "Refused: the reference commit names no earliest releasable state; nothing is published." >&2
  exit 1
fi
if ! git merge-base --is-ancestor "$first" "$commit"; then
  echo "Refused: the tag $tag is on a commit before the earliest releasable state $first; nothing is published." >&2
  exit 1
fi
# The workflows of the tagged commit (TASK-146, finding F3 of the review of TASK-140), read structurally and refused on any
# doubt: a read error, a missing release workflow, a release workflow whose top level "on" is anything but exactly the one
# event workflow_dispatch in block form (a single value, a list, a flow mapping, another event beside it, anchors, a
# second "on", a key that YAML 1.1 reads as true, tabs), and any other workflow that may write packages or contents or
# leaves its permissions to the defaults of the repository. Only that shape is accepted, so no spelling of push or create
# gets through. Runs no code of the tagged commit: git hands out the files, Python reads them as text.
if ! git cat-file -e "$commit:.github/workflows/release.yml" 2>/dev/null; then
  echo "Refused: the tagged commit has no release workflow .github/workflows/release.yml; nothing is published." >&2
  exit 1
fi
if ! reason=$(python3 -I - "$commit" <<'PY' 2>&1
import re
import subprocess
import sys

commit = sys.argv[1]


def git(*arguments):
    result = subprocess.run(["git", *arguments], capture_output=True)
    if result.returncode != 0:
        raise SystemExit("git " + " ".join(arguments[:1]) + " failed for the workflows of the tagged commit")
    return result.stdout


def text(path):
    try:
        return git("show", f"{commit}:{path}").decode("utf-8")
    except UnicodeDecodeError:
        raise SystemExit(f"{path} of the tagged commit is no UTF-8 text")


KEY = re.compile(r"""^(?P<key>[A-Za-z_][A-Za-z0-9_-]*|"[A-Za-z_][A-Za-z0-9_-]*"|'[A-Za-z_][A-Za-z0-9_-]*')[ ]*:(?:[ ]+(?P<rest>.*))?$""")
# Keys YAML 1.1 reads as a truth value; "on" itself is one of them and is the only one allowed, exactly once.
TRUTH = {"y", "yes", "n", "no", "true", "false", "on", "off"}


def significant(line):
    stripped = line.strip()
    return stripped != "" and not stripped.startswith("#")


def comment_or_empty(rest):
    return rest is None or rest.strip() == "" or rest.lstrip().startswith("#")


def release_events(source):
    lines = source.replace("\r\n", "\n").split("\n")
    if any("\t" in line[:len(line) - len(line.lstrip())] for line in lines):
        raise SystemExit("the release workflow indents with tabs")
    top = []
    for number, line in enumerate(lines):
        if not significant(line) or line[0] in " ":
            continue
        if number == 0 and line.strip() == "---":
            continue
        match = KEY.match(line)
        if not match:
            raise SystemExit(f"line {number + 1} of the release workflow is no plain key at the top level")
        top.append((number, match.group("key").strip("\"'"), match.group("rest")))
    keys = [key for _, key, _ in top]
    if len(keys) != len(set(keys)):
        raise SystemExit("the release workflow repeats a key at the top level")
    ambiguous = [key for key in keys if key.lower() in TRUTH and key != "on"]
    if ambiguous:
        raise SystemExit("the release workflow has a top level key YAML may read as true or false: " + ", ".join(ambiguous))
    found = [(number, rest) for number, key, rest in top if key == "on"]
    if len(found) != 1:
        raise SystemExit("the release workflow has no single top level key on")
    number, rest = found[0]
    if not comment_or_empty(rest):
        raise SystemExit("the events of the release workflow are not a block of events (on: " + rest.strip() + ")")
    end = next((n for n, _, _ in top if n > number), len(lines))
    block = [(n, line) for n, line in enumerate(lines[number + 1:end], number + 1) if significant(line)]
    if not block:
        raise SystemExit("the release workflow names no event")
    indent = len(block[0][1]) - len(block[0][1].lstrip(" "))
    events = []
    for n, line in block:
        depth = len(line) - len(line.lstrip(" "))
        if depth < indent:
            raise SystemExit(f"line {n + 1} of the release workflow breaks the indentation of its events")
        if depth > indent:
            continue
        match = KEY.match(line[indent:])
        if not match:
            raise SystemExit(f"line {n + 1} of the release workflow is no plain event")
        if not comment_or_empty(match.group("rest")):
            raise SystemExit(f"the event on line {n + 1} of the release workflow is not written as a block")
        events.append(match.group("key").strip("\"'"))
    if events != ["workflow_dispatch"]:
        raise SystemExit("the release workflow reacts to " + ", ".join(events) + "; only workflow_dispatch is allowed")


WRITE = re.compile(r"""(?i)\b(packages|contents)\b["']?\s*:\s*["']?write\b|write-all""")
PERMISSIONS = re.compile(r"""^["']?permissions["']?[ ]*:""", re.M)

release_events(text(".github/workflows/release.yml"))
for name in git("ls-tree", "-z", "--name-only", f"{commit}:.github/workflows").decode("utf-8").split("\0"):
    if not name or name == "release.yml":
        continue
    source = text(f".github/workflows/{name}")
    if WRITE.search(source):
        raise SystemExit(f"the workflow {name} of the tagged commit may write packages or contents")
    if not PERMISSIONS.search(source):
        raise SystemExit(f"the workflow {name} of the tagged commit leaves its permissions to the repository")
PY
); then
  echo "Refused: the workflows of the tagged commit do not pass the check (${reason:-no reason given}); nothing is published." >&2
  exit 1
fi
echo "${tag#v} $commit"
