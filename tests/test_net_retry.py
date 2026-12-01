"""Repetition of image builds and pulls on a network failure of an external source (TASK-146, red checks Image, Restore
and Update on 1 December 2026: the Ubuntu mirrors timed out and Maven Central answered 429).

The class of failure: every step of CI that fetches from an external source (base images, apt, Maven, npm, registries).
Covered here: the helper repeats exactly on network failures and on nothing else, it keeps the code of the command, it
gives up after its waits, pull-pinned.sh fetches exactly the pinned external images, and every build or pull in the
workflows and check scripts goes through the helpers.
"""

import os
import pathlib
import re
import subprocess
import tempfile
import textwrap
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
RETRY = ROOT / "tools" / "ci" / "net-retry.sh"
PULL = ROOT / "tools" / "ci" / "pull-pinned.sh"

# One real line per alternative of the signatures, from CI logs or the documented output of the tool.
NETWORK = {
    "apt connect": "Could not connect to archive.ubuntu.com:80 (91.189.91.82), connection timed out",
    "apt unreachable": "Could not connect to security.ubuntu.com:80 (91.189.91.81) - connect (101: Network is unreachable)",
    "apt unable": "W: Failed to fetch http://archive.ubuntu.com/ubuntu/dists/noble-backports/InRelease  Unable to connect to archive.ubuntu.com:80:",
    "timed out lower": "dial tcp 1.2.3.4:443: connect: connection timed out",
    "timed out upper": "java.net.ConnectException: Connection timed out",
    "java connect": "java.net.SocketTimeoutException: Connect timed out",
    "java read": "java.net.SocketTimeoutException: Read timed out",
    "wget dns": "wget: unable to resolve host address 'repo.maven.apache.org'",
    "wget 429": "HTTP request sent, awaiting response... 429 Too Many Requests",
    "refused": "curl: (7) Failed to connect to repo.example port 443: Connection refused",
    "reset": "read tcp 10.0.0.2:4711->1.2.3.4:443: read: connection reset by peer",
    "apt dns": "Temporary failure resolving 'archive.ubuntu.com'",
    "curl dns": "curl: (6) Could not resolve host: registry.npmjs.org",
    "apt dns debian": "W: Failed to fetch http://deb.debian.org/debian/dists/trixie/InRelease  Could not resolve 'deb.debian.org'",
    "unreachable": "dial tcp 1.2.3.4:443: connect: network is unreachable".replace("network is", "Network is"),
    "no route": "curl: (7) Failed to connect to repo.example port 443: No route to host",
    "go dns": "dial tcp: lookup registry-1.docker.io: no such host",
    "go timeout": "Get \"https://registry-1.docker.io/v2/\": dial tcp 1.2.3.4:443: i/o timeout",
    "tls": "Get \"https://registry-1.docker.io/v2/\": net/http: TLS handshake timeout",
    "canceled": "net/http: request canceled while waiting for connection",
    "eof": "failed to copy: httpReadSeeker: failed open: unexpected EOF",
    "npm timeout": "npm error code ETIMEDOUT",
    "npm reset": "npm error code ECONNRESET",
    "npm refused": "npm error code ECONNREFUSED",
    "npm dns": "npm error code EAI_AGAIN",
    "socket": "npm error network socket hang up",
    "wrapper 429": "java.io.IOException: Server returned HTTP response code: 429 for URL: https://repo.maven.apache.org/x.zip",
    "wrapper 503": "java.io.IOException: Server returned HTTP response code: 503 for URL: https://repo.maven.apache.org/x.zip",
    "maven 429": "status code: 429, reason phrase: Too Many Requests (429)",
    "maven 502": "Could not transfer artifact a:b:pom:1 from/to central: status code: 502, reason phrase: Bad Gateway (502)",
    "curl 503": "curl: (22) The requested URL returned error: 503 Service Unavailable",
    "proxy 504": "unexpected status from GET request: 504 Gateway Timeout",
    "docker hub": "toomanyrequests: You have reached your pull rate limit.",
}

