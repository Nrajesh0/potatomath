import unittest
from unittest.mock import patch
import publish


class PublishTest(unittest.TestCase):
    def setUp(self):
        self.live = dict.fromkeys(
            publish.tomllib.loads(publish.Path("worker/wrangler.toml").read_text())["vars"], "live")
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
            publish.publish(b"module")
        metadata = self.upload.call_args.args[1]
        self.assertFalse(metadata["bindings"])
        self.assertIn("plain_text", metadata["keep_bindings"])
        self.assertIn("secret_text", metadata["keep_bindings"])
        self.assertEqual(self.api.call_args.args[0], "deployments")

    def test_changed_setting(self):
        self.bindings.side_effect = [self.live, dict(self.live, RIVALS_REWARDS="changed")]
        with self.assertRaises(RuntimeError):
            publish.publish(b"module")
        self.api.assert_not_called()

    def test_concurrent_deploy(self):
        self.active.side_effect = ["old", "other"]
        with self.assertRaises(RuntimeError):
            publish.publish(b"module")
        self.api.assert_not_called()


if __name__ == "__main__":
    unittest.main()
