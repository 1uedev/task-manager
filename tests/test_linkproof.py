"""TASK-168 (DEC-198), F4: the evaluation of the proofs of the emulated link (tools/measure/linkproof.py)."""

import importlib.util
import json
import subprocess
import sys
import unittest
from pathlib import Path

PATH = Path(__file__).resolve().parents[1] / "tools" / "measure" / "linkproof.py"
spec = importlib.util.spec_from_file_location("linkproof", PATH)
linkproof = importlib.util.module_from_spec(spec)
spec.loader.exec_module(linkproof)


def good(direction="both", **change):
    base = {"direction": direction, "delay_ms": 2.0, "rate_mbit": 100.0, "base_ms": 1.0,
            "shaped_ms": 9.0 if direction == "both" else 5.0, "control_base_ms": 1.0, "control_shaped_ms": 1.1,
            "counters_before": "host=0 inside=0",
            "counters_after": {"both": "host=40 inside=60", "in": "host=40 inside=0", "out": "host=0 inside=60"}.get(direction, "host=1 inside=1"),
            "shaped_mbit": 92.0, "control_mbit": 900.0}
    return base | change


def failing(measured):
    return {item["name"] for item in linkproof.evaluate(measured) if not item["ok"]}


class EvaluateTests(unittest.TestCase):
    def test_a_correct_link_passes_in_every_direction(self):
        for direction in linkproof.DIRECTIONS:
            with self.subTest(direction=direction):
                self.assertEqual(failing(good(direction)), set())

    def test_no_delay_is_found(self):
        self.assertIn("delay of the shaped port", failing(good(shaped_ms=1.2)))

    def test_a_delay_in_one_direction_does_not_pass_as_both(self):
        # A single direction adds about 2 d; both must add about 4 d.
        self.assertIn("delay of the shaped port", failing(good("both", shaped_ms=5.0)))

    def test_a_delay_in_both_directions_does_not_pass_as_one(self):
        self.assertIn("delay of the shaped port", failing(good("in", shaped_ms=9.0)))
        self.assertIn("delay of the shaped port", failing(good("out", shaped_ms=9.0)))

    def test_a_port_that_is_not_shaped_must_not_move(self):
        self.assertIn("isolation of the control port", failing(good(control_shaped_ms=5.0)))
        self.assertIn("isolation of the control port", failing(good(control_shaped_ms=2.5)))

    def test_a_short_delay_still_allows_one_millisecond_of_noise(self):
        self.assertEqual(failing(good(delay_ms=1.0, shaped_ms=5.0, control_shaped_ms=1.9)), set())

    def test_the_counters_must_grow_where_the_shaping_is_meant_to_be(self):
        self.assertIn("packets at the host end", failing(good("both", counters_after="host=0 inside=60")))
        self.assertIn("packets inside the container", failing(good("both", counters_after="host=40 inside=0")))
        self.assertIn("packets inside the container", failing(good("out", counters_after="host=0 inside=0")))

    def test_the_counters_must_not_grow_where_no_shaping_is_meant_to_be(self):
        self.assertIn("packets inside the container", failing(good("in", counters_after="host=40 inside=5")))
        self.assertIn("packets at the host end", failing(good("out", counters_after="host=3 inside=60")))

    def test_the_counters_count_from_the_state_before(self):
        self.assertEqual(failing(good(counters_before="host=100 inside=100", counters_after="host=140 inside=160")), set())
        self.assertIn("packets at the host end", failing(good(counters_before="host=100 inside=100", counters_after="host=100 inside=160")))

    def test_the_bandwidth_is_limited_from_both_sides(self):
        self.assertIn("bandwidth of the shaped port", failing(good(shaped_mbit=400.0)))
        self.assertIn("bandwidth of the shaped port", failing(good(shaped_mbit=10.0)))
        self.assertEqual(failing(good(shaped_mbit=114.0)), set())
        self.assertIn("bandwidth of the shaped port", failing(good(shaped_mbit=116.0)))

    def test_a_control_port_that_is_just_as_slow_shows_a_slow_machine_not_a_limit(self):
        self.assertIn("bandwidth of the control port", failing(good(shaped_mbit=95.0, control_mbit=100.0)))

    def test_a_direction_without_shaping_inside_has_no_bandwidth_check(self):
        names = {item["name"] for item in linkproof.evaluate(good("in"))}
        self.assertNotIn("bandwidth of the shaped port", names)
        self.assertIn("bandwidth of the shaped port", {item["name"] for item in linkproof.evaluate(good("out"))})

    def test_bad_input_is_refused_instead_of_passed(self):
        for change in ({"direction": "sideways"}, {"delay_ms": 0}, {"rate_mbit": -1}, {"shaped_ms": float("nan")},
                       {"shaped_mbit": float("inf")}, {"base_ms": "1"}, {"control_mbit": True}, {"counters_after": "host=1"},
                       {"counters_after": "host=-1 inside=0"}, {"counters_after": "host=x inside=0"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                linkproof.evaluate(good(**change))
        missing = good()
        del missing["control_mbit"]
        with self.assertRaises(ValueError):
            linkproof.evaluate(missing)


class CommandLineTests(unittest.TestCase):
    def run_cli(self, text):
        return subprocess.run([sys.executable, "-I", str(PATH)], input=text, capture_output=True, text=True, timeout=30)

    def test_a_correct_link_exits_0_and_names_every_check(self):
        done = self.run_cli(json.dumps(good()))
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertTrue(json.loads(done.stdout)["ok"])
        self.assertIn("ok   delay of the shaped port", done.stderr)

    def test_a_failed_check_exits_1_and_names_it(self):
        done = self.run_cli(json.dumps(good(shaped_ms=1.0)))
        self.assertEqual(done.returncode, 1)
        self.assertIn("FAIL delay of the shaped port", done.stderr)
        self.assertFalse(json.loads(done.stdout)["ok"])

    def test_unreadable_input_exits_2(self):
        self.assertEqual(self.run_cli("not json").returncode, 2)
        self.assertEqual(self.run_cli(json.dumps({"direction": "both"})).returncode, 2)


if __name__ == "__main__":
    unittest.main()
