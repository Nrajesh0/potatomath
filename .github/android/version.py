"""Check the Android upgrade path before any release side effects."""
import os
from pathlib import Path
import re
import subprocess

GRADLE = "app/build.gradle.kts"
NAME = r"(?:0|[1-9][0-9]*)(?:\.(?:0|[1-9][0-9]*)){2}"


def version(text):
    def one(field, pattern):
        values = re.findall(rf"^[ \t]*{field}\s*=\s*{pattern}[ \t]*(?://.*)?$", text, re.M)
        if len(values) != 1:
            raise ValueError(f"Expected exactly one valid {field} in {GRADLE}")
        return values[0]

    code = int(one("versionCode", r"([1-9][0-9]*)"))
    if code > 2_100_000_000:
        raise ValueError("versionCode exceeds the Play limit")
    return code, one("versionName", rf'"({NAME})"')


def parts(name):
    return tuple(map(int, name.split(".")))


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def plan(current, previous, mode, tags, read_tag):
    code, name = current
    if mode in ("verify", "rules"):
        return False
    if mode not in ("", "android"):
        raise ValueError("Unexpected release mode")
    if previous:
        if code < previous[0]:
            raise ValueError("versionCode cannot decrease")
        if code == previous[0]:
            if name != previous[1]:
                raise ValueError("Bump versionCode together with versionName")
            return False
        if parts(name) <= parts(previous[1]):
            raise ValueError("Increase versionName for the new versionCode")
    releases = [t for t in tags if re.fullmatch("v" + NAME, t)]
    if not releases:
        raise ValueError("No Android release tags found. Check checkout history.")
    latest = max(releases, key=lambda t: parts(t[1:]))
    if parts(name) <= parts(latest[1:]):
        raise ValueError(f"Use a new version above {latest}. Published tags cannot be reused.")
    last_code, last_name = read_tag(latest)
    if latest != "v" + last_name or code <= last_code:
        raise ValueError("Check the last release tag and increase versionCode")
    return True


if __name__ == "__main__":
    before = os.environ["BEFORE_SHA"]
    previous = None
    if os.environ["GITHUB_EVENT_NAME"] == "push" and before != "0" * 40:
        if not re.fullmatch("[0-9a-f]{40}", before):
            raise ValueError("Invalid push base")
        previous = version(git("show", f"{before}:{GRADLE}"))
    current = version(Path(GRADLE).read_text())
    build = plan(current, previous, os.environ["RELEASE_MODE"],
                 git("tag", "--list", "v*").splitlines(),
                 lambda tag: version(git("show", f"refs/tags/{tag}:{GRADLE}")))
    print(f"code={current[0]}")
    print(f"version={current[1]}")
    print(f"build={str(build).lower()}")
