"""The backup service through its entry point, "backup.sh once" (TASK-146, finding F7 of the review of TASK-140).

The real backup.sh and lib.sh run with stand ins for restic, psql, pg_basebackup, pg_archivecleanup and the clock. The
stand in of restic records every call in order, so a test sees whether the names were taken over before candidates were
forgotten and which name the point got."""

import json
import os
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SERVICE = ROOT / "deploy" / "backup" / "backup.sh"
SEGMENT = "000000010000000000000003"
SEGMENT_SIZE = 1048576

RESTIC = r'''#!/usr/bin/env bash
echo "restic $*" >> "$FAKE/calls"
args=" $* "
case "$args" in
  *" cat config "*) exit 0 ;;
  *" unlock "*) exit 0 ;;
  *" list snapshots "*)
    [ ! -e "$FAKE/list.fails" ] || exit 1
    cat "$FAKE/list"; exit 0 ;;
  *" snapshots --tag candidate --json "*) cat "$FAKE/candidates.json"; exit 0 ;;
  *" snapshots --json "*)
    [ ! -e "$FAKE/warning" ] || cat "$FAKE/warning" >&2
    cat "$FAKE/snapshots.json"; exit 0 ;;
  *" backup "*)
    printf '{"message_type":"summary","snapshot_id":"%s"}\n' "$(printf 'e%.0s' $(seq 64))"; exit 0 ;;
  *" dump "*) cat "${@: -1}"; exit 0 ;;
  *" tag "*|*" forget "*) exit 0 ;;
esac
echo "unexpected restic $*" >&2
exit 9
'''

PSQL = r'''#!/usr/bin/env bash
out=
while [ $# -gt 0 ]; do
  if [ "$1" = -c ]; then
    query=$2; shift 2
    case "$query" in
      *pg_current_wal_lsn*) echo 00000001 ;;
      *to_regprocedure*) echo f ;;
      *clock_timestamp*) echo 2026-11-24T10:00:00.000000Z ;;
      *pg_create_restore_point*) echo 0/3000060 ;;
      *pg_walfile_name*) echo "$SEGMENT" ;;
      *wal_segment_size*) echo "$SEGMENT_SIZE" ;;
      *pg_switch_wal*) echo 0/3000078 ;;
      *operations_backup_content*) ;;
      *flyway_schema_history*) echo 0074 ;;
      *) echo "unexpected query: $query" >&2; exit 3 ;;
    esac
  else
    shift
  fi
done
'''

TOOLS = {
    "restic": RESTIC,
    "psql": PSQL,
    "pg_archivecleanup": "#!/bin/sh\nexit 0\n",
    "pg_basebackup": "#!/bin/sh\necho unexpected base backup >&2\nexit 9\n",
    # The clock of the service: a fixed second, every other use of date as usual.
    "date": '#!/usr/bin/env bash\nif [ "$*" = "-u +%s" ]; then echo "$CLOCK"; else exec /bin/date "$@"; fi\n',
}

POINT_1000 = "a" * 64
POINT_0959 = "b" * 64
BASE_0800 = "c" * 64
CANDIDATE_1100 = "d" * 64


def snapshot(identifier, *tags):
    return {"id": identifier, "short_id": identifier[:8], "time": "2026-11-24T10:00:00Z", "tree": "f" * 64,
            "paths": ["/archive", "/data/files"], "hostname": "backup", "tags": list(tags),
            "summary": {"files_new": 1, "total_bytes_processed": 10}}


# The target of a template of TASK-136 after the clock went back: a retained point of 10:00:00 above latest-point
# 09:59:59, the base of 08:00:00 and a candidate of 11:00:00 that a killed run left behind.
TARGET = [snapshot(POINT_1000, "point", "point=20261124T100000Z"),
          snapshot(POINT_0959, "point", "point=20261124T095959Z"),
          snapshot(BASE_0800, "base", "base=20261124T080000Z"),
          snapshot(CANDIDATE_1100, "candidate", "point=20261124T110000Z")]
CLOCK_0959 = 1795514399  # 2026-11-24T09:59:59Z


