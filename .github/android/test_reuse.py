"""Exercise the main-only fast path with synthetic GitHub responses."""
from datetime import datetime, timezone
import subprocess
import unittest
from unittest.mock import patch
import reuse

BASE = "a" * 40
OLDER = "b" * 40
NOW = datetime(2026, 1, 11, tzinfo=timezone.utc)
RUN = dict(id=101, head_sha=OLDER, head_branch="main", path=reuse.WORKFLOW,
           event="push", conclusion="success", created_at="2026-01-10T00:00:00Z")


def jobs(worker="success", rules="success"):
    return {"jobs": [dict(name="worker", conclusion=worker),
                     dict(name="rules-tests / rules", conclusion=rules)]}


class Inputs(unittest.TestCase):
    def matches(self, paths, before=b"", after=b""):
        with patch("reuse.git", side_effect=[b"", paths, before, after]):
            return reuse.inputs_match(BASE)

    def test_visual_only(self):
        self.assertTrue(self.matches(b"app/src/main/java/com/example/ui/Home.kt\0"
                                     b"app/src/main/res/drawable/hat.xml\0docs/index.html\0"))
        self.assertTrue(self.matches(b"app/build.gradle.kts\0",
                                     b' versionCode = 43\n versionName = "1.1.32"\n',
                                     b' versionCode = 44\n versionName = "1.1.33"\n'))
        self.assertFalse(self.matches(b"app/build.gradle.kts\0", b"depA", b"depB"))

    def test_sensitive_and_unknown_paths(self):
        for path in ("worker/src/index.ts", "worker/tests/emulator.mjs", "firebase.json",
                     "firestore.rules", "firestore.test.js", "worker/package-lock.json",
                     "app/src/main/res/values/firebase_applet_config.xml",
                     "app/src/main/java/com/example/billing/PlayBillingManager.kt",
                     reuse.WORKFLOW, ".github/android/reuse.py", "new-input"):
            with self.subTest(path=path):
                self.assertFalse(self.matches(b"docs/a\0" + path.encode() + b"\0"))


class History(unittest.TestCase):
    def test_manual_deploy_and_unknown_inputs_never_skip(self):
        for event, changed in (("workflow_dispatch", "false"), ("push", "true"), ("push", "")):
            self.assertIsNone(reuse.plan(event, BASE, changed))
        for bad in ("", "0" * 40, "not-a-commit"):
            self.assertIsNone(reuse.plan("push", bad, "false"))
        with patch("reuse.inputs_match", side_effect=subprocess.CalledProcessError(1, "git")):
            self.assertIsNone(reuse.plan("push", BASE, "false"))

    @patch("reuse.inputs_match", return_value=True)
    def test_needs_two_actual_passes(self, match):
        for checks, result in [(jobs(), 101), (jobs("skipped"), None), (jobs(rules="failure"), None),
                               (jobs("cancelled"), None), ({"jobs": []}, None)]:
            with patch("reuse.api", side_effect=[{"workflow_runs": [RUN]}, checks]):
                self.assertEqual(reuse.evidence(BASE, NOW), result)

    @patch("reuse.inputs_match", return_value=True)
    def test_reject_untrusted_or_stale_run(self, match):
        for change in [dict(head_branch="test"), dict(event="pull_request"), dict(path="other"),
                       dict(conclusion="failure"), dict(created_at="2026-01-01T00:00:00Z")]:
            with patch("reuse.api", side_effect=[{"workflow_runs": [RUN | change]}]):
                self.assertIsNone(reuse.evidence(BASE, NOW))
        with patch("reuse.api", side_effect=TimeoutError):
            self.assertIsNone(reuse.plan("push", BASE, "false"))

    def test_both_push_and_historical_inputs_must_match(self):
        for match in ([False], [True, False]):
            with patch("reuse.inputs_match", side_effect=match), patch(
                    "reuse.api", side_effect=[{"workflow_runs": [RUN]}]):
                self.assertIsNone(reuse.evidence(BASE, NOW))

    @patch("reuse.inputs_match", return_value=True)
    def test_look_past_skipped_run(self, match):
        history = {"workflow_runs": [RUN | dict(id=102), RUN]}
        with patch("reuse.api", side_effect=[history, jobs("skipped", "skipped"), jobs()]):
            self.assertEqual(reuse.evidence(BASE, NOW), 101)


if __name__ == "__main__":
    unittest.main()
