# 09 · Backend consistency, capacity and cost

**Ready with limitations for review.** [GitHub checks](https://github.com/Nrajesh0/potatomath/actions/runs/50077848088) passed on [8d76418](https://github.com/Nrajesh0/potatomath/tree/8d764180e0e7fc4c7953d234549538cccc8ac3c5). The Worker build and 131 tests passed, along with 13 Firestore rules tests, 19 emulator tests and three deployment checks. Android passed debug assembly, unit and Robolectric checks, optimized developer assembly and mapping verification.

Started from [Batch 8](https://github.com/Nrajesh0/potatomath/tree/b7f4aad). Scope covers the Worker’s Firestore REST client, retries, scheduled work, account cleanup, Play background jobs, Rivals and Monday league settlement. All executions used GitHub automation, synthetic inputs and a demo database. No access to player records, billing, live flags or production infrastructure.

## Findings and fixes

The [baseline Worker run](https://github.com/Nrajesh0/potatomath/actions/runs/50077438119/job/154388783709) passed 123 tests and failed five new cases. The failures below are synthetic reproductions. Their production frequency is unknown.

| ID | Severity | Evidence | Change |
| --- | --- | --- | --- |
| B1 | P1 | A batch returned an explicit missing result for one document and omitted the other. The client treated both as absent and allowed a write. | Require one explicit result per requested path. Reject unexpected, duplicate and missing results. Verify rollback without commit. |
| B2 | P2 | A request for 201 positions containing 100 different paths made three batch calls. | Deduplicate across the entire call before chunking. One request now restores all 201 positions in caller order, even with reversed results. Transaction reads already deduplicated paths, so this saving applies to repeated direct batch lookups. |
| B3 | P1 | An empty transaction-start response allowed the callback to run without a transaction ID. | Require an ID before executing the callback. Reject malformed successful responses and check one write result per mutation. An uncertain commit returns an error without replaying the callback. |
| B4 | P1 | Collection discovery ignored the next page token. A deletion could advance without checking later collections. | Follow page tokens in ordinary enumeration. Deletion drains a page under the existing lease and resumes before deleting a parent or calling Auth when more pages remain. An 18-collection progress test already passed before the fix. Separate tests cover two pages and repeated tokens. |
| B5 | P1 | A failed first group stopped the rest of the settlement pass and expired pool cleanup. | Process each group independently. Finish cleanup and report failed groups. Scheduled conflicts wait for the next pass. The test leaves only the failed and seventh groups, then clears both on retry. |

Additional source findings led to splitting scheduled work, sharing simultaneous credential refreshes within a request and batching next-week pool lookups. No live limit breach was observed. The Firestore client now counts HTTP attempts separately from logical document operations.

## Monday capacity and cost

The [Firestore emulator run](https://github.com/Nrajesh0/potatomath/actions/runs/50077848088/job/154390218495) settled six groups of 30. Every member had pending XP. The test verified the next tier, group size, individual credit and one history entry for each of 180 members. The measured pass used **38 Firestore HTTP requests, 579 document lookups and 263 committed writes**. Setup and post-run verification calls were excluded.

| Active league schedule | Before | Branch |
| --- | ---: | ---: |
| Groups attempted per ten-minute pass | 2 | 6 |
| Maximum scheduled attempts per hour | 12 | 36 |
| Full groups of 20, member slots per hour | 240 | 720 |

These are scheduled ceilings assuming timely successful passes. Board reads can also settle a group. A full successful scheduled pass budgets up to six Firestore requests per group plus three for scans and cleanup. With a rollback per group, the estimate is 45 Firestore requests plus a possible cold OAuth exchange. The estimate assumes valid groups of at most 30 and no redirects. [Cloudflare's limits](https://developers.cloudflare.com/workers/platform/limits/) list 50 subrequests and 10 ms of cron CPU on Free. The emulator cannot establish the deployed plan, CPU time or real latency.

An active group scan and pool scan every ten minutes produce 288 scheduled queries per day even with no results. Hourly closed-board cleanup produces 48. [Firestore billing](https://firebase.google.com/docs/firestore/pricing) includes a minimum read per query, plus applicable document, index, storage and network charges. The counters are diagnostic. They do not establish a monthly bill. The increase in group attempts targets backlog, with no increase to scan frequency.

## Scheduled workload changes

- The existing ten-minute trigger handles group settlement independently. The every-minute trigger checks deletion at minutes ending in 4 and Rivals at minutes ending in 9. Pruning runs at minute 09 every six hours. No new trigger or binding is required by the checked-in configuration.
- Idle maintenance slots return to Play delivery. With notifications enabled and continuous maintenance demand, eight dedicated Play delivery polls per hour remain, each taking up to three jobs. Previously those 12 additional slots were available to delivery regardless of maintenance. Monitor oldest undelivered purchase and retry age before rollout. Pending purchases, notifications, voids and refund polling keep their scheduled minutes.
- The former shared invocation could combine a 28-request deletion cleanup allowance, lease and identity checks, two group transactions, up to three duel settlements and four pruning queries. Separate invocations reduce contention for the same request allowance. Foreground deletion continuation, heavily retried transactions and exceptional provider failures still require live budget measurements.

## Engineering comparison and rollout limits

[Firestore batch reads](https://firebase.google.com/docs/firestore/reference/rest/v1/projects.databases.documents/batchGet) can reorder results and collapse duplicate names. [Commit responses](https://firebase.google.com/docs/firestore/reference/rest/v1/projects.databases.documents/commit) report outcomes per write. [Collection enumeration](https://firebase.google.com/docs/firestore/reference/rest/v1/projects.databases.documents/listCollectionIds) exposes a continuation token. The checks follow these contracts.

[Firestore recommends workload-specific contention testing](https://firebase.google.com/docs/firestore/best-practices). The demo measured a single sweep. It did not simulate concurrent production devices, cross-region latency or a full Monday traffic spike. Measure p95 CPU, transaction aborts, oldest due group and delivery backlog before enabling a wider rollout. Repeated failures in all six leading groups could still starve later work. If failures persist, isolate them for review using a bounded retry design such as [Cloudflare's dead-letter queues](https://developers.cloudflare.com/queues/configuration/dead-letter-queues/). No queue service was added.
