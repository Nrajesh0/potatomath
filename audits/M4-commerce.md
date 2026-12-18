# M4 · Purchases, refunds and wallet monitoring

Search private Worker logs for `potato_commerce_v1` after deployment. Group by operation and outcome. Retry counts are bucketed. No account, event, subscription or purchase identifiers, amounts, exception text or free-form reasons are added. This batch uses existing reads, including Firestore document creation metadata. It adds no writes, scheduled scans or notification credentials.

| Signal | Meaning and response |
| --- | --- |
| credit / grant_missing | A completed verification with remaining units returned invalid or empty net credit. Investigate immediately. Check the original receipt, refund quantities, ledger and app reconciliation privately. Never automatically grant again. |
| credit / granted | A new positive grant committed. An existing token replay is excluded. |
| checkout / stale | Reconciliation observed a configured notification subscription with missing, mismatched or stale heartbeat (15 minutes), or invalid clock. Check scheduled pulls, service permissions and checkout availability. |
| pending / delayed | A payment still pending at a poll after 24 hours. Pending payment alone does not prove a successful charge. Check Play state before taking action. |
| delivery or refund / delayed | A retry failed after the job reached an hour old. Check provider availability, quota and queue health. Delivery follows grant and is separate from credit. |
| pending, refund or delivery / review | A retry job was parked for manual review. Investigate immediately. These jobs no longer appear in ordinary due polls. |
| retry, reconciliation / failed | A notification, check or settlement needs another attempt. Compare repeated signals with M2 job failures. A job can complete with deferred items. |
| refund or delivery / cleared | A retry job was removed after processing. This alone does not establish a new credit or refund amount. |
| reward / held, training, transfer_limit, adjusted | New validation hold, training evidence mismatch, daily limit or value adjustment. Check for spikes after releases before changing validation. |
| reward / stale, unresolved | A scanned earn row remains held at least 24 hours, or a non-refund hold balance persists without a new hold signal. Inspect evidence and recovery fixtures. |
| reward / recovered, duplicate_cleared | A recovery committed or a previously paid duplicate was cleared. Duplicate removal is not a new payment. |
| wallet / spend_conflict | A committed sync still needs spending resolution. Pure refund debt is excluded from reward balance signals. |

The release owner should review critical signals before expanding rollout. Compare five-minute windows for repeated failures and use the normal release approval process for repairs. Do not replay purchases, remove holds or publish private records based on an event alone.

These are observations, not unique players or a complete backlog. Repeated checks can repeat signals. Only touched orders, due jobs and bounded recovery pages are observed. Dormant accounts, never-submitted orders, jobs already parked before rollout, unobserved partial shortfalls and client-side display failures may be invisible. M3 checks uptime only. No commerce paging or persistent log configuration is enabled here.

Verify with a controlled Play license tester after deployment, including pending completion, cancellation, lost response, duplicate restore, partial and full refunds. Confirm private log visibility, retention and operator routing separately. GitHub tests use synthetic data.