# Real failures that a repetition never fixes: they end at once with the code of the command.
OTHER = {
    "compiler": "[ERROR] /build/backend/src/main/java/A.java:[3,1] class, interface, enum, or record expected",
    "test": "[ERROR] Tests run: 3, Failures: 1, Errors: 0, Skipped: 0",
    "apt package": "E: Unable to locate package openssh-clientx",
    "pull denied": "Error response from daemon: pull access denied for task-manager, repository does not exist",
    "manifest": "manifest unknown: manifest unknown",
    "npm 404": "npm error 404 Not Found - GET https://registry.npmjs.org/no-such-package",
    "maven 404": "Could not find artifact a:b:jar:1 in central (https://repo.maven.apache.org/maven2)",
    "maven 401": "status code: 401, reason phrase: Unauthorized (401)",
    "checksum": "Error: Failed to validate Maven distribution SHA-256, your Maven distribution might be compromised.",
    "dockerfile": "failed to solve: dockerfile parse error on line 3: unknown instruction: RUNN",
    "wget quiet": "wget: Failed to fetch https://repo.maven.apache.org/maven2/x.zip",
}


def run_retry(outputs, codes, waits="0 0 0", command=None):
    """Runs net-retry.sh with a fake command that prints outputs[i] and ends with codes[i] at call i.

    Returns (status, stdout, stderr, calls).
    """
    with tempfile.TemporaryDirectory() as root:
        for index, (output, code) in enumerate(zip(outputs, codes)):
            pathlib.Path(root, f"out{index}").write_text(output + "\n")
            pathlib.Path(root, f"code{index}").write_text(str(code))
        fake = pathlib.Path(root, "fetch")
        fake.write_text(textwrap.dedent(f"""\
            #!/usr/bin/env bash
            calls=$(cat {root}/calls 2>/dev/null || echo 0)
            echo $((calls + 1)) > {root}/calls
            cat {root}/out$calls >&2
            echo "stdout of call $calls"
            exit $(cat {root}/code$calls)
            """))
        fake.chmod(0o755)
        env = dict(os.environ, NET_RETRY_WAITS=waits)
        result = subprocess.run([str(RETRY), *(command or [str(fake)]), "argument"], capture_output=True, text=True,
                                env=env, timeout=60)
        calls = int(pathlib.Path(root, "calls").read_text()) if pathlib.Path(root, "calls").exists() else 0
        return result.returncode, result.stdout, result.stderr, calls


