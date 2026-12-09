"""The checks of a release without publishing anything (TASK-136, findings F7 and F12 of the review of TASK-132)."""

from pathlib import Path
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import textwrap
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools" / "release"))
import bundle  # noqa: E402

CHECK_TAG = ROOT / "tools" / "release" / "check-tag.sh"
DIGESTS = {
    "TASK_MANAGER_IMAGE_DIGEST": "sha256:" + "a" * 64,
    "TASK_MANAGER_BACKUP_IMAGE_DIGEST": "sha256:" + "b" * 64,
}


def git(directory, *arguments):
    environment = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@example.org", GIT_COMMITTER_NAME="t",
                       GIT_COMMITTER_EMAIL="t@example.org", GIT_CONFIG_GLOBAL=os.devnull)
    return subprocess.run(["git", *arguments], cwd=directory, env=environment, check=True, capture_output=True,
                          text=True).stdout.strip()


class CheckTagTest(unittest.TestCase):
    """check-tag.sh against a fixed reference commit of main (TASK-139, finding F1 of the review of TASK-137)."""

    @classmethod
    def setUpClass(cls):
        cls.directory = tempfile.mkdtemp()
        git(cls.directory, "init", "-q", "-b", "main")
        workflows = Path(cls.directory) / ".github" / "workflows"
        workflows.mkdir(parents=True)
        # An old state of main whose release workflow still reacts to pushed tags (TASK-140, N1 of the review of TASK-139).
        (workflows / "release.yml").write_text("on:\n  push:\n    tags: ['v*']\n", encoding="utf-8")
        git(cls.directory, "add", "-A")
        git(cls.directory, "commit", "-q", "-m", "old release workflow")
        cls.before_first = git(cls.directory, "rev-parse", "HEAD")
        (workflows / "release.yml").write_text("on:\n  workflow_dispatch:\njobs:\n  release:\n    steps:\n"
                                               "      - run: docker push x\n", encoding="utf-8")
        git(cls.directory, "add", "-A")
        git(cls.directory, "commit", "-q", "-m", "first releasable state")
        cls.first = git(cls.directory, "rev-parse", "HEAD")
        (Path(cls.directory) / "tools" / "release").mkdir(parents=True)
        (Path(cls.directory) / "tools" / "release" / "first-releasable").write_text(cls.first + "\n", encoding="utf-8")
        git(cls.directory, "add", "-A")
        git(cls.directory, "commit", "-q", "-m", "name the earliest releasable state")
        cls.on_main = git(cls.directory, "rev-parse", "HEAD")
        # The reference: main when the run starts.
        cls.reference = cls.on_main
        # A commit that reaches main only after the start of the run.
        git(cls.directory, "commit", "-q", "--allow-empty", "-m", "later")
        cls.later = git(cls.directory, "rev-parse", "HEAD")
        # A later commit whose release workflow reacts to pushed tags again.
        (workflows / "release.yml").write_text("on:\n  workflow_dispatch:\n  push:\n    tags: ['v*']\n", encoding="utf-8")
        git(cls.directory, "add", "-A")
        git(cls.directory, "commit", "-q", "-m", "push trigger again")
        cls.push_again = git(cls.directory, "rev-parse", "HEAD")
        git(cls.directory, "checkout", "-q", "-b", "side", cls.on_main)
        git(cls.directory, "commit", "-q", "--allow-empty", "-m", "side")
        cls.off_main = git(cls.directory, "rev-parse", "HEAD")
        git(cls.directory, "checkout", "-q", "main")

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.directory)

    def check(self, tag, commit, reference=None):
        if commit is not None and re.fullmatch(r"v\d+\.\d+\.\d+", tag):
            git(self.directory, "tag", "-f", tag, commit)
        return subprocess.run(["bash", str(CHECK_TAG), tag, reference or self.reference], cwd=self.directory,
                              capture_output=True, text=True)

    def test_a_version_on_main_is_allowed(self):
        for tag, version in (("v1.0.0", "1.0.0"), ("v0.12.3", "0.12.3"), ("v10.0.100", "10.0.100")):
            result = self.check(tag, self.on_main)
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertEqual(f"{version} {self.on_main}", result.stdout.strip())

    def test_other_tags_are_refused(self):
        for tag in ("v1.0", "1.0.0", "v1.0.0-rc1", "v01.0.0", "v1.0.0 ", "vx.y.z", "v1.0.0\nv2.0.0", "release"):
            result = self.check(tag, None)
            self.assertEqual(1, result.returncode, tag)
            self.assertIn("not a version", result.stderr)
            self.assertEqual("", result.stdout)

    def test_a_tag_outside_main_is_refused(self):
        result = self.check("v1.0.1", self.off_main)
        self.assertEqual(1, result.returncode)
        self.assertIn("not on main at the reference commit", result.stderr)

    def test_a_commit_that_reaches_main_after_the_start_is_refused(self):
        # The reference point is fixed at the start of the run: the later commit is on main now, but not at the reference.
        result = self.check("v1.0.2", self.later)
        self.assertEqual(1, result.returncode)
        self.assertIn("not on main at the reference commit", result.stderr)
        self.assertEqual(0, self.check("v1.0.2", self.later, reference=self.later).returncode)

    def test_a_moving_or_unknown_reference_is_refused(self):
        git(self.directory, "tag", "-f", "v1.0.3", self.on_main)
        for reference in ("main", "origin/main", "HEAD", self.on_main[:12], "0" * 40):
            with self.subTest(reference=reference):
                result = subprocess.run(["bash", str(CHECK_TAG), "v1.0.3", reference], cwd=self.directory,
                                        capture_output=True, text=True)
                self.assertEqual(1, result.returncode)
                self.assertIn("full hash of a known commit", result.stderr)

    def test_a_tag_before_the_earliest_releasable_state_is_refused(self):
        # N1 of the review of TASK-139: on such a commit GitHub would run its old workflow for the pushed tag.
        result = self.check("v1.0.4", self.before_first)
        self.assertEqual(1, result.returncode)
        self.assertIn("before the earliest releasable state " + self.first, result.stderr)
        self.assertEqual("", result.stdout)
        self.assertEqual(0, self.check("v1.0.5", self.first).returncode)

    def test_a_tagged_workflow_that_reacts_to_pushed_tags_is_refused(self):
        result = self.check("v1.0.6", self.push_again, reference=self.push_again)
        self.assertEqual(1, result.returncode)
        self.assertIn("reacts to workflow_dispatch, push; only workflow_dispatch is allowed", result.stderr)

    def state(self, files, gitlinks=()):
        """A commit on top of main with the given workflow files (None removes one) and gitlinks in their place."""
        git(self.directory, "checkout", "-q", "--detach", self.on_main)
        workflows = Path(self.directory) / ".github" / "workflows"
        for name, content in files.items():
            if content is None:
                (workflows / name).unlink()
            else:
                (workflows / name).write_bytes(content if isinstance(content, bytes) else content.encode("utf-8"))
        git(self.directory, "add", "-A")
        for name in gitlinks:
            git(self.directory, "update-index", "--add", "--cacheinfo", f"160000,{'1' * 40},.github/workflows/{name}")
        git(self.directory, "commit", "-q", "--allow-empty", "-m", "workflow shape")
        commit = git(self.directory, "rev-parse", "HEAD")
        git(self.directory, "checkout", "-q", "-f", "main")
        return commit

    def test_every_spelling_of_another_event_and_every_doubt_refuses_the_tag(self):
        # TASK-146, F3 of the review of TASK-140: GitHub takes the events of the top level "on" as a single value, a
        # list or a block; only exactly workflow_dispatch in block form passes, everything else and every doubt refuses.
        jobs = "jobs:\n  release:\n    runs-on: ubuntu-24.04\n"
        refused = {}
        for event in ("push", "create"):
            refused.update({
                f"single {event}": f"on: {event}\n",
                f"quoted single {event}": f"on: '{event}'\n",
                f"flow list {event}": f"on: [{event}]\n",
                f"flow list with dispatch {event}": f"on: [workflow_dispatch, {event}]\n",
                f"block list {event}": f"on:\n  - workflow_dispatch\n  - {event}\n",
                f"block {event}": f"on:\n  {event}:\n    tags: ['v*']\n",
                f"block with dispatch {event}": f"on:\n  workflow_dispatch:\n  {event}:\n",
                f"quoted block {event}": f'"on":\n  workflow_dispatch:\n  "{event}":\n',
                f"flow mapping {event}": f"on: {{workflow_dispatch: {{}}, {event}: {{}}}}\n",
                f"event with flow value {event}": f"on:\n  workflow_dispatch: {{}}\n  {event}: {{tags: [v1]}}\n",
                f"true key {event}": f"true:\n  {event}:\non:\n  workflow_dispatch:\n",
                f"yes key {event}": f"on:\n  workflow_dispatch:\nYes:\n  {event}:\n",
                f"capital On {event}": f"On:\n  {event}:\non:\n  workflow_dispatch:\n",
                f"second on {event}": f"on:\n  workflow_dispatch:\n{jobs}on:\n  {event}:\n",
                f"quoted second on {event}": f"on:\n  workflow_dispatch:\n'on':\n  {event}:\n",
                f"anchor {event}": f"x: &events\n  {event}:\non: *events\n",
                f"merge key {event}": f"x: &events\n  {event}:\non:\n  workflow_dispatch:\n  <<: *events\n",
                f"shallow second event {event}": f"on:\n    workflow_dispatch:\n  {event}:\n",
                f"tab {event}": f"on:\n\tworkflow_dispatch:\n\t{event}:\n",
                f"complex key {event}": f"? on\n: {event}\n",
                f"second document {event}": f"on:\n  workflow_dispatch:\n---\non: {event}\n",
                f"value and block {event}": f"on: {event}\n  workflow_dispatch:\n",
                f"flow over lines {event}": f"on: {{{event}: {{}},\n  workflow_dispatch: }}\n",
            })
        refused.update({
            "no on": jobs,
            "empty on": "on:\n" + jobs,
            "lone carriage return": "on:\r  workflow_dispatch:\n",
            "no text": b"on:\n  workflow_dispatch:\n\xff\n",
        })
        for case, content in refused.items():
            with self.subTest(case=case):
                commit = self.state({"release.yml": content + (jobs if isinstance(content, str) else "")
                                     if isinstance(content, str) else content})
                result = self.check("v1.1.0", commit, reference=commit)
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertIn("do not pass the check", result.stderr)
                self.assertEqual("", result.stdout)

    def test_the_one_accepted_shape_with_comments_quotes_and_line_ends(self):
        for case, content in {
                "plain": "on:\n  workflow_dispatch:\n    inputs:\n      tag:\n        type: string\n",
                "comments": "# manual only\non: # started by hand\n  # nothing else\n  workflow_dispatch: # by Holger\n",
                "quoted": '"on":\n  "workflow_dispatch":\n',
                "document start": "---\nname: Release\non:\n  workflow_dispatch:\n",
                "windows line ends": "on:\r\n  workflow_dispatch:\r\n"}.items():
            with self.subTest(case=case):
                commit = self.state({"release.yml": content + "jobs:\n  release:\n    runs-on: ubuntu-24.04\n"})
                result = self.check("v1.2.0", commit, reference=commit)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_another_workflow_that_may_publish_or_a_read_error_refuses_the_tag(self):
        base = "name: x\non: push\njobs:\n  a:\n    runs-on: ubuntu-24.04\n"
        for case, files, gitlinks, reason in (
                ("packages write", {"other.yml": base + "permissions:\n  packages: write\n"}, (), "may write packages"),
                ("contents write flow", {"other.yml": base + "permissions: {contents: write}\n"}, (), "may write packages"),
                ("quoted write", {"other.yml": base + "permissions:\n  'packages': 'write'\n"}, (), "may write"),
                ("write all", {"other.yml": base + "permissions: write-all\n"}, (), "may write"),
                ("job level write", {"other.yml": base + "    permissions:\n      contents: write\npermissions: {}\n"},
                 (), "may write"),
                ("default permissions", {"other.yml": base}, (), "leaves its permissions"),
                ("no release workflow", {"release.yml": None}, (), "has no release workflow"),
                ("unreadable release workflow", {"release.yml": None}, ("release.yml",), "has no release workflow"),
                ("unreadable other workflow", {}, ("other.yml",), "do not pass the check")):
            with self.subTest(case=case):
                commit = self.state(files, gitlinks)
                result = self.check("v1.3.0", commit, reference=commit)
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertIn(reason, result.stderr)
                self.assertEqual("", result.stdout)
        commit = self.state({"other.yml": base + "permissions:\n  contents: read\n  packages: read\n"})
        self.assertEqual(0, self.check("v1.3.1", commit, reference=commit).returncode)

    def test_permissions_are_read_from_the_decoded_yaml_tree(self):
        # TASK-156, F3 of the follow up review of TASK-146: the rights of the other workflows are read as YAML, with keys
        # and values decoded, at workflow and job level. Every spelling that GitHub decodes to a write right on packages
        # or contents, and every doubt (escapes the check cannot decode, anchors, tags, duplicate keys, unknown scopes or
        # values, a read error), refuses the tag.
        head = "name: x\non: push\n"
        job = "jobs:\n  a:\n    runs-on: ubuntu-24.04\n"
        refused = {
            "escaped key": head + 'permissions:\n  "cont\\x65nts": write\n' + job,
            "escaped value": head + 'permissions:\n  contents: "wr\\x69te"\n' + job,
            "unicode escaped key": head + 'permissions:\n  "\\u0070ackages": write\n' + job,
            "long unicode escape": head + 'permissions:\n  packages: "\\U00000077rite"\n' + job,
            "escaped write all": head + 'permissions: "write\\x2dall"\n' + job,
            "escaped key of the workflow": head + '"perm\\x69ssions": "write-all"\n' + job,
            "escaped job level": head + "permissions: {}\njobs:\n  a:\n    permissions:\n      'contents': \"\\x77rite\"\n",
            "folded quoted value": head + 'permissions:\n  contents: "wr\\\n    ite"\n' + job,
            "block scalar value": head + "permissions:\n  contents: |-\n    write\n" + job,
            "anchor and alias": head + "x: &w write\npermissions:\n  contents: *w\n" + job,
            "explicit tag": head + "permissions:\n  contents: !!str write\n" + job,
            "duplicate permissions": head + "permissions: {}\npermissions: 'write-all'\n" + job,
            "duplicate scope": head + "permissions:\n  contents: read\n  contents: write\n" + job,
            # A key given twice where the later value is harmless: which one counts is a doubt, never the later one.
            "duplicate scope write first": head + "permissions:\n  contents: write\n  contents: read\n" + job,
            "duplicate permissions write first": head + "permissions: write-all\npermissions: {}\n" + job,
            "duplicate job write first": head + "permissions: {}\njobs:\n  a:\n    permissions: write-all\n  a:\n"
                                                "    runs-on: x\n",
            "duplicate in flow": head + "permissions: {contents: write, contents: read}\n" + job,
            "unknown escape": head + 'permissions:\n  contents: "rea\\d"\n' + job,
            "duplicate job": head + "permissions: {}\njobs:\n  a:\n    runs-on: x\n  a:\n    permissions: write-all\n",
            "job without rights beside the workflow default": head + "jobs:\n  a:\n    permissions: {}\n  b:\n"
                                                                     "    runs-on: x\n",
            "unknown scope": head + "permissions:\n  Contents: write\n" + job,
            "unknown value": head + "permissions:\n  contents: writ\n" + job,
            "empty permissions": head + "permissions:\n" + job,
            "merge key": head + "base: &b {contents: write}\npermissions:\n  <<: *b\n" + job,
            "complex key": head + "permissions:\n  ? contents\n  : write\n" + job,
            "second document": head + "permissions: {}\n" + job + "---\npermissions: write-all\n",
            "value on the next line": head + "permissions:\n  contents:\n    write\n" + job,
            "flow over lines": head + "permissions: {contents:\n  write}\n" + job,
            "no jobs": head + "permissions: {}\n",
        }
        for case, content in refused.items():
            with self.subTest(case=case):
                commit = self.state({"other.yml": content})
                result = self.check("v1.4.0", commit, reference=commit)
                self.assertEqual(1, result.returncode, case)
                self.assertIn("do not pass the check", result.stderr)
                self.assertEqual("", result.stdout)
        accepted = {
            "rights per job": head + "jobs:\n  a:\n    permissions:\n      contents: read\n  b:\n"
                                     "    permissions: read-all\n",
            "write elsewhere": head + "permissions:\n  contents: read\nenv:\n  contents: write\n" + job
                              + "    steps:\n      - run: \"echo 'packages: write'\"\n        with:\n          contents: write\n",
            "other scopes write": head + "permissions:\n  issues: write\n  pull-requests: write\n  contents: none\n" + job,
            "quoted and escaped read": head + 'permissions:\n  "con\\x74ents": "r\\u0065ad"\n' + job,
            "job narrows the workflow": head + "permissions: read-all\njobs:\n  a:\n    permissions: {}\n",
        }
        for case, content in accepted.items():
            with self.subTest(case=case):
                commit = self.state({"other.yml": content})
                result = self.check("v1.4.1", commit, reference=commit)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_a_character_another_yaml_parser_reads_as_a_line_break_or_hides_refuses_the_tag(self):
        # TASK-156, K1 of the separate Claude review: YAML 1.1 parsers (PyYAML, go-yaml, the libyaml family) break lines
        # also at U+0085, U+2028 and U+2029; a comment would hide a second line from the reader. Every control and format
        # character except the line feed and the CR of a CRLF, the tab, every space other than U+0020 and every private
        # or unassigned code point refuses the tag, in every workflow.
        characters = ["\x85", "\u2028", "\u2029", "\x0b", "\x0c", "\x1b", "\x7f", "\x00", "\x9b", "\ufeff",
                      "\u200b", "\u200e", "\u202e", "\u2066", "\u00ad", "\t", "\r", "\u00a0", "\u3000", "\u2007",
                      "\ue000", "\U000e0001", "\u0378"]
        head = "name: x\non: push\npermissions: read-all\njobs:\n  a:\n    runs-on: x\n"
        for character in characters:
            hidden = {
                "rights": {"other.yml": head + f"    # harmless{character}    permissions: write-all\n"},
                "events": {"release.yml": "on:\n  workflow_dispatch:\n" + f"  # note{character}  push:{character}"
                           "    tags: ['v*']\njobs:\n  release:\n    runs-on: x\n"},
                "value": {"other.yml": head.replace("read-all", f"read{character}-all")},
            }
            for case, files in hidden.items():
                with self.subTest(character=hex(ord(character)), case=case):
                    commit = self.state(files)
                    result = self.check("v1.5.0", commit, reference=commit)
                    self.assertEqual(1, result.returncode, result.stdout)
                    self.assertIn("do not pass the check", result.stderr)
                    self.assertEqual("", result.stdout)

    def test_letters_in_comments_and_line_ends_with_a_carriage_return_still_pass(self):
        # The counter case of K1: umlauts and other letters in comments and CRLF line ends are no doubtful characters.
        head = "name: x\non: push\npermissions: read-all\njobs:\n  a:\n    runs-on: x\n"
        for files in ({"other.yml": head + "    # Prüfung für Größen, Zeichen é ß\n"},
                      {"other.yml": head.replace("\n", "\r\n")}):
            with self.subTest(files=files):
                commit = self.state(files)
                result = self.check("v1.5.0", commit, reference=commit)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_this_repository_passes_its_own_check(self):
        # The workflows of the current state and of the earliest releasable state pass the structural check of
        # check-tag.sh (read only, no tag is set); otherwise no tag on them could ever be released.
        script = CHECK_TAG.read_text(encoding="utf-8")
        check = script[script.index("<<'PY'") + len("<<'PY'"):script.index("\nPY\n")].split("\n", 1)[1]
        first = (ROOT / "tools" / "release" / "first-releasable").read_text(encoding="utf-8").strip()
        for commit in ("HEAD", first):
            with self.subTest(commit=commit):
                if subprocess.run(["git", "cat-file", "-e", f"{commit}^{{commit}}"], cwd=ROOT).returncode != 0:
                    self.skipTest("the earliest releasable state is not in this clone")
                result = subprocess.run([sys.executable, "-I", "-", commit], input=check, cwd=ROOT, capture_output=True,
                                        text=True)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_a_reference_without_the_earliest_releasable_state_is_refused(self):
        result = self.check("v1.0.7", self.first, reference=self.first)
        self.assertEqual(1, result.returncode)
        self.assertIn("names no earliest releasable state", result.stderr)

    def test_the_earliest_releasable_state_of_this_repository_is_a_full_hash(self):
        value = (ROOT / "tools" / "release" / "first-releasable").read_text(encoding="utf-8")
        self.assertRegex(value, r"\A[0-9a-f]{40}\n\Z")

    def test_an_unknown_tag_is_refused(self):
        result = subprocess.run(["bash", str(CHECK_TAG), "v9.9.9", self.reference], cwd=self.directory,
                                capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertIn("not known", result.stderr)

    def test_the_release_workflow_uses_the_check_and_the_protected_environment(self):
        workflow = (ROOT / ".github" / "workflows" / "release.yml").read_text(encoding="utf-8")
        self.assertIn("tools/release/check-tag.sh", workflow)
        self.assertRegex(workflow, r"(?m)^    environment: release$")
        self.assertIn("tools/release/bundle.py", workflow)
        self.assertIn("tools/release/check-package.sh", workflow)

    def test_the_check_runs_from_main_before_any_code_of_the_tag_and_binds_the_build(self):
        # F1 of the review of TASK-137: no push trigger (that would run this file from the tag); the run starts on main,
        # the check job checks out exactly that commit, fetches only the git objects of the tag and compares against
        # GITHUB_SHA; a run on another ref is refused. The release job waits for it and builds exactly the checked commit.
        text = (ROOT / ".github" / "workflows" / "release.yml").read_text(encoding="utf-8")
        trigger = text[text.index("\non:\n"):text.index("\npermissions:\n")]
        self.assertIn("workflow_dispatch:", trigger)
        self.assertNotIn("push", trigger)
        self.assertNotIn("GITHUB_REF_NAME", text)
        jobs = text[text.index("\njobs:\n"):]
        check = jobs[jobs.index("\n  check:\n"):jobs.index("\n  release:\n")]
        release = jobs[jobs.index("\n  release:\n"):]
        self.assertIn("\n    if: github.ref == 'refs/heads/main'\n", check)
        self.assertRegex(check, r"\n    permissions:\n      contents: read\n    outputs:")
        self.assertNotIn("environment:", check)
        self.assertIn("ref: ${{ github.sha }}", check)
        self.assertIn('[ "$GITHUB_REF" = refs/heads/main ]', check)
        self.assertIn('check-tag.sh "$TAG" "$GITHUB_SHA"', check)
        self.assertIn('TAG: ${{ inputs.tag }}', check)
        self.assertNotIn("${{ inputs.tag }}\"", check)
        # Before check-tag.sh only the checkout of main and the fetch of the tag objects happen.
        before = check[:check.index("check-tag.sh")]
        for runs_tag_code in ("docker", "python", "sh tools", "bash tools/release/bundle", "make", "./"):
            self.assertNotIn(runs_tag_code, before.replace("tools/release/check-tag.sh", ""))
        self.assertIn("\n    needs: check\n", release)
        self.assertIn("\n    environment: release\n", release)
        self.assertIn("ref: ${{ needs.check.outputs.commit }}", release)
        self.assertNotIn("check-tag.sh", release)
        self.assertNotIn("inputs.tag", release)


class RemoteTagTest(unittest.TestCase):
    """The tag is compared again right before and after the publication (TASK-140, finding N2 of the review of TASK-139)."""

    WORKFLOW = (ROOT / ".github" / "workflows" / "release.yml").read_text(encoding="utf-8")

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.directory)
        self.work = self.directory / "work"
        self.work.mkdir()
        git(self.work, "init", "-q", "-b", "main")
        git(self.work, "commit", "-q", "--allow-empty", "-m", "built")
        self.built = git(self.work, "rev-parse", "HEAD")
        git(self.work, "commit", "-q", "--allow-empty", "-m", "other")
        self.other = git(self.work, "rev-parse", "HEAD")
        git(self.work, "tag", "v1.0.0", self.built)
        git(self.work, "tag", "-a", "v1.0.1", "-m", "annotated", self.built)
        git(self.directory, "clone", "-q", "--bare", str(self.work), "remote.git")
        git(self.work, "remote", "add", "origin", str(self.directory / "remote.git"))
        block = self.WORKFLOW[self.WORKFLOW.index("# remote-tag-commit begin"):self.WORKFLOW.index("# remote-tag-commit end")]
        self.function = textwrap.dedent("          " + block)

    def remote(self, tag):
        script = self.function + '\nremote_tag_commit "$1"\n'
        return subprocess.run(["bash", "-c", script, "probe", tag], cwd=self.work, capture_output=True, text=True)

    def test_lightweight_and_annotated_tags_name_their_commit(self):
        for tag in ("v1.0.0", "v1.0.1"):
            with self.subTest(tag=tag):
                result = self.remote(tag)
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertEqual(self.built, result.stdout.strip())

    def test_a_tag_moved_later_names_the_other_commit(self):
        self.assertEqual(self.built, self.remote("v1.0.0").stdout.strip())
        git(self.work, "tag", "-f", "v1.0.0", self.other)
        git(self.work, "push", "-q", "-f", "origin", "refs/tags/v1.0.0")
        self.assertEqual(self.other, self.remote("v1.0.0").stdout.strip())

    def test_an_unknown_tag_names_no_commit(self):
        self.assertEqual("", self.remote("v9.9.9").stdout.strip())

    def test_the_release_is_a_draft_until_the_tag_was_compared_again(self):
        # The order as text; ReleaseFlowTest runs the steps themselves.
        step = self.WORKFLOW[self.WORKFLOW.index("      - name: Create the release\n"):]
        order = [step.index(text) for text in (
            "same || {", 'gh release create "$TAG"', "if ! same; then", "gh release delete", "--draft=false",
            "same || { echo \"::error::the tag moved during the publication")]
        self.assertEqual(sorted(order), order)
        self.assertIn("--verify-tag --draft", step)
        self.assertIn("CHECKED: ${{ steps.tag.outputs.commit }}", step)


