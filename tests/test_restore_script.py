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


if __name__ == "__main__":
    unittest.main()
