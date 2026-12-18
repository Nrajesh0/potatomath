"""Public Worker reachability only. Never print server-controlled text."""
import http.client
import json
import os
import re
import time

HOST = "potatomath-api.byrj-dev.workers.dev"
LIMIT = 1024


def probe():
    connection = http.client.HTTPSConnection(HOST, timeout=8)
    try:
        connection.request("GET", "/health", headers={
            "Cache-Control": "no-cache", "User-Agent": "PotatoMath-Uptime/1"
        })
        response = connection.getresponse()
        if response.status != 200:
            return f"HTTP {response.status}"
        if response.headers.get_content_type() != "application/json":
            return "unexpected content type"
        data = response.read(LIMIT + 1)
        if len(data) > LIMIT:
            return "oversized response"
        payload = json.loads(data)
        if not isinstance(payload, dict) or payload.get("ok") is not True or payload.get("service") != "potatomath-api":
            return "unexpected service response"
        if not re.fullmatch("[0-9a-f]{64}", response.getheader("X-Potato-Worker", "")):
            return "missing or invalid deployment marker"
        return None
    except TimeoutError:
        return "timeout"
    except (ValueError, RecursionError):
        return "malformed response"
    except (OSError, http.client.HTTPException):
        return "connection failure"
    finally:
        connection.close()


def monitor(check=probe, pause=time.sleep, previous=""):
    for attempt, delay in enumerate((0, 15, 30), 1):
        if delay:
            pause(delay)
        start = time.monotonic()
        issue = check()
        elapsed = round((time.monotonic() - start) * 1000)
        print(f"Attempt {attempt} in {elapsed} ms — {issue or 'healthy'}", flush=True)
        if issue is None:
            if previous == "failure":
                return 0, "Recovered after a failed scheduled check"
            if attempt > 1:
                return 0, "Healthy after retry"
            return 0, "Healthy"
    return 1, "Worker health check failed three times"


def main():
    code, message = monitor(previous=os.getenv("PREVIOUS_RESULT", ""))
    print(("::error::" if code else "::notice::") + message)
    if summary := os.getenv("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as out:
            out.write(f"### Potato Math API — {message}\n\n")
            out.write("This probe checks the public Worker response and deployment marker only. ")
            out.write("See [the response checklist](https://github.com/Nrajesh0/potatomath/blob/main/audits/M3-uptime.md).\n")
    return code


if __name__ == "__main__":
    raise SystemExit(main())