class BackupServiceTest(unittest.TestCase):
    def setUp(self):
        self.root = pathlib.Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.root)
        self.fake = self.root / "fake"
        self.bin = self.root / "bin"
        self.state = self.root / "state"
        self.archive = self.root / "archive"
        self.files = self.root / "files"
        for directory in (self.fake, self.bin, self.state, self.archive, self.files / "content"):
            directory.mkdir(parents=True)
        for name, text in TOOLS.items():
            (self.bin / name).write_text(text)
            (self.bin / name).chmod(0o755)
        with open(self.archive / SEGMENT, "wb") as segment:
            segment.truncate(SEGMENT_SIZE)
        # A template of TASK-136: base and point in the state, no counter, no marker; the base is fresh.
        (self.state / "base-name").write_text("20261124T080000Z")
        (self.state / "base-start").write_text(SEGMENT)
        (self.state / "latest-point").write_text("20261124T095959Z 2026-11-24T09:59:59.000000Z\n")
        self.target(TARGET)

    def target(self, snapshots, listed=None, candidates=None):
        (self.fake / "snapshots.json").write_text(json.dumps(snapshots))
        if listed is None:
            listed = [item["id"] for item in snapshots]
        (self.fake / "list").write_text("".join(f"{identifier}\n" for identifier in listed))
        if candidates is None:
            candidates = [item for item in snapshots if "candidate" in item["tags"]]
        (self.fake / "candidates.json").write_text(json.dumps(candidates))

    def service(self, clock=CLOCK_0959):
        (self.state / "base-time").write_text(str(clock))
        if (self.fake / "calls").exists():
            (self.fake / "calls").unlink()
        environment = {
            **os.environ, "PATH": f"{self.bin}:{os.environ['PATH']}", "FAKE": str(self.fake), "CLOCK": str(clock),
            "SEGMENT": SEGMENT, "SEGMENT_SIZE": str(SEGMENT_SIZE),
            "TASK_MANAGER_BACKUP_REPOSITORY": "sftp:backup@target:/points", "RESTIC_PASSWORD": "synthetic",
            "TASK_MANAGER_BACKUP_ARCHIVE": str(self.archive), "TASK_MANAGER_BACKUP_FILES": str(self.files),
            "TASK_MANAGER_BACKUP_STATE": str(self.state), "PGHOST": "db", "PGUSER": "taskmanager_backup",
            "PGPASSWORD": "synthetic", "PGDATABASE": "taskmanager"}
        result = subprocess.run(["bash", str(SERVICE), "once"], env=environment, capture_output=True, text=True, timeout=60)
        calls = (self.fake / "calls").read_text().splitlines() if (self.fake / "calls").exists() else []
        return result, calls

    def point_name(self, calls):
        stored = [call for call in calls if " backup --tag candidate --tag point=" in call]
        self.assertEqual(1, len(stored), calls)
        return stored[0].split("--tag point=")[1].split()[0]

    def test_the_first_run_takes_over_every_name_before_candidates_are_forgotten(self):
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        # The candidate of 11:00:00 is the highest name; the point follows it although the clock says 09:59:59.
        self.assertEqual("20261124T110001Z", self.point_name(calls))
        listing = calls.index("restic --quiet list snapshots")
        forget = next(index for index, call in enumerate(calls) if call.startswith("restic --quiet forget " + CANDIDATE_1100))
        self.assertLess(listing, forget, calls)
        self.assertLess(calls.index("restic --quiet snapshots --json"), forget, calls)
        self.assertEqual(str(1795518001), (self.state / "last-name-epoch").read_text())
        self.assertTrue((self.state / "names-taken-over").exists())
        # The next run does not read the target again; its names follow the counter.
        (self.fake / "list.fails").write_text("")
        self.target([], candidates=[])
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("20261124T110002Z", self.point_name(calls))
        self.assertNotIn("restic --quiet list snapshots", calls)

    def test_a_snapshot_restic_skipped_ends_the_run_before_anything_is_named_or_forgotten(self):
        # restic 0.18 skips a snapshot it cannot read, warns and ends with 0; here it is the highest one.
        self.target(TARGET[:3], listed=[item["id"] for item in TARGET])
        for warning in ('Ignoring "%s", could not load snapshot: ciphertext verification failed\n' % CANDIDATE_1100, None):
            with self.subTest(warning=warning is not None):
                if warning is None:
                    (self.fake / "warning").unlink()
                else:
                    (self.fake / "warning").write_text(warning)
                result, calls = self.service()
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertRegex(result.stderr, "reported a problem|keeps 4 snapshot\\(s\\), restic read 3")
                self.assertFalse([call for call in calls if " forget " in call or " backup " in call], calls)
                self.assertFalse((self.state / "last-name-epoch").exists())
                self.assertFalse((self.state / "names-taken-over").exists())

    def test_an_incomplete_or_unreadable_listing_ends_the_run_the_same_way(self):
        complete = json.dumps(TARGET)
        for case, prepare in (
                ("cut off", lambda: (self.fake / "snapshots.json").write_text(complete[:-40])),
                ("list fails", lambda: (self.fake / "list.fails").write_text("")),
                ("broken tag", lambda: self.target([snapshot(POINT_1000, "point", "point=20261124T106000Z")]))):
            with self.subTest(case=case):
                self.target(TARGET)
                if (self.fake / "list.fails").exists():
                    (self.fake / "list.fails").unlink()
                prepare()
                result, calls = self.service()
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertIn("no name is given", result.stderr)
                self.assertFalse([call for call in calls if " forget " in call or " backup " in call], calls)
                self.assertFalse((self.state / "last-name-epoch").exists())

    def test_a_counter_of_task_139_without_marker_still_reads_the_target_once(self):
        (self.state / "last-name-epoch").write_text(str(CLOCK_0959))
        self.target(TARGET[:3])
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("20261124T100001Z", self.point_name(calls))
        self.assertIn("restic --quiet list snapshots", calls)


if __name__ == "__main__":
    unittest.main()
