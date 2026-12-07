#!/usr/bin/env python3
"""Executable mutation list of the AI assistance (TASK-149, H2).

Every entry of manifest.json names one exact replacement in one source file, the test that must catch it and the test that must be
the first one to fail. The tool applies the replacement, runs the test, restores the file in every case (also on an interrupt)
and writes a table of what happened. A mutation counts as caught only when the unchanged tree is green for the same test, the
mutated tree is red and the expected test is the first failing one (TASK-150, H2). A change that does not compile is an error, never a catch.

    python3 tools/mutations/run.py --check              # the manifest against the tree, no test is run (used by tests/)
    python3 tools/mutations/run.py --list               # the entries
    python3 tools/mutations/run.py --ids F5-fence       # run the entries with this prefix, in the tree of --root
    python3 tools/mutations/run.py --report out.md      # run everything and write the table

Run it in a clean worktree of the commit to be judged (git worktree add DIR HEAD), never in a tree with uncommitted work: the
files are changed in place for the duration of one run and put back afterwards. Backend runs need the settings of the normal
backend tests (MUTATION_MVN_ARGS holds extra arguments of Maven, e.g. the JDBC settings of a local database); browser runs need
TASKMANAGER_BROWSER and the installed dependencies of frontend/.
"""
from __future__ import annotations

import argparse
import atexit
import glob
import html
import json
import os
import shlex
import signal
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULT_ROOT = HERE.parent.parent
MANIFEST = HERE / "manifest.json"
ACTIVE = Path(tempfile.gettempdir()) / "taskmanager-mutations-active.json"
RUNNERS = ("backend", "node", "browser")

_restore_list: list[tuple[Path, bytes]] = []


def load_manifest(path: Path = MANIFEST) -> list[dict]:
    data = json.loads(path.read_text(encoding="utf-8"))
    return data["mutations"]


def occurrences(root: Path, entry: dict) -> int:
    return (root / entry["file"]).read_text(encoding="utf-8").count(entry["replace"])


def check_entry(root: Path, entry: dict) -> list[str]:
    """The problems of one entry against the tree: an exact, single, effective replacement and tests that exist."""
    problems: list[str] = []
    for key in ("id", "finding", "layer", "file", "replace", "with", "runner", "tests", "expect"):
        if key not in entry:
            problems.append(f"{entry.get('id', '?')}: missing {key}")
    if problems:
        return problems
    name = entry["id"]
    if entry["runner"] not in RUNNERS:
        problems.append(f"{name}: unknown runner {entry['runner']}")
    if not (root / entry["file"]).is_file():
        return problems + [f"{name}: no such file {entry['file']}"]
    count = occurrences(root, entry)
    if count != 1:
        problems.append(f"{name}: the replaced text occurs {count} times in {entry['file']}, not once")
    if entry["replace"] == entry["with"]:
        problems.append(f"{name}: the replacement does not change anything")
    if not entry["tests"]:
        problems.append(f"{name}: no test")
    for test in entry["tests"]:
        source = test_source(root, entry["runner"], test)
        if source is None:
            problems.append(f"{name}: no test file for {test}")
        elif test.get("name") and test["name"] not in source.read_text(encoding="utf-8"):
            problems.append(f"{name}: the test name {test['name']!r} is not in {source.relative_to(root)}")
    for kept in entry.get("keep", []):
        if not any(test.get("name") == kept or test_has(root, entry["runner"], test, kept) for test in entry["tests"]):
            problems.append(f"{name}: the test to keep green {kept!r} is not named in any test of the entry")
    if not entry["expect"]:
        problems.append(f"{name}: no expected first failing test")
    elif not any(entry["expect"] in (test.get("name") or "") or test_has(root, entry["runner"], test, entry["expect"])
                 for test in entry["tests"]):
        problems.append(f"{name}: the expected test {entry['expect']!r} is not named in any test of the entry")
    return problems


def test_source(root: Path, runner: str, test: dict) -> Path | None:
    """The file that holds a test selector: backend {class}, node and browser {file}."""
    if runner == "backend":
        found = sorted((root / "backend" / "src" / "test").rglob(test["class"] + ".java"))
        return found[0] if len(found) == 1 else None
    path = root / "frontend" / "tests" / ("browser" if runner == "browser" else "") / test["file"]
    return path if path.is_file() else None


def test_has(root: Path, runner: str, test: dict, text: str) -> bool:
    source = test_source(root, runner, test)
    return source is not None and text in source.read_text(encoding="utf-8")


def restore_all() -> None:
    while _restore_list:
        path, original = _restore_list.pop()
        path.write_bytes(original)
    if ACTIVE.exists():
        ACTIVE.unlink()