class NetRetryTest(unittest.TestCase):
    def test_success_runs_once(self):
        status, out, err, calls = run_retry(["fine"], [0])
        self.assertEqual((status, calls), (0, 1))
        self.assertIn("stdout of call 0", out)
        self.assertIn("fine", out)  # the output of the command is shown, also its error output
        self.assertNotIn("net-retry", err)

    def test_every_network_signature_is_repeated(self):
        for label, line in NETWORK.items():
            with self.subTest(label):
                status, out, err, calls = run_retry([f"step 3\n{line}\nmore", "ok"], [100, 0])
                self.assertEqual((status, calls), (0, 2), err)
                self.assertIn("network failure of an external source (attempt 1 of 4)", err)

    def test_other_failures_end_at_once_with_their_code(self):
        for label, line in OTHER.items():
            with self.subTest(label):
                status, out, err, calls = run_retry([line, "ok"], [7, 0])
                self.assertEqual((status, calls), (7, 1), err)
                self.assertNotIn("net-retry", err)

    def test_network_lines_after_success_change_nothing(self):
        status, _, err, calls = run_retry([NETWORK["apt connect"]], [0])
        self.assertEqual((status, calls), (0, 1))
        self.assertNotIn("net-retry", err)

    def test_gives_up_after_the_waits_with_the_code_of_the_command(self):
        line = NETWORK["maven 429"]
        status, _, err, calls = run_retry([line] * 5, [100] * 5, waits="0 0 0")
        self.assertEqual((status, calls), (100, 4))
        self.assertIn("failed 4 times with a network failure of an external source; giving up", err)
        self.assertIn("attempt 3 of 4", err)

    def test_number_of_attempts_follows_the_waits(self):
        line = NETWORK["docker hub"]
        self.assertEqual(run_retry([line] * 3, [1] * 3, waits="")[3], 1)
        self.assertEqual(run_retry([line] * 3, [1] * 3, waits="0")[3], 2)
        self.assertEqual(run_retry([line, line, "ok"], [1, 1, 0], waits="0 0")[:1], (0,))

    def test_a_network_failure_then_a_real_error_ends_with_the_real_error(self):
        status, _, err, calls = run_retry([NETWORK["apt dns"], OTHER["compiler"], "ok"], [100, 1, 0])
        self.assertEqual((status, calls), (1, 2))

    def test_waits_are_kept(self):
        with tempfile.TemporaryDirectory() as root:
            fake = pathlib.Path(root, "sleep")
            fake.write_text(f"#!/bin/sh\necho \"$1\" >> {root}/slept\n")
            fake.chmod(0o755)
            env = dict(os.environ, NET_RETRY_WAITS="5 9", PATH=f"{root}:{os.environ['PATH']}")
            command = ["bash", "-c", f"echo '{NETWORK['tls']}'; exit 1"]
            result = subprocess.run([str(RETRY), *command], capture_output=True, text=True, env=env, timeout=30)
            self.assertEqual(result.returncode, 1)
            self.assertEqual(pathlib.Path(root, "slept").read_text().split(), ["5", "9"])
            self.assertIn("next attempt in 5 seconds", result.stderr)

    def test_the_default_waits_last_about_twelve_minutes(self):
        text = RETRY.read_text()
        default = re.search(r'NET_RETRY_WAITS-([0-9 ]+)\}', text).group(1).split()
        self.assertEqual(sum(map(int, default)), 720)

    def test_wrong_use_is_refused(self):
        result = subprocess.run([str(RETRY)], capture_output=True, text=True)
        self.assertEqual(result.returncode, 2)
        env = dict(os.environ, NET_RETRY_WAITS="5 x")
        result = subprocess.run([str(RETRY), "true"], capture_output=True, text=True, env=env)
        self.assertEqual(result.returncode, 2)
        self.assertIn("not a number of seconds", result.stderr)

    def test_arguments_reach_the_command_unchanged(self):
        result = subprocess.run([str(RETRY), "printf", "%s|", "a b", "*", ""], capture_output=True, text=True)
        self.assertEqual((result.returncode, result.stdout), (0, "a b|*||"))


PINNED = "sha256:" + "a" * 64
OTHER_PINNED = "sha256:" + "b" * 64


def run_pull(files, present=(), flaky=False):
    """Runs pull-pinned.sh with a fake docker on the given compose files. Returns (status, pulled refs, stderr)."""
    with tempfile.TemporaryDirectory() as root:
        paths = []
        for index, text in enumerate(files):
            path = pathlib.Path(root, f"compose{index}.yaml")
            path.write_text(textwrap.dedent(text))
            paths.append(str(path))
        if flaky:
            pathlib.Path(root, "flaky").write_text("")
        pathlib.Path(root, "present").write_text("".join(f"{ref}\n" for ref in present))
        fake = pathlib.Path(root, "docker")
        fake.write_text(textwrap.dedent(f"""\
            #!/usr/bin/env bash
            case "$1" in
              image) grep -qxF "$3" {root}/present ;;
              pull) echo "${{@: -1}}" >> {root}/pulled
                    if [ -e {root}/flaky ]; then rm {root}/flaky; echo "toomanyrequests: rate limit" >&2; exit 1; fi ;;
              *) exit 9 ;;
            esac
            """))
        fake.chmod(0o755)
        env = dict(os.environ, PATH=f"{root}:{os.environ['PATH']}", NET_RETRY_WAITS="0")
        result = subprocess.run([str(PULL), *paths], capture_output=True, text=True, env=env, timeout=30)
        pulled_file = pathlib.Path(root, "pulled")
        pulled = pulled_file.read_text().split() if pulled_file.exists() else []
        return result.returncode, pulled, result.stderr


