"""Names of bases and points of the backup service (TASK-137, finding N4 of the review of TASK-136; TASK-139, finding F6
of the review of TASK-137; TASK-146, finding F7 of the review of TASK-140)."""

import os
import re
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "deploy" / "backup" / "backup.sh"
LIBRARY = ROOT / "deploy" / "backup" / "lib.sh"


def run(count, files=None, clock=None, unreadable=(), snapshots="[]", listed=None, warning=""):
    """Runs unique_name of backup.sh count times on a fresh state directory with the given state files.

    clock: a fixed second for date -u +%s (a frozen or reset clock). snapshots: what restic snapshots --json prints, or
    None for a target that cannot be read. listed: what restic list snapshots prints (by default the identifiers of the
    snapshots); warning: what restic writes to its error output. Returns (status, names, error).
    """
    with tempfile.TemporaryDirectory() as root:
        state = os.path.join(root, "state")
        os.mkdir(state)
        if snapshots is not None:
            pathlib.Path(root, "snapshots.json").write_text(snapshots)
            if listed is None:
                listed = "".join(f"{identifier}\n" for identifier in re.findall(r'"id":"([0-9a-f]{64})"', snapshots))
            pathlib.Path(root, "listed").write_text(listed)
        pathlib.Path(root, "warning").write_text(warning)
        for name, content in (files or {}).items():
            pathlib.Path(state, name).write_text(content)
        for name in unreadable:
            pathlib.Path(state, name).mkdir()
        functions = "".join(subprocess.run(["sed", "-n", f"/^{name}() {{/,/^}}/p", str(SCRIPT)], check=True,
                                           capture_output=True, text=True).stdout
                            for name in ("name_epoch", "take_over_names", "unique_name"))
        functions += "".join(subprocess.run(["sed", "-n", f"/^{name}() {{/,/^}}/p", str(LIBRARY)], check=True,
                                            capture_output=True, text=True).stdout
                             for name in ("unique_keys", "snapshot_records"))
        frozen = "" if clock is None else (
            f'date() {{ if [ "$*" = "-u +%s" ]; then echo {clock}; else command date "$@"; fi; }}\n')
        restic = ('restic() { return 1; }\n' if snapshots is None else
                  'restic() { echo "$*" >> "$ROOT/calls"; cat "$ROOT/warning" >&2; case "$*" in\n'
                  '  "--quiet list snapshots") cat "$ROOT/listed" ;;\n'
                  '  "--quiet snapshots --json") cat "$ROOT/snapshots.json" ;;\n'
                  '  *) return 9 ;; esac; }\n')
        program = (f'set -euo pipefail\nstate="$STATE"\nlast_name_file="$STATE/last-name-epoch"\n'
                   f'names_file="$STATE/names-taken-over"\nbase_name_file="$STATE/base-name"\n'
                   f'latest_file="$STATE/latest-point"\nlog() {{ :; }}\nfail() {{ echo "FAILED: $*" >&2; return 1; }}\n'
                   f'{frozen}{restic}{functions}\n'
                   f'for i in $(seq {count}); do unique_name || exit 1; echo; done\n')
        result = subprocess.run(["bash", "-c", program], capture_output=True, text=True,
                                env={**os.environ, "STATE": state, "ROOT": root})
        calls = pathlib.Path(root, "calls")
        run.calls = calls.read_text().splitlines() if calls.exists() else []
        return result.returncode, result.stdout.split(), result.stderr


def names(count, **arguments):
    status, result, error = run(count, **arguments)
    assert status == 0, error
    return result


LISTING = ('[{"id":"%s","tags":["point","point=20261124T100000Z"]},'
           '{"id":"%s","tags":["point","point=20261124T095959Z"]},'
           '{"id":"%s","tags":["base","base=20261124T080000Z"]}]' % ("a" * 64, "b" * 64, "c" * 64))


