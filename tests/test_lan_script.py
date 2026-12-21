"""TASK-168 (DEC-198), F4 of the Codex review of TASK-134: tools/measure/lan.sh sets up and removes its shaping safely.

The commands tc, ip, nsenter, docker and sudo are replaced by small programs that keep the queue disciplines of a host end
and of the inside of a container in files, so that the script runs without root rights. What the real kernel does with the
filter is proved by the link proof of the workflow (tools/measure/linkproof.py), not here."""

from pathlib import Path
import os
import stat
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools" / "measure" / "lan.sh"

FAKE_TC = r'''#!/usr/bin/env python3
import os, sys
state = os.environ["FAKE_DIR"]
ns = os.environ.get("FAKE_NS", "host")
args = sys.argv[1:]
stats = False
if args and args[0] == "-s":
    stats = True
    args = args[1:]
kind, verb = args[0], args[1]
dev = args[args.index("dev") + 1]
def path(suffix): return os.path.join(state, f"{ns}-{dev}.{suffix}")
def read(suffix, default=""):
    try:
        return open(path(suffix)).read()
    except FileNotFoundError:
        return default
def write(suffix, text, mode="w"):
    with open(path(suffix), mode) as handle:
        handle.write(text)
with open(os.path.join(state, "calls.log"), "a") as log:
    log.write(f"{ns} {' '.join(sys.argv[1:])}\n")
fail = os.environ.get("FAKE_TC_FAIL", "")
if fail and fail == f"{ns}:{kind}:{verb}":
    print("RTNETLINK answers: Operation not permitted", file=sys.stderr)
    sys.exit(2)
root = read("root", "qdisc noqueue 0: root refcnt 2\n")
if kind == "qdisc" and verb == "show":
    if "root" in args:
        sys.stdout.write(root)
    else:
        sys.stdout.write(root + read("netem"))
        if stats:
            sys.stdout.write("qdisc netem 30: parent 7a11:3 limit 20000 delay 2ms\n Sent %s bytes %s pkt (dropped 0)\n" % (int(read("sent", "0")) * 100, read("sent", "0")))
elif kind == "qdisc" and verb == "del":
    if os.environ.get("FAKE_TC_NODEL"):
        sys.exit(0)
    for suffix in ("root", "netem", "filters"):
        if os.path.exists(path(suffix)):
            os.remove(path(suffix))
elif kind == "qdisc" and verb == "add":
    if "root" in args:
        if "7a11:" in read("root"):
            print("RTNETLINK answers: File exists", file=sys.stderr)
            sys.exit(2)
        handle = args[args.index("handle") + 1]
        write("root", f"qdisc prio {handle} root refcnt 2 bands 3\n")
    else:
        write("netem", "qdisc netem 30: parent 7a11:3 limit 20000 %s\n" % " ".join(args[args.index("netem"):]))
elif kind == "filter" and verb == "add":
    write("filters", " ".join(args) + "\n", "a")
elif kind == "filter" and verb == "show":
    sys.stdout.write(read("filters"))
else:
    print("unexpected tc call: %s" % " ".join(sys.argv[1:]), file=sys.stderr)
    sys.exit(3)
'''

FAKE_SH = {
    "sudo": 'exec "$@"\n',
    "modprobe": "exit 0\n",
    "docker": 'if [ "$FAKE_CONTAINER" = "$4" ] || [ "$FAKE_CONTAINER" = "$3" ]; then echo 4242; else echo 0; fi\n',
    "nsenter": 'shift 3; FAKE_NS=inside exec "$@"\n',
    "ip": ('if [ "${FAKE_NS:-host}" = inside ]; then echo "7: eth0@if8: <BROADCAST,MULTICAST,UP> mtu 1500 qdisc noqueue state UP"; '
           'else echo "8: vethabcd@if7: <BROADCAST,MULTICAST,UP> mtu 1500 qdisc noqueue master docker0 state UP"; fi\n'),
}


class LanScriptTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.state = Path(self.temp.name) / "state"
        self.state.mkdir()
        self.bin = Path(self.temp.name) / "bin"
        self.bin.mkdir()
        (self.bin / "tc").write_text(FAKE_TC)
        for name, body in FAKE_SH.items():
            (self.bin / name).write_text("#!/usr/bin/env bash\n" + body)
        for entry in self.bin.iterdir():
            entry.chmod(entry.stat().st_mode | stat.S_IXUSR)
        self.env = {"PATH": f"{self.bin}:{os.environ['PATH']}", "FAKE_DIR": str(self.state), "FAKE_CONTAINER": "app1"}

    def run_lan(self, *args, **env):
        return subprocess.run(["bash", str(SCRIPT), *args], env=self.env | env, capture_output=True, text=True, timeout=60)

    def read(self, ns, dev, suffix):
        path = self.state / f"{ns}-{dev}.{suffix}"
        return path.read_text() if path.exists() else None

    def test_up_shapes_both_ends_with_a_tcp_port_filter(self):
        done = self.run_lan("up", "app1", "2", "100")
        self.assertEqual(done.returncode, 0, done.stderr)
        for ns, dev, match in (("host", "vethabcd", "dport"), ("inside", "eth0", "sport")):
            self.assertIn("qdisc prio 7a11: root", self.read(ns, dev, "root"))
            self.assertIn("delay 2ms rate 100mbit", self.read(ns, dev, "netem"))
            filters = self.read(ns, dev, "filters")
            self.assertIn("match ip protocol 6 0xff", filters, "only TCP")
            self.assertIn(f"match ip {match} 8080 0xffff", filters)

    def test_the_ports_come_from_lan_ports(self):
        done = self.run_lan("up", "app1", "2", "100", LAN_PORTS="8080 8081")
        self.assertEqual(done.returncode, 0, done.stderr)
        filters = self.read("host", "vethabcd", "filters")
        self.assertIn("dport 8080 0xffff", filters)
        self.assertIn("dport 8081 0xffff", filters)
        self.assertNotIn("8082", filters)

    def test_one_direction_only(self):
        self.assertEqual(self.run_lan("up", "app1", "2", "100", "in").returncode, 0)
        self.assertIsNotNone(self.read("host", "vethabcd", "root"))
        self.assertIsNone(self.read("inside", "eth0", "root"))
        self.assertEqual(self.run_lan("down", "app1").returncode, 0)
        self.assertEqual(self.run_lan("up", "app1", "2", "100", "out").returncode, 0)
        self.assertIsNone(self.read("host", "vethabcd", "root"))
        self.assertIsNotNone(self.read("inside", "eth0", "root"))

    def test_a_foreign_queue_discipline_is_refused_and_left_alone(self):
        (self.state / "host-vethabcd.root").write_text("qdisc htb 1: root refcnt 2 r2q 10\n")
        done = self.run_lan("up", "app1", "2", "100")
        self.assertNotEqual(done.returncode, 0)
        self.assertIn("not ours", done.stderr)
        self.assertEqual(self.read("host", "vethabcd", "root"), "qdisc htb 1: root refcnt 2 r2q 10\n")
        self.assertIsNone(self.read("inside", "eth0", "root"), "nothing was changed on the other end either")
        calls = (self.state / "calls.log").read_text()
        self.assertNotIn(" add ", calls)
        self.assertNotIn(" del ", calls)

    def test_a_foreign_queue_discipline_inside_is_refused_before_the_host_end_is_changed(self):
        (self.state / "inside-eth0.root").write_text("qdisc tbf 8001: root refcnt 2\n")
        done = self.run_lan("up", "app1", "2", "100")
        self.assertNotEqual(done.returncode, 0)
        self.assertIsNone(self.read("host", "vethabcd", "root"))

    def test_the_defaults_of_an_interface_are_replaced(self):
        for default in ("qdisc noqueue 0: root refcnt 2\n", "qdisc fq_codel 0: root refcnt 2 limit 10240p\n", "qdisc mq 0: root\n"):
            with self.subTest(default=default):
                (self.state / "host-vethabcd.root").write_text(default)
                (self.state / "inside-eth0.root").write_text(default)
                done = self.run_lan("up", "app1", "2", "100")
                self.assertEqual(done.returncode, 0, done.stderr)
                self.assertEqual(self.run_lan("down", "app1").returncode, 0)

    def test_a_second_up_replaces_its_own_shaping(self):
        self.assertEqual(self.run_lan("up", "app1", "2", "100").returncode, 0)
        self.assertEqual(self.run_lan("up", "app1", "15", "20").returncode, 0)
        self.assertIn("delay 15ms rate 20mbit", self.read("host", "vethabcd", "netem"))
        self.assertEqual(self.read("host", "vethabcd", "filters").count("dport 8080"), 1)

    def test_a_failure_inside_removes_what_was_set_up_on_the_host_end(self):
        done = self.run_lan("up", "app1", "2", "100", FAKE_TC_FAIL="inside:filter:add")
        self.assertNotEqual(done.returncode, 0)
        self.assertIn("removing what was set up", done.stderr)
        for ns, dev in (("host", "vethabcd"), ("inside", "eth0")):
            self.assertIsNone(self.read(ns, dev, "root"), f"{ns} still shaped")
            self.assertIsNone(self.read(ns, dev, "netem"))

    def test_a_failure_on_the_host_end_leaves_nothing_behind(self):
        done = self.run_lan("up", "app1", "2", "100", FAKE_TC_FAIL="host:filter:add")
        self.assertNotEqual(done.returncode, 0)
        self.assertIsNone(self.read("host", "vethabcd", "root"))
        self.assertIsNone(self.read("inside", "eth0", "root"))

    def test_a_rollback_never_touches_a_foreign_queue_discipline(self):
        # The inside end holds somebody else's discipline; up refuses before it changes anything, so a rollback has nothing to undo.
        (self.state / "inside-eth0.root").write_text("qdisc htb 1: root refcnt 2\n")
        self.run_lan("up", "app1", "2", "100")
        self.assertEqual(self.read("inside", "eth0", "root"), "qdisc htb 1: root refcnt 2\n")

    def test_down_removes_both_ends_and_says_so_only_when_it_is_true(self):
        self.run_lan("up", "app1", "2", "100")
        done = self.run_lan("down", "app1")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertIn("removed", done.stdout)
        self.assertIsNone(self.read("host", "vethabcd", "root"))
        self.assertIsNone(self.read("inside", "eth0", "root"))

    def test_down_that_cannot_remove_fails_and_names_the_end(self):
        self.run_lan("up", "app1", "2", "100")
        done = self.run_lan("down", "app1", FAKE_TC_NODEL="1")
        self.assertNotEqual(done.returncode, 0)
        self.assertIn("still in place", done.stderr)
        self.assertNotIn("removed", done.stdout)
        self.assertIn("vethabcd", done.stderr)
        self.assertIn("eth0", done.stderr)

    def test_down_leaves_a_foreign_discipline_alone(self):
        (self.state / "host-vethabcd.root").write_text("qdisc htb 1: root refcnt 2\n")
        done = self.run_lan("down", "app1")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(self.read("host", "vethabcd", "root"), "qdisc htb 1: root refcnt 2\n")
        self.assertNotIn(" del ", (self.state / "calls.log").read_text() if (self.state / "calls.log").exists() else "")

    def test_down_of_a_container_that_is_gone_is_no_error(self):
        done = self.run_lan("down", "unknown")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertIn("gone", done.stdout)

    def test_up_for_a_container_that_does_not_run_fails(self):
        done = self.run_lan("up", "unknown", "2", "100")
        self.assertNotEqual(done.returncode, 0)
        self.assertIn("does not run", done.stderr)

    def test_the_counters_read_the_packets_of_the_delayed_band(self):
        self.run_lan("up", "app1", "2", "100")
        (self.state / "host-vethabcd.sent").write_text("120")
        (self.state / "inside-eth0.sent").write_text("98")
        done = self.run_lan("counters", "app1")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(done.stdout.strip(), "host=120 inside=98")

    def test_the_counters_without_shaping_are_zero(self):
        done = self.run_lan("counters", "app1")
        self.assertEqual(done.stdout.strip(), "host=0 inside=0")

    def test_bad_arguments_are_refused(self):
        for args in (("up", "app1", "x", "100"), ("up", "app1", "2", ""), ("up", "app1", "2", "100", "sideways"), ("nonsense",)):
            with self.subTest(args=args):
                self.assertEqual(self.run_lan(*args).returncode, 2)
        done = self.run_lan("up", "app1", "2", "100", LAN_PORTS="8080 abc")
        self.assertEqual(done.returncode, 2)


