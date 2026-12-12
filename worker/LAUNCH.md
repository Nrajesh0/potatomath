# Account and weekly league launch checks

Keep the league off for public users during validation. Use separate test accounts and a staging database. Developer and Play apps that point at the same Firebase project and database share real accounts, balances and standings.

## Account behavior to verify on two phones

| Scenario | Expected outcome |
| --- | --- |
| Fresh install, practice offline, first sign-in as A | The initial offline save becomes A’s. If both saves have progress and differ, review the conflict choices before continuing. |
| A signs out with pending edits | The device retains A’s save. Signing out does not guarantee an upload. Guest mode cannot read A’s progress. |
| Guest plays, then A signs back in | A resumes their own save. Later guest play stays in the guest slot. |
| B signs in on the same device | B starts fresh or restores B’s own cloud save. A’s profile, purchases, equipped items and history must not appear. |
| Network drops during backup or a second device changes the backup during a conflict | Retry sync. A stale version must not replace a more recent backup. Confirm all three conflict choices separately using disposable saves. |
| Fresh phone signs in | Check progression, equipped items, settings, notebook, quests, missions, sessions and balances. Compare a repeated sync to the first one. |
| Register by email, verify, reset password, sign in with Google | Confirm actual email delivery, token refresh and cancellation behavior, including returning from the email app. Check Play signing certificates on a Play-installed build. |
| Delete A while B and a separate guest have progress | Confirm recent sign-in. Preserve the guest unless explicitly replacing it. Verify deletion, including any queued work, on the server and reopen B after restarting. Test both local erase and local retention. |

Merge combines records and takes the higher value for several lifetime counters. Two independently played device saves can have more combined history than the merged XP total. Check offline changes before discarding either save. A zero miss count records a notebook deletion until a newer miss reopens it. Deploy the updated Firestore rules before distributing this client. Older clients may reopen deleted entries.

## Ranking and rewards

Use Stats → Leaderboard → Play ranked sprint. The account needs a verified email and a synced profile. Only the explicit 60-second medium mixed sprint contributes. Pausing or backgrounding an active run ends ranking. Starting another ranked sprint on the same account replaces the outstanding challenge. Local practice and league XP are separate.

The Worker assigns the week at issue time. Weeks start Monday at 00:00 UTC. It accepts answers 60 to 90 seconds after issue and checks the ordered question IDs, timing bounds and answers. Each correct answer earns 7 XP, plus 2 per step in the longest correct streak and 25 bonus XP for at least 90% accuracy across at least 8 attempts. The highest number correct in one sprint determines the division for that week. A promotion moves the whole week’s score.

| Bronze | Silver | Gold |
| --- | --- | --- |
| 1–19 | 20–39 | 40+ |

Rank by weekly XP, then best pace, then descending Firestore document ID. The global view has no separate prize. Each division pays its top three 300 coins and 15 gems, 200 and 10, or 100 and 5. The Monday job runs at minute 10 each hour UTC and retries unfinished divisions. A transaction commits each division’s payouts and settlement marker together. Winners see their prior-week receipt on the board. Sync to refresh the wallet.

## Rollout

1. Run the Android tests and the Worker build and tests. Run firestore.test.js against the Firestore emulator with @firebase/rules-unit-testing and firebase installed. Confirm the owner-only records, bounded leaderboard queries and server-only writes.
2. Deploy firestore.rules and firestore.indexes.json to the named database configured in firebase.json. Wait for both new indexes to be ready. Verify the app and Worker use the same project and database. Confirm the Worker service account, Auth providers, Play signing certificates and scheduled triggers in staging.
3. Enable WEEKLY_LEAGUE_ENABLED in the staging Worker and deploy. Enable the Firebase Remote Config boolean weekly_leaderboard_enabled for the test build only. Older clients must stay off. The app caches Remote Config for an hour. Verify the preview, sign-in prompt, verified-email check and live board separately.
4. Use two devices to test completed, paused, interrupted, repeated and concurrent runs. Verify division promotion, a zero score, a Sunday run submitted on Monday, all nine payouts and a second settlement run. Check a deleted player and a winner with pending offline earnings. Verify the next sync never duplicates a prize.
5. Before opening to everyone, check Play Data safety, public nickname moderation, quotas and abuse monitoring. Server grading cannot prove that a human solved a question. Consider app attestation and review unusually fast runs before offering higher-value prizes.
6. Enable the production Worker first and the app flag last. For a normal shutdown, hide the app entry first and leave the Worker on through the last payout. Disabling the Worker immediately also stops settlement. Check league_settlements for all three markers on Monday. If missing, investigate scheduled logs and retry settlement before the next week starts.
