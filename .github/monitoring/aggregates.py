"""Optional aggregate-only check for a protected, main-only GitHub environment."""
import http.client
import json
import math
import os
import re
import time


def field(key, value, operation="eq"):
    return {"key": key, "type": "number" if isinstance(value, int) else "string",
            "operation": operation, "value": value}


WORKER = field("event", "potato_worker_v1")
COMMERCE = field("event", "potato_commerce_v1")
JOB = field("kind", "job")
POLICIES = (
    ("request errors", 3, [WORKER, field("kind", "request"), field("status", 500, "gte")]),
    ("slow requests", 10, [WORKER, field("kind", "request"), field("durationMs", 2000, "gte")]),
    ("job failure", 1, [WORKER, JOB, field("outcome", "failed")]),
    ("urgent commerce", 1, [COMMERCE, field("outcome", "review,grant_missing,permission,unavailable", "in")]),
    ("refund failures", 1, [COMMERCE, field("operation", "refund"), field("outcome", "retry,delayed", "in")]),
    ("checkout unavailable", 1, [COMMERCE, field("operation", "checkout"), field("outcome", "stale")]),
    ("delayed payments", 1, [COMMERCE, field("outcome", "delayed")]),
    ("recurring reward holds", 5, [COMMERCE, field("operation", "reward"), field("outcome", "stale,unresolved", "in")]),
)


def payload(end, filters):
    return {"queryId": "potato-aggregate", "view": "calculations",
            "timeframe": {"from": end - 30 * 60_000, "to": end},
            "parameters": {"datasets": ["cloudflare-workers"], "calculations": [{"operator": "count"}], "filterCombination": "and",
                           "filters": [field("$metadata.service", "potatomath-api"), *filters]}}


def count(data):
    if data.get("success") is not True or data.get("errors"):
        raise ValueError()
    result = data["result"]
    if result["run"]["status"] != "COMPLETED":
        raise ValueError()
    calculation, = result["calculations"]
    aggregates = calculation["aggregates"]
    if aggregates == []:
        return 0
    bucket, = aggregates
    value = bucket["value"]
    if type(value) not in (float, int) or not math.isfinite(value) or value < 0:
        raise ValueError()
    return value


class QueryFailure(Exception):
    pass


class AccessFailure(Exception):
    pass


def diagnose(response, token):
    # Never expose response bodies, provider messages, token IDs or headers.
    code = "unknown"
    try:
        number = json.loads(response.read(65536))["errors"][0]["code"]
        if type(number) is int and 0 < number < 1000000:
            code = str(number)
    except Exception:
        pass
    state = "unverified"
    conn = http.client.HTTPSConnection("api.cloudflare.com", timeout=10)
    try:
        conn.request("GET", "/client/v4/user/tokens/verify",
                     headers={"Authorization": "Bearer " + token, "User-Agent": "PotatoMath-Monitor/1"})
        result = conn.getresponse()
        if result.status == 200 and json.loads(result.read(65536))["result"]["status"] == "active":
            state = "active"
        elif result.status in (401, 403):
            state = "verification denied"
    except Exception:
        pass
    finally:
        conn.close()
    return f"Aggregate telemetry unavailable (HTTP {response.status}, provider code {code}, token {state})"


def query(end, filters):
    account = os.environ["MONITOR_ACCOUNT"]
    token = os.environ["MONITOR_TOKEN"].strip()
    if not re.fullmatch("[a-f0-9]{32}", account) or not token:
        raise ValueError()
    conn = http.client.HTTPSConnection("api.cloudflare.com", timeout=10)
    try:
        conn.request("POST", f"/client/v4/accounts/{account}/workers/observability/telemetry/query",
                     json.dumps(payload(end, filters)), {"Content-Type": "application/json", "User-Agent": "PotatoMath-Monitor/1",
                     "Authorization": "Bearer " + token})
        response = conn.getresponse()
        if response.status in (401, 403):
            raise AccessFailure(diagnose(response, token))
        if response.status != 200:
            raise QueryFailure(response.status)
        try:
            return count(json.loads(response.read(1_000_000)))
        except (ValueError, TypeError, KeyError) as error:
            raise QueryFailure(None) from error
    finally:
        conn.close()


def check(fetch=query):
    end = int(time.time() * 1000) - 120_000
    try:
        # M2 emits a job completion or failure even when the minute poll finds no work.
        if fetch(end, [WORKER, JOB, field("outcome", "completed,failed", "in")]) < 1:
            return "Telemetry heartbeat missing"
        if any(fetch(end, filters) >= threshold for _, threshold, filters in POLICIES):
            return "Review private Worker and commerce signals"
    except AccessFailure as error:
        return str(error)
    except QueryFailure as error:
        status, = error.args
        if type(status) is int and 100 <= status <= 599:
            return f"Aggregate telemetry unavailable (HTTP {status})"
        return "Aggregate telemetry unavailable (unexpected query response)"
    except Exception:
        return "Aggregate telemetry unavailable"
    return "No configured threshold crossed"


def configured_check():
    account = os.getenv("MONITOR_ACCOUNT")
    token = os.getenv("MONITOR_TOKEN")
    if not account and not token and os.getenv("REQUIRE_MONITORING") != "true":
        return "Unverified - awaiting Cloudflare monitoring setup", 0
    if not account or not token:
        return "Incomplete cloudflare-monitoring configuration", 1
    status = check()
    return status, int(status != "No configured threshold crossed")


if __name__ == "__main__":
    status, code = configured_check()
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
        out.write("### Protected aggregate checks\n\n" + status + "\n")
    print(("::notice::" if not code else "::error::") + status)
    raise SystemExit(code)