def on_signal(signum, _frame) -> None:
    restore_all()
    sys.exit(128 + signum)


def apply(root: Path, entry: dict) -> None:
    path = root / entry["file"]
    original = path.read_bytes()
    text = original.decode("utf-8")
    if text.count(entry["replace"]) != 1:
        raise RuntimeError(f"{entry['id']}: the replaced text does not occur exactly once")
    _restore_list.append((path, original))
    # A record outside the tree, so a killed run can be undone with --restore.
    ACTIVE.write_text(json.dumps({"file": str(path), "original": original.decode("utf-8")}), encoding="utf-8")
    path.write_text(text.replace(entry["replace"], entry["with"], 1), encoding="utf-8")


def run(command: list[str], cwd: Path, env: dict | None = None, timeout: int = 1800) -> subprocess.CompletedProcess:
    merged = dict(os.environ)
    merged.update(env or {})
    return subprocess.run(command, cwd=cwd, env=merged, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, timeout=timeout)


def failing_backend(root: Path) -> tuple[list[str], int]:
    failed: list[str] = []
    total = 0
    for report in sorted(glob.glob(str(root / "backend" / "target" / "surefire-reports" / "TEST-*.xml")), key=os.path.getmtime):
        suite = ET.parse(report).getroot()
        for case in suite.findall("testcase"):
            total += 1
            if case.find("failure") is not None or case.find("error") is not None:
                failed.append(case.get("classname", "").rsplit(".", 1)[-1] + "#" + case.get("name", ""))
    return failed, total


def run_backend(root: Path, tests: list[dict]) -> tuple[list[str], int, int]:
    selector = ",".join(test["class"] + ("#" + test["name"] if test.get("name") else "") for test in tests)
    reports = root / "backend" / "target" / "surefire-reports"
    for old in glob.glob(str(reports / "TEST-*.xml")):
        os.unlink(old)
    command = ["./mvnw", "-q", "-o", "test", f"-Dtest={selector}", "-Dsurefire.failIfNoSpecifiedTests=false"]
    command += shlex.split(os.environ.get("MUTATION_MVN_ARGS", ""))
    done = run(command, root / "backend")
    failed, total = failing_backend(root)
    return failed, total, done.returncode


def clean_xml(data: bytes) -> str:
    """The report of the test runner without the characters XML 1.0 does not allow (the colour codes of a failure message)."""
    text = data.decode("utf-8", errors="replace")
    return "".join(ch for ch in text if ch in "\t\n\r" or " " <= ch <= "\ud7ff" or "\ue000" <= ch <= "\ufffd" or ch >= "\U00010000")


def run_node(root: Path, tests: list[dict], browser: bool) -> tuple[list[str], int, int]:
    frontend = root / "frontend"
    if browser:
        build = run(["npx", "vite", "build"], frontend)
        if build.returncode != 0:
            return [], 0, build.returncode
    failed: list[str] = []
    total = 0
    code = 0
    for test in tests:
        with tempfile.NamedTemporaryFile(suffix=".xml", delete=False) as handle:
            destination = handle.name
        command = ["node", "--test", "--test-reporter=junit", f"--test-reporter-destination={destination}"]
        if test.get("pattern"):
            command.append(f"--test-name-pattern={test['pattern']}")
        command.append(("tests/browser/" if browser else "tests/") + test["file"])
        env = {"NO_COLOR": "1", "FORCE_COLOR": "0"}
        if browser:
            env["TASKMANAGER_BROWSER"] = os.environ.get("TASKMANAGER_BROWSER", "")
        done = run(command, frontend, env)
        code = code or done.returncode
        try:
            suite = ET.fromstring(clean_xml(Path(destination).read_bytes()))
        except ET.ParseError:
            return failed, total, 2
        finally:
            os.unlink(destination)
        for case in suite.iter("testcase"):
            if case.get("name") == test["file"] or case.find("skipped") is not None:
                continue
            total += 1
            if case.find("failure") is not None:
                failed.append(test["file"] + "#" + (case.get("name") or ""))
    return failed, total, code


def execute(root: Path, entry: dict) -> tuple[list[str], int, int]:
    if entry["runner"] == "backend":
        return run_backend(root, entry["tests"])
    return run_node(root, entry["tests"], entry["runner"] == "browser")