class PullPinnedTest(unittest.TestCase):
    def test_pulls_exactly_the_literal_pinned_images_once(self):
        status, pulled, err = run_pull([f"""\
            services:
              db:
                image: postgres:18.6@{PINNED}
              again:
                image: postgres:18.6@{PINNED}
              quoted:
                image: "python:3.13@{PINNED}"
              registry:
                image: ${{registry}}/task-manager@{PINNED}
              proxy:
                image: caddy@{OTHER_PINNED}  # pinned without tag
              app:
                image: ghcr.io/1uedev/task-manager@${{TASK_MANAGER_IMAGE_DIGEST:?}}
              local:
                image: task-manager:demo
              # image: commented@{PINNED}
            """, f"""\
            services:
              sftp:
                image: atmoz/sftp:debian@{PINNED}
            """])
        self.assertEqual(status, 0, err)
        self.assertEqual(sorted(pulled), sorted([f"postgres:18.6@{PINNED}", f"caddy@{OTHER_PINNED}",
                                                 f"python:3.13@{PINNED}",
                                                 f"atmoz/sftp:debian@{PINNED}"]))

    def test_images_on_the_host_are_not_pulled(self):
        status, pulled, _ = run_pull([f"services:\n  db:\n    image: postgres:18.6@{PINNED}\n"],
                                     present=[f"postgres:18.6@{PINNED}"])
        self.assertEqual((status, pulled), (0, []))

    def test_a_pull_is_repeated_on_a_network_failure(self):
        status, pulled, err = run_pull([f"services:\n  db:\n    image: postgres:18.6@{PINNED}\n"], flaky=True)
        self.assertEqual((status, pulled), (0, [f"postgres:18.6@{PINNED}"] * 2), err)
        self.assertIn("net-retry", err)

    def test_a_missing_file_fails(self):
        with tempfile.TemporaryDirectory() as root:
            result = subprocess.run([str(PULL), os.path.join(root, "missing.yaml")], capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)


# Lines that fetch images or build them from external sources: docker build, docker pull, compose build or pull.
FETCH = re.compile(r'(\bdocker\s+(build|pull|buildx\s+build)\b|\bcompose\b[^#\n]*\s(build|pull)\b|\bdc\s+(build|pull)\b|'
                   r'\]\}"\s+(build|pull)\b)')


def fetch_lines():
    files = sorted((ROOT / ".github" / "workflows").glob("*.yml")) + sorted((ROOT / "tools").rglob("*.sh"))
    for path in files:
        if path.parent.name == "ci" and path.parent.parent.name == "tools":
            continue
        lines = path.read_text().splitlines()
        for number, line in enumerate(lines, 1):
            code = line.split("#", 1)[0] if not line.lstrip().startswith("#") else ""
            if FETCH.search(code):
                yield path.relative_to(ROOT), number, line, lines[number - 2] if number > 1 else ""


