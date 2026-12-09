"""Every block of the way back in docs/INSTALL.md, section "Rückkehr" (TASK-140, finding N5 of the review of TASK-139;
TASK-146, findings F1 and F2 of the review of TASK-140), run in the order of the guide with a stand in for docker.
tools/update/update-check.sh runs the same blocks against real containers and volumes."""

import os
import pathlib
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools" / "update"))
import guide_blocks  # noqa: E402

BLOCKS = guide_blocks.blocks((ROOT / "docs" / "INSTALL.md").read_text(encoding="utf-8"), "Rückkehr")
POINT = "20261124T100000Z"

# The installation whose project name is $PROJECT; its volumes are the ones in $VOLUMES, each with the labels of the
# installation "task-manager" unless $LABEL_PROJECT says otherwise, and the creation time in $CREATED/<volume> if that
# file exists. Every call goes to $LOG; reading calls are marked "read", every other call changes something.
DOCKER = r'''#!/usr/bin/env bash
read() { echo "read $*" >> "$LOG"; }
change() { echo "change $*" >> "$LOG"; }
case "$1 $2" in
  "compose config") read "$@"; [ -z "${NO_COMPOSE:-}" ] || { echo "no configuration file provided: not found" >&2; exit 14; }; printf '{"name": "%s"}\n' "$PROJECT"; exit 0 ;;
  "volume inspect")
    read "$@"
    shift 2
    format=
    if [ "$1" = -f ]; then format=$2; shift 2; fi
    case " $VOLUMES " in *" $1 "*) ;; *) echo "Error: no such volume: $1" >&2; exit 1 ;; esac
    case "$format" in
      *com.docker.compose.project*) echo "${LABEL_PROJECT:-task-manager}" ;;
      *com.docker.compose.volume*) echo "${LABEL_VOLUME:-${1#task-manager_}}" ;;
      *CreatedAt*) if [ -f "$CREATED/$1" ]; then cat "$CREATED/$1"; else echo 2026-11-20T08:00:00Z; fi ;;
    esac
    exit 0 ;;
  "ps -aq")
    read "$@"
    for volume in $IN_USE; do case "$*" in *"volume=$volume"*) echo 0123456789ab ;; esac; done
    exit 0 ;;
esac
if [ "$1" = run ]; then
  to=; target=; from=
  while [ $# -gt 0 ]; do
    case "$1" in
      -v) case "$2" in *:/to) to=${2%:/to} ;; *:/from:ro) from=${2%%:*} ;; esac; shift 2 ;;
      -czf) target=$2; shift 2 ;;
      *) shift ;;
    esac
  done
  change "run tar $from"
  [ "$from" != "$FAIL_ARCHIVE" ] || { echo "tar: write error" >&2; exit 2; }
  file="$to/${target#/to/}"
  if [ "$from" = "$DAMAGE_ARCHIVE" ]; then echo kaputt > "$file"; exit 0; fi
  tar -czf "$file" -C "$EMPTY" .
  exit 0
fi
change "$@"
case "$*" in
  "compose run --rm --no-deps backup points") echo "$POINT 2026-11-24T10:00:00Z (base 20261124T080000Z)" ;;
  "compose run --rm --no-deps backup restore /restore "*) [ -z "${NO_PROOF:-}" ] || exit 0; echo "2026-12-01T10:00:00Z backup: point ${!#} restored and proven in /restore: database at restore point x, 3 contents checked" ;;
esac
exit 0
'''

# The name of a new attempt: the next second after the one in $CLOCK, which the stand in keeps; $FROZEN keeps it.
# $FAIL_DATE makes the clock fail before an attempt has a name.
DATE = r'''#!/usr/bin/env bash
if [ "$*" = "-u +%Y%m%dT%H%M%SZ" ]; then
  [ -z "${FAIL_DATE:-}" ] || { echo "date: clock unavailable" >&2; exit 1; }
  second=$(cat "$CLOCK")
  [ -n "${FROZEN:-}" ] || { second=$((second + 1)); echo "$second" > "$CLOCK"; }
  exec /bin/date -u -d "@$second" +%Y%m%dT%H%M%SZ
fi
exec /bin/date "$@"
'''


