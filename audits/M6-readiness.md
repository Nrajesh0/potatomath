# M6 · Production monitoring and response

[Dashboard runs](https://github.com/Nrajesh0/potatomath/actions/workflows/monitoring.yml) · [Uptime](https://github.com/Nrajesh0/potatomath/actions/workflows/uptime.yml) · [Release history](https://github.com/Nrajesh0/potatomath/actions/workflows/release.yml) · [Firebase](https://console.firebase.google.com/project/gen-lang-client-0320073518/crashlytics) · [Cloudflare](https://dash.cloudflare.com/) · [Play Console](https://play.google.com/console/)

The release owner handles incidents. Open the latest Production monitoring run summary. GitHub schedules a dashboard every 20 minutes on main. Failure notifications depend on the scheduled actor's [Actions settings](https://github.com/settings/notifications). Public summaries expose workflow health and aggregate alert status. Never put player details or private logs in issues or Actions output.

## Readiness review

| Area | Evidence before release | Required production evidence |
| --- | --- | --- |
| [M1](M1-crashlytics.md) | Synthetic builds and consent tests | Both signed mappings, private test reports, new fatal, nonfatal, ANR and regression alert routing. Check Play vitals separately. |
| [M2](M2-worker-monitoring.md) | Worker tests and dry run | Approved deployment with matching revision, restricted log access and live job events. |
| [M3](M3-uptime.md) | Branch probe and synthetic outages | Two scheduled runs on main and verified failure email. No completed runs initially can trigger a warning. |
| [M4](M4-commerce.md) | Synthetic ledger and retry tests | License tester payment, refund and restore checks, plus private signal review. |
| [M5](M5-reliability.md) | Android tests and optimized builds | Two-device duel, reconnect and backup recovery tests. Verify opt-in and revocation on both editions. |
| M6 | Synthetic threshold tests and branch dashboard | Verify recipients, schedule, protected telemetry query and response drill. |

Keep broad rollout on hold until the production evidence is recorded privately. Publish the revised privacy policy on the separately hosted site and review Play Data safety before distributing Android. A GitHub release alone says nothing about Play distribution. Merging Worker changes can start the existing approval-gated deployment. Keep the reviewer and verify live bindings. No monitoring job deploys or modifies balances.

## Dashboard and alerts

- The last 36 scheduled runs are a sample. Missing history, a future timestamp or a latest non-success fails the dashboard. A successful result older than 45 minutes triggers a scheduling warning and a fresh public health check. Three failed attempts fail the workflow even if the revision matches. M3 probes every ten minutes. Both depend on GitHub, so a platform outage can silence both. Use an independent heartbeat for stronger coverage.
- A failed main push or a live revision mismatch requires review. A later successful publication for the exact same commit counts as recovery. A verification-only run does not. A running release gets 90 minutes for approval before mismatch alerts. API or endpoint errors fail the check. The dashboard compares against main even during branch previews. It does not compare against a staged branch or infer store release status.
- Failure-only notifications can repeat until recovery. The next successful summary is recovery evidence. Check the actual recipient after enabling schedules or changing the cron. Check weekly for disabled workflows and missed alerts.
- Use Firebase Crashlytics alerts privately for M1 and M5. Opt-in reports require a later launch. Missing telemetry is not proof of zero crashes.

## Optional Worker and commerce alerts

1. After M2 and M4 deploy, confirm [Workers Logs](https://developers.cloudflare.com/workers/observability/logs/workers-logs/) access, retention, sampling and cost. Inspect the actual structured fields in Query Builder. Disable unnecessary invocation URLs and traces. Verify event, kind, status, durationMs, operation and outcome match the filters in [aggregates.py](../.github/monitoring/aggregates.py). Check both event families using synthetic test activity. A job heartbeat alone cannot validate commerce fields.
2. Use a separate GitHub environment named `cloudflare-monitoring` restricted to the main branch only. Store account ID as environment variable `MONITOR_ACCOUNT` and an account-scoped Workers Observability Read token as environment secret `MONITOR_TOKEN`. Never reuse deployment credentials. The read token can access private logs. Protect workflow changes. Adding the variable and secret activates the protected check automatically. Add both before the next scheduled check, then dispatch Production monitoring on main. The job reports unverified if both inputs are absent and fails on incomplete setup. Once verified, setting repository variable `ENABLE_WORKER_MONITORING` to true makes missing credentials an error even when both disappear.
3. Check the private job for API compatibility and compare against [Cloudflare aggregate queries](https://developers.cloudflare.com/api/observability/telemetry/methods/query/). The job reads counts only and emits a generic public result. A missing job heartbeat, unavailable query or invalid data fails closed. Set the repository variable to false and revoke the separate token to disconnect.
4. Each query covers 30 minutes ending two minutes ago. Review three server errors, ten slow responses, one failed job, one grant anomaly, manual review, failed refund retry, delayed payment or stale checkout, or five unresolved/stale reward observations. Thresholds are starting points. Windows overlap. Events may repeat for one order. Calibrate with real traffic and check the private dashboard for the category.

## Incident checklist

1. **Triage.** Record UTC time, edition, version, impacted feature and last good deployment privately. Distinguish a failing monitor from a failing service. Check M3, Cloudflare metrics, release approvals and provider status. Confirm through a second observation.
2. **Contain.** Pause rollout for startup loops, missing credits, save loss or widespread unavailability. Preserve local saves, receipts, pending deliveries, refunds and deletion retries. Never issue credits from alerts. Keep investigation and remediation under the existing production approval process.
3. **Repair.** Reproduce with synthetic data on a branch. Review changed bindings and data compatibility before any rollback. Run the full audit. Use the existing protected deployment workflow for a reviewed fix.
4. **Recover.** Require two green probes, matching source and a successful affected feature check. Confirm retry queues drain and the next private dashboard is clear. Record the cause and adjust thresholds. Run a private notification drill before launch and after changing recipients.