class EveryFetchIsRepeatedTest(unittest.TestCase):
    """Every build or pull in workflows and check scripts runs through net-retry.sh (or is named local)."""

    # Lines that only name the words: strings of commands that a check expects to be refused, the pull the guide
    # blocks leave out, the help texts. Each stays listed with its reason; a new fetch must use the helper.
    NOT_FETCHING = {
        ("tools/update/update-check.sh", 'for command in "pull app worker migrate backup"'):
            "N7 expects pull to be refused before any fetch",
        ("tools/update/update-check.sh", 'pull) echo "pull left out'):
            "the guide blocks leave pull out",
    }

    def test_every_fetch_uses_the_helper(self):
        found = list(fetch_lines())
        self.assertTrue(found)
        offending = []
        for path, number, line, previous in found:
            if "tools/ci/net-retry.sh" in line or previous.strip().startswith("# net-retry: local"):
                continue
            if any(str(path) == file and marker in line for (file, marker) in self.NOT_FETCHING):
                continue
            offending.append(f"{path}:{number}: {line.strip()}")
        self.assertEqual(offending, [])

    def test_the_known_fetches_are_found(self):
        found = {(str(path), line.strip().split()[1] if line.strip().startswith("tools/ci") else "")
                 for path, _, line, _ in fetch_lines()}
        files = {path for path, _ in found}
        for expected in (".github/workflows/release.yml", ".github/workflows/update.yml", "tools/demo/image-check.sh",
                         "tools/restore/restore-check.sh", "tools/git/gitlab-check.sh"):
            self.assertIn(expected, files)

    def test_every_pinned_compose_file_of_a_check_is_pulled_first(self):
        expected = {
            "tools/demo/image-check.sh": ["compose.yaml"],
            "tools/restore/restore-check.sh": ['"$compose"'],
            "tools/git/gitlab-check.sh": ["compose.yaml", "tools/git/compose.gitlab.yaml"],
            "tools/update/update-check.sh": ["deploy/compose.yaml", '"$old_template/compose.yaml"'],
        }
        for script, files in expected.items():
            text = (ROOT / script).read_text()
            calls = [line for line in text.splitlines() if line.startswith("tools/ci/pull-pinned.sh ")]
            self.assertEqual(len(calls), 1, script)
            for file in files:
                self.assertIn(file, calls[0], script)
            # The pull comes before the first start of a container.
            lines = text.splitlines()
            starts = [number for number, line in enumerate(lines)
                      if re.match(r'(dc|docker compose|"\$\{compose\[@\]\}")\s.*\b(up|create|run)\b', line)]
            self.assertTrue(starts, script)
            pull = next(number for number, line in enumerate(lines) if line.startswith("tools/ci/pull-pinned.sh "))
            self.assertLess(pull, starts[0], script)
        # Every compose file of the repository that pins an external image is pulled by one of the checks.
        covered = {"compose.yaml", "tools/git/compose.gitlab.yaml", "tools/restore/compose.restore.yaml",
                   "deploy/compose.yaml"}
        pinned = {str(path.relative_to(ROOT)) for path in ROOT.rglob("*.y*ml")
                  if "node_modules" not in path.parts and ".github" not in path.parts
                  and re.search(r"^\s*image:\s*\"?[a-z0-9][^$\s]*@sha256:[0-9a-f]{64}", path.read_text(), re.M)}
        self.assertEqual(pinned - covered, set())


class EveryDependencyFetchIsRepeatedTest(unittest.TestCase):
    """Maven and npm in the workflows fetch from Maven Central and the npm registry: both go through net-retry.sh."""

    def workflows(self):
        return sorted((ROOT / ".github" / "workflows").glob("*.yml"))

    def test_every_npm_install_uses_the_helper(self):
        found = 0
        for path in self.workflows():
            for line in path.read_text().splitlines():
                if re.search(r"\bnpm (ci|install)\b", line.split("#", 1)[0]):
                    found += 1
                    self.assertIn("tools/ci/net-retry.sh npm ", line, f"{path.name}: {line.strip()}")
        self.assertGreaterEqual(found, 2)

    def test_maven_is_fetched_with_the_helper_before_its_first_use(self):
        found = 0
        for path in self.workflows():
            lines = path.read_text().splitlines()
            uses = [number for number, line in enumerate(lines) if "./mvnw" in line.split("#", 1)[0]]
            if not uses:
                continue
            found += 1
            first = uses[0]
            self.assertRegex(lines[first], r"run: (\.\./)+tools/ci/net-retry\.sh \./mvnw .*dependency:go-offline$",
                             path.name)
            # The wrapper names the reason of a failed download (429, timeout) only in verbose mode.
            step = "\n".join(lines[max(0, first - 4):first])
            self.assertIn('MVNW_VERBOSE: "true"', step, path.name)
        self.assertGreaterEqual(found, 2)

    def test_the_wrapper_names_the_reason_only_when_verbose(self):
        # Quiet, wget prints only "Failed to fetch", which is no network signature; verbose names the reason.
        text = (ROOT / "backend" / "mvnw").read_text()
        self.assertIn("__MVNW_QUIET_WGET=--quiet", text)
        self.assertIn("[ \"${MVNW_VERBOSE-}\" != true ] || __MVNW_QUIET_WGET=''", text)


if __name__ == "__main__":
    unittest.main()
