"""Identify Worker source independently of app-only version and documentation changes."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parent
HEADER = "X-Potato-Worker"
NAME = "potatomath-api"
HEALTH = "https://potatomath-api.byrj-dev.workers.dev/health"


def revision(root=ROOT):
    digest = hashlib.sha256()
    files = [root / f for f in ("package.json", "package-lock.json", "tsconfig.json", "wrangler.toml", "revision.py")]
    files.extend(p for p in (root / "src").rglob("*") if p.is_file())
    for path in sorted(files):
        digest.update(path.relative_to(root).as_posix().encode() + b"\0")
        digest.update(hashlib.sha256(path.read_bytes()).digest())
    return digest.hexdigest()


def healthy(expected=None):
    request = Request(HEALTH, headers={"User-Agent": "PotatoMath-Release/1.0", "Cache-Control": "no-cache"})
    with urlopen(request, timeout=10) as response:
        return (response.geturl() == HEALTH and json.load(response) == {"ok": True, "service": NAME}
                and (expected is None or response.headers.get(HEADER) == expected))


if __name__ == "__main__":
    value = revision()
    if sys.argv[1:] == ["verify"]:
        if not healthy(value):
            raise SystemExit("Worker health or source mismatch. Verify the matching Worker deployment before Android publication.")
        print("Verified Worker source", value)
    elif sys.argv[1:2] == ["deploy"]:
        subprocess.run(["wrangler", "deploy", "--define", f"POTATO_WORKER_SOURCE:'{value}'", *sys.argv[2:]],
                       cwd=ROOT, check=True)
    elif len(sys.argv) == 1:
        print(value)
    else:
        raise SystemExit("Unknown revision command")