def workflow_step(workflow, name):
    """The shell of one step of a workflow, as GitHub runs it (the literal block without its indentation)."""
    start = workflow.index(f"      - name: {name}\n")
    run = workflow.index("        run: |\n", start) + len("        run: |\n")
    lines = []
    for line in workflow[run:].split("\n"):
        if line.strip() and not line.startswith(" " * 10):
            break
        lines.append(line[10:])
    script = "\n".join(lines)
    assert "${{" not in script, f"the step {name} uses an expression in its shell"
    return script


RELEASE_DOCKER = r'''#!/usr/bin/env bash
echo "docker $*" >> "$LOG"
[ "docker $*" != "$MOVE_AT" ] || { git -C "$WORK" tag -f "$TAG" "$OTHER" > /dev/null && git -C "$WORK" push -q -f origin "refs/tags/$TAG"; }
case "$1" in
  login) cat > /dev/null ;;
  push) [ "$2" != "$FAIL_PUSH" ] || exit 1 ;;
  image) echo "${@: -1}" | sed -E 's/:[^:]*$//; s/$/@sha256:'"$(printf 'f%.0s' $(seq 64))"'/' ;;
esac
'''

# The stand in of gh keeps the release of this run in $STATE and answers the lists of releases and of package versions
# as GitHub does: pages of 100 JSON objects, only the first without --paginate, with --jq applied to each page. 100 older
# releases come first, so the release of this run is on the second page. $FAIL_DELETE makes the deletion of a draft fail.
RELEASE_GH = r'''#!/usr/bin/env bash
echo "gh $*" >> "$LOG"
[ "gh $*" != "$MOVE_AT" ] || { git -C "$WORK" tag -f "$TAG" "$OTHER" > /dev/null && git -C "$WORK" push -q -f origin "refs/tags/$TAG"; }
paginate=; filter=.; path=
for argument in "$@"; do
  case "$previous" in --jq) filter=$argument ;; esac
  case "$argument" in --paginate) paginate=1 ;; repos/*|orgs/*|users/*) path=$argument ;; esac
  previous=$argument
done
pages() {
  local page
  for page in "$@"; do
    jq -r "$filter" <<< "$page" || exit 1
    [ -n "$paginate" ] || break
  done
}
case "$1 $2" in
  "release create") echo draft > "$STATE" ;;
  "release delete") [ -z "${FAIL_DELETE:-}" ] || exit 1; rm -f "$STATE" ;;
  "release edit") echo published > "$STATE" ;;
  "api "*)
    case "$path" in
      repos/1uedev/task-manager/releases/tags/*) echo "$IMMUTABLE" ;;
      "repos/1uedev/task-manager/releases?per_page=100")
        older=$(jq -nc '[range(100) | {id: (1000 + .), tag_name: "v0.0.\(.)", draft: false, immutable: true}]')
        mine='[]'
        [ ! -e "$STATE" ] || mine=$(jq -nc --arg draft "$(cat "$STATE")" --arg immutable "$IMMUTABLE" \
          '[{id: 4242, tag_name: "v1.0.0", draft: ($draft == "draft"), immutable: ($immutable == "true")}]')
        pages "$older" "$mine" ;;
      users/1uedev/packages/container/*/versions*)
        older=$(jq -nc '[range(100) | {id: (2000 + .), name: ("sha256:" + ("0" * 63) + "\(. % 10)"), metadata: {container: {tags: ["0.0.\(.)"]}}}]')
        pages "$older" "$(cat "$VERSIONS" 2> /dev/null || echo '[]')" ;;
      *) echo "unexpected gh $*" >&2; exit 9 ;;
    esac ;;
esac
'''