def judge(entry: dict, baseline: tuple[list[str], int, int], mutated: tuple[list[str], int, int]) -> tuple[str, str]:
    """The verdict of one entry and the first failing test of the mutated run."""
    base_failed, base_total, _ = baseline
    failed, total, code = mutated
    if base_total == 0:
        return "error", ""
    if base_failed:
        return "baseline red", ""
    if total == 0:
        return "error", ""
    if not failed:
        return "survived", ""
    first = failed[0]
    # TASK-150, H2: the expected test must be the FIRST one that fails, not merely one of them; an entry whose expected test is
    # second names the wrong layer. An entry that selects one test by its pattern makes that test the only one.
    if entry["expect"] not in first:
        return "other first failure", first
    # A test the entry names under "keep" proves what the mutation must NOT touch: it stays green, or the entry is not a clean catch.
    if any(kept in name for name in failed for kept in entry.get("keep", [])):
        return "keep violated", first
    return "caught", first


def selected(entries: list[dict], ids: list[str] | None) -> list[dict]:
    if not ids:
        return entries
    return [entry for entry in entries if any(entry["id"].startswith(prefix) for prefix in ids)]


def cell(text: str) -> str:
    """A table cell: the names a test runner reports can hold escaped characters and the bar of a table."""
    return html.unescape(html.unescape(text)).replace("|", "\\|").replace("\n", " ")


def table(results: list[dict]) -> str:
    lines = [
        "| Id | Befund | Schicht | Datei | Test | Erwartete Abweichung | Bleibt grün | Erste Abweichung | Ergebnis |",
        "| --- | --- | --- | --- | --- | --- | --- | --- | --- |",
    ]
    for item in results:
        tests = "<br>".join(
            (test.get("class") or test.get("file")) + ("#" + test["name"] if test.get("name") else (" ~ " + test["pattern"] if test.get("pattern") else ""))
            for test in item["tests"]
        )
        lines.append(
            f"| {item['id']} | {item['finding']} | {cell(item['layer'])} | `{item['file'].rsplit('/', 1)[-1]}` | {cell(tests)} | "
            f"{cell(item['expect'])} | {'<br>'.join(item.get('keep', [])) or 'keiner'} | {cell(item.get('first') or 'keiner')} | {item['verdict']} |"
        )
    return "\n".join(lines) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT, help="the tree to mutate; use a clean worktree")
    parser.add_argument("--manifest", type=Path, default=MANIFEST)
    parser.add_argument("--check", action="store_true", help="check the manifest against the tree and stop")
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--restore", action="store_true", help="put back the file of a killed run")
    parser.add_argument("--ids", nargs="*", help="run only entries whose id starts with one of these")
    parser.add_argument("--report", type=Path, help="write the table as Markdown")
    parser.add_argument("--json", type=Path, help="write the results as JSON")
    options = parser.parse_args()
    root = options.root.resolve()

    if options.restore:
        if ACTIVE.exists():
            record = json.loads(ACTIVE.read_text(encoding="utf-8"))
            Path(record["file"]).write_text(record["original"], encoding="utf-8")
            ACTIVE.unlink()
            print("restored", record["file"])
        else:
            print("nothing to restore")
        return 0

    entries = load_manifest(options.manifest)
    if options.list:
        for entry in selected(entries, options.ids):
            print(entry["id"], entry["finding"], entry["file"], "->", entry["expect"])
        return 0
    problems = [problem for entry in entries for problem in check_entry(root, entry)]
    ids = [entry["id"] for entry in entries]
    problems += [f"{name}: id used twice" for name in sorted({i for i in ids if ids.count(i) > 1})]
    if problems:
        print("\n".join(problems), file=sys.stderr)
        return 1
    if options.check:
        print(f"{len(entries)} mutations checked")
        return 0

    if ACTIVE.exists():
        print(f"a run was killed before it put a file back: see {ACTIVE}, then run with --restore", file=sys.stderr)
        return 2
    atexit.register(restore_all)
    signal.signal(signal.SIGINT, on_signal)
    signal.signal(signal.SIGTERM, on_signal)

    baselines: dict[str, tuple[list[str], int, int]] = {}
    results: list[dict] = []
    for entry in selected(entries, options.ids):
        started = time.time()
        key = json.dumps([entry["runner"], entry["tests"]], sort_keys=True)
        if key not in baselines:
            baselines[key] = execute(root, entry)
        apply(root, entry)
        try:
            mutated = execute(root, entry)
        finally:
            restore_all()
        verdict, first = judge(entry, baselines[key], mutated)
        item = dict(entry)
        item.update(verdict=verdict, first=first, failing=mutated[0], baseline_failing=baselines[key][0],
                    seconds=round(time.time() - started))
        for heavy in ("replace", "with"):
            item.pop(heavy, None)
        results.append(item)
        print(f"{entry['id']}: {verdict}" + (f" ({first})" if first else ""), flush=True)

    if options.json:
        options.json.write_text(json.dumps(results, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if options.report:
        options.report.write_text(table(results), encoding="utf-8")
    bad = [item["id"] for item in results if item["verdict"] != "caught"]
    if bad:
        print("not caught: " + ", ".join(bad), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
