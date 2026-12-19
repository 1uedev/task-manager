"""The command "backup-status" of the backup image (TASK-133, DEC-163).

The real entry point and status.sh run with stand ins for restic and the clock. The command reads the backup target only;
there is no database and no stand in for one, so a call of psql would fail the test."""

import json
import os
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
BACKUP = ROOT / "deploy" / "backup"
STATUS = BACKUP / "status.sh"

RESTIC = r'''#!/usr/bin/env bash
echo "restic $*" >> "$FAKE/calls"
[ ! -e "$FAKE/restic.fails" ] || { echo "Fatal: unable to open repository" >&2; exit 1; }
case " $* " in
  *" snapshots --tag point --json "*)
    # restic answers only the snapshots that carry the tag, unless the test wants the answer of a misbehaving target.
    if [ -e "$FAKE/unfiltered" ]; then cat "$FAKE/snapshots.json"; else jq -c '[.[] | select(.tags | index("point"))]' "$FAKE/snapshots.json"; fi
    exit 0 ;;
esac
echo "unexpected restic $*" >&2
exit 9
'''
FAILING = "#!/bin/sh\necho unexpected call of $0 >&2\nexit 9\n"
TOOLS = {
    "restic": RESTIC,
    "psql": FAILING,
    "pg_basebackup": FAILING,
    "date": '#!/usr/bin/env bash\nif [ "$*" = "-u +%s" ]; then echo "$CLOCK"; else exec /bin/date "$@"; fi\n',
}

# 2026-11-24T10:00:00Z
NOW = 1795514400


def snapshot(identifier, *tags):
    return {"id": identifier, "short_id": identifier[:8], "time": "2026-11-24T10:00:00Z", "tree": "f" * 64,
            "paths": ["/archive"], "hostname": "backup", "tags": list(tags)}


def point(name, identifier="a" * 64):
    return snapshot(identifier, "point", "point=" + name)