class PrePushBlockTest(unittest.TestCase):
    """The block of docs/INSTALL.md that checks a tag before it is pushed (TASK-146, finding F3 of the review of TASK-140):
    run as written against a remote whose main carries this check, with the version and the commit filled in."""

    def setUp(self):
        sys.path.insert(0, str(ROOT / "tools" / "update"))
        import guide_blocks
        found = dict(guide_blocks.blocks((ROOT / "docs" / "INSTALL.md").read_text(encoding="utf-8"),
                                         "Veröffentlichen einer Version"))
        self.block = found["Tag prüfen, setzen und Lauf starten:"]
        self.directory = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.directory)
        self.origin = self.directory / "origin.git"
        git(self.directory, "init", "-q", "--bare", "-b", "main", str(self.origin))
        self.clone = self.directory / "clone"
        git(self.directory, "clone", "-q", str(self.origin), str(self.clone))
        workflows = self.clone / ".github" / "workflows"
        workflows.mkdir(parents=True)
        (workflows / "release.yml").write_text("on:\n  workflow_dispatch:\n", encoding="utf-8")
        (self.clone / "tools" / "release").mkdir(parents=True)
        shutil.copy(CHECK_TAG, self.clone / "tools" / "release" / "check-tag.sh")
        git(self.clone, "checkout", "-q", "-b", "main")
        git(self.clone, "add", "-A")
        git(self.clone, "commit", "-q", "-m", "first releasable state")
        self.first = git(self.clone, "rev-parse", "HEAD")
        (self.clone / "tools" / "release" / "first-releasable").write_text(self.first + "\n", encoding="utf-8")
        git(self.clone, "add", "-A")
        git(self.clone, "commit", "-q", "-m", "name it")
        self.on_main = git(self.clone, "rev-parse", "HEAD")
        git(self.clone, "push", "-q", "origin", "main")
        # A commit only on a side branch and one of main whose release workflow reacts to pushed tags.
        git(self.clone, "checkout", "-q", "-b", "side")
        git(self.clone, "commit", "-q", "--allow-empty", "-m", "side")
        self.off_main = git(self.clone, "rev-parse", "HEAD")
        git(self.clone, "checkout", "-q", "main")
        (workflows / "release.yml").write_text("on: [workflow_dispatch, push]\n", encoding="utf-8")
        git(self.clone, "commit", "-q", "-am", "push trigger")
        self.push_trigger = git(self.clone, "rev-parse", "HEAD")
        git(self.clone, "push", "-q", "origin", "main")

    def run_block(self, tag, commit):
        code = self.block.replace("tag=vX.Y.Z\n", f"tag={tag}\n").replace("commit=COMMIT\n", f"commit={commit}\n")
        self.assertNotEqual(code, self.block)
        environment = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@example.org", GIT_COMMITTER_NAME="t",
                           GIT_COMMITTER_EMAIL="t@example.org", GIT_CONFIG_GLOBAL=os.devnull)
        return subprocess.run(["sh", "-c", code], cwd=self.clone, env=environment, capture_output=True, text=True)

    def remote_tags(self):
        return git(self.clone, "ls-remote", "--tags", "origin")

    def test_a_tag_that_passes_is_pushed(self):
        result = self.run_block("v1.2.3", self.on_main)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(f"1.2.3 {self.on_main}", result.stdout)
        self.assertIn(f"{self.on_main}\trefs/tags/v1.2.3", self.remote_tags())

    def test_a_refused_tag_is_deleted_and_never_pushed(self):
        for tag, commit, reason in (("v1.2.4", self.off_main, "not on main"),
                                    ("v1.2.5", self.push_trigger, "not a block of events"),
                                    ("v1.2", self.on_main, "not a version")):
            with self.subTest(reason=reason):
                result = self.run_block(tag, commit)
                self.assertNotEqual(0, result.returncode)
                self.assertIn(reason, result.stderr)
                self.assertIn(f"abgebrochen: {tag} wird nicht gepusht", result.stderr)
                self.assertEqual("", self.remote_tags())
                self.assertEqual("", git(self.clone, "tag", "--list", tag))


    def test_a_checker_that_cannot_be_read_or_did_not_check_never_pushes(self):
        # TASK-156, F3 of the follow up review of TASK-146: the push follows only a checker read successfully from main
        # that confirmed exactly this version and commit; a read error, an empty or a silent checker refuses the tag.
        checker = self.clone / "tools" / "release" / "check-tag.sh"
        for case, change in (("missing on main", lambda: checker.unlink()),
                             ("empty on main", lambda: checker.write_text("", encoding="utf-8")),
                             ("silent on main", lambda: checker.write_text("exit 0\n", encoding="utf-8")),
                             ("another answer", lambda: checker.write_text("echo 9.9.9 x\n", encoding="utf-8"))):
            with self.subTest(case=case):
                git(self.clone, "checkout", "-q", "-f", "main")
                git(self.clone, "reset", "-q", "--hard", self.push_trigger)
                change()
                git(self.clone, "add", "-A")
                git(self.clone, "commit", "-q", "-m", case)
                git(self.clone, "push", "-q", "-f", "origin", "main")
                result = self.run_block("v1.3.0", self.on_main)
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertEqual("", self.remote_tags())
                self.assertEqual("", git(self.clone, "tag", "--list", "v1.3.0"))


