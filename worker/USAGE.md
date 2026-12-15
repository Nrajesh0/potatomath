# Potato Math backend consumption audit

## How to read the numbers

These are Firestore document lookups requested by the Worker and client timers.
They measure code paths, not billed units. Firebase's overview combines traffic
from the two Android builds, server jobs and administrative access. It cannot
identify the number of games behind a spike. The current database uses Firestore
Enterprise Native mode. Compare quota consumption with its read and write unit
metrics, not just the overview's document chart.

| Path | Before | With both changes installed |
| --- | --- | --- |
| Active Rivals status or answer | 11 document paths | 6 paths with a valid match and opponent hint, 7 for three testers without the opponent hint |
| Open lobby, one idle minute | 10 scheduled refreshes | 5 scheduled refreshes |
| Outside Rivals while resumed | 30 s | 40 s with registered alerts, 30 s otherwise |
| Live countdown | 1.1 s polls | Wake at server deadline |
| Repeated unchanged FCM registration | Timestamp write per registration | At most once a day for same current token |
| Wallet spend history | Up to 100 records per event batch | Only when an unresolved overspend remains |
| Unchanged backup and wallet | Version and timestamp rewrites | Skip identical data after validation |

For two idle phones over a 60-second round, the three-tester estimate
changes from 27 polls × 2 × 7 paths (378) to 17 × 2 × 6 (204).
These are estimates of passive polling. The visible friends list checks
two additional paths for a third party's availability. Each invite and
ten-minute private sweep query due matches for settlement.
Answer submissions, latency, retries, invitations, presence, and final rewards
change actual totals. An answer also supplies the latest score, so the new
client defers a redundant poll until 3.5 seconds after that reply. It still
checks at the round deadline. Final rewards and history always use full state.
A new client accepts full replies from the old Worker. Old clients omit the
liveId hint and always get full replies.

## Checks retained

- A device-session listener detects transfers. The Worker verifies the caller
  inside each transaction. The compact route reads both accounts, both session
  markers, the relationship and the match. The caller marker is cached only
  within that transaction. Access changes and finished games fall back to the
  existing full response. Only the private roster can use Rivals.
- Cold starts, manual restores and conflicts still read complete gameplay
  collections. A larger history can be expensive. Incremental saves reuse the
  in-memory baseline. A persistent baseline would need invalidation on device
  transfer, rollback and remote wallet changes before it could safely replace
  those full reads.
- Play billing keeps pending orders, refunds and server verification. Empty
  automatic reconciliations are throttled for 15 minutes within the account
  view model. Delivery, refund and deletion jobs keep their retry windows.
  Two staggered ten-minute triggers provide 288 scheduled invocations per day
  even with no players. Each invocation can run several queries.
- Closed leaderboard requests exit before opening Firestore. When open, the
  standings screen uses a one-minute cache bounded by week rollover. Earnings
  can invalidate it. Remote Config uses a live listener and a fetch interval.

## Measurement

Run the Worker TypeScript check, the Node test file and the demo Firestore
emulator suite. The tests assert per-request lookup and write counts, including
a repeated answer and simultaneous reward requests.

For a short diagnostic window, the optional Worker variable LOG_DB_USAGE set
to true emits db-usage counts for successful authenticated database routes.
Leave it unset for normal operation. Only fixed route and action labels and
counts are included. Query rows, empty queries and lookup attempts are tracked
separately. Counts exclude direct Android Firestore operations, async jobs,
scheduled tasks and failed requests. No metrics are stored in Firestore.

After rollout, compare equal intervals with the same two accounts, first
idle, then in the lobby, then playing a timed duel. Check end-of-round balances
on both devices and reconnect once during a game. Keep the same live access,
reward and league flags when deploying the Worker.

## Outage behavior

Failed passive Rivals polls wait progressively longer, up to one minute.
Queued answers retry quickly during a round and slow down after its deadline.
Automatic backup retries wait 30 seconds, 90 seconds, five minutes and then
15 minutes between failures while online and resumed. Manual sync bypasses
this delay. A successful backup resets the schedule. A database denial alone
does not establish a device takeover.