# mkdir that fails before the directory exists ($FAIL_MKDIR=before) or after it made it ($FAIL_MKDIR=after).
MKDIR = r'''#!/usr/bin/env bash
case "${FAIL_MKDIR:-}" in
  before) echo "mkdir: No space left on device" >&2; exit 1 ;;
  after) /bin/mkdir "$@"; echo "mkdir: I/O error" >&2; exit 1 ;;
esac
exec /bin/mkdir "$@"
'''


def block(label):
    found = [code for name, code in BLOCKS if name.startswith(label)]
    assert len(found) == 1, label
    return found[0]


def filled(code):
    """A block as an operator runs it: the point and the person filled in."""
    return code.replace("point=NAME ", f"point={POINT} ").replace('person="Name der Person"', 'person="Probe"')


class ReturnBlocksTest(unittest.TestCase):
    def setUp(self):
        self.directory = pathlib.Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.directory)
        self.bin = self.directory / "bin"
        self.bin.mkdir()
        for name, text in (("docker", DOCKER), ("date", DATE), ("mkdir", MKDIR)):
            (self.bin / name).write_text(text)
            (self.bin / name).chmod(0o755)
        self.here = self.directory / "here"
        self.here.mkdir()
        (self.directory / "empty").mkdir()
        (self.directory / "empty" / "PG_VERSION").write_text("18\n")
        (self.directory / "created").mkdir()
        (self.directory / "clock").write_text("1795507200")
        self.log = self.directory / "log"
        self.environment = {
            "PROJECT": "task-manager", "VOLUMES": "task-manager_db-data task-manager_files-data", "IN_USE": "",
            "FAIL_ARCHIVE": "", "DAMAGE_ARCHIVE": ""}

    def run_block(self, code, **settings):
        environment = {**os.environ, "PATH": f"{self.bin}:{os.environ['PATH']}", "LOG": str(self.log),
                       "EMPTY": str(self.directory / "empty"), "CREATED": str(self.directory / "created"),
                       "CLOCK": str(self.directory / "clock"), "POINT": POINT, **self.environment, **settings}
        return subprocess.run(["sh", "-c", filled(code)], cwd=self.here, env=environment, capture_output=True, text=True)

    def calls(self, kind):
        lines = self.log.read_text().splitlines() if self.log.exists() else []
        return [line[len(kind) + 1:] for line in lines if line.startswith(kind + " ")]

    def attempts(self):
        return sorted(path.name for path in self.here.iterdir() if path.name.startswith("gescheitert-"))

    def test_the_guide_has_one_block_per_step_and_each_starts_with_the_check(self):
        self.assertEqual(["Kontrollieren", "Anhalten:", "Vorherige Version eintragen:", "Punkt zurückspielen und beweisen:",
                          "Container entfernen:", "Sichern, wenn der Stand des gescheiterten Updates zur Analyse bleiben soll:",
                          "Löschen", "An ihren Platz legen:", "Freigeben:", "Starten:"], [label for label, _ in BLOCKS])
        for label, code in BLOCKS:
            with self.subTest(label=label):
                lines = [line.strip() for line in code.splitlines()]
                self.assertEqual(["(", "set -eu"], lines[:2])
                self.assertTrue(lines[2].startswith("expected=task-manager "))
                self.assertTrue(lines[3].startswith("project=$(docker compose config"))
                self.assertTrue(lines[4].startswith('[ "$project" = "$expected" ] || {'))

    def test_a_wrong_project_changes_nothing_in_any_block(self):
        # F2: whoever stands in the directory of another installation gets the refusal at every step, also at the stop.
        for label, code in BLOCKS:
            with self.subTest(label=label):
                result = self.run_block(code, PROJECT="andere")
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertIn("abgebrochen: Projekt andere statt task-manager, nichts geändert", result.stderr)
        # A directory without the template: the name cannot be read, and the block stops just as well.
        for label, code in BLOCKS:
            with self.subTest(label=label, compose="missing"):
                result = self.run_block(code, NO_COMPOSE="1")
                self.assertNotEqual(0, result.returncode, result.stdout)
        self.assertEqual([], self.calls("change"))
        self.assertEqual([], self.attempts())

    def test_volumes_of_another_installation_change_nothing(self):
        for label in ("Kontrollieren", "Container entfernen", "Sichern", "Löschen"):
            with self.subTest(label=label):
                result = self.run_block(block(label), LABEL_PROJECT="andere")
                self.assertNotEqual(0, result.returncode)
                self.assertIn("gehört nicht zu task-manager", result.stderr)
                result = self.run_block(block(label), LABEL_VOLUME="db-data")
                self.assertNotEqual(0, result.returncode)
                self.assertIn("task-manager_files-data gehört nicht zu task-manager", result.stderr)
                result = self.run_block(block(label), VOLUMES="task-manager_db-data")
                self.assertNotEqual(0, result.returncode)
        self.assertEqual([], self.calls("change"))
        self.assertEqual([], self.attempts())

    def test_the_check_changes_nothing(self):
        result = self.run_block(block("Kontrollieren"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("Kontrolle bestanden: task-manager", result.stdout)
        self.assertEqual([], self.calls("change"))

    def test_the_whole_way_back_in_the_order_of_the_guide(self):
        for label, code in BLOCKS:
            with self.subTest(label=label):
                result = self.run_block(code)
                self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([
            "compose stop", "compose run --rm images", "compose pull",
            "compose run --rm --no-deps backup points", f"compose run --rm --no-deps backup restore /restore {POINT}",
            "compose down", "run tar task-manager_db-data", "run tar task-manager_files-data",
            "volume rm task-manager_db-data task-manager_files-data", "compose run --rm restore-place",
            "compose up -d --wait db", "compose run --rm app after-restore Probe", "compose up -d"], self.calls("change"))
        # Every changing call of a block came after the check of the project in that block.
        lines = self.log.read_text().splitlines()
        self.assertTrue(lines[0].startswith("read compose config"))

    def test_a_point_that_is_not_listed_or_not_proven_stops_the_way_back(self):
        result = self.run_block(block("Punkt").replace(f"point=NAME ", "point=20261124T110000Z "))
        self.assertNotEqual(0, result.returncode)
        self.assertIn("steht nicht in der Liste", result.stderr)
        self.assertNotIn("restore", " ".join(self.calls("change")))
        # A restore that does not report the proven point stops the way back as well.
        result = self.run_block(block("Punkt"), NO_PROOF="1")
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"der Punkt {POINT} ist nicht bewiesen zurückgespielt", result.stderr)
        # Without the point filled in, the placeholder is never found either.
        self.assertNotEqual(0, subprocess.run(["sh", "-c", block("Punkt")], cwd=self.here, capture_output=True, env={
            **os.environ, "PATH": f"{self.bin}:{os.environ['PATH']}", "LOG": str(self.log), "POINT": POINT,
            **self.environment}).returncode)

    def archive(self, **settings):
        return self.run_block(block("Sichern"), **settings)

    def delete(self, **settings):
        return self.run_block(block("Löschen"), **settings)

    def test_each_attempt_has_its_own_directory_and_only_a_complete_one_has_its_set(self):
        result = self.archive()
        self.assertEqual(0, result.returncode, result.stderr)
        [attempt] = self.attempts()
        self.assertIn(f"beide Archive vollständig in {attempt}", result.stdout)
        content = (self.here / attempt / "satz").read_text().splitlines()
        self.assertEqual("projekt task-manager", content[0])
        self.assertEqual(["db-data", "files-data"], [line.split()[0] for line in content[1:]])
        self.assertFalse((self.here / attempt / "satz.neu").exists())
        self.assertEqual(0, self.delete().returncode)
        self.assertEqual(["task-manager_db-data task-manager_files-data"], self.calls("change volume rm"))

    def test_two_complete_old_attempts_and_a_failed_new_one_never_delete(self):
        # F1: the counter check of the review. Two complete attempts, then a new one whose first archive fails.
        self.assertEqual(0, self.archive().returncode)
        self.assertEqual(0, self.archive().returncode)
        failed = self.archive(FAIL_ARCHIVE="task-manager_db-data")
        self.assertNotEqual(0, failed.returncode)
        self.assertNotIn("beide Archive vollständig", failed.stdout)
        old_one, old_two, new = self.attempts()
        self.assertTrue((self.here / old_one / "satz").exists() and (self.here / old_two / "satz").exists())
        self.assertFalse((self.here / new / "satz").exists())
        # The failed attempt stopped at its first archive.
        self.assertEqual(["run tar task-manager_db-data"], self.calls("change")[-1:])
        self.assertFalse((self.here / new / "files-data.tar.gz").exists())
        result = self.delete()
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"der neueste Sicherungsversuch {new} ist nicht vollständig", result.stderr)
        self.assertEqual([], self.calls("change volume rm"))
        # A further attempt that completes releases the delete again.
        self.assertEqual(0, self.archive().returncode)
        self.assertEqual(0, self.delete().returncode)

    def test_a_damaged_second_archive_leaves_the_attempt_incomplete(self):
        result = self.archive(DAMAGE_ARCHIVE="task-manager_files-data")
        self.assertNotEqual(0, result.returncode)
        [attempt] = self.attempts()
        self.assertFalse((self.here / attempt / "satz").exists())
        self.assertNotEqual(0, self.delete().returncode)
        self.assertEqual([], self.calls("change volume rm"))

    def test_a_set_that_does_not_fit_these_volumes_never_deletes(self):
        messages = {"archive missing": "db-data.tar.gz fehlt", "another project": "sichert nicht task-manager",
                    "extra line": "sichert nicht task-manager"}
        cases = {
            # The volumes were made anew after the archive (another failed update, another installation of that name).
            "volumes made anew": lambda attempt: (self.directory / "created" / "task-manager_db-data").write_text(
                "2026-11-30T09:00:00Z\n"),
            "archive replaced": lambda attempt: subprocess.run(
                ["tar", "-czf", str(self.here / attempt / "files-data.tar.gz"), "-C", str(self.directory), "empty",
                 "created"], check=True),
            "archive missing": lambda attempt: (self.here / attempt / "db-data.tar.gz").unlink(),
            "another project": lambda attempt: (self.here / attempt / "satz").write_text(
                (self.here / attempt / "satz").read_text().replace("projekt task-manager", "projekt andere")),
            "extra line": lambda attempt: (self.here / attempt / "satz").write_text(
                (self.here / attempt / "satz").read_text() + "db-data x y\n"),
            "damaged archive": lambda attempt: (self.here / attempt / "db-data.tar.gz").write_bytes(b"\x1f\x8b kaputt"),
        }
        for case, spoil in cases.items():
            with self.subTest(case=case):
                self.reset()
                for path in (self.directory / "created").iterdir():
                    path.unlink()
                self.assertEqual(0, self.archive().returncode)
                [attempt] = self.attempts()
                spoil(attempt)
                result = self.delete()
                self.assertNotEqual(0, result.returncode, case)
                self.assertIn(messages.get(case, "gehört nicht zu diesem Volume oder ist verändert"), result.stderr)
                self.assertEqual([], self.calls("change volume rm"))

    def test_without_an_attempt_only_the_explicit_choice_deletes(self):
        result = self.delete()
        self.assertNotEqual(0, result.returncode)
        self.assertIn("der neueste Sicherungsversuch (keiner) ist nicht vollständig", result.stderr)
        # A failed attempt does not stop the explicit choice to keep no archive.
        self.assertNotEqual(0, self.archive(FAIL_ARCHIVE="task-manager_db-data").returncode)
        skipped = block("Löschen").replace("  archive=ja ", "  archive=nein ")
        self.assertNotEqual(skipped, block("Löschen"))
        result = self.run_block(skipped)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(1, len(self.calls("change volume rm")))

    def test_a_volume_in_use_is_neither_archived_nor_deleted(self):
        for volume in ("task-manager_db-data", "task-manager_files-data"):
            with self.subTest(volume=volume):
                result = self.archive(IN_USE=volume)
                self.assertNotEqual(0, result.returncode)
                self.assertIn("ein Container benutzt noch " + volume, result.stderr)
                self.assertEqual([], self.attempts())
        self.assertEqual(0, self.archive().returncode)
        result = self.delete(IN_USE="task-manager_files-data")
        self.assertNotEqual(0, result.returncode)
        self.assertEqual([], self.calls("change volume rm"))

    # TASK-156, finding F1 of the follow up review of TASK-146: the newest attempt is the one that ran last, whatever its
    # name, its clock or the place where it failed. A complete older attempt never releases a delete after it.
    FAILURES = {
        "clock fails": {"FAIL_DATE": "1"},
        "mkdir fails before the directory": {"FAIL_MKDIR": "before"},
        "mkdir fails after the directory": {"FAIL_MKDIR": "after"},
        "first archive fails": {"FAIL_ARCHIVE": "task-manager_db-data"},
        "first archive damaged": {"DAMAGE_ARCHIVE": "task-manager_db-data"},
        "second archive fails": {"FAIL_ARCHIVE": "task-manager_files-data"},
        "second archive damaged": {"DAMAGE_ARCHIVE": "task-manager_files-data"},
    }
    CLOCKS = ("next second", "same second", "set back")

    def reset(self):
        for path in self.here.iterdir():
            shutil.rmtree(path) if path.is_dir() else path.unlink()
        if self.log.exists():
            self.log.unlink()
        (self.directory / "clock").write_text("1795507200")

    def test_a_failed_newest_attempt_never_releases_an_older_complete_one(self):
        for clock in self.CLOCKS:
            for failure, settings in self.FAILURES.items():
                with self.subTest(clock=clock, failure=failure):
                    self.reset()
                    for _ in range(2):
                        self.assertEqual(0, self.archive().returncode)
                    complete = self.attempts()
                    if clock == "same second":
                        settings = {**settings, "FROZEN": "1"}
                    elif clock == "set back":
                        (self.directory / "clock").write_text("1700000000")
                    failed = self.archive(**settings)
                    self.assertNotEqual(0, failed.returncode, failed.stdout)
                    self.assertNotIn("beide Archive vollständig", failed.stdout)
                    # The complete older attempts are untouched and still complete.
                    for attempt in complete:
                        self.assertTrue((self.here / attempt / "satz").exists(), attempt)
                    result = self.delete()
                    self.assertNotEqual(0, result.returncode, result.stdout)
                    self.assertIn("ist nicht vollständig", result.stderr)
                    self.assertEqual([], self.calls("change volume rm"))
                    # Only a further complete attempt releases the delete again, also with the clock set back.
                    again = self.archive(FROZEN="1") if clock == "same second" else self.archive()
                    self.assertEqual(0, again.returncode, again.stderr)
                    self.assertEqual(0, self.delete().returncode)
                    self.assertEqual(1, len(self.calls("change volume rm")))

    def test_a_complete_attempt_with_the_clock_set_back_releases_the_delete(self):
        # The order of the runs counts, not the order of the names: the newest complete attempt has the older name.
        self.assertNotEqual(0, self.archive(FAIL_ARCHIVE="task-manager_db-data").returncode)
        (self.directory / "clock").write_text("1700000000")
        result = self.archive()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(0, self.delete().returncode)
        self.assertEqual(1, len(self.calls("change volume rm")))

    def test_the_delete_block_takes_no_attempt_it_did_not_register(self):
        # A copied or renamed directory with a complete set is no attempt of this directory.
        self.assertEqual(0, self.archive().returncode)
        [attempt] = self.attempts()
        shutil.copytree(self.here / attempt, self.here / "gescheitert-29991231T235959Z")
        shutil.rmtree(self.here / attempt)
        result = self.delete()
        self.assertNotEqual(0, result.returncode)
        self.assertEqual([], self.calls("change volume rm"))

    def test_a_refused_project_keeps_the_registration_and_every_later_refusal_revokes_it(self):
        # TASK-156, K3 of the separate Claude review: the registration is revoked right after the check of the project.
        # Another project stops before it, because its directory may hold the registration of another installation; a
        # refusal at the volumes or at a container that still uses one is a new attempt and revokes the older release.
        self.assertEqual(0, self.archive().returncode)
        self.assertNotEqual(0, self.archive(PROJECT="andere").returncode)
        self.assertNotEqual(0, self.archive(NO_COMPOSE="1").returncode)
        self.assertTrue((self.here / "sicherung-neueste").exists())
        self.assertEqual(0, self.delete().returncode)
        for case, settings in {"another installation": {"LABEL_PROJECT": "andere"}, "volume missing":
                               {"VOLUMES": "task-manager_db-data"}, "volume in use": {"IN_USE": "task-manager_db-data"}}.items():
            with self.subTest(case=case):
                self.reset()
                self.assertEqual(0, self.archive().returncode)
                self.assertNotEqual(0, self.archive(**settings).returncode)
                self.assertFalse((self.here / "sicherung-neueste").exists())
                self.assertNotEqual(0, self.delete().returncode)
                self.assertEqual([], self.calls("change volume rm"))

    def test_an_attempt_in_the_same_second_touches_no_earlier_attempt(self):
        self.assertEqual(0, self.archive().returncode)
        [attempt] = self.attempts()
        before = {path.name: path.read_bytes() for path in (self.here / attempt).iterdir()}
        result = self.archive(FROZEN="1")
        self.assertEqual(0, result.returncode, result.stderr)
        [second] = [name for name in self.attempts() if name != attempt]
        self.assertEqual(attempt.split("-")[1], second.split("-")[1])
        self.assertEqual(before, {path.name: path.read_bytes() for path in (self.here / attempt).iterdir()})
        self.assertEqual(f"task-manager {second}\n", (self.here / "sicherung-neueste").read_text())

    def test_an_existing_directory_never_becomes_the_new_attempt(self):
        # The name of a new attempt meets an existing directory (the same second and the same random part): mkdir
        # refuses it, the attempt stops unregistered, and the delete block refuses.
        self.assertEqual(0, self.archive().returncode)
        [attempt] = self.attempts()
        (self.bin / "od").write_text(f"#!/bin/sh\necho ' {' '.join(attempt[-8:][i:i + 2] for i in range(0, 8, 2))}'\n")
        (self.bin / "od").chmod(0o755)
        result = self.archive(FROZEN="1")
        self.assertNotEqual(0, result.returncode)
        self.assertEqual([attempt], self.attempts())
        self.assertFalse((self.here / "sicherung-neueste").exists())
        self.assertNotEqual(0, self.delete().returncode)
        self.assertEqual([], self.calls("change volume rm"))

    def test_no_random_part_stops_the_attempt_before_it_registers(self):
        # od fails or prints nothing: the pipe to tr hides the status, so the length of the part decides.
        self.assertEqual(0, self.archive().returncode)
        for case, text in {"fails": "#!/bin/sh\nexit 1\n", "silent": "#!/bin/sh\nexit 0\n",
                           "short": "#!/bin/sh\necho ' 0a 0b'\n"}.items():
            with self.subTest(case=case):
                (self.bin / "od").write_text(text)
                (self.bin / "od").chmod(0o755)
                result = self.archive()
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertIn("kein Name für den Versuch", result.stderr)
                self.assertFalse((self.here / "sicherung-neueste").exists())
                self.assertEqual(1, len(self.attempts()))
                self.assertNotEqual(0, self.delete().returncode)
        self.assertEqual([], self.calls("change volume rm"))

    def test_a_damaged_registration_never_deletes(self):
        self.assertEqual(0, self.archive().returncode)
        [attempt] = self.attempts()
        registration = self.here / "sicherung-neueste"
        for case, text in {"another project": f"andere {attempt}\n", "two lines": f"task-manager {attempt}\nx\n",
                           "extra word": f"task-manager {attempt} x\n", "path": f"task-manager ../here/{attempt}\n",
                           "other name": "task-manager satz\n", "empty": "", "bare prefix": "task-manager gescheitert-\n"
                           }.items():
            with self.subTest(case=case):
                registration.write_text(text)
                result = self.delete()
                self.assertNotEqual(0, result.returncode)
                self.assertIn("ist nicht vollständig", result.stderr)
        self.assertEqual([], self.calls("change volume rm"))
        registration.write_text(f"task-manager {attempt}\n")
        self.assertEqual(0, self.delete().returncode)

if __name__ == "__main__":
    unittest.main()
