import unittest
from unittest.mock import Mock
from publish import ATTACHMENT, ROOT, RELEASE, deploy


class DeploymentTest(unittest.TestCase):
    old = {"name": RELEASE, "rulesetName": ROOT + "/rulesets/old"}
    new = {"name": RELEASE, "rulesetName": ROOT + "/rulesets/new"}
    source = {"source": {"files": [{"content": "previous"}]}}

    def test_unchanged_and_verification_are_read_only(self):
        for content, verify in [("previous", False), ("changed", True)]:
            api = Mock(side_effect=[self.old, self.source])
            deploy(api, content, verify)
            self.assertEqual([call.args[0] for call in api.call_args_list], ["GET", "GET"])

    def test_reused_checks_block_drift_without_writing(self):
        api = Mock(side_effect=[self.old, self.source])
        with self.assertRaisesRegex(RuntimeError, "Live rules differ"):
            deploy(api, "changed", require_match=True)
        self.assertEqual([call.args[0] for call in api.call_args_list], ["GET", "GET"])
        api = Mock(side_effect=[self.old, self.source])
        deploy(api, "previous", require_match=True)
        self.assertEqual(api.call_count, 2)

    def test_publication_and_verification(self):
        for final in [self.new, self.old]:
            api = Mock(side_effect=[self.old, self.source, {"name": self.new["rulesetName"]},
                                    self.old, self.new, final])
            if final == self.new:
                deploy(api, "changed")
            else:
                with self.assertRaises(RuntimeError):
                    deploy(api, "changed")
            self.assertEqual(api.call_args_list[2].args[2]["attachmentPoint"], ATTACHMENT)
            self.assertEqual(api.call_args_list[4].args, ("PATCH", RELEASE, {"release": self.new}))

    def test_concurrent_update_stops_publication(self):
        api = Mock(side_effect=[self.old, self.source, {"name": self.new["rulesetName"]}, self.new])
        with self.assertRaises(RuntimeError):
            deploy(api, "changed")
        self.assertNotIn("PATCH", [call.args[0] for call in api.call_args_list])


if __name__ == "__main__":
    unittest.main()
