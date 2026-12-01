"""The shell blocks of one section of docs/INSTALL.md in their order (TASK-146, findings F1 and F2 of the review of
TASK-140). tests/test_return_blocks.py and tools/update/update-check.sh run exactly these blocks, so the guide is what
is tested.

    python3 guide_blocks.py INSTALL.md SECTION            lists "NUMBER LABEL" per block
    python3 guide_blocks.py INSTALL.md SECTION NUMBER     prints block NUMBER (from 1) without its indentation

The label is the bold text of the list item the block belongs to, for example "Anhalten:".
"""
import re
import sys
import textwrap


def blocks(text, section):
    start = text.index(f"\n## {section}\n")
    end = text.find("\n## ", start + 1)
    body = text[start:end if end != -1 else len(text)]
    found = []
    label = None
    lines = body.split("\n")
    index = 0
    while index < len(lines):
        line = lines[index]
        bold = re.match(r"\s*\d+\.\s+\*\*([^*]+)\*\*", line)
        if bold:
            label = bold.group(1).strip()
        if line.strip() == "```sh":
            indent = line[:len(line) - len(line.lstrip())]
            code = []
            index += 1
            while lines[index].strip() != "```":
                code.append(lines[index])
                index += 1
            if label is None:
                raise SystemExit(f"a block of section {section} belongs to no numbered step")
            found.append((label, textwrap.dedent("\n".join(code)) + "\n"))
        index += 1
    return found


def main():
    text = open(sys.argv[1], encoding="utf-8").read()
    found = blocks(text, sys.argv[2])
    if len(sys.argv) == 3:
        for number, (label, _) in enumerate(found, 1):
            print(number, label)
    else:
        sys.stdout.write(found[int(sys.argv[3]) - 1][1])


if __name__ == "__main__":
    main()