class UniqueNameTest(unittest.TestCase):
    def test_runs_in_the_same_second_get_different_rising_names(self):
        result = names(5)
        self.assertEqual(len(set(result)), 5, result)
        self.assertEqual(result, sorted(result))
        for name in result:
            self.assertRegex(name, r"^[0-9]{8}T[0-9]{6}Z$")

    def test_a_frozen_clock_still_gives_rising_names(self):
        self.assertEqual(names(3, clock=1767225600),  # 2026-01-01T00:00:00Z
                         ["20260101T000000Z", "20260101T000001Z", "20260101T000002Z"])

    def test_a_clock_that_went_back_never_repeats_a_name(self):
        # The last name of the volume lies in the future (the clock went back): the next names follow it.
        result = names(2, files={"last-name-epoch": "4102444800"})  # 2100-01-01T00:00:00Z
        self.assertEqual(result, ["21000101T000001Z", "21000101T000002Z"])

    def test_a_volume_of_task_136_without_counter_takes_over_its_base_and_point(self):
        # F6: the state of the template of TASK-136 has base-name and latest-point but no counter; a clock at or before
        # them never gives one of their names again.
        files = {"base-name": "20261120T101500Z", "latest-point": "20261124T080000Z 2026-11-24 08:00:00+00\n"}
        for clock in (1795507200, 1795507199, 1763631300):  # exactly the point, a second before, a year back
            with self.subTest(clock=clock):
                self.assertEqual(names(2, files=files, clock=clock), ["20261124T080001Z", "20261124T080002Z"])
        # Only a base, without a point yet.
        self.assertEqual(names(1, files={"base-name": "20261120T101500Z"}, clock=1795169700), ["20261120T101501Z"])
        # A counter behind the names of the state does not win either.
        self.assertEqual(names(1, files={**files, "last-name-epoch": "1700000000"}, clock=1700000000),
                         ["20261124T080001Z"])

    def test_a_retained_point_with_a_higher_name_than_latest_point_never_comes_back(self):
        # TASK-140, N4: under TASK-136 a point of 10:00:00 was kept, the clock went back and the old service wrote
        # 09:59:59 as latest-point; the base is from 08:00:00. The first run reads the target as well.
        files = {"base-name": "20261124T080000Z", "latest-point": "20261124T095959Z 2026-11-24 09:59:59+00\n"}
        for clock in (1795514399, 1795514400):  # 09:59:59 and 10:00:00
            with self.subTest(clock=clock):
                self.assertEqual(names(2, files=files, clock=clock, snapshots=LISTING),
                                 ["20261124T100001Z", "20261124T100002Z"])

    def test_a_candidate_left_behind_counts_as_well(self):
        listing = '[{"id":"%s","tags":["candidate","point=20261124T110000Z"]}]' % ("d" * 64)
        self.assertEqual(names(1, clock=1795514399, snapshots=listing), ["20261124T110001Z"])

    def test_the_target_is_read_once_and_never_again(self):
        # TASK-146, F7: after the names were taken over, counter and marker decide; a target that cannot be read no
        # longer stops the naming.
        self.assertEqual(names(1, files={"last-name-epoch": "1795514400", "names-taken-over": "2026-12-01T00:00:00Z\n"},
                               clock=1795514399, snapshots=None), ["20261124T100001Z"])
        # The name counter of TASK-139 or TASK-140 without the marker: the target is read once and its higher name wins.
        self.assertEqual(names(1, files={"last-name-epoch": "1795514399"}, clock=1795514399, snapshots=LISTING),
                         ["20261124T100001Z"])
        self.assertEqual(["--quiet list snapshots", "--quiet snapshots --json"], run.calls)
        # A marker without counter is read again as well.
        self.assertEqual(names(1, files={"names-taken-over": "x\n"}, clock=1795514399, snapshots=LISTING),
                         ["20261124T100001Z"])

    def test_a_target_that_cannot_be_read_at_the_first_run_ends_without_a_name(self):
        for snapshots in (None, "", "kaputt", "[", '[{"id":"%s","tags":["point=20261124T100000Z"]}' % ("a" * 64)):
            with self.subTest(snapshots=snapshots):
                status, result, error = run(1, clock=1767225600, snapshots=snapshots)
                self.assertEqual(1, status, result)
                self.assertEqual([], result)
                self.assertRegex(error, "cannot be listed|no complete list")

    def test_an_incomplete_set_of_snapshots_ends_without_a_name(self):
        # TASK-146, F7: restic 0.18 skips a snapshot it cannot read, warns and ends with status 0; the highest name is
        # exactly the one missing. A partial list without warning, a damaged list of files and a broken tag end as well.
        listed = "".join(f"{c * 64}\n" for c in "abcd")
        for snapshots, kwargs, reason in (
                (LISTING, {"listed": listed, "warning": "Ignoring \"dddd\", could not load snapshot: damaged\n"},
                 "reported a problem"),
                (LISTING, {"listed": listed}, "keeps 4 snapshot\\(s\\), restic read 3"),
                # A warning refuses even when both lists agree: restic said it could not read everything.
                (LISTING, {"warning": "Load(<lock/1234>) returned error, retrying after 1s\n"}, "reported a problem"),
                (LISTING, {"listed": listed[:-1] + "x\n"}, "unexpected line"),
                ('[{"id":"%s","tags":["point=20261399T100000Z"]}]' % ("a" * 64), {}, "no valid second"),
                ('[{"id":"%s","tags":["point=kaputt"]}]' % ("a" * 64), {}, "no valid second"),
                # Empty, with a blank or a glob character: each value is read as one line, never split or expanded.
                ('[{"id":"%s","tags":["point="]}]' % ("a" * 64), {}, "no valid second \\(\\)"),
                # A tag with a blank is no plain text: refused while the list is read (TASK-156).
                ('[{"id":"%s","tags":["point=20261124T100000Z 20261124T100001Z"]}]' % ("a" * 64), {}, "no complete list"),
                ('[{"id":"%s","tags":["point=*"]}]' % ("a" * 64), {}, "no valid second \\(\\*\\)")):
            with self.subTest(reason=reason):
                status, result, error = run(1, clock=1795514399, snapshots=snapshots, **kwargs)
                self.assertEqual(1, status, result)
                self.assertEqual([], result)
                self.assertRegex(error, reason)

    def test_an_unreadable_or_damaged_state_ends_without_a_name(self):
        for files, unreadable, reason in (
                ({"last-name-epoch": "kaputt"}, (), "holds no second"),
                ({"last-name-epoch": ""}, (), "holds no second"),
                ({"base-name": "kaputt"}, (), "base-name holds no name"),
                ({"latest-point": ""}, (), "latest-point"),
                ({}, ("last-name-epoch",), "cannot be read"),
                ({}, ("base-name",), "base-name")):
            with self.subTest(files=files, unreadable=unreadable):
                status, result, error = run(1, files=files, unreadable=unreadable, clock=1767225600)
                self.assertEqual(1, status, result)
                self.assertEqual([], result)
                self.assertIn(reason, error)


if __name__ == "__main__":
    unittest.main()
