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
# Since TASK-156 (F3 of the follow up review of TASK-146) the rights are read from a YAML tree with decoded keys and values
# at workflow and job level by the strict reader below (standard library only, so the check also runs before a push on
# the machine of the person who sets the tag); every form it cannot read beyond doubt refuses the tag.
if ! git cat-file -e "$commit:.github/workflows/release.yml" 2>/dev/null; then
  echo "Refused: the tagged commit has no release workflow .github/workflows/release.yml; nothing is published." >&2
  exit 1
fi
if ! reason=$(python3 -I - "$commit" <<'PY' 2>&1
import re
import subprocess
import sys
import unicodedata

commit = sys.argv[1]


def git(*arguments):
    result = subprocess.run(["git", *arguments], capture_output=True)
    if result.returncode != 0:
        raise SystemExit("git " + " ".join(arguments[:1]) + " failed for the workflows of the tagged commit")
    return result.stdout


def doubtful(character):
    # Characters another YAML parser may read as a line break, as white space, drop or treat differently than this
    # reader, which splits only at \n and knows only the space as white space (TASK-156, K1 of the separate Claude
    # review): every C0 control including the tab (a carriage return only right before a line feed), DEL, the C1 block
    # with NEL U+0085, every space other than U+0020 such as U+00A0 or U+3000, the separators U+2028 and U+2029, every
    # format character such as the byte order mark or a zero width character, and unassigned or private code points,
    # anywhere in the file. Letters such as umlauts in comments stay allowed.
    code = ord(character)
    if character in "\n ":
        return False
    return code < 0x20 or 0x7F <= code <= 0x9F or unicodedata.category(character) in {"Cf", "Zl", "Zp", "Zs", "Cs", "Co", "Cn"}


def text(path):
    try:
        content = git("show", f"{commit}:{path}").decode("utf-8")
    except UnicodeDecodeError:
        raise SystemExit(f"{path} of the tagged commit is no UTF-8 text")
    content = content.replace("\r\n", "\n")
    for line, row in enumerate(content.split("\n"), 1):
        for character in row:
            if doubtful(character):
                raise SystemExit(f"{path} of the tagged commit holds the character U+{ord(character):04X} in line {line},"
                                 " which YAML parsers read differently; no tag is accepted")
    return content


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


# A strict reader of the YAML the workflows use (TASK-156, F3 of the follow up review of TASK-146). It decodes keys and
# values (quoted scalars with their escapes) into a tree and refuses everything whose meaning it cannot establish beyond
# doubt: anchors, aliases, tags, merge and complex keys, duplicate keys, directives, further documents, tabs in the
# indentation, quoted or flow values over several lines, plain values continued on the next line, unknown escapes.
class Doubt(Exception):
    pass


class Block(str):
    """The text of a block scalar (| or >); never accepted where a right is read."""


INDICATORS = "-?:,[]{}#&*!|>'\"%@`"
SIMPLE_ESCAPES = {"0": "\0", "a": "\a", "b": "\b", "t": "\t", "\t": "\t", "n": "\n", "v": "\v", "f": "\f", "r": "\r",
                  "e": "\x1b", " ": " ", '"': '"', "/": "/", "\\": "\\", "N": "\x85", "_": "\xa0", "L": " ",
                  "P": " "}
HEX_ESCAPES = {"x": 2, "u": 4, "U": 8}


def double_quoted(text, start):
    """The decoded value of the double quoted scalar at text[start] and the position after its closing quote."""
    out = []
    i = start + 1
    while i < len(text):
        c = text[i]
        if c == '"':
            return "".join(out), i + 1
        if c == "\\":
            if i + 1 >= len(text):
                raise Doubt("a quoted value continues on the next line")
            e = text[i + 1]
            if e in SIMPLE_ESCAPES:
                out.append(SIMPLE_ESCAPES[e])
                i += 2
                continue
            if e in HEX_ESCAPES:
                digits = text[i + 2:i + 2 + HEX_ESCAPES[e]]
                if len(digits) != HEX_ESCAPES[e] or any(d not in "0123456789abcdefABCDEF" for d in digits):
                    raise Doubt("an escape without its hex digits")
                code = int(digits, 16)
                if code > 0x10FFFF or 0xD800 <= code <= 0xDFFF:
                    raise Doubt("an escape that names no character")
                out.append(chr(code))
                i += 2 + HEX_ESCAPES[e]
                continue
            raise Doubt("an unknown escape \\" + e)
        out.append(c)
        i += 1
    raise Doubt("a quoted value continues on the next line")


def single_quoted(text, start):
    out = []
    i = start + 1
    while i < len(text):
        if text[i] == "'":
            if text[i + 1:i + 2] == "'":
                out.append("'")
                i += 2
                continue
            return "".join(out), i + 1
        out.append(text[i])
        i += 1
    raise Doubt("a quoted value continues on the next line")


def rest_is_comment(text, i):
    rest = text[i:]
    if rest.strip() == "":
        return True
    stripped = rest.lstrip(" ")
    return stripped.startswith("#") and (rest[0] == " " or (i > 0 and text[i - 1] == " "))


def plain_end(text, start, flow):
    """End of a plain scalar starting at text[start]: before " #", and in flow context before , ] } and ": "."""
    i = start
    while i < len(text):
        c = text[i]
        if c == "#" and i > start and text[i - 1] == " ":
            break
        if flow and c in ",[]{}":
            break
        if c == ":" and (i + 1 == len(text) or text[i + 1] == " " or (flow and text[i + 1] in ",[]{}")):
            break
        i += 1
    return text[start:i].rstrip(" "), i


def check_plain(value):
    if value == "":
        return
    if value[0] in INDICATORS and not (value[0] in "-?:" and len(value) > 1 and value[1] not in " "):
        raise Doubt("a value that starts with an indicator: " + value[:20])
    if value[0] in "&*!":
        raise Doubt("an anchor, alias or tag")


def scalar_or_flow(text, start, flow):
    """A value inside one line: quoted, flow collection or plain. Returns (value, position after it)."""
    c = text[start] if start < len(text) else ""
    if c == '"':
        return double_quoted(text, start)
    if c == "'":
        return single_quoted(text, start)
    if c == "[":
        return flow_sequence(text, start)
    if c == "{":
        return flow_mapping(text, start)
    if c in "&*!|>%@`?" or (c == "-" and text[start + 1:start + 2] in ("", " ")):
        raise Doubt("an anchor, alias, tag, block value or indicator inside a line")
    value, end = plain_end(text, start, flow)
    check_plain(value)
    return value, end


def skip_spaces(text, i):
    while i < len(text) and text[i] == " ":
        i += 1
    return i


def flow_sequence(text, start):
    items = []
    i = skip_spaces(text, start + 1)
    if i < len(text) and text[i] == "]":
        return items, i + 1
    while True:
        if i >= len(text):
            raise Doubt("a flow list continues on the next line")
        value, i = scalar_or_flow(text, i, True)
        i = skip_spaces(text, i)
        if i < len(text) and text[i] == ":":
            raise Doubt("a mapping inside a flow list")
        items.append(value)
        if i >= len(text):
            raise Doubt("a flow list continues on the next line")
        if text[i] == "]":
            return items, i + 1
        if text[i] != ",":
            raise Doubt("an unexpected character in a flow list")
        i = skip_spaces(text, i + 1)


def flow_mapping(text, start):
    mapping = {}
    i = skip_spaces(text, start + 1)
    if i < len(text) and text[i] == "}":
        return mapping, i + 1
    while True:
        if i >= len(text):
            raise Doubt("a flow mapping continues on the next line")
        if text[i] in "[{":
            raise Doubt("a collection as key")
        key, i = scalar_or_flow(text, i, True)
        i = skip_spaces(text, i)
        value = None
        if i < len(text) and text[i] == ":":
            i = skip_spaces(text, i + 1)
            if i < len(text) and text[i] not in ",}":
                value, i = scalar_or_flow(text, i, True)
                i = skip_spaces(text, i)
        add(mapping, key)
        mapping[key] = value
        if i >= len(text):
            raise Doubt("a flow mapping continues on the next line")
        if text[i] == "}":
            return mapping, i + 1
        if text[i] != ",":
            raise Doubt("an unexpected character in a flow mapping")
        i = skip_spaces(text, i + 1)


def add(mapping, key):
    if not isinstance(key, str):
        raise Doubt("a key that is no text")
    if key == "<<":
        raise Doubt("a merge key")
    if key in mapping:
        raise Doubt("the key " + key + " appears twice")


class Reader:
    def __init__(self, source):
        if "\r" in source.replace("\r\n", ""):
            raise Doubt("a lone carriage return")
        self.lines = source.replace("\r\n", "\n").split("\n")
        if self.lines and self.lines[0].startswith("﻿"):
            raise Doubt("a byte order mark")

    def significant(self, n):
        """The next line from n on that carries content, as (number, indent, text), or None."""
        while n < len(self.lines):
            line = self.lines[n]
            body = line.lstrip(" ")
            if body.strip() == "" or body.startswith("#"):
                if "\t" in line[:len(line) - len(line.lstrip(" \t"))] and body.strip() != "":
                    raise Doubt("a tab in the indentation")
                n += 1
                continue
            if body.startswith("\t"):
                raise Doubt("a tab in the indentation")
            return n, len(line) - len(body), body
        return None

    def document(self):
        first = self.significant(0)
        if first is None:
            raise Doubt("an empty workflow")
        n, indent, text = first
        if text.startswith("%"):
            raise Doubt("a directive")
        if text.rstrip() == "---" or text.startswith("--- "):
            if text.rstrip() != "---":
                raise Doubt("a value on the line of the document start")
            first = self.significant(n + 1)
            if first is None:
                raise Doubt("an empty workflow")
            n, indent, text = first
        if indent != 0:
            raise Doubt("the workflow does not start at the left margin")
        value, n = self.node(n, 0)
        rest = self.significant(n)
        if rest is not None:
            raise Doubt(f"line {rest[0] + 1} is outside the structure (a further document or a broken indentation)")
        return value

    def node(self, n, indent):
        """The block node whose first line is n at exactly this indentation."""
        _, _, text = self.significant(n)
        if text == "-" or text.startswith("- "):
            return self.sequence(n, indent)
        return self.mapping(n, indent)

    def key_of(self, text, number):
        if text[0] in "?":
            raise Doubt(f"a complex key on line {number + 1}")
        if text[0] == '"':
            key, i = double_quoted(text, 0)
        elif text[0] == "'":
            key, i = single_quoted(text, 0)
        else:
            if text[0] in INDICATORS:
                raise Doubt(f"line {number + 1} starts with an indicator")
            key, i = plain_end(text, 0, False)
            if text[0] in "&*!":
                raise Doubt("an anchor, alias or tag")
        i = skip_spaces(text, i)
        if i >= len(text) or text[i] != ":" or (i + 1 < len(text) and text[i + 1] != " "):
            raise Doubt(f"line {number + 1} is no key with a value")
        return key, skip_spaces(text, i + 1)

    def mapping(self, n, indent):
        mapping = {}
        while True:
            found = self.significant(n)
            if found is None or found[1] < indent:
                return mapping, n if found is None else found[0]
            number, depth, text = found
            if depth > indent:
                raise Doubt(f"line {number + 1} breaks the indentation")
            if text == "-" or text.startswith("- "):
                return mapping, number
            if text.rstrip() in ("---", "...") or text.startswith("--- "):
                raise Doubt(f"a further document on line {number + 1}")
            key, i = self.key_of(text, number)
            add(mapping, key)
            mapping[key], n = self.value(text, i, number, indent, in_mapping=True)

    def sequence(self, n, indent):
        items = []
        while True:
            found = self.significant(n)
            if found is None or found[1] < indent:
                return items, n if found is None else found[0]
            number, depth, text = found
            if depth > indent:
                raise Doubt(f"line {number + 1} breaks the indentation")
            if not (text == "-" or text.startswith("- ")):
                return items, number
            i = skip_spaces(text, 1)
            if i >= len(text) or text[i] == "#":
                value, n = self.nested(number + 1, indent, allow_same=False)
                items.append(value)
                continue
            inner = text[i:]
            # "- key: value" opens a mapping whose keys stand at the column of the first key.
            column = depth + i
            if self.looks_like_key(inner):
                self.lines[number] = " " * column + inner
                value, n = self.mapping(number, column)
                items.append(value)
                continue
            if inner == "-" or inner.startswith("- "):
                raise Doubt(f"a nested list on one line {number + 1}")
            value, n = self.value(text, i, number, indent, in_mapping=False)
            items.append(value)

    def looks_like_key(self, text):
        try:
            self.key_of(text, -1)
            return True
        except Doubt:
            return False

    def nested(self, n, indent, allow_same):
        found = self.significant(n)
        if found is None:
            return None, n
        number, depth, text = found
        if depth > indent:
            return self.node(number, depth)
        if allow_same and depth == indent and (text == "-" or text.startswith("- ")):
            return self.sequence(number, depth)
        return None, number

    def value(self, text, i, number, indent, in_mapping):
        if i >= len(text) or text[i] == "#":
            return self.nested(number + 1, indent, allow_same=in_mapping)
        c = text[i]
        if c in "|>":
            return self.block_scalar(text[i:], number, indent)
        value, end = scalar_or_flow(text, i, False)
        if not rest_is_comment(text, end):
            raise Doubt(f"line {number + 1} goes on after its value")
        following = self.significant(number + 1)
        if following is not None and following[1] > indent and not (in_mapping is False and following[1] <= indent):
            # A plain value continued on the next line, or a nested node under a value.
            raise Doubt(f"the value on line {number + 1} continues on the next line")
        return value, number + 1

    def block_scalar(self, header, number, indent):
        head = header.split(" #", 1)[0].rstrip()
        if not all(c in "|>+-0123456789" for c in head) or head.count("|") + head.count(">") != 1:
            raise Doubt(f"a block value with an unknown header on line {number + 1}")
        n = number + 1
        body = []
        while n < len(self.lines):
            line = self.lines[n]
            if line.strip() == "" or len(line) - len(line.lstrip(" ")) > indent:
                body.append(line)
                n += 1
                continue
            break
        while body and body[-1].strip() == "":
            body.pop()
            n -= 1
        content = [line for line in body if line.strip()]
        margin = min((len(line) - len(line.lstrip(" ")) for line in content), default=0)
        return Block("\n".join(line[margin:] for line in body)), n


# The rights GitHub knows for the token of a workflow and the values of each; any other name or value is a doubt.
SCOPES = {"actions", "attestations", "checks", "contents", "deployments", "discussions", "id-token", "issues", "models",
          "packages", "pages", "pull-requests", "repository-projects", "security-events", "statuses"}
LEVELS = {"read", "write", "none"}
MISSING = object()


def rights(value, where):
    """Refuses rights that may write packages or contents, and every value whose meaning is not certain."""
    if isinstance(value, Block) or value is None:
        raise SystemExit(f"{where} has permissions without a plain value")
    if isinstance(value, str):
        if value == "read-all":
            return
        if value == "write-all":
            raise SystemExit(f"{where} may write packages or contents (write-all)")
        raise SystemExit(f"{where} has unknown permissions {value!r}")
    if not isinstance(value, dict):
        raise SystemExit(f"{where} has permissions that are no mapping")
    for scope, level in value.items():
        if scope not in SCOPES:
            raise SystemExit(f"{where} names an unknown permission {scope!r}")
        if isinstance(level, Block) or level not in LEVELS:
            raise SystemExit(f"{where} gives {scope} the unknown value {level!r}")
        if scope in ("contents", "packages") and level == "write":
            raise SystemExit(f"{where} may write packages or contents ({scope}: write)")


def workflow_rights(name, source):
    try:
        tree = Reader(source).document()
    except Doubt as doubt:
        raise SystemExit(f"the workflow {name} of the tagged commit cannot be read beyond doubt: {doubt}")
    if not isinstance(tree, dict):
        raise SystemExit(f"the workflow {name} of the tagged commit is no mapping")
    top = tree.get("permissions", MISSING)
    if top is not MISSING:
        rights(top, f"the workflow {name}")
    jobs = tree.get("jobs", MISSING)
    if not isinstance(jobs, dict) or not jobs:
        raise SystemExit(f"the workflow {name} of the tagged commit has no jobs to check")
    for job, body in jobs.items():
        if not isinstance(body, dict):
            raise SystemExit(f"the job {job} of the workflow {name} is no mapping")
        own = body.get("permissions", MISSING)
        if own is MISSING and top is MISSING:
            raise SystemExit(f"the workflow {name} of the tagged commit leaves its permissions to the repository (job {job})")
        if own is not MISSING:
            rights(own, f"the job {job} of the workflow {name}")


release_events(text(".github/workflows/release.yml"))
try:
    if not isinstance(Reader(text(".github/workflows/release.yml")).document(), dict):
        raise SystemExit("the release workflow is no mapping")
except Doubt as doubt:
    raise SystemExit(f"the release workflow cannot be read beyond doubt: {doubt}")
for entry in git("ls-tree", "-z", f"{commit}:.github/workflows").decode("utf-8").split("\0"):
    if not entry:
        continue
    mode_type_object, name = entry.split("\t", 1)
    if mode_type_object.split()[1] != "blob":
        raise SystemExit(f"the workflow {name} of the tagged commit is no file")
    if name == "release.yml":
        continue
    workflow_rights(name, text(f".github/workflows/{name}"))
PY
); then
  echo "Refused: the workflows of the tagged commit do not pass the check (${reason:-no reason given}); nothing is published." >&2
  exit 1
fi
echo "${tag#v} $commit"
