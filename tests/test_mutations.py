"""The executable mutation list of the AI assistance (TASK-149, H2) against the tree.

The list is evidence only while every entry still names one exact, effective replacement and tests that exist. The runs
themselves (which take minutes and need the backend and browser tests) are made by tools/mutations/run.py in a clean worktree and
written into the review report; this test keeps the list from rotting between those runs.
"""
from __future__ import annotations

import importlib.util
import sys
import unittest
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SPEC = importlib.util.spec_from_file_location("mutation_runner", ROOT / "tools" / "mutations" / "run.py")
runner = importlib.util.module_from_spec(SPEC)
sys.modules["mutation_runner"] = runner
SPEC.loader.exec_module(runner)

# TASK-149: F2 (two agreeing passes) is retired, TASK-150 replaced it by one snapshot (see "retired" in the manifest).
FINDINGS = {"F1", "F3", "F4", "F5", "F6", "H1", "H2"}
# TASK-150: its findings carry the task in the name and "T150-" in the id.
FINDINGS_150 = {f"{name} (TASK-150)" for name in ("F1", "F2", "F3", "F4", "F5", "F6", "H2")}
# TASK-153: the same, with "T153-" in the id (H2 is repaired in the existing entries, so it has none of its own).
FINDINGS_153 = {f"{name} (TASK-153)" for name in ("F1", "F2", "F3", "F4", "F5", "F6")}
# TASK-155: the same, with "T155-" in the id (F1 is a browser case, F5 and H3 are texts and catalogs with no replacement of code).
FINDINGS_155 = {f"{name} (TASK-155)" for name in ("F2", "F3", "F4", "F6", "H2", "P1", "P2", "H1", "H3")}
# TASK-157: the same, with "T157-" in the id (H2 is the layer text of an entry of TASK-155, H3 a text of the README: no entries of their own).
# H3 had one entry (T157-H3-waiting-anyone); TASK-158 replaced it by the T158-F2.2 entries, which bind the wait proof to the action.
FINDINGS_157 = {f"{name} (TASK-157)" for name in ("F2", "F3", "F4", "F6", "C1", "C2", "C3", "H2")}
# TASK-158: the same, with "T158-" in the id (H2 is the list of the results with their ids in the self review: no entries of its own).
FINDINGS_158 = {f"{name} (TASK-158)" for name in ("F2.1", "F2.2", "F2.3", "F3", "F4", "F6")}
# TASK-159: the same, with "T159-" in the id (H1 and H3 are texts of rules and self review: no entries of their own; H2 is the direction of the red cursor cases).
FINDINGS_159 = {f"{name} (TASK-159)" for name in ("F1", "F2", "F3", "H2")}
# TASK-160: the same, with "T160-" in the id (H1 and H3 are texts and a test of the answers, H2 the numbers of the type lookup, H4 the describe by the flow).
FINDINGS_160 = {f"{name} (TASK-160)" for name in ("F1", "F2", "H2", "H4")}
# TASK-161: "T161-" in the id (F1 the opening of a rejected execution, F3 the describe by statement, F2 and F4 the pinned named limits).
FINDINGS_161 = {f"{name} (TASK-161)" for name in ("F1", "F2", "F3", "F4")}
# TASK-162: "T162-" in the id (F1 the wire proof per way, move and recording, F2 the class of rejection and return paths, F3 the describe by parse instance).
FINDINGS_162 = {f"{name} (TASK-162)" for name in ("F1", "F2", "F3")}
# TASK-163: "T163-" in the id (F1 the preparatory move apart from the measured move, F3 the two pairs of a text with several statements, F2 the pinned named limit).
FINDINGS_163 = {f"{name} (TASK-163)" for name in ("F1", "F2", "F3")}
# TASK-165: "T165-" in the id (F1 the cases of the wire table that every executing group runs, F3 the letter e only for a result without a row, H1 the identity of a jump and the named unreached cells, H2 the isolated conditions of the pair proof).
FINDINGS_165 = {f"{name} (TASK-165)" for name in ("F1", "F3", "H1", "H2")}


class MutationListTest(unittest.TestCase):
    def setUp(self) -> None:
        self.entries = runner.load_manifest()

    def test_every_replaced_text_occurs_exactly_once_and_changes_something(self) -> None:
        problems = [problem for entry in self.entries for problem in runner.check_entry(ROOT, entry)]
        self.assertEqual([], problems)

    def test_ids_are_unique_and_every_finding_has_entries(self) -> None:
        counts = Counter(entry["id"] for entry in self.entries)
        self.assertEqual([], [name for name, number in counts.items() if number > 1])
        self.assertEqual(FINDINGS | FINDINGS_150 | FINDINGS_153 | FINDINGS_155 | FINDINGS_157 | FINDINGS_158 | FINDINGS_159 | FINDINGS_160 | FINDINGS_161 | FINDINGS_162 | FINDINGS_163 | FINDINGS_165, {entry["finding"] for entry in self.entries})
        for entry in self.entries:
            finding = entry["finding"]
            if finding in FINDINGS_165:
                prefix = "T165-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_163:
                prefix = "T163-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_162:
                prefix = "T162-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_161:
                prefix = "T161-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_160:
                prefix = "T160-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_159:
                prefix = "T159-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_158:
                prefix = "T158-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_157:
                prefix = "T157-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_155:
                prefix = "T155-" + finding.split(" ")[0] + "-"
            elif finding in FINDINGS_153:
                prefix = "T153-" + finding.split(" ")[0] + "-"
            else:
                prefix = "T150-" + finding.split(" ")[0] + "-" if finding in FINDINGS_150 else finding + "-"
            self.assertTrue(entry["id"].startswith(prefix), entry["id"])

    def test_every_entry_names_a_known_runner_and_its_tests(self) -> None:
        for entry in self.entries:
            self.assertIn(entry["runner"], runner.RUNNERS, entry["id"])
            self.assertTrue(entry["tests"], entry["id"])
            for test in entry["tests"]:
                self.assertIsNotNone(runner.test_source(ROOT, entry["runner"], test), f"{entry['id']}: {test}")

    def test_a_replacement_that_does_not_change_anything_is_refused(self) -> None:
        entry = dict(self.entries[0])
        entry["with"] = entry["replace"]
        self.assertTrue(any("does not change" in problem for problem in runner.check_entry(ROOT, entry)))

    def test_a_replaced_text_that_occurs_twice_or_never_is_refused(self) -> None:
        entry = dict(self.entries[0])
        entry["replace"] = "import "
        self.assertTrue(any("occurs" in problem for problem in runner.check_entry(ROOT, entry)))
        entry["replace"] = "text that is surely not in the file 8f2c1a"
        self.assertTrue(any("occurs 0 times" in problem for problem in runner.check_entry(ROOT, entry)))

    def test_the_report_of_a_failing_test_with_colour_codes_is_still_read(self) -> None:
        """A failure message of the browser tests carries ESC characters, which XML refuses: the run counted such an entry as an error."""
        import xml.etree.ElementTree as ET
        report = b'<?xml version="1.0" encoding="utf-8"?><testsuites><testsuite name="a"><testcase name="x"><failure message="\x1b[31mred\x1b[39m"/></testcase></testsuite></testsuites>'
        with self.assertRaises(ET.ParseError):
            ET.fromstring(report)
        root = ET.fromstring(runner.clean_xml(report))
        self.assertEqual(1, len(list(root.iter("failure"))))


if __name__ == "__main__":
    unittest.main()
