# M3 · Public API uptime

The [GitHub uptime workflow](https://github.com/Nrajesh0/potatomath/actions/workflows/uptime.yml) runs from main every ten minutes at minutes 03, 13, 23, 33, 43 and 53 UTC. The release owner handles alerts. The schedule starts only after merge. No deployment, account, Firebase key or Cloudflare token is required.

A GitHub runner requests the fixed HTTPS /health endpoint with caching discouraged and no redirects. It expects HTTP 200, the service name, a boolean true and a well-formed deployment marker. This checks reachability and response shape, not whether the latest revision is deployed, Firebase is healthy or purchases work. The release pipeline independently checks the expected revision.

## Activation checklist

- Confirm the first scheduled run and its actor. GitHub sends scheduled workflow notifications to the account that last changed the cron expression. If needed the owner should edit the cron in GitHub to a different off-hour minute offset, then verify the next actor.
- In [personal notification settings](https://github.com/settings/notifications), enable Actions email for failures. Verify delivery with a controlled drill in a private test repository before relying on it. The public project does not post incident issues, send webhooks or store credentials. Workflow status and summarized logs are public.
- A failed check sleeps 15 and then 30 seconds between attempts. Each connection uses an eight-second socket timeout. Three failures make the job red. Continued failure can notify on each run. Setup or checkout failures can also produce a red workflow, so inspect the failed step. The next successful scheduled probe marks recovery in the run summary if the previous completed scheduled result was a failure. History lookup is best effort. Failure-only email does not send a recovery message.
- To test on a branch, dispatch Closed testing checks with check_uptime selected. Pull requests run offline scenarios. For a manual recheck after merge, dispatch Potato Math API uptime on main.

## Incident response

1. Check the last successful run and retry manually. Compare Cloudflare service status and Worker invocation metrics with the M2 event logs. A runner network error alone does not prove a global outage.
2. If confirmed, pause releases and check the last deployment and bindings. Preserve payment and deletion retries. Use the protected deployment process for any repair.
3. Confirm recovery with two consecutive green checks and inspect affected features separately. Keep private data out of GitHub logs and issues.
4. Review the schedule weekly. GitHub can delay or drop runs and disables schedules after 60 days without repository activity in public repositories. A GitHub outage or stopped schedule needs an independent heartbeat service for detection.

[GitHub schedule and notification behavior](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule)
