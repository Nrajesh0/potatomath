# M2 · Worker request and job monitoring

Based on the tested M1 branch. No new credentials, external storage, runtime bindings, database reads or production settings. Application events can be viewed only after deployment. No automated notifications are enabled by this change.

## Signals

Search for the structured event `potato_worker_v1` in Cloudflare Workers Logs or a private live tail. Group requests by route and status. Unknown paths become `unknown`. Duration is Worker wall time through response creation and excludes client networking and background work. All HTTP 5xx including storage 503, 429 and requests taking at least 2 seconds are emitted. Others use 1% sampling. For rates use platform totals or weight by inverse sampleRate where appropriate. Raw event percentages overstate failures. Platform sampling and retention can further reduce coverage.

Group job events by job and outcome. Each registered promise emits on completion or rejection. Dispatch failures are separate. Jobs taking at least 30 seconds produce warnings. Completed means the promise resolved. A job may have deferred individual items or found nothing. Check existing Play retry and review warnings, deletion retries and invitation errors separately. No idle event is emitted for intentionally skipped cron slots. Worker termination or a missed cron may emit nothing.

## Rollout and triage

1. Keep the existing manual production gate. After deployment verify the live revision through the release workflow. Inspect Cloudflare logging access, sampling, retention and cost before enabling persistence. Avoid automatic invocation URLs and traces. Application fields are restricted, but Cloudflare metadata and unhandled exceptions may contain extra details. Do not paste live logs into public issues.
2. Confirm a successful job event from a normal scheduled run. Check trigger history for failures or missed invocations. Verify sample traffic on a private staging environment with synthetic data. Never inject production faults. The health endpoint only checks the Worker, not Firebase, billing or data integrity.
3. Initial investigation thresholds for the release owner are three 5xx responses on one route in five minutes, repeated slow requests on the same route, two consecutive failures for one job or any payment review warning. These are manual checks until alerting is configured. Compare with the previous version and normal traffic, check Firestore availability, quotas and cron history. Investigate repeated 429 separately before changing limits.
4. Pause rollout for confirmed regressions. Preserve delivery, refunds and deletion retries. Never replay purchases manually. Check active bindings and revision before a reviewed rollback and verify recovery with fresh events.

Next monitoring work is external uptime checks and tested outage notifications, including independent detection when the Worker cannot emit logs.

[Workers Logs](https://developers.cloudflare.com/workers/observability/logs/workers-logs/) · [Scheduled handlers](https://developers.cloudflare.com/workers/runtime-apis/handlers/scheduled/)
