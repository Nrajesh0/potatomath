"""Publish only the configured named database's existing Firebase Rules release."""
import json
import os
from pathlib import Path
import urllib.request

PROJECT = "gen-lang-client-0320073518"
NUMBER = "841676341189"
DATABASE = "ai-studio-android-potatoma-3c20f765-b19e-425b-9dc3-94909886f158"
ROOT = "projects/" + PROJECT
RELEASE = ROOT + "/releases/cloud.firestore/" + DATABASE
ATTACHMENT = f"firestore.googleapis.com/projects/{NUMBER}/databases/{DATABASE}"


def request(method, path, body=None):
    if not path.startswith(ROOT + "/"):
        raise ValueError("Unexpected Firebase project")
    req = urllib.request.Request(
        "https://firebaserules.googleapis.com/v1/" + path, method=method,
        headers={"Authorization": "Bearer " + os.environ["RULES_TOKEN"],
                 "Content-Type": "application/json"},
        data=json.dumps(body).encode() if body else None,
    )
    with urllib.request.urlopen(req, timeout=30) as response:
        return json.load(response)


def deploy(api, content, check_only=False, *, require_match=False):
    current = api("GET", RELEASE)
    if current["name"] != RELEASE:
        raise RuntimeError("Unexpected Firebase release")
    old = current["rulesetName"]
    print("Previous ruleset", old)
    existing = api("GET", old)["source"]["files"]
    if len(existing) == 1 and existing[0]["content"] == content:
        print("Live rules already match this commit.")
        return
    if require_match:
        raise RuntimeError("Live rules differ from the tested revision. Review drift and run rules mode.")
    if check_only:
        print("Identity verified. Live rules differ. No changes made.")
        return
    source = {"files": [{"name": "firestore.rules", "content": content}]}
    new = api("POST", ROOT + "/rulesets", {"source": source, "attachmentPoint": ATTACHMENT})["name"]
    if not new.startswith(ROOT + "/rulesets/") or api("GET", RELEASE)["rulesetName"] != old:
        raise RuntimeError("Release changed while preparing deployment")
    api("PATCH", RELEASE, {"release": {"name": RELEASE, "rulesetName": new}})
    if api("GET", RELEASE)["rulesetName"] != new:
        raise RuntimeError("Live release verification failed")
    print("Verified active ruleset", new)


if __name__ == "__main__":
    expected = [{"database": DATABASE, "rules": "firestore.rules", "indexes": "firestore.indexes.json"}]
    if json.loads(Path("firebase.json").read_text())["firestore"] != expected:
        raise RuntimeError("Review the Firebase target before deploying")
    mode = os.environ["DEPLOY_MODE"]
    if mode not in ("rules", "verify", "match"):
        raise ValueError("Unknown rules mode")
    deploy(request, Path("firestore.rules").read_text(), mode == "verify", require_match=mode == "match")
