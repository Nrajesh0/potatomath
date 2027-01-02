import unittest
import os
import tempfile
from pathlib import Path
import uptime
from datetime import datetime, timedelta, timezone
from unittest.mock import Mock, patch
import dashboard
import aggregates as signals


class DashboardTests(unittest.TestCase):
    now = datetime(2026, 12, 18, tzinfo=timezone.utc)

    def run_at(self, minutes=1, conclusion="success", status="completed"):
        return {"created_at": (self.now - timedelta(minutes=minutes)).isoformat(),
                "status": status, "conclusion": conclusion}

    def check_rows(self, probes=None, release=None, matches=True, preview=False):
        return dashboard.evaluate(self.now, [self.run_at()] if probes is None else probes,
                                  [release or self.run_at()], matches, preview)

    def test_healthy_and_recovered_history(self):
        rows = self.check_rows([self.run_at(), self.run_at(20, "failure")])
        self.assertFalse(any(row[2] for row in rows))
        self.assertIn("1/2", dashboard.render(rows))

    def test_missing_stale_cancelled_and_branch_preview(self):
        self.assertTrue(self.check_rows([])[0][2])
        self.assertFalse(self.check_rows([], preview=True)[0][2])
        self.assertFalse(self.check_rows([self.run_at(45)])[0][2])
        self.assertTrue(self.check_rows([self.run_at(-1)])[0][2])
        self.assertTrue(self.check_rows([self.run_at(259, "failure")])[0][2])
        self.assertTrue(self.check_rows([self.run_at(2, "cancelled")])[0][2])

    def test_delayed_schedule_checks_live_api_and_propagates_outages(self):
        for issues, expected in [([None], 0), (["timeout", None], 0), (["HTTP 503"] * 3, 1)]:
            check = Mock(side_effect=issues)
            monitor = uptime.monitor
            with tempfile.TemporaryDirectory() as folder:
                summary = Path(folder) / "summary"
                with patch.dict(os.environ, {"GITHUB_REF": "refs/heads/main", "GITHUB_STEP_SUMMARY": str(summary)}), \
                        patch.object(dashboard, "history", return_value=[self.run_at(259)]), \
                        patch.object(dashboard, "release_history", return_value=[self.run_at()]), \
                        patch.object(dashboard.revision, "revision", return_value="main"), \
                        patch.object(dashboard.revision, "healthy", return_value=True), \
                        patch.object(uptime, "monitor", side_effect=lambda: monitor(check, Mock())):
                    with patch("builtins.print"), patch.object(dashboard, "datetime", wraps=datetime) as clock:
                        clock.now.return_value = self.now
                        self.assertEqual(dashboard.main(), expected)
                self.assertEqual(check.call_count, len(issues))
                self.assertIn("Schedule delayed", summary.read_text())
                self.assertIn("Live API check", summary.read_text())
                self.assertEqual("**Review**" in summary.read_text(), bool(expected))

    def test_only_same_revision_published_after_failure_counts(self):
        failed = dict(self.run_at(60, "failure"), head_sha="current", updated_at="2026-12-18T09:00:00Z")
        manual = dict(self.run_at(), id=42, head_sha="current", updated_at="2026-12-18T10:00:00Z")
        for candidate, conclusion, recovered in [
            (manual, "success", True),
            (manual, "skipped", False),
            (dict(manual, head_sha="other"), "success", False),
            (dict(manual, updated_at=failed["updated_at"]), "success", False),
            (dict(manual, conclusion="failure"), "success", False),
        ]:
            jobs = {"jobs": [{"name": "publish", "conclusion": conclusion}]}
            with patch.object(dashboard, "history", side_effect=[[failed], [candidate]]), patch.object(
                    dashboard, "actions", return_value=jobs):
                rows = self.check_rows(release=dashboard.release_history()[0])
                self.assertEqual(rows[1][2], not recovered)

    def test_release_and_revision(self):
        self.assertTrue(self.check_rows(release=self.run_at(1, "failure"))[1][2])
        self.assertTrue(self.check_rows(matches=False)[2][2])
        self.assertTrue(self.check_rows(matches=None)[2][2])
        self.assertFalse(self.check_rows(release=self.run_at(89, None, "waiting"), matches=False)[2][2])
        rows = self.check_rows(release=self.run_at(90, None, "waiting"), matches=False)
        self.assertTrue(rows[1][2] and rows[2][2])


