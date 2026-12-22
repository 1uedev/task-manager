"""TASK-168: the restore check reads a log into a variable before it searches it.

Under `set -o pipefail` the pipeline `docker compose logs | grep -q TEXT` ends with status 141 when grep stops at the first hit
and the writer is still writing (SIGPIPE): the check then reports a worker that did start as not started. The longer the log, the
likelier it is; it happened in the Restore check of the pull request of TASK-168."""

from pathlib import Path
import re
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = (ROOT / "tools" / "restore" / "restore-check.sh").read_text()


class LogSearchTests(unittest.TestCase):
    def test_a_pipeline_with_grep_q_loses_the_hit_of_a_long_log_the_helper_does_not(self):
        """The mechanism with a long writer: the old form fails, the form of the script finds the text."""
        long_log = "echo Started; seq 1 400000"
        old = subprocess.run(["bash", "-c", f"set -o pipefail; {{ {long_log}; }} | grep -q Started"])
        self.assertNotEqual(old.returncode, 0, "the form that the script left behind loses the hit when the writer is long")
        new = subprocess.run(["bash", "-c", f'set -o pipefail; text=$({{ {long_log}; }}); grep -q -- Started <<< "$text"'])
        self.assertEqual(new.returncode, 0)

    def test_the_script_has_no_grep_q_behind_a_log_pipe(self):
        for number, line in enumerate(SCRIPT.splitlines(), start=1):
            if line.lstrip().startswith("#"):
                continue
            self.assertIsNone(re.search(r"dc logs[^|]*\|\s*grep -q", line), f"line {number}: {line.strip()}")

    def test_the_helper_is_used_for_the_three_log_checks(self):
        self.assertIn("log_has() {", SCRIPT)
        for text in ('log_has restored-app "was not released yet"', 'log_has restored-worker "was not released yet"', 'log_has restored-worker "Started"'):
            self.assertIn(text, SCRIPT)


# TASK-169, H3: the class behind the finding. A pipeline whose last stage stops reading early (grep -q, grep -m, head, sed ...q,
# awk ... exit) ends the writer in front of it with SIGPIPE when that writer still has more to write; under `set -o pipefail` the
# whole pipeline then has status 141, although the reader found what it looked for. In `if`, `until` and `$(...)` that reads
# as "not found" or stops the script. The form of the scripts is: read the writer completely first, then search the text.
EARLY_FORMS = {
    "grep -q": "grep -q Found",
    "grep -m 1": "grep -m 1 Found",
    "head -n 1": "head -n 1",
    "sed q": "sed -n '1p;1q'",
    "awk exit": "awk '/Found/ { print; exit }'",
}
EARLY_READER = re.compile(r"\|\s*(grep\s+-\w*[qm]\w*|head\b|sed\s+-n\s+['\"][^'\"]*q|awk\b[^|]*\bexit\b)")
SCRIPTS = sorted(path for path in (ROOT / "tools").rglob("*.sh"))

# Every pipeline of the tool scripts that ends in an early reader, with the reason it cannot lose a result. Anything else fails.
KNOWN_SAFE = {
    "tools/restore/restore-check.sh": [
        ("grep -o '\\\"id\\\"", "runs inside restic_in: the inner bash has no pipefail, so the status is that of the last stage"),
    ],
    "tools/update/update-check.sh": [
        ("/actuator/health/readiness\" 2> /dev/null | grep -q", "curl writes the small health answer in one write"),
        ("printf '%s\\n' \"$table\" | grep -Eq", "printf writes one line"),
        ("docker inspect --format '{{range .Mounts}}", "docker inspect prints one short line"),
        ("docker inspect --format '{{json .HostConfig.SecurityOpt}}'", "docker inspect prints one short line"),
        ("docker inspect --format '{{json .HostConfig.CapDrop}}'", "docker inspect prints one short line"),
    ],
    "tools/update/release-files.sh": [
        ("printf '%s' \"$expected\" | grep -Eqx", "printf writes one short value"),
        ("printf '%s' \"$found\" | grep -Eqx", "printf writes one short value"),
    ],
    "tools/demo/image-check.sh": [
        ("docker image inspect task-manager:demo --format", "docker prints one short line"),
        ("grep -o '/assets/index-", "grep -o finds the one bundle named in the index page"),
        ("curl -fsS -D - -o /dev/null", "curl writes the few header lines in one write"),
    ],
    "tools/measure/browser-check.sh": [
        ("/actuator/health/readiness\" 2> /dev/null | grep -q", "curl writes the small health answer in one write"),
    ],
    "tools/caddy/check-log.sh": [
        ("sed -n \"${from},${to}p\"", "the script runs with set -eu and no pipefail: the status is that of grep"),
    ],
}


class EarlyReaderTests(unittest.TestCase):
    def run_bash(self, script):
        return subprocess.run(["bash", "-c", f"set -o pipefail; {script}"], capture_output=True, text=True)

    def test_every_form_of_an_early_reader_loses_the_result_behind_a_long_writer_and_the_variable_form_does_not(self):
        writer = "{ echo Found; seq 1 400000; }"
        for name, reader in EARLY_FORMS.items():
            with self.subTest(form=name):
                direct = self.run_bash(f"{writer} | {reader}")
                self.assertNotEqual(direct.returncode, 0, "the direct pipeline must fail under pipefail (SIGPIPE), or the class is not real")
                held = self.run_bash(f'text=$({writer}); {reader} <<< "$text"')
                self.assertEqual(held.returncode, 0, held.stderr)

    def test_a_reader_that_ends_early_behind_a_short_writer_is_harmless(self):
        """Why the short writers of KNOWN_SAFE are safe: the writer has finished writing before the reader can stop."""
        for name, reader in EARLY_FORMS.items():
            with self.subTest(form=name):
                self.assertEqual(self.run_bash(f"echo Found | {reader}").returncode, 0)

    def test_the_scanner_sees_every_early_reader_of_the_forms(self):
        for name, reader in EARLY_FORMS.items():
            with self.subTest(form=name):
                self.assertIsNotNone(EARLY_READER.search(f"x=$(writer | {reader})"), name)
                self.assertIsNotNone(EARLY_READER.search(f"  | {reader})"), name)
        self.assertIsNone(EARLY_READER.search("grep -q Found file"))
        self.assertIsNone(EARLY_READER.search("a | tail -n 1"))

    def test_no_tool_script_has_an_early_reader_behind_a_writer_unless_it_is_known_to_be_safe(self):
        self.assertGreater(len(SCRIPTS), 10)
        unknown, used = [], set()
        for path in SCRIPTS:
            relative = str(path.relative_to(ROOT))
            for number, line in enumerate(path.read_text().splitlines(), start=1):
                if line.lstrip().startswith("#") or not EARLY_READER.search(line):
                    continue
                match = [entry for entry in KNOWN_SAFE.get(relative, []) if entry[0] in line]
                if match:
                    used.add((relative, match[0][0]))
                else:
                    unknown.append(f"{relative}:{number}: {line.strip()[:140]}")
        self.assertEqual(unknown, [], "read the writer into a variable first, then search it (or list the line with its reason)")
        stale = [(file, fragment) for file, entries in KNOWN_SAFE.items() for fragment, _ in entries if (file, fragment) not in used]
        self.assertEqual(stale, [], "an entry of KNOWN_SAFE no longer matches a line: remove it")


if __name__ == "__main__":
    unittest.main()