class BackupStatusTest(unittest.TestCase):
    def setUp(self):
        self.root = pathlib.Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.root)
        self.fake = self.root / "fake"
        self.bin = self.root / "bin"
        self.fake.mkdir()
        self.bin.mkdir()
        for name, text in TOOLS.items():
            (self.bin / name).write_text(text)
            (self.bin / name).chmod(0o755)
        self.target([])

    def target(self, snapshots):
        text = snapshots if isinstance(snapshots, str) else json.dumps(snapshots)
        (self.fake / "snapshots.json").write_text(text)

    def run_status(self, clock=NOW, **settings):
        environment = {key: value for key, value in os.environ.items() if not key.startswith(("RESTIC", "TASK_MANAGER", "PG"))}
        environment.update({"PATH": f"{self.bin}:{os.environ['PATH']}", "FAKE": str(self.fake), "CLOCK": str(clock),
                            "TASK_MANAGER_BACKUP_REPOSITORY": "sftp:backup@target:/points", "RESTIC_PASSWORD": "synthetic"})
        for key, value in settings.items():
            if value is None:
                environment.pop(key, None)
            else:
                environment[key] = value
        result = subprocess.run(["bash", str(STATUS)], env=environment, capture_output=True, text=True,
                                timeout=60, cwd=STATUS.parent)
        calls = (self.fake / "calls").read_text().splitlines() if (self.fake / "calls").exists() else []
        return result, calls

    def test_the_image_dispatches_the_command_to_this_script(self):
        entry = (BACKUP / "entrypoint.sh").read_text()
        self.assertRegex(entry, r'(?m)^  backup-status\) exec /opt/backup/status\.sh "\$@" ;;$')
        # The image carries the script, and the dispatch comes before the catch all of the service.
        self.assertLess(entry.index("backup-status)"), entry.index("*) exec /opt/backup/backup.sh"))
        self.assertRegex((BACKUP / "Dockerfile").read_text(), r"(?m)^COPY .*\bstatus\.sh\b.* /opt/backup/$")
        self.assertTrue(os.access(STATUS, os.X_OK))

    def test_a_young_point_is_ok_and_only_the_target_is_read(self):
        self.target([point("20261124T095500Z")])
        result, calls = self.run_status()
        self.assertEqual((0, ""), (result.returncode, result.stderr))
        self.assertEqual("OK: the newest backup point 20261124T095500Z is 5 minutes old\n", result.stdout)
        self.assertEqual(["restic --quiet snapshots --tag point --json"], calls)

    def test_the_levels_follow_30_and_45_minutes_over_the_boundaries(self):
        self.target([point("20261124T093000Z")])
        for age, code, word in ((1800, 0, "OK"), (1801, 1, "WARNING"), (2700, 1, "WARNING"), (2701, 2, "CRITICAL")):
            with self.subTest(age=age):
                result, _ = self.run_status(clock=NOW - 1800 + age)
                self.assertEqual(code, result.returncode, result.stdout)
                self.assertTrue(result.stdout.startswith(word + ":"), result.stdout)
                self.assertEqual(1, len(result.stdout.splitlines()))

    def test_the_newest_of_several_points_decides_whatever_the_order(self):
        old = point("20261124T080000Z", "1" * 64)
        new = point("20261124T095900Z", "2" * 64)
        for listing in ([old, new], [new, old]):
            with self.subTest(first=listing[0]["id"][0]):
                self.target(listing)
                result, _ = self.run_status()
                self.assertEqual(0, result.returncode, result.stdout)
                self.assertIn("20261124T095900Z is 1 minutes old", result.stdout)

    def test_a_target_without_a_point_is_critical_not_unknown(self):
        for case, listing in {"empty": [], "only a base": [snapshot("b" * 64, "base", "base=20261124T080000Z")],
                              "only a candidate": [snapshot("c" * 64, "candidate", "point=20261124T095900Z")]}.items():
            with self.subTest(case=case):
                self.target(listing)
                result, _ = self.run_status()
                self.assertEqual(2, result.returncode, result.stdout)
                self.assertEqual("CRITICAL: the backup target holds no complete backup point\n", result.stdout)

    def test_an_answer_without_the_asked_tag_decides_nothing(self):
        (self.fake / "unfiltered").write_text("")
        self.target([point("20261124T095900Z", "1" * 64), snapshot("c" * 64, "candidate", "point=20261124T095950Z")])
        result, _ = self.run_status()
        self.assertEqual(3, result.returncode, result.stdout)
        self.assertEqual("UNKNOWN: the target answered a snapshot without the tag point\n", result.stdout)

    def test_what_cannot_be_judged_is_unknown(self):
        good = point("20261124T095900Z")
        young_and_broken = [good, snapshot("d" * 64, "point", "point=20261124T106000Z")]
        two_names = [snapshot("e" * 64, "point", "point=20261124T095900Z", "point=20261124T095800Z")]
        no_name = [snapshot("f" * 64, "point")]
        cases = {
            "cut off": json.dumps([good])[:-5], "no list": json.dumps({"id": "a" * 64}),
            "two values": json.dumps([good]) + json.dumps([good]), "snapshot without id": json.dumps([{"tags": ["point"]}]),
            "key twice": json.dumps([good])[:-2] + ', "tags": ["point"]}]',
            "impossible time in the name": young_and_broken, "two names": two_names, "no name": no_name,
            "name in the future": [point("20261124T110000Z")],
        }
        for case, listing in cases.items():
            with self.subTest(case=case):
                self.target(listing)
                result, _ = self.run_status()
                self.assertEqual(3, result.returncode, result.stdout)
                self.assertTrue(result.stdout.startswith("UNKNOWN:"), result.stdout)
                self.assertEqual(1, len(result.stdout.splitlines()))

    def test_a_target_that_cannot_be_read_is_unknown_without_the_text_of_restic(self):
        (self.fake / "restic.fails").write_text("")
        result, _ = self.run_status()
        self.assertEqual(3, result.returncode)
        self.assertEqual("UNKNOWN: the backup target cannot be read\n", result.stdout)
        self.assertNotIn("Fatal", result.stdout + result.stderr)

    def test_missing_or_wrong_settings_are_unknown_before_restic_is_called(self):
        for case, settings in {"no repository": {"TASK_MANAGER_BACKUP_REPOSITORY": None},
                               "no password": {"RESTIC_PASSWORD": None},
                               "limits not numbers": {"TASK_MANAGER_BACKUP_WARNING": "soon"},
                               "warning not below critical": {"TASK_MANAGER_BACKUP_WARNING": "3000", "TASK_MANAGER_BACKUP_CRITICAL": "3000"}}.items():
            with self.subTest(case=case):
                result, calls = self.run_status(**settings)
                self.assertEqual(3, result.returncode, result.stdout)
                self.assertTrue(result.stdout.startswith("UNKNOWN:"), result.stdout)
                self.assertEqual([], calls)

    def test_the_limits_can_be_set(self):
        self.target([point("20261124T095000Z")])
        result, _ = self.run_status(TASK_MANAGER_BACKUP_WARNING="300", TASK_MANAGER_BACKUP_CRITICAL="900")
        self.assertEqual(1, result.returncode, result.stdout)
        result, _ = self.run_status(TASK_MANAGER_BACKUP_WARNING="300", TASK_MANAGER_BACKUP_CRITICAL="500")
        self.assertEqual(2, result.returncode, result.stdout)

    def test_the_password_never_appears_in_the_output(self):
        self.target([point("20261124T095500Z")])
        result, _ = self.run_status(RESTIC_PASSWORD="synthetic-secret-value")
        self.assertNotIn("synthetic-secret-value", result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
