"""Reuse a recent pair of real checks, never a chain of skipped jobs."""
from datetime import datetime, timedelta, timezone
import json
import os
import re
import subprocess
import time

GRADLE = "app/build.gradle.kts"
UI = ("app/src/main/java/com/example/ui/", "app/src/main/res/drawable/",
      "app/src/main/res/font/", "docs/")
WORKFLOW = ".github/workflows/release.yml"


def git(*args):
    return subprocess.check_output(["git", *args], timeout=10)


def inputs_match(base):
    if not re.fullmatch(r"[a-f0-9]{40}", base) or base == "0" * 40:
        return False
    git("merge-base", "--is-ancestor", base, "HEAD")
    # Include both sides of moves. Compare the whole tree except narrow exemptions.
    changed = git("diff", "--no-renames", "--name-only", "-z", base, "HEAD").decode()
    for path in changed.split("\0"):
        if not path or path.startswith(UI) or path == "README.md":
            continue
        if path != GRADLE:
            return False
        def normalized(ref):
            data = git("show", ref + ":" + GRADLE)
            return re.sub(rb'(?m)^([ \t]*version(?:Name|Code)[ \t]*=[ \t]*)(?:[0-9]+|"[0-9.]+")$',
                          rb'\1VERSION', data)
        if normalized(base) != normalized("HEAD"):
            return False
    return True


def api(endpoint):
    return json.loads(subprocess.check_output(
        ["gh", "api", "repos/" + os.environ["GITHUB_REPOSITORY"] + "/actions/" + endpoint],
        timeout=8))


def evidence(before, now):
    if not inputs_match(before):
        return None
    history = api("workflows/release.yml/runs?event=push&branch=main&status=success&per_page=10")
    deadline = time.monotonic() + 15
    for run in history["workflow_runs"]:
        if time.monotonic() > deadline:
            break
        if (run["event"] != "push" or run["head_branch"] != "main"
                or run["path"] != WORKFLOW or run["conclusion"] != "success"
                or datetime.fromisoformat(run["created_at"].replace("Z", "+00:00")) < now - timedelta(days=7)
                or not inputs_match(run["head_sha"])):
            continue
        jobs = api(f'runs/{run["id"]}/jobs?filter=latest&per_page=100')["jobs"]
        if all([j["conclusion"] for j in jobs if j["name"] == name] == ["success"]
               for name in ("worker", "rules-tests / rules")):
            return run["id"]
    return None


def plan(event, before, worker_changed):
    if event != "push" or worker_changed != "false":
        return None
    try:
        return evidence(before, datetime.now(timezone.utc))
    except (OSError, subprocess.SubprocessError, ValueError, KeyError, TypeError, AttributeError):
        print("::warning::Cannot verify previous checks. Running both suites.")
        return None


if __name__ == "__main__":
    run = plan(os.environ["GITHUB_EVENT_NAME"], os.environ["BEFORE_SHA"], os.environ["WORKER_CHANGED"])
    message = "Running full Worker and Firestore checks."
    if run:
        url = f'{os.environ["GITHUB_SERVER_URL"]}/{os.environ["GITHUB_REPOSITORY"]}/actions/runs/{run}'
        message = f"Reusing Worker and Firestore checks from [run {run}]({url}) for matching inputs."
    print(message)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as summary:
        print(message, file=summary)
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print("reuse=" + ("true" if run else "false"), file=output)
