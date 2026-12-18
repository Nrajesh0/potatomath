"""Read-only Actions dashboard. Only fixed labels and public check counts are displayed."""
import json
import os
from datetime import datetime, timezone
from pathlib import Path
import sys
from urllib.request import Request, urlopen

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "worker"))
import revision


def history(workflow, event, limit):
    url = ("https://api.github.com/repos/Nrajesh0/potatomath/actions/workflows/"
           f"{workflow}.yml/runs?branch=main&event={event}&per_page={limit}")
    req = Request(url, headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"]})
    with urlopen(req, timeout=12) as response:
        return json.load(response)["workflow_runs"]


def evaluate(now, probes, releases, matches, preview):
    rows = []
    def add(label, detail, failed=False):
        rows.append((label, detail, failed))

    completed = [r for r in probes if r["status"] == "completed"]
    if not completed:
        if preview:
            add("Scheduled API checks", "Branch preview · schedule unverified")
        else:
            add("Scheduled API checks", "No completed checks", True)
    else:
        latest = completed[0]
        age = (now - datetime.fromisoformat(latest["created_at"].replace("Z", "+00:00"))).total_seconds()
        green = sum(r["conclusion"] == "success" for r in completed)
        detail = f"{green}/{len(completed)} recent checks passed. Latest started {int(age // 60)} min ago."
        if age > 2700 or age < 0:
            add("Scheduled API checks", "Stale history. " + detail, True)
        elif latest["conclusion"] != "success":
            add("Scheduled API checks", "Latest check did not pass. " + detail, True)
        else:
            add("Scheduled API checks", detail)

    current = releases[0] if releases else None
    rolling = False
    if current is None:
        add("Main pipeline", "History unavailable", True)
    elif current["status"] != "completed":
        age = (now - datetime.fromisoformat(current["created_at"].replace("Z", "+00:00"))).total_seconds()
        rolling = 0 <= age < 5400
        add("Main pipeline", "In progress or awaiting approval" if rolling else "Check pending over 90 min", not rolling)
    else:
        passed = current["conclusion"] == "success"
        add("Main pipeline", "Last push passed" if passed else "Last push did not pass", not passed)

    if matches is None:
        add("Worker revision", "Unable to verify public endpoint", True)
    elif matches:
        add("Worker revision", "Live source matches main")
    else:
        add("Worker revision", "Deployment in progress" if rolling else "Live source differs from main", not rolling)
    add("Worker and commerce signals", "See separate protected job" if os.getenv("CF_ENABLED") == "true" else "Unverified · optional integration off")
    add("Android crashes and recovery", "Verify privately in Firebase and Play")
    return rows


def render(rows):
    return ("## Potato Math production checks\n\n| Check | Result |\n|---|---|\n" +
            "".join(f"| {name} | {'**Review** · ' if failed else ''}{value} |\n" for name,value,failed in rows) +
            "\n[Incident checklist](https://github.com/Nrajesh0/potatomath/blob/main/audits/M6-readiness.md) · "
            "[Uptime runs](https://github.com/Nrajesh0/potatomath/actions/workflows/uptime.yml) · "
            "[Main builds](https://github.com/Nrajesh0/potatomath/actions/workflows/release.yml)\n"
            "\nCheck results are observations from GitHub, not a continuous availability percentage or Play release status.\n")


def main():
    preview = os.environ.get("GITHUB_REF") != "refs/heads/main"
    try:
        probes = [] if preview else history("uptime", "schedule", 36)
        releases = history("release", "push", 1)
    except Exception:
        print("::error::Unable to read GitHub workflow history")
        return 1
    try:
        matches = revision.healthy(revision.revision(Path("production/worker")))
    except Exception:
        matches = None
    rows = evaluate(datetime.now(timezone.utc), probes, releases, matches, preview)
    summary = render(rows)
    print(summary)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
        out.write(summary)
    return int(any(failed for _, _, failed in rows))


if __name__ == "__main__":
    raise SystemExit(main())
