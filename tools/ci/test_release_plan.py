import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("resolve-release.sh").resolve()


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
        self.gh = self.root / "gh"
        self.gh.write_text("""#!/usr/bin/env bash
if [[ "$1 $2" == 'api repos/test/project/actions/workflows/release-tag.yml' ]]; then
  echo 10
elif [[ " $* " == *' branch=main '* && " $* " == *' event=push '* ]]; then
  printf '%s\n' "$MOCK_SUCCESS_SHA"
else
  exit 5
fi
""")
        self.gh.chmod(0o755)

    def run_git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.root, text=True)

    def plan(self, **overrides):
        outputs = self.root / "outputs"
        outputs.unlink(missing_ok=True)
        env = dict(os.environ, PATH=f"{self.root}:{os.environ['PATH']}", GITHUB_REPOSITORY="test/project",
                   GITHUB_EVENT_NAME="workflow_dispatch", REQUESTED_TAG="v0.6.1", MOCK_SUCCESS_SHA=self.commit,
                   GITHUB_OUTPUT=str(outputs), GITHUB_STEP_SUMMARY=str(self.root / "summary"))
        env.update(overrides)
        proc = subprocess.run(["bash", str(SCRIPT)], cwd=self.root, env=env, capture_output=True, text=True)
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

    def test_ambiguous_signal_fails_closed(self):
        self.run_git("tag", "v0.6.3", self.commit)
        proc, outputs = self.plan(GITHUB_EVENT_NAME="workflow_run", SIGNAL_SHA=self.commit,
                                  SIGNAL_WORKFLOW="10", SIGNAL_REF="")
        self.assertNotEqual(proc.returncode, 0)
        self.assertEqual(outputs, "")


if __name__ == "__main__":
    unittest.main()
