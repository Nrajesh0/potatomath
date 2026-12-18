import unittest
from version import plan, version


class ReleaseChecks(unittest.TestCase):
    def check(self, current, previous=(37, "1.1.26"), mode=""):
        return plan(current, previous, mode, ["v1.1.9", "v1.1.26", "unrelated"],
                    lambda tag: (37, "1.1.26"))

    def test_normal_push_and_manual_recovery(self):
        self.assertFalse(self.check((37, "1.1.26")))
        self.assertTrue(self.check((38, "1.1.27")))
        self.assertTrue(self.check((38, "1.1.27"), None, "android"))

    def test_no_replacement_even_from_manual_or_rolled_back_main(self):
        for pair in [(37, "1.1.26"), (38, "1.1.26"), (37, "1.2.0"), (38, "1.1.9")]:
            with self.subTest(pair=pair), self.assertRaises(ValueError):
                self.check(pair, None, "android")
        with self.assertRaises(ValueError):
            self.check((37, "1.1.26"), (36, "1.1.25"))

    def test_push_rejects_partial_bumps_and_downgrades(self):
        for pair in [(37, "1.1.27"), (38, "1.1.26"), (36, "1.1.25")]:
            with self.subTest(pair=pair), self.assertRaises(ValueError):
                self.check(pair)

    def test_non_publishing_modes(self):
        for mode in ["verify", "rules"]:
            self.assertFalse(self.check((37, "1.1.26"), None, mode))

    def test_gradle_and_play_limits(self):
        text = 'versionCode = 2100000000\n versionName = "1.10.0"'
        self.assertEqual(version(text), (2100000000, "1.10.0"))
        for invalid in [text.replace("2100000000", "2100000001"), text + "\n" + text,
                        text.replace("1.10.0", "beta"), text.replace("2100000000", "0")]:
            with self.assertRaises(ValueError):
                version(invalid)


if __name__ == "__main__":
    unittest.main()
