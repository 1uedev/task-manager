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
RESTORE = ROOT / "deploy" / "backup" / "restore.sh"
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
  *" snapshots --tag point --json "*) cat "$FAKE/snapshots.json"; exit 0 ;;
  *" snapshots --json "*)
    [ ! -e "$FAKE/warning" ] || cat "$FAKE/warning" >&2
    cat "$FAKE/snapshots.json"; exit 0 ;;
  *" backup "*)
    if [ -e "$FAKE/backup.out" ]; then cat "$FAKE/backup.out"; exit 0; fi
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
      *"to_regprocedure('operations_backup_report"*) if [ -e "$FAKE/report.fn" ]; then echo t; else echo f; fi ;;
      *"select operations_backup_report("*)
        echo "$query" >> "$FAKE/reports"
        if [ -e "$FAKE/report.fails" ]; then echo "permission denied" >&2; exit 3; fi ;;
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

    def service(self, clock=CLOCK_0959, arguments=None):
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
        result = subprocess.run(["bash", str(SERVICE), *(arguments or ["once"])], env=environment, capture_output=True,
                                text=True, timeout=60, cwd=SERVICE.parent)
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

    # TASK-156, F7 of the follow up review of TASK-146: every answer of restic in JSON is read as one complete JSON value
    # and validated per snapshot (an object, a top level id of 64 hex digits, a list of plain text tags, no key twice);
    # the identifiers and names come only from the validated objects. Text that still holds every id is no proof.
    def damaged_listings(self):
        whole = json.dumps(TARGET)
        last = json.dumps(TARGET[3])
        return {
            # The counter check of the review: the last object is cut off, the array is closed again, all ids are there.
            "last object cut off": json.dumps(TARGET[:3])[:-1] + ', {"id": "%s", "short_id": "dddd", "tags": ["cand' % (
                CANDIDATE_1100) + "]",
            "two arrays": json.dumps(TARGET[:2]) + json.dumps(TARGET[2:]),
            "id only nested": json.dumps(TARGET[:3] + [{"parent": {"id": CANDIDATE_1100}, "tags": ["candidate"]}]),
            "tags twice": whole[:-2] + ', "tags": ["candidate"]}]',
            "id twice": whole[:-2] + ', "id": "%s"}]' % ("9" * 64),
            # K2 of the separate Claude review: a key given twice whose values are lists or objects of other shapes.
            "empty tags after full tags": whole[:-2] + ', "tags": []}]',
            "full tags after empty tags": json.dumps(TARGET[:3])[:-1] + ', {"id": "%s", "tags": [], "tags": %s}]' % (
                CANDIDATE_1100, json.dumps(TARGET[3]["tags"])),
            "two objects of other keys": whole[:-2] + ', "summary": {"other": 1}}]',
            "object and text": whole[:-2] + ', "summary": "x"}]',
            "tags as text then list": json.dumps(TARGET[:3])[:-1] + ', {"id": "%s", "tags": "x", "tags": %s}]' % (
                CANDIDATE_1100, json.dumps(TARGET[3]["tags"])),
            "tags no list": json.dumps(TARGET[:3] + [dict(TARGET[3], tags="candidate point=20261124T110000Z")]),
            "tag no text": json.dumps(TARGET[:3] + [dict(TARGET[3], tags=["candidate", {"point": "20261124T110000Z"}])]),
            "tag with a blank": json.dumps(TARGET[:3] + [dict(TARGET[3], tags=["candidate", "point=20261124T110000Z x"])]),
            "entry no object": json.dumps(TARGET[:3] + [[last]]),
            "id no hex": json.dumps(TARGET[:3] + [dict(TARGET[3], id=CANDIDATE_1100.upper())]),
            "no list": json.dumps({"snapshots": TARGET}),
            "garbage after": whole + " x",
            "empty list first": "[]" + whole,
            "empty": "",
        }

    def test_an_escaped_name_is_read_as_the_name_it_encodes(self):
        # Valid JSON that spells the highest name with an escape: decoded, it is the candidate of 11:00:00, and the point
        # follows it (a text pattern would have missed it and given 10:00:01).
        self.target(TARGET)
        (self.fake / "snapshots.json").write_text(
            json.dumps(TARGET).replace('"point=20261124T110000Z"', '"point\\u003d20261124T110000Z"'))
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("20261124T110001Z", self.point_name(calls))

    def test_a_damaged_listing_ends_the_run_before_anything_is_named_or_forgotten(self):
        for case, text in self.damaged_listings().items():
            with self.subTest(case=case):
                self.target(TARGET)
                (self.fake / "snapshots.json").write_text(text)
                for name in ("last-name-epoch", "names-taken-over"):
                    if (self.state / name).exists():
                        (self.state / name).unlink()
                result, calls = self.service()
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertIn("no name is given", result.stderr)
                self.assertFalse([call for call in calls if " forget " in call or " backup " in call], calls)
                self.assertFalse((self.state / "last-name-epoch").exists())
                self.assertFalse((self.state / "names-taken-over").exists())

    def test_a_damaged_list_of_candidates_forgets_nothing(self):
        # Names already taken over: the run goes on to the candidates. A damaged answer, or one that names a snapshot
        # without the tag "candidate", forgets nothing and ends the run before the backup.
        point = snapshot(POINT_1000, "point", "point=20261124T100000Z")
        candidate = snapshot(CANDIDATE_1100, "candidate", "point=20261124T110000Z")
        for case, text in {"cut off": json.dumps([candidate])[:-5],
                           "closed again": json.dumps([candidate])[:-3] + "]",
                           "a point among them": json.dumps([candidate, point]),
                           "id only nested": json.dumps([{"parent": {"id": CANDIDATE_1100}, "tags": ["candidate"]}]),
                           "two arrays": json.dumps([candidate]) + json.dumps([candidate])}.items():
            with self.subTest(case=case):
                (self.state / "last-name-epoch").write_text(str(1795518000))
                (self.state / "names-taken-over").write_text("x\n")
                (self.fake / "candidates.json").write_text(text)
                result, calls = self.service()
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertFalse([call for call in calls if " forget " in call or " backup " in call], calls)
        (self.fake / "candidates.json").write_text(json.dumps([candidate]))
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(f"restic --quiet forget {CANDIDATE_1100}", calls)

    def test_a_damaged_answer_of_the_backup_never_completes_the_point(self):
        summary = '{"message_type":"summary","snapshot_id":"%s"}' % ("e" * 64)
        status = '{"message_type":"status","percent_done":0.5,"files_done":3}'
        # The answer of a real run: many status lines with the same keys, then the one summary. It completes the point.
        (self.state / "last-name-epoch").write_text(str(1795518000))
        (self.state / "names-taken-over").write_text("x\n")
        (self.fake / "candidates.json").write_text("[]")
        (self.fake / "backup.out").write_text((status + "\n") * 50 + summary + "\n")
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertTrue([call for call in calls if " tag --add point --remove candidate " + "e" * 64 in call], calls)
        for case, text in {"cut off": summary[:-1] + "\n",
                           "two summaries": summary + "\n" + summary.replace("e" * 64, "f" * 64) + "\n",
                           "two summaries of another shape": summary + "\n" + '{"message_type":"summary","x":1,'
                           '"snapshot_id":"%s"}\n' % ("f" * 64),
                           "two objects on one line": status + summary + "\n",
                           "id no hex": summary.replace("e" * 64, "E" * 64) + "\n",
                           "id twice": summary[:-1] + ',"snapshot_id":"%s"}\n' % ("f" * 64),
                           "object twice": summary[:-1] + ',"x":{"a":1},"x":{"b":2}}\n',
                           "empty list twice": summary[:-1] + ',"x":[],"x":[1]}\n',
                           "garbage line": '{"message_type":"status"}\nkaputt\n' + summary + "\n",
                           "no summary": '{"message_type":"status","snapshot_id":"%s"}\n' % ("e" * 64)}.items():
            with self.subTest(case=case):
                (self.state / "last-name-epoch").write_text(str(1795518000))
                (self.state / "names-taken-over").write_text("x\n")
                (self.fake / "candidates.json").write_text("[]")
                (self.fake / "backup.out").write_text(text)
                result, calls = self.service()
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertFalse([call for call in calls if " tag --add " in call], calls)

    def test_the_points_of_a_restore_come_only_from_a_valid_listing(self):
        environment_result = self.restore_points(json.dumps(TARGET[:2]))
        self.assertEqual(0, environment_result.returncode, environment_result.stderr)
        self.assertEqual([f"20261124T100000Z {POINT_1000}", f"20261124T095959Z {POINT_0959}"],
                         environment_result.stdout.splitlines())
        for case, text in self.damaged_listings().items():
            with self.subTest(case=case):
                result = self.restore_points(text)
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertEqual("", result.stdout)
        # A point with two names, without a name, with a broken name, or a snapshot without the tag "point" in the answer
        # to "--tag point" lists nothing.
        for tags in (("point", "point=20261124T100000Z", "point=20261124T120000Z"), ("point",),
                     ("point", "point=20261124T1000Z"), ("candidate", "point=20261124T100000Z")):
            with self.subTest(tags=tags):
                result = self.restore_points(json.dumps(TARGET[:2] + [snapshot("e" * 64, *tags)]))
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertEqual("", result.stdout)

    def manifest_valid(self, text, point="20261124T100000Z"):
        functions = "".join(subprocess.run(["sed", "-n", f"/^{name}() {{/,/^}}/p", str(source)], check=True,
                                           capture_output=True, text=True).stdout
                            for name, source in (("unique_keys", SERVICE.parent / "lib.sh"), ("manifest_valid", RESTORE)))
        return subprocess.run(["bash", "-c", "set -euo pipefail\n" + functions + '\nmanifest_valid "$1"', "x", point],
                              input=text, capture_output=True, text=True).returncode

    def test_only_a_manifest_of_exactly_this_point_in_its_form_is_taken(self):
        # TASK-156, K2 and H3 of the separate Claude review: the manifest is one object without a key twice, names this
        # point, its base and restore point in the form the service writes (a comma would add a condition to the tag
        # filter of restic), and a whole number of contents.
        good = {"point": "20261124T100000Z", "time": "t", "timeAfter": "t", "restorePoint": "tm-20261124T100000Z",
                "lsn": "0/1", "segment": "s", "base": "20261124T080000Z", "schema": "0074", "contents": 3}
        self.assertEqual(0, self.manifest_valid(json.dumps(good)))
        text = json.dumps(good)
        for case, damaged in {
                "other point": json.dumps(dict(good, point="20261124T110000Z")),
                "comma in base": json.dumps(dict(good, base="20261124T080000Z,point")),
                "base no name": json.dumps(dict(good, base="base")),
                "restore point of another": json.dumps(dict(good, restorePoint="tm-20261124T110000Z")),
                "contents no whole number": json.dumps(dict(good, contents=2.5)),
                "contents negative": json.dumps(dict(good, contents=-1)),
                "contents text": json.dumps(dict(good, contents="3")),
                "base twice": text[:-1] + ', "base": "20261124T070000Z"}',
                "object twice": text[:-1] + ', "x": {"a": 1}, "x": {"b": 2}}',
                "two values": text + text,
                "cut off": text[:-2]}.items():
            with self.subTest(case=case):
                self.assertNotEqual(0, self.manifest_valid(damaged))

    def restore_points(self, text):
        (self.fake / "snapshots.json").write_text(text)
        environment = {
            **os.environ, "PATH": f"{self.bin}:{os.environ['PATH']}", "FAKE": str(self.fake),
            "TASK_MANAGER_BACKUP_REPOSITORY": "sftp:backup@target:/points", "RESTIC_PASSWORD": "synthetic",
            "TASK_MANAGER_BACKUP_ARCHIVE": str(self.archive), "TASK_MANAGER_BACKUP_FILES": str(self.files),
            "TASK_MANAGER_BACKUP_STATE": str(self.state), "PGHOST": "db", "PGUSER": "taskmanager_backup",
            "PGPASSWORD": "synthetic", "PGDATABASE": "taskmanager"}
        return subprocess.run(["bash", str(RESTORE), "points"], env=environment, capture_output=True, text=True,
                              timeout=60, cwd=RESTORE.parent)

    def test_a_counter_of_task_139_without_marker_still_reads_the_target_once(self):
        (self.state / "last-name-epoch").write_text(str(CLOCK_0959))
        self.target(TARGET[:3])
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("20261124T100001Z", self.point_name(calls))
        self.assertIn("restic --quiet list snapshots", calls)

    # TASK-133: the point is reported to the application only after it is complete, and the report never decides about the
    # point.
    def reports(self):
        path = self.fake / "reports"
        return path.read_text().splitlines() if path.exists() else []

    def test_a_complete_point_is_reported_to_the_application_with_its_name_and_database_time(self):
        (self.fake / "report.fn").write_text("")
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        name = self.point_name(calls)
        self.assertEqual(["select operations_backup_report('%s', '2026-11-24T10:00:00.000000Z')" % name], self.reports())
        # Only after the snapshot got its tag.
        self.assertTrue([call for call in calls if " tag --add point " in call], calls)

    def test_a_database_without_the_report_function_still_gets_its_point(self):
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([], self.reports())
        self.assertIn("V0074", result.stdout)
        self.assertTrue([call for call in calls if " tag --add point " in call], calls)

    def test_a_refused_report_does_not_make_the_point_fail(self):
        (self.fake / "report.fn").write_text("")
        (self.fake / "report.fails").write_text("")
        result, calls = self.service()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(1, len(self.reports()))
        self.assertIn("could not be reported to the application", result.stdout)
        self.assertRegex(result.stdout, "point 2026.* complete")
        self.assertNotIn("permission denied", result.stdout + result.stderr)

    def test_a_point_that_is_not_complete_is_not_reported(self):
        (self.fake / "report.fn").write_text("")
        (self.fake / "backup.out").write_text("")
        result, calls = self.service()
        self.assertNotEqual(0, result.returncode)
        self.assertEqual([], self.reports())


if __name__ == "__main__":
    unittest.main()
