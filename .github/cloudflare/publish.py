"""Publish a prebuilt module, preserving runtime bindings and scheduled triggers."""
import json
import os
import re
import secrets
import sys
import time
import tomllib
from pathlib import Path
from urllib.request import Request, urlopen

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "worker"))
from revision import NAME, healthy, revision


def api(path, data=None, content_type="application/json"):
    account = os.getenv("CLOUDFLARE_ACCOUNT_ID", "").strip()
    token = os.getenv("CLOUDFLARE_API_TOKEN", "").strip()
    invalid = []
    if not token:
        invalid.append("CLOUDFLARE_API_TOKEN")
    if not re.fullmatch("[a-f0-9]{32}", account):
        invalid.append("CLOUDFLARE_ACCOUNT_ID")
    if invalid:
        raise RuntimeError("Missing or invalid cloudflare-production input(s): " + ", ".join(invalid))
    url = f"https://api.cloudflare.com/client/v4/accounts/{account}/workers/scripts/{NAME}/{path}"
    request = Request(url, data, {"Authorization": f"Bearer {token}", "Content-Type": content_type})
    with urlopen(request, timeout=30) as response:
        body = json.load(response)
    if not body["success"]:
        raise RuntimeError("Cloudflare rejected request")
    return body["result"]


def active():
    versions = api("deployments")["deployments"][0]["versions"]
    if len(versions) != 1 or versions[0]["percentage"] != 100:
        raise RuntimeError("Review staged rollout before deploying")
    return versions[0]["version_id"]


def bindings(version):
    items = api("versions/" + version)["resources"]["bindings"]
    return {item["name"]: item for item in items}


def upload(module, metadata):
    boundary = secrets.token_hex(24)
    def part(name, kind, data):
        return (f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"; filename="{name}"\r\n'
                f'Content-Type: {kind}\r\n\r\n').encode() + data + b"\r\n"
    body = part("metadata", "application/json", json.dumps(metadata).encode())
    body += part("index.js", "application/javascript+module", module)
    body += f"--{boundary}--\r\n".encode()
    return api("versions", body, f"multipart/form-data; boundary={boundary}")["id"]


def publish(module):
    config = tomllib.loads(Path("worker/wrangler.toml").read_text())
    sha = os.environ["GITHUB_SHA"]
    version = re.search(r'versionName = "([0-9.]+)"', Path("app/build.gradle.kts").read_text())[1]
    if config["name"] != NAME or not module or not re.fullmatch("[0-9a-f]{40}", sha):
        raise RuntimeError("Unexpected target or artifact")
    expected = revision()
    if expected.encode() not in module:
        raise RuntimeError("Worker artifact does not match this checkout")
    previous = active()
    current = bindings(previous)
    if not healthy() or not set(config["vars"]).union({"GOOGLE_SERVICE_ACCOUNT_JSON"}) <= current.keys():
        raise RuntimeError("Unexpected production configuration")
    for key in ("FIREBASE_PROJECT_ID", "FIRESTORE_DATABASE_ID", "PLAY_PACKAGE_NAME"):
        if current[key].get("type") != "plain_text" or current[key].get("text") != config["vars"][key]:
            raise RuntimeError(f"Production target mismatch for {key}")
    message = f"Potato Math {version} {sha[:12]}"
    # Create an inactive version first. Do not send repository defaults or secrets.
    candidate = upload(module, {
        "main_module": "index.js", "compatibility_date": config["compatibility_date"],
        "compatibility_flags": config.get("compatibility_flags", []),
        **({"placement": {"mode": "smart"}} if config.get("placement", {}).get("mode") == "smart" else {}),
        "bindings": ([{"name": "RIVAL_ROOMS", "type": "durable_object_namespace",
                       "class_name": "DuelRoom", "script_name": "potatomath-rival-rooms"}]
                     if "RIVAL_ROOMS" in current else []),
        "keep_bindings": ["plain_text", "json", "secret_text", "secret_key"],
        "annotations": {"workers/tag": "v" + version, "workers/message": message}
    })
    if bindings(candidate) != current or active() != previous:
        raise RuntimeError("Bindings or active version changed. Candidate was not activated.")
    print("Previous version", previous, "candidate", candidate, flush=True)
    api("deployments", json.dumps({
        "strategy": "percentage", "versions": [{"version_id": candidate, "percentage": 100}],
        "annotations": {"workers/message": message}
    }).encode())
    for _ in range(6):
        time.sleep(5)
        if active() == candidate and healthy(expected):
            print("Verified 100% deployment and health", candidate)
            return
    raise RuntimeError("Check Cloudflare deployment and health")


if __name__ == "__main__":
    publish(Path(sys.argv[1]).read_bytes())
