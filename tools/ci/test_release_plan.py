import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("resolve-release.sh").resolve()
TAG_SCRIPT = SCRIPT.with_name("ensure-release-tag.sh")


class ReleasePlanTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.run_git("init", "-q")
        self.run_git("config", "user.email", "test@example.com")
        self.run_git("config", "user.name", "CI test")
        self.run_git("commit", "--allow-empty", "-qm", "reviewed source")
        self.commit = self.run_git("rev-parse", "HEAD").strip()
        self.run_git("update-ref", "refs/remotes/origin/main", self.commit)
        self.run_git("tag", "-am", "candidate", "v0.6.1")
        self.run_git("commit", "--allow-empty", "-qm", "work only")
        self.work = self.run_git("rev-parse", "HEAD").strip()
        self.run_git("tag", "v0.6.2")
        self.remote = self.root / "remote"
        self.run_git("clone", "-q", "--bare", str(self.root), str(self.remote))
        self.run_git("remote", "add", "origin", str(self.remote))
        self.gh = self.root / "gh"
        self.gh.write_text("""#!/usr/bin/env bash
if [[ "$1 $2" == 'api repos/test/project/actions/workflows/release-tag.yml' ]]; then
  echo 10
elif [[ "$1 $2 $3 $4" == 'api --method GET repos/test/project/actions/workflows/ci.yml/runs' &&
        " $* " == *' branch=main '* && " $* " == *' event=push '* &&
        " $* " == *" head_sha=$GITHUB_SHA "* ]]; then
  # Simulate the false negative from the provider when the status filter is used.
  if [[ " $* " == *' status='* ]]; then
    echo '{"workflow_runs":[]}'
  else
    python3 - <<'JSON_FIXTURE'
import json
import os
print(json.dumps({"workflow_runs": [
    dict(head_sha=os.environ["GITHUB_SHA"], head_branch="main", event="push",
         status="completed", conclusion="failure"),
    dict(head_sha=os.environ["MOCK_SUCCESS_SHA"],
         head_branch=os.getenv("MOCK_BRANCH", "main"),
         event=os.getenv("MOCK_EVENT", "push"),
         status=os.getenv("MOCK_STATUS", "completed"),
         conclusion=os.getenv("MOCK_CONCLUSION", "success")),
]}))
JSON_FIXTURE
  fi
elif [[ "$1 $2 $3 $4" == 'api --method POST repos/test/project/git/refs' ]]; then
  [[ "$5" == "-f" && "$7" == "-f" && "$9" == "--silent" ]] || exit 6
  git --git-dir="$MOCK_REMOTE" update-ref "${6#ref=}" "${8#sha=}" ""
else
  exit 5
fi
""")
        self.gh.chmod(0o755)

    def run_git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.root, text=True)

    def plan(self, script=SCRIPT, **overrides):
        outputs = self.root / "outputs"
        outputs.unlink(missing_ok=True)
        env = dict(os.environ, PATH=f"{self.root}:{os.environ['PATH']}", GITHUB_REPOSITORY="test/project",
                   GITHUB_EVENT_NAME="workflow_dispatch", REQUESTED_TAG="v0.6.1", MOCK_SUCCESS_SHA=self.commit,
                   GITHUB_REF="refs/heads/main", GITHUB_SHA=self.commit, CREATE_TAG="false",
                   TAG="v0.6.1", SOURCE=self.commit, MOCK_REMOTE=str(self.remote),
                   GITHUB_OUTPUT=str(outputs), GITHUB_STEP_SUMMARY=str(self.root / "summary"))
        env.update(overrides)
        proc = subprocess.run(["bash", str(script)], cwd=self.root, env=env, capture_output=True, text=True)
        return proc, outputs.read_text() if outputs.is_file() else ""

    def test_exact_manual_tag(self):
        proc, outputs = self.plan()
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertEqual(outputs, f"tag=v0.6.1\nsha={self.commit}\n")

    def test_signal_recovers_unique_annotated_tag(self):
        proc, outputs = self.plan(GITHUB_EVENT_NAME="workflow_run", SIGNAL_SHA=self.commit,
                                  SIGNAL_WORKFLOW="10", SIGNAL_REF="")
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertIn("tag=v0.6.1\n", outputs)

    def test_rejects_unverified_and_work_only_commits(self):
        for given in (dict(MOCK_SUCCESS_SHA=""), dict(REQUESTED_TAG="v0.6.2", MOCK_SUCCESS_SHA=self.work),
                      dict(REQUESTED_TAG="main"), dict(REQUESTED_TAG="v0.6.1\nsha=bad"),
                      dict(GITHUB_EVENT_NAME="workflow_run", SIGNAL_SHA=self.commit,
                           SIGNAL_WORKFLOW="4", SIGNAL_REF="v0.6.1"),
                      dict(GITHUB_EVENT_NAME="workflow_run", SIGNAL_SHA=self.work,
                           SIGNAL_WORKFLOW="10", SIGNAL_REF="v0.6.1")):
            with self.subTest(given=given):
                proc, outputs = self.plan(**given)
                self.assertNotEqual(proc.returncode, 0)
                self.assertEqual(outputs, "")

    def test_web_creation_plans_only_the_verified_main_dispatch_commit(self):
        self.run_git("checkout", "-q", "--detach", self.commit)
        options = dict(CREATE_TAG="true", REQUESTED_TAG="v0.6.3")
        proc, outputs = self.plan(**options)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertEqual(outputs, f"tag=v0.6.3\nsha={self.commit}\n")
        for overrides in (
            dict(CREATE_TAG="false"),
            dict(MOCK_SUCCESS_SHA=""),
            dict(GITHUB_REF="refs/heads/work/other"),
            dict(GITHUB_SHA=self.work, MOCK_SUCCESS_SHA=self.work),
            dict(REQUESTED_TAG="v0.6.2"),
        ):
            with self.subTest(overrides=overrides):
                proc, outputs = self.plan(**(options | overrides))
                self.assertNotEqual(proc.returncode, 0)
                self.assertEqual(outputs, "")

    def test_requires_exact_success_when_provider_returns_unfiltered_runs(self):
        proc, outputs = self.plan()
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertIn(f"sha={self.commit}\n", outputs)
        for options in (
            dict(MOCK_CONCLUSION="failure"),
            dict(MOCK_STATUS="in_progress"),
            dict(MOCK_BRANCH="work/other"),
            dict(MOCK_EVENT="pull_request"),
            dict(MOCK_SUCCESS_SHA=self.work),
        ):
            with self.subTest(options=options):
                proc, outputs = self.plan(**options)
                self.assertNotEqual(proc.returncode, 0)
                self.assertEqual(outputs, "")

    def test_protected_writer_only_creates_when_explicitly_requested(self):
        for options in (
            dict(CREATE_TAG="false"),
            dict(CREATE_TAG="true", GITHUB_EVENT_NAME="workflow_run"),
            dict(CREATE_TAG="true", GITHUB_REF="refs/heads/work/other"),
            dict(CREATE_TAG="true", GITHUB_SHA=self.work),
            dict(CREATE_TAG="true", SOURCE=self.work, GITHUB_SHA=self.work),
        ):
            with self.subTest(options=options):
                proc, _ = self.plan(TAG_SCRIPT, TAG="v0.6.3", **options)
                self.assertNotEqual(proc.returncode, 0)
                self.assertEqual(self.run_git("ls-remote", "origin", "refs/tags/v0.6.3"), "")
        proc, _ = self.plan(TAG_SCRIPT, TAG="v0.6.3", CREATE_TAG="true")
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertEqual(self.run_git("ls-remote", "origin", "refs/tags/v0.6.3"),
                         f"{self.commit}\trefs/tags/v0.6.3\n")

    def test_writer_accepts_annotated_tag_but_never_moves_a_tag(self):
        proc, _ = self.plan(TAG_SCRIPT)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        proc, _ = self.plan(TAG_SCRIPT, TAG="v0.6.2", CREATE_TAG="true")
        self.assertNotEqual(proc.returncode, 0)
        self.assertEqual(self.run_git("ls-remote", "origin", "refs/tags/v0.6.2"),
                         f"{self.work}\trefs/tags/v0.6.2\n")

    def test_ambiguous_signal_fails_closed(self):
        self.run_git("tag", "v0.6.3", self.commit)
        proc, outputs = self.plan(GITHUB_EVENT_NAME="workflow_run", SIGNAL_SHA=self.commit,
                                  SIGNAL_WORKFLOW="10", SIGNAL_REF="")
        self.assertNotEqual(proc.returncode, 0)
        self.assertEqual(outputs, "")


if __name__ == "__main__":
    unittest.main()
