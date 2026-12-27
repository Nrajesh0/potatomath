import io
import json
from pathlib import Path
from xml.etree import ElementTree
import unittest
from unittest.mock import patch
import publish
import revision


class DeploymentGateTest(unittest.TestCase):
    def test_release_and_manual_jobs_share_the_same_protected_steps(self):
        release = Path(".github/workflows/release.yml").read_text()
        manual = Path(".github/workflows/worker.yml").read_text()
        job = release.split("\n  deploy-worker:\n", 1)[1].split("\n  publish:\n", 1)[0]
        gate = "    environment: cloudflare-production\n"
        self.assertIn(gate, job)
        self.assertEqual(job.split(gate)[1].strip(), manual.split(gate)[1].strip())
        for requirement in ("github.event_name == 'push'", "github.ref == 'refs/heads/main'",
                            "needs.version.outputs.worker_changed == 'true'",
                            "needs.worker.result == 'success'", "needs.rules-tests.result == 'success'",
                            "needs.firebase.result == 'success'", "concurrency: production-potatomath-api",
                            "Check main before publishing"):
            self.assertIn(requirement, job)
        self.assertNotIn("secrets: inherit", release)
        self.assertEqual(release.count("name: worker-${{ github.sha }}"), 2)
        self.assertIn("python3 worker/revision.py verify", release)
        for key in ("CLOUDFLARE_ACCOUNT_ID", "CLOUDFLARE_API_TOKEN"):
            self.assertEqual(release.count("secrets." + key), 1)
            self.assertIn("secrets." + key, job.split("Publish and verify production Worker")[1])

    def test_missing_credentials_fail_before_network_without_values(self):
        for token, account, missing in [
            ("", "", ["CLOUDFLARE_API_TOKEN", "CLOUDFLARE_ACCOUNT_ID"]),
            (" ", "a"*32, ["CLOUDFLARE_API_TOKEN"]),
            ("private-token", "invalid-account", ["CLOUDFLARE_ACCOUNT_ID"]),
        ]:
            env = {"CLOUDFLARE_API_TOKEN": token, "CLOUDFLARE_ACCOUNT_ID": account}
            with patch.dict("os.environ", env, clear=True), patch.object(publish, "urlopen") as request:
                with self.assertRaises(RuntimeError) as error:
                    publish.api("deployments")
                request.assert_not_called()
                self.assertEqual(str(error.exception), "Missing or invalid cloudflare-production input(s): " + ", ".join(missing))


class PublishTest(unittest.TestCase):
    def setUp(self):
        config = publish.tomllib.loads(publish.Path("worker/wrangler.toml").read_text())
        self.live = {k: {"type": "plain_text", "text": v} for k, v in config["vars"].items()}
        self.live["RIVALS_REWARDS"]["text"] = "production override"
        self.module = publish.revision().encode()
        self.live.update(GOOGLE_SERVICE_ACCOUNT_JSON="secret", EXTRA_FLAG="preserve")
        for name in ("api", "active", "healthy", "upload", "bindings"):
            mock = patch.object(publish, name)
            setattr(self, name, mock.start())
            self.addCleanup(mock.stop)
        self.upload.return_value = "candidate"
        self.bindings.return_value = self.live
        self.active.side_effect = ["old", "old", "candidate"]

    def test_preserves_bindings(self):
        with patch("time.sleep"):
            publish.publish(self.module)
        metadata = self.upload.call_args.args[1]
        self.assertEqual(metadata["placement"], {"mode": "smart"})
        self.assertFalse(metadata["bindings"])
        self.assertIn("plain_text", metadata["keep_bindings"])
        self.assertIn("secret_text", metadata["keep_bindings"])
        self.assertEqual(self.api.call_args.args[0], "deployments")

    def test_publication_requires_exact_live_revision(self):
        expected = publish.revision()
        for value in (None, "older", expected):
            body = io.BytesIO(b'{"ok":true,"service":"potatomath-api"}')
            body.headers = {revision.HEADER: value}
            body.geturl = lambda: revision.HEALTH
            with patch.object(revision, "urlopen", return_value=body):
                self.assertEqual(revision.healthy(expected), value == expected)

    def test_android_and_firebase_match_worker_destination(self):
        xml = ElementTree.parse("app/src/main/res/values/firebase_applet_config.xml")
        base = xml.findtext("./string[@name='cloud_worker_base_url']")
        database = xml.findtext("./string[@name='firestore_database_id']")
        self.assertEqual(base + "/health", revision.HEALTH)
        self.assertEqual(database, self.live["FIRESTORE_DATABASE_ID"]["text"])
        self.assertEqual(database, json.loads(Path("firebase.json").read_text())["firestore"][0]["database"])

    def test_wrong_artifact(self):
        with self.assertRaisesRegex(RuntimeError, "artifact"):
            publish.publish(b"unrelated")
        self.upload.assert_not_called()

    def test_wrong_production_target(self):
        for key in ("FIREBASE_PROJECT_ID", "FIRESTORE_DATABASE_ID", "PLAY_PACKAGE_NAME"):
            self.active.side_effect = ["old"]
            self.bindings.return_value = dict(self.live, **{key: {"type": "plain_text", "text": "other"}})
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, key):
                publish.publish(self.module)
        self.upload.assert_not_called()

    def test_old_response_after_activation(self):
        self.active.side_effect = ["old", "old"] + ["candidate"] * 6
        self.healthy.side_effect = [True] + [False] * 6
        with patch("time.sleep"), self.assertRaisesRegex(RuntimeError, "deployment and health"):
            publish.publish(self.module)
        self.healthy.assert_called_with(publish.revision())

    def test_changed_setting(self):
        self.bindings.side_effect = [self.live, dict(self.live, RIVALS_REWARDS="changed")]
        with self.assertRaises(RuntimeError):
            publish.publish(self.module)
        self.api.assert_not_called()

    def test_concurrent_deploy(self):
        self.active.side_effect = ["old", "other"]
        with self.assertRaises(RuntimeError):
            publish.publish(self.module)
        self.api.assert_not_called()


if __name__ == "__main__":
    unittest.main()
