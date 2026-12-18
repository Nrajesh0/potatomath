"""Simulate the GitHub CLI offline. No release credentials or network."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().with_name("publish.sh")


class Publication(unittest.TestCase):
    def simulate(self, *, head="current", tag="", ref="refs/heads/main", bundle=True, fail=False):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            gh = folder / "gh"
            gh.write_text("""#!/bin/bash
case "$1 $2" in
  "api "*/matching-refs/*) [[ "$FAIL" == True ]] && exit 1; echo "$TAG" ;;
  "api "*/ref/heads/main) echo "$HEAD" ;;
  "release create") echo "$@" >> calls ;;
  *) exit 1 ;;
esac
""")
            gh.chmod(0o700)
            (folder / "staged").mkdir()
            (folder / "staged/app-developer.apk").write_text("apk")
            if bundle:
                (folder / "staged/app-release.aab").write_text("bundle")
            env = dict(PATH=tmp + ":" + os.defpath, GITHUB_REF=ref, GITHUB_SHA="current",
                       VERSION="1.1.27", GITHUB_REPOSITORY="example/demo",
                       TAG=tag, HEAD=head, FAIL=str(fail))
            result = subprocess.run(["bash", str(SCRIPT)], cwd=tmp, env=env, capture_output=True)
            calls = folder / "calls"
            return result.returncode, calls.read_text().splitlines() if calls.exists() else []

    def test_one_publication_with_both_assets(self):
        result, calls = self.simulate(tag="refs/tags/v1.1.270")
        self.assertEqual(result, 0)
        self.assertEqual(len(calls), 1)
        self.assertIn("release create v1.1.27 Potato-Math-1.1.27-developer.apk Potato-Math-1.1.27-play.aab", calls[0])
        self.assertIn("--target current", calls[0])

    def test_refuse_unsafe_publication(self):
        for case in [dict(head="later"), dict(tag="refs/tags/v1.1.27"), dict(bundle=False),
                     dict(ref="refs/heads/another"), dict(fail=True)]:
            with self.subTest(case=case):
                result, calls = self.simulate(**case)
                self.assertNotEqual(result, 0)
                self.assertEqual(calls, [])


if __name__ == "__main__":
    unittest.main()
