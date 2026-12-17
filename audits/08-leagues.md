# 08 · Leagues and competition

**Ready with limitations for review.** [Final GitHub checks](https://github.com/Nrajesh0/potatomath/actions/runs/50073111677) passed on [50c2dc1](https://github.com/Nrajesh0/potatomath/tree/50c2dc13c4b3dddd346267786b1fbf55b1e40901). Android debug assembly, unit and Robolectric checks, optimized developer assembly and mapping verification passed. Worker build and 122 tests passed, alongside 13 rules tests, 18 emulator tests and three deployment checks.

Started at [Batch 7](https://github.com/Nrajesh0/potatomath/tree/ede000f). Review scope includes Android enrollment, weekly scoring, standings, rank changes, sprint grading, rollover, payout and legacy leaderboard compatibility. Tests used synthetic players. No production access, changes to feature switches, release or deployment.

## Findings and fixes

The [regression run](https://github.com/Nrajesh0/potatomath/actions/runs/50071748058/job/154368792676) passed 117 existing Worker tests and failed all five new cases.

| ID | Severity | Reproduction | Fix and evidence |
| --- | --- | --- | --- |
| C1 | P1 | Monday practice synced while the prior group was awaiting settlement. After settlement those players had no new group. Their points could expire if they never returned. | Place members with pending current-week XP into their resulting tiers in the settlement transaction. Share staged seats across placements and consume pending points once. Two players retain their scores through an interrupted commit, retry, another sweep and a full week without opening the board. |
| C2 | P1 | A sprint began at 23:59:30 UTC with 990 XP earned. Submission one minute later awarded 115 XP and consumed the new day's allowance. | Use the server-issued challenge start for both the day and week. The test awards 10 XP, replays the receipt and verifies the next 1,000 XP are available. |
| C3 | P1 | After a device change, a ticket from the prior installation still credited practice before the next board refresh. | Check the recorded installation against the active session for practice, sprint issuance and sprint credit. Verify stale practice and sprint starts are rejected and refreshed membership works. Preserve earlier same-device practice completed before reauthentication. |
| C4 | P2 | The rules advertised relegation in Bronze. The service also returned promotion slots at Royal Potato. | Report zero unavailable slots. Retain the Android floor check for older servers. Test both limits and a middle tier with ten scoring players. |
| C5 | P1 | Two players tied at 1,000 XP and a pace of 30. A later sprint at 40 failed to change the second player's best pace or rank. | Apply the cap to XP only. A verified faster pace can change a tie while awarding zero XP. Android explains the rule. |

## Android and screenshot evidence

The [initial audit checks](https://github.com/Nrajesh0/potatomath/actions/runs/50072036063) passed on `1c02085`. The [separate screenshot run](https://github.com/Nrajesh0/potatomath/actions/runs/50072083229) caught two stale Rivals assertions. The tests expected “Accept request” and a heading without a count. The revised tests require the current 1/3 daily progress and verify that tapping “Accept” sends one acceptance for the intended synthetic friend.

[The corrected screenshot run](https://github.com/Nrajesh0/potatomath/actions/runs/50073119655) passed. Visual review covered the closed state, nickname entry, compact promotion layout and standings. The eligible and overall positions were separately visible, and the sprint button fit on the compact screen. The fixture omits individual simulation flags, so these images do not verify simulated row labels.

## Competition rules checked

- The week starts Monday at 00:00 UTC. Practice is limited to 2,000 XP per UTC day. Accepted unique activity drives practice credit. Ranked sessions are excluded from practice. Sprint XP is limited separately to 1,000. The server grades ordered answers and permits submission 60–90 seconds after issuance. The two-minute settlement delay allows late Sunday submissions.
- Eligible rank uses scoring humans, ordered by XP, best pace and the order scores were accepted into the group. Simulations are labeled and excluded from outcomes. For pending scores from one prior group, placement uses the server time of the last pending credit, with prior seat order on equal timestamps. Across groups placement follows settlement order.
- Reaching the tier target protects against demotion and promotes where possible. With at least ten scorers, the top quarter rounded up can also advance. With demotion enabled, the bottom sixth rounded down can drop. No change to thresholds, tier targets or prize amounts.
- Group prizes require three humans with at least 100 XP each and enabled rewards. The Firestore emulator checks all three prizes (300/200/100 coins and 15/10/5 gems), two players moving to Silver, one remaining in Bronze, pending scores in both tiers and repeat settlement. Legacy division standings and group payouts share a weekly receipt. Rules tests deny direct client access to group, placement and membership documents.

## Comparison and remaining evidence

[Duolingo describes matching by study habits and time zone](https://blog.duolingo.com/duolingo-leagues-leaderboards/). Potato Math fills open groups by week and tier, with a common UTC deadline. Before splitting a small player pool further, compare aggregate group size, XP spread, late joiners and prize qualification. Track eligible rank separately from display position when simulations are enabled.

[Firestore transactions can retry after concurrent edits](https://firebase.google.com/docs/firestore/manage-data/transactions). Placement state stays inside each attempt. Scheduled settlement currently processes up to two due groups per ten-minute tick while active, with additional settlement on board reads. Batch 9 should measure backlog, contention on shared group and pool documents, and request cost under Monday load. A backlog extending past another weekly boundary could still strand older pending credit.

Physical device handoff, real offline latency, production traffic, live flags and actual prize delivery remain unverified. No historical award adjustments were made. Review the sprint day and tie rules before rollout. Deploy the Worker changes before distributing Android copy that promises them.