class ReleaseFlowTest(unittest.TestCase):
    """The steps of the job "release" from the push of the images on, run as GitHub runs them with stand ins for docker
    and gh and a real remote repository (TASK-146, finding F4 of the review of TASK-140)."""

    WORKFLOW = (ROOT / ".github" / "workflows" / "release.yml").read_text(encoding="utf-8")
    STEPS = ("Functions of the tag comparison and the record of pushed images", "Publish both images", "Create the release")

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.directory)
        self.work = self.directory / "work"
        self.work.mkdir()
        git(self.work, "init", "-q", "-b", "main")
        git(self.work, "commit", "-q", "--allow-empty", "-m", "built")
        self.built = git(self.work, "rev-parse", "HEAD")
        git(self.work, "commit", "-q", "--allow-empty", "-m", "other")
        self.other = git(self.work, "rev-parse", "HEAD")
        git(self.work, "tag", "v1.0.0", self.built)
        git(self.directory, "clone", "-q", "--bare", str(self.work), "remote.git")
        git(self.work, "remote", "add", "origin", str(self.directory / "remote.git"))
        (self.work / "release").mkdir()
        self.bin = self.directory / "bin"
        self.bin.mkdir()
        for name, text in (("docker", RELEASE_DOCKER), ("gh", RELEASE_GH), ("sleep", "#!/bin/sh\nexit 0\n")):
            (self.bin / name).write_text(text)
            (self.bin / name).chmod(0o755)
        self.temp = self.directory / "runner"
        self.temp.mkdir()

    def release(self, move_at="", fail_push="", immutable="true", fail_delete="", versions=None):
        if versions is not None:
            (self.directory / "versions.json").write_text(json.dumps(versions))
        environment = dict(
            os.environ, PATH=f"{self.bin}:{os.environ['PATH']}", LOG=str(self.directory / "log"),
            STATE=str(self.directory / "release-state"), WORK=str(self.work), OTHER=self.other, MOVE_AT=move_at,
            FAIL_PUSH=fail_push, IMMUTABLE=immutable, FAIL_DELETE=fail_delete, VERSIONS=str(self.directory / "versions.json"), RUNNER_TEMP=str(self.temp), GITHUB_REPOSITORY="1uedev/task-manager",
            GITHUB_ACTOR="holger", GITHUB_OUTPUT=str(self.directory / "output"), APP_IMAGE="ghcr.io/1uedev/task-manager",
            BACKUP_IMAGE="ghcr.io/1uedev/task-manager-backup", VERSION="1.0.0", TAG="v1.0.0", CHECKED=self.built,
            REGISTRY_TOKEN="synthetic", GH_TOKEN="synthetic", GIT_CONFIG_GLOBAL=os.devnull)
        failed = None
        output = ""
        for name in self.STEPS:
            result = subprocess.run(["bash", "-e", "-c", workflow_step(self.WORKFLOW, name)], cwd=self.work,
                                    env=environment, capture_output=True, text=True)
            output += result.stdout + result.stderr
            if result.returncode != 0:
                failed = name
                break
        if failed:
            way_back = subprocess.run(["bash", "-e", "-c", workflow_step(self.WORKFLOW, "Way back after a failure")],
                                      cwd=self.work, env=environment, capture_output=True, text=True)
            output += way_back.stdout + way_back.stderr
        log = (self.directory / "log").read_text().splitlines() if (self.directory / "log").exists() else []
        return failed, output, log

    def test_a_run_with_a_steady_tag_publishes_an_immutable_release(self):
        failed, output, log = self.release()
        self.assertIsNone(failed, output)
        self.assertIn("release v1.0.0 is published and immutable", output)
        calls = [line.split(" --")[0] for line in log if line.startswith(("docker push", "gh release", "gh api"))]
        self.assertEqual(["docker push ghcr.io/1uedev/task-manager:1.0.0", "docker push ghcr.io/1uedev/task-manager-backup:1.0.0",
                          "gh release create v1.0.0", "gh release edit v1.0.0",
                          "gh api repos/1uedev/task-manager/releases/tags/v1.0.0"], calls)

    def test_a_tag_moved_before_the_push_pushes_nothing(self):
        git(self.work, "tag", "-f", "v1.0.0", self.other)
        git(self.work, "push", "-q", "-f", "origin", "refs/tags/v1.0.0")
        failed, output, log = self.release()
        self.assertEqual("Publish both images", failed)
        self.assertIn("nothing is pushed or published", output)
        self.assertFalse([line for line in log if line.startswith(("docker push", "docker login", "gh release"))], log)
        self.assertNotIn("were pushed to ghcr.io", output)
        self.assertNotIn("release v1.0.0 exists", output)

    def test_a_tag_moved_at_the_login_or_between_the_pushes_pushes_nothing_more(self):
        # TASK-156, F4 of the follow up review of TASK-146: the tag is compared after the login right before each push.
        failed, output, log = self.release(move_at="docker login ghcr.io --username holger --password-stdin")
        self.assertEqual("Publish both images", failed, output)
        self.assertFalse([line for line in log if line.startswith(("docker push", "gh release"))], log)
        self.assertNotIn("were pushed to ghcr.io", output)
        for leftover in (self.directory / "log", self.temp / "pushed"):
            leftover.unlink()
        git(self.work, "tag", "-f", "v1.0.0", self.built)
        git(self.work, "push", "-q", "-f", "origin", "refs/tags/v1.0.0")
        failed, output, log = self.release(move_at="docker push ghcr.io/1uedev/task-manager:1.0.0",
                                           versions=[self.version(7001, "f" * 64, "1.0.0")])
        self.assertEqual("Publish both images", failed, output)
        self.assertEqual(["docker push ghcr.io/1uedev/task-manager:1.0.0"],
                         [line for line in log if line.startswith("docker push")])
        self.assertIn("ghcr.io/1uedev/task-manager@sha256:" + "f" * 64, output)
        self.assertNotIn("task-manager-backup:1.0.0", output)

    @staticmethod
    def version(identifier, digest, *tags):
        return {"id": identifier, "name": "sha256:" + digest, "metadata": {"container": {"tags": list(tags)}}}

    def test_the_way_back_names_a_left_draft_and_a_version_pushed_without_digest_by_their_ids(self):
        # A draft the run could not delete stands on the second page of the releases; GitHub finds drafts only in the
        # list. A push that broke off left no digest on the runner; the registry version is found by its tag.
        failed, output, log = self.release(move_at="gh release create v1.0.0 --repo 1uedev/task-manager --verify-tag "
                                           "--draft --title Task Manager 1.0.0 --notes-file " + str(self.temp / "notes.md")
                                           + " release/digests-1.0.0.env", fail_delete="1")
        self.assertEqual("Create the release", failed, output)
        self.assertIn("release v1.0.0 exists (id=4242 draft=true", output)
        for leftover in (self.directory / "log", self.temp / "pushed", self.directory / "release-state"):
            if leftover.exists():
                leftover.unlink()
        git(self.work, "tag", "-f", "v1.0.0", self.built)
        git(self.work, "push", "-q", "-f", "origin", "refs/tags/v1.0.0")
        failed, output, log = self.release(fail_push="ghcr.io/1uedev/task-manager:1.0.0",
                                           versions=[self.version(7002, "a" * 64, "1.0.0")])
        self.assertEqual("Publish both images", failed, output)
        self.assertIn("ghcr.io/1uedev/task-manager:1.0.0 is package version 7002 (sha256:" + "a" * 64 + ")", output)
        # Not in the registry: said so, never silently left out.
        for leftover in (self.directory / "log", self.temp / "pushed"):
            leftover.unlink()
        failed, output, log = self.release(fail_push="ghcr.io/1uedev/task-manager:1.0.0", versions=[])
        self.assertIn("ghcr.io/1uedev/task-manager:1.0.0 has no package version in the registry", output)

    def test_every_failure_after_a_push_names_the_pushed_images_and_the_release(self):
        app = "ghcr.io/1uedev/task-manager@sha256:" + "f" * 64
        backup = "ghcr.io/1uedev/task-manager-backup@sha256:" + "f" * 64
        for case, arguments, step, names, release in (
                ("tag moved after the pushes", {"move_at": "docker logout ghcr.io"}, "Create the release",
                 (app, backup), None),
                ("tag moved while the draft was made", {"move_at": "gh release create v1.0.0 --repo 1uedev/task-manager "
                 "--verify-tag --draft --title Task Manager 1.0.0 --notes-file " + str(self.temp / "notes.md") + " release/"
                 "digests-1.0.0.env"}, "Create the release", (app, backup), None),
                ("tag moved during the publication", {"move_at": "gh release edit v1.0.0 --repo 1uedev/task-manager "
                 "--draft=false"}, "Create the release", (app, backup), "id=4242 draft=false immutable=true"),
                ("published without immutability", {"immutable": "false"}, "Create the release", (app, backup),
                 "id=4242 draft=false immutable=false"),
                ("second push failed", {"fail_push": "ghcr.io/1uedev/task-manager-backup:1.0.0"}, "Publish both images",
                 (app, "ghcr.io/1uedev/task-manager-backup:1.0.0"), None)):
            with self.subTest(case=case):
                git(self.work, "tag", "-f", "v1.0.0", self.built)
                git(self.work, "push", "-q", "-f", "origin", "refs/tags/v1.0.0")
                for leftover in (self.directory / "log", self.directory / "release-state", self.temp / "pushed"):
                    if leftover.exists():
                        leftover.unlink()
                failed, output, log = self.release(**arguments)
                self.assertEqual(step, failed, output)
                self.assertIn("were pushed to ghcr.io", output)
                for name in names:
                    self.assertIn(name, output)
                if release:
                    self.assertIn(f"release v1.0.0 exists ({release})", output)
                else:
                    self.assertNotIn("release v1.0.0 exists", output)
                if case == "tag moved while the draft was made":
                    self.assertIn("gh release delete v1.0.0 --repo 1uedev/task-manager --yes", log)