class ProbeTests(unittest.TestCase):
    """The probe counts only healthy answers (F4: both probes accepted HTTP error answers)."""

    def probe(self, answers):
        with tempfile.TemporaryDirectory() as temp:
            curl = Path(temp) / "curl"
            curl.write_text("#!/usr/bin/env bash\ncat \"$FAKE_ANSWERS\" | head -n 1 > /dev/null\n"
                            "n=$(cat \"$FAKE_COUNT\" 2>/dev/null || echo 0); n=$((n+1)); echo $n > \"$FAKE_COUNT\"\n"
                            "sed -n \"${n}p\" \"$FAKE_ANSWERS\"\n")
            curl.chmod(0o755)
            (Path(temp) / "answers").write_text("".join(f"{line}\n" for line in answers))
            env = {"PATH": f"{temp}:{os.environ['PATH']}", "FAKE_ANSWERS": str(Path(temp) / "answers"), "FAKE_COUNT": str(Path(temp) / "count")}
            return subprocess.run(["bash", str(SCRIPT), "probe", "127.0.0.1:1", "/x", str(len(answers))], env=env, capture_output=True, text=True, timeout=60)

    def test_healthy_answers_give_the_mean_in_milliseconds(self):
        done = self.probe(["200 0.002", "200 0.004"])
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(done.stdout.strip(), "3.00")

    def test_an_error_answer_fails_the_probe(self):
        done = self.probe(["200 0.002", "503 0.001", "200 0.002"])
        self.assertNotEqual(done.returncode, 0)
        self.assertIn("1 of 3", done.stderr)

    def test_a_refused_connection_fails_the_probe(self):
        done = self.probe(["000 0.000", "000 0.000"])
        self.assertNotEqual(done.returncode, 0)


class ThroughputTests(unittest.TestCase):
    def throughput(self, line):
        with tempfile.TemporaryDirectory() as temp:
            curl = Path(temp) / "curl"
            curl.write_text(f"#!/usr/bin/env bash\necho '{line}'\n")
            curl.chmod(0o755)
            env = {"PATH": f"{temp}:{os.environ['PATH']}"}
            return subprocess.run(["bash", str(SCRIPT), "throughput", "127.0.0.1:1", "/big", "6000000"], env=env, capture_output=True, text=True, timeout=60)

    def test_a_complete_download_gives_mbit_per_second(self):
        done = self.throughput("200 6000000 12500000.000")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(done.stdout.strip(), "100.0")

    def test_an_error_answer_a_short_body_or_a_long_body_fail(self):
        for line in ("503 6000000 1000", "200 5999999 1000", "200 6000001 1000", "000 0 0"):
            with self.subTest(line=line):
                self.assertNotEqual(self.throughput(line).returncode, 0)


if __name__ == "__main__":
    unittest.main()