class AggregateTests(unittest.TestCase):
    def test_denial_redacts_provider_and_token_data(self):
        response = Mock(status=403)
        response.read.return_value = b'{"errors":[{"code":10000,"message":"private"}]}'
        with patch.object(signals.http.client, "HTTPSConnection") as client:
            verify = client.return_value.getresponse.return_value
            verify.status = 200
            verify.read.return_value = b'{"result":{"status":"active","id":"private"}}'
            self.assertEqual(signals.diagnose(response, "private"),
                             "Aggregate telemetry unavailable (HTTP 403, provider code 10000, token active)")

    def test_query_errors_expose_only_status(self):
        for value, expected in [(403, "HTTP 403"), ("private detail", "unexpected query response")]:
            fetch = Mock(side_effect=signals.QueryFailure(value))
            self.assertEqual(signals.check(fetch), f"Aggregate telemetry unavailable ({expected})")

    def test_no_raw_data_and_only_fixed_service(self):
        for _, _, filters in signals.POLICIES:
            request = signals.payload(2000000, filters)
            self.assertEqual(request["view"], "calculations")
            params = request["parameters"]
            self.assertEqual(params["datasets"], ["cloudflare-workers"])
            self.assertEqual(params["calculations"], [{"operator": "count"}])
            self.assertEqual(params["filters"][0]["value"], "potatomath-api")
            self.assertEqual(request["timeframe"]["from"], 200000)

    def test_credential_activation_and_fail_closed(self):
        for env, code in [
            ({}, 0), ({"REQUIRE_MONITORING": "true"}, 1),
            ({"MONITOR_TOKEN": "private"}, 1), ({"MONITOR_ACCOUNT": "a"*32}, 1),
        ]:
            with patch.dict(signals.os.environ, env, clear=True), patch.object(signals, "check") as check:
                message, actual = signals.configured_check()
                self.assertNotIn("private", message)
                self.assertEqual(actual, code)
                check.assert_not_called()
        env = {"MONITOR_TOKEN": "private", "MONITOR_ACCOUNT": "a"*32}
        with patch.dict(signals.os.environ, env, clear=True), patch.object(
                signals, "check", return_value="Telemetry heartbeat missing") as check:
            self.assertEqual(signals.configured_check()[1], 1)
            check.assert_called_once()

    def test_every_threshold(self):
        values = [1] + [threshold - 1 for _, threshold, _ in signals.POLICIES]
        self.assertEqual(signals.check(Mock(side_effect=values)), "No configured threshold crossed")
        for i, (_, limit, _) in enumerate(signals.POLICIES, 1):
            changed = list(values)
            changed[i] = limit
            self.assertIn("Review private", signals.check(Mock(side_effect=changed)))

    def test_missing_data_is_never_healthy(self):
        self.assertIn("missing", signals.check(Mock(return_value=0)))
        self.assertEqual(signals.check(Mock(side_effect=Exception("PRIVATE"))),
                         "Aggregate telemetry unavailable")

    def test_lookup_failures_share_existing_urgent_commerce_check(self):
        for outcome in ("permission", "unavailable", "review", "grant_missing"):
            def fetch(end, filters):
                if signals.JOB in filters:
                    return 1
                return int(signals.COMMERCE in filters and any(
                    f["key"] == "outcome" and outcome in f["value"].split(",") for f in filters))
            self.assertEqual(signals.check(fetch), "Review private Worker and commerce signals")

    def test_aggregate_validation(self):
        data = {"success": True, "result": {"run": {"status": "COMPLETED"},
                "calculations": [{"aggregates": [{"value": 3}]}]}}
        self.assertEqual(signals.count(data), 3)
        for bad in [True, -1, "PRIVATE", None, float("nan")]:
            data["result"]["calculations"][0]["aggregates"][0]["value"] = bad
            with self.assertRaises(ValueError):
                signals.count(data)
        data["result"]["run"]["status"] = "STARTED"
        data["result"]["calculations"][0]["aggregates"] = []
        with self.assertRaises(ValueError):
            signals.count(data)
