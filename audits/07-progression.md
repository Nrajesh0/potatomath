# 07 · Learning, retention and progression

**Ready with limitations for review.** [GitHub checks](https://github.com/Nrajesh0/potatomath/actions/runs/50069419282) passed on [f57ce65](https://github.com/Nrajesh0/potatomath/tree/f57ce65c08401135ef2d81999a109a49d0d52d98). Android passed debug assembly, unit and Robolectric tests, optimized developer assembly and the backup mapping check. The Worker build and 117 tests passed. The rules job passed suites of 13 and 17 tests plus three deployment checks. Skipped tests remain outside the evidence.

Started at [Batch 6](https://github.com/Nrajesh0/potatomath/tree/9aa64dc). This review covers practice rewards, memory scheduling, warm-ups, streaks, missions, campaign progression and level rewards. All evidence comes from source and synthetic checks. No account access, production changes or release.

## Findings and fixes

The [regression run](https://github.com/Nrajesh0/potatomath/actions/runs/50068556427) reproduced six failures on Android before the fixes. It reported 225 tests, six failures and 16 skips. The last two rows below are additional findings from code review.

| ID | Severity | Observed behavior | Change and evidence |
| --- | --- | --- | --- |
| L1 | P1 | A 240-answer table drill with instant answers generated 720 coins. The Worker permits at most 220 per training event. This could put legitimate rewards under review. | Apply the existing server limit to both the local credit and queued event. The regression checks 220 coins, all 972 XP and all 240 correct answers. Separate level rewards remain intact. Worker tests cover 220, 720 and insufficient activity evidence. |
| L2 | P1 | Moving the calendar back one day changed a nine-day streak to one. | Share date handling between training, sessions, Home and claims. Preserve the newer date, streak and freezes during a rollback of one or two days. Block another daily payout during that window. The regression exercises a one-day rollback. |
| L3 | P1 | Two current weekly missions and an obsolete third row prevented creation of the missing quest mission. | Match the three expected IDs for each daily and weekly period during initialization, display, progress and claims. Keep old records on disk. Check that the required objective returns and the weekly bonus can be earned. |
| L4 | P1 | Fraction cards taught 14.28% for 1/7 and 42.85% for 3/7. | Round the original ratio to 14.29% and 42.86%. Check every fraction card against integer arithmetic and require four distinct choices. Update the corresponding exam hint. |
| L5 | P2 | A newly missed fact scheduled for retry in one minute displaced an overdue fact immediately. | Select due facts first, prioritizing weak facts and then age within each group. Fill spare places with unseen facts before future reviews. Shuffle the selected set. Check ordering immediately and at the retry boundary. |
| L6 | P2 | The mixed warm-up only considered the first 30 table facts. An overdue fact from the 25 table never appeared. | Include core factors across tables 2–25 alongside squares, cubes and powers of two. Check the overdue fact enters the 24-card numeric queue. Keep the pool stable during a run and stop input at the stage deadline. |
| L7 | P1 | The level banner showed one 50-coin reward and could omit a gem milestone crossed before the final level. Higher levels could generate unsupported credits. | Display actual summed level rewards. Check a jump across level five and no payout at 1001. Worker boundary tests cover level thresholds up to 1000. XP and levels can continue. |
| L8 | P2 | A milestone could advertise a freeze even when inventory was full. | Report only the number added. Check the day-30 milestone still gives gems at full inventory. |

## Product decisions and limits

- Ordinary training awards at most `min(220, max(50, 4 × solves))` coins. Warm-ups allow at most `min(220, 80 + solves)`. Both require 1–600 solves. Audio ends at 600 correct answers and shows the capped award. Worker production code is unchanged. Existing holds remain unresolved by this change, and earlier clients may still submit oversized awards.
- The two-day rollback allowance covers short local date changes without allowing a far-future stored date to block claims indefinitely. A missed day can still consume one freeze. Two consecutive missed days still reset the streak. Claiming from Home retains its existing behavior.
- A synthetic three-star run checks the active campaign across 12 chapters and chapter chest eligibility. This establishes reachability under ideal scores. It cannot establish difficulty for beginners or player retention.

## Comparison and follow-up

[Anki distinguishes learning, new and due cards](https://docs.ankiweb.net/studying.html). Potato Math now refreshes the due count as reviews become available and on resume. Short drills can still use future cards when due and unseen cards run out. Explicit ordered table practice remains available. The [IES practice guide](https://ies.ed.gov/ncee/WWC/PracticeGuide/1) supports spaced practice and retrieval. The exact intervals here still need evaluation.

[Duolingo describes streak freezes as a way to support consistent practice](https://blog.duolingo.com/how-duolingo-streak-builds-habit/). Make the one-day protection rule clear to players before changing it. For a future evaluation, compare delayed recall, overdue queue age, retries, return rates on days 1, 7 and 30, and the frequency of capped or held rewards using aggregate counts. No analytics were added.

## Remaining verification

Check real timezone changes, midnight and daylight-saving transitions, legacy backup upgrades including matching IDs with changed mission definitions, long offline practice followed by sync, audio completion on a phone, warm-up timing after backgrounding and disabled campaign content before enabling it. No production frequency or individual cause of a reward hold was established.