class BundleTest(unittest.TestCase):
    def setUp(self):
        self.target = Path(tempfile.mkdtemp())

    def tearDown(self):
        shutil.rmtree(self.target)

    def test_the_bundle_holds_every_mounted_file_and_every_link_works(self):
        result = bundle.build("1.2.3", DIGESTS, self.target)
        for name in bundle.DEPLOY:
            self.assertTrue((result / "deploy" / name).is_file(), name)
        example = (result / "deploy" / ".env.example").read_text(encoding="utf-8")
        self.assertIn("TASK_MANAGER_IMAGE_DIGEST=" + DIGESTS["TASK_MANAGER_IMAGE_DIGEST"] + "\n", example)
        self.assertIn("TASK_MANAGER_BACKUP_IMAGE_DIGEST=" + DIGESTS["TASK_MANAGER_BACKUP_IMAGE_DIGEST"] + "\n", example)
        for guide in ("INSTALL.md", "BACKUP_RESTORE.md", "OPERATIONS.md"):
            self.assertTrue((result / "docs" / guide).is_file(), guide)
        # The checks of the repository stay in the repository; the guide links the restore check at the tag (N11).
        self.assertFalse((result / "tools").exists())
        self.assertIn("/blob/v1.2.3/tools/restore/restore-check.sh", (result / "docs" / "BACKUP_RESTORE.md").read_text(encoding="utf-8"))
        checked, rewritten = 0, 0
        for guide in (result / "docs").glob("*.md"):
            for target in re.findall(r"\]\(([^)\s]+)\)", guide.read_text(encoding="utf-8")):
                path = target.split("#", 1)[0]
                if not path or "://" in path or path.startswith("mailto:"):
                    rewritten += bool(re.match(r"https://github\.com/1uedev/task-manager/(blob|tree)/v1\.2\.3/", path))
                    continue
                self.assertTrue((guide.parent / path).exists(), f"{guide.name}: {target}")
                checked += 1
        self.assertGreater(checked, 10)
        # Links to the source of the demonstration lead to the repository at the tag.
        self.assertGreater(rewritten, 0)
        self.assertIn("/blob/v1.2.3/tools/demo/demo.py", (result / "docs" / "DEMO.md").read_text(encoding="utf-8"))

    def test_a_tag_or_a_whole_reference_is_refused(self):
        for value in ("1.2.3", "ghcr.io/1uedev/task-manager@sha256:" + "a" * 64, "sha256:" + "a" * 63, "sha512:" + "a" * 64):
            with self.assertRaises(bundle.BundleError):
                bundle.build("1.2.3", dict(DIGESTS, TASK_MANAGER_IMAGE_DIGEST=value),
                             self.target / value.replace("/", "_").replace(":", "_"))

    def test_a_dead_link_refuses_the_bundle(self):
        root = self.target / "repository"
        shutil.copytree(ROOT / "deploy", root / "deploy")
        shutil.copytree(ROOT / "tools" / "restore", root / "tools" / "restore")
        (root / "docs").mkdir()
        for guide in bundle.GUIDES:
            (root / "docs" / guide).write_text("# " + guide + "\n", encoding="utf-8")
        (root / "docs" / "OPERATIONS.md").write_text("See [the plan](../PLAN.md).\n", encoding="utf-8")
        with self.assertRaisesRegex(bundle.BundleError, "does not exist"):
            bundle.build("1.2.3", DIGESTS, self.target / "out", root)


class PackageCheckTest(unittest.TestCase):
    """tools/release/check-package.sh against a bundle in a fresh directory (TASK-137, N11)."""

    def setUp(self):
        if shutil.which("docker") is None or subprocess.run(["docker", "compose", "version"], capture_output=True).returncode:
            self.skipTest("needs Docker Compose")
        self.target = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.target)
        self.built = bundle.build("1.2.3", DIGESTS, self.target)

    def check(self):
        archive = self.target / "package.tar.gz"
        subprocess.run(["tar", "-C", str(self.target), "-czf", str(archive), self.built.name], check=True)
        return subprocess.run(["sh", str(ROOT / "tools" / "release" / "check-package.sh"), str(archive), "1.2.3"],
                              capture_output=True, text=True)

    def test_the_unpacked_package_resolves_with_and_without_the_proxy_file(self):
        result = self.check()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("template resolved with and without the proxy file", result.stdout)

    def test_a_missing_mounted_file_refuses_the_package(self):
        (self.built / "deploy" / "db-roles.sql").unlink()
        result = self.check()
        self.assertEqual(1, result.returncode)
        self.assertIn("db mounts db-roles.sql, which the package lacks", result.stderr)


if __name__ == "__main__":
    unittest.main()
