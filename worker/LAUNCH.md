# Account, checkout and weekly league launch checks

Keep the league off for public users during validation. Use separate test accounts and a staging database. Developer and Play apps that point at the same Firebase project and database share real accounts, balances and standings.

## Android and Worker release order

Use the [integration checklist](../audits/14-integration.md#live-evidence-and-next-release) before publishing Android. Land the reviewed backend and rules on main before the version bump. Merging Worker source, package, lockfile, TypeScript, Wrangler or revision helper changes into protected main triggers the [production workflow](../.github/workflows/worker.yml) automatically after backend tests and any required Firestore deployment. Review deployment code before merging. Android publication waits for the Worker when both change together. App-only, test-only and documentation-only changes leave the Worker alone. The manual Worker workflow still defaults to building only. For recovery after a superseded commit, first verify the current deployment and then run it on main with deployment enabled if needed. Confirm the active version, traffic allocation and runtime flags.

The GitHub build uses the package deployment script to embed a Worker source fingerprint. A plain Wrangler build without this definition cannot satisfy the release check. From the matching checkout, `python3 worker/revision.py verify` performs a read-only health and fingerprint check. If it fails, check the deployed source, endpoint and traffic split before retrying. Do not rerun a production deployment blindly after a post-activation failure. Check Cloudflare for the active version first. If necessary, restore a known compatible version while preserving current bindings and pending work.

## Wallet reward recovery

Publish the Firestore rules to the configured database first, then deploy the Worker, then release Android. Older backups can omit `masteryEarned`. New Android builds write it to both regular and staged mistake records. Rolling the rules back while these builds are active can block backup writes.

On a demo account, master a question, miss it again before syncing and verify the notebook still shows the miss. Sync twice and verify one 10-coin credit. Submit two copies of a daily claim with different event IDs and verify the second ledger row has zero value and status `DUPLICATE_IGNORED`. Verify a refund shortfall is still visible and that an invalid session stays held.

Wallet sync examines up to 20 held events per transaction, continuing on later wallet requests. It can clear a duplicate backed by a claim and credit a previously held mastery after evidence arrives. Confirm that the active backup, ledger, claim and totals agree. Older migration rows and some older bonus rows lack the original requested amount. Leave those ambiguous totals intact. Never infer a payout from the profile’s last hold reason. New migration rows record the difference separately in `migrationAdjustedCoins` and `migrationAdjustedGems`.

## Independent launch controls

Ship the updated Android code and deploy the tested Worker before enabling either control. Keep both new Firebase Remote Config booleans false by default and target only the intended test build initially. Leave the old keys off for older clients. Foreground clients refresh on start, reconnection and about every 7½ minutes with a 15-minute expiry. A missing, expired or failed configuration closes new starts. Remote changes take time to reach users.

| Feature | Enable after testing | Pause |
| --- | --- | --- |
| Coin and gem checkout | Complete the protocol 2 checks below, then target `play_checkout_v4_enabled` only to tested protocol 2 Play builds. | Set the flag false. For an urgent stop also deactivate sales in Play. Keep fulfillment, refunds and reconciliation running. |
| Weekly leaderboard | Set Worker `WEEKLY_LEAGUE_ENABLED` to the string `true`, verify the deployment, then enable `weekly_league_v2_enabled`. | Set the Firebase flag false and the Worker variable to `draining`. Verify the final payouts before setting the Worker to `false`. |

Keep the deployed Worker setting consistent with wrangler.toml across deployments. Draining blocks new runs but accepts valid outstanding submissions and settles prizes. Emergency `false` stops all three. A second phone cannot replace an unfinished ranked sprint for its 90-second submission window. Abandoning a run may require waiting for that window to expire.

## Play order recovery and release

1. Keep v2 and v3 disabled. Leave v4 off until the protocol 2 checklist passes. Steps 2 and 3 apply only to installations already using RTDN. Skip them for the current subscription-free deployment. Deploy the Worker and its updated cron configuration together before inviting testers. Keep the verification and refund routes online during a sales pause.
2. Use [Google Play real-time developer notifications](https://developer.android.com/google/play/billing/rtdn-reference) with one-time product events enabled for this package. Configure a dedicated [Pub/Sub pull subscription](https://docs.cloud.google.com/pubsub/docs/reference/rest/v1/projects.subscriptions/pull). Give the Worker service account subscriber access on that subscription. Set the Worker variable `PLAY_RTDN_SUBSCRIPTION` to its resource name, e.g. `projects/PROJECT_ID/subscriptions/SUBSCRIPTION_ID`. Configure dead lettering and alert on undelivered messages, repeated deferrals and dead letters. Keep the subscription isolated from unrelated consumers.
3. Send a Play test notification and confirm acknowledgement. Check `billing_jobs/play_notifications.checkedMillis` advances. The Android client checks the Worker's readiness on reconciliation. A missing subscription or no successful pull in the last 15 minutes pauses new sales at the next check. A healthy empty pull alone cannot prove Play is publishing. Confirm with an actual license-test order before public rollout.
4. On the corrected app, complete account sync before checkout. Reconciliation registers the account digest in `play_accounts`. Test a pending approval with the phone force-stopped, including a lost initial callback. Verify a single credit, delivery and restore after restart. Test a decline, a delayed duplicate and a lost confirmation. Unknown account bindings are deferred for investigation. Historical pending rows from before deployment enter the polling queue when next observed by reconciliation. Check for outstanding legacy orders before rollout.
5. The payment cron runs every minute. With the subscription configured there are 12 pending sweeps, 12 notification pulls, 12 refund retry sweeps, 4 void scans and 20 delivery sweeps per hour. Each pull or pending sweep takes up to two orders. Delivery sweeps take three. The immediate purchase path runs independently. These are batch limits, not throughput guarantees. Compare peak traffic and recovery time with those limits before expanding the cohort.
6. Monitor `play_pending_jobs`, `play_delivery_jobs`, `play_refund_retry_jobs` and the `billing_jobs/voided_play_purchases` cursor. Alert on any `needsReview`, delivery older than one hour, a growing subscription backlog or two missed void scans. Check retries against Play before changing balances. Test a multi-page backlog and a restart while paging. Confirm account deletion removes the mapping and jobs.

Use Play license testers on the closed track. Verify a live localized price, one server credit, consumption and restoration on a second phone for each SKU. The Android and Worker catalogs agree on the following grants.

| Product | Coins | Gems |
| --- | ---: | ---: |
| pack_bundle_starter | 2000 | 50 |
| pack_gems_starter | 0 | 80 |
| pack_gems_scholar | 0 | 220 |
| pack_gems_sovereign | 0 | 550 |
| pack_coins_treasury | 5000 | 0 |

Also exercise cancellation, pending approval, a lost reply, account switching, partial and full refunds, and refunds after spending. Verify closing checkout hides new offers while earlier orders can finish. Verify developer APKs cannot open Play checkout. Update public availability text when each feature launches.

## One active installation per account

Deploy the new Worker with the claimDevice endpoint and the updated Firestore rules before distributing the Android update. Test on disposable accounts first. A new client needs both services. Keep the Worker and rules in place if the app rollout pauses. Reverting either can remove protection or strand registered users. Until a UID first registers, older clients continue to use the legacy path. Retire unsupported builds before general availability.

The first successful claim creates a Worker-managed device_sessions record. Android keeps a random installation key per account in private storage. The Worker stores its digest and checks the key and Firebase sign-in time in transactions. Firestore checks the active sign-in time on account access. Firebase timestamps have second precision, so the Worker rejects transfers with identical or older sign-in times. This is an app session policy, not Firebase-wide credential revocation. Sign out locally whenever needed. The last installation stays reserved, so another installation still asks for confirmation, even after offline sign-out. Developer and Play installs on one phone count separately.

| Check | Expected outcome |
| --- | --- |
| Start a transfer, then cancel | Current phone stays active. New phone returns to Guest without claiming that save or syncing. |
| Confirm on a new phone | New phone checks the backup. Old phone signs out on a server-confirmed marker change. No access to the old phone is needed. |
| Original phone is offline | It can practice locally. Its older session cannot upload after the switch. On reconnect it returns to Guest and explains where the save remains. |
| Return to the original phone | Sign in again, confirm transfer and review divergent saves. Offline changes are not automatically copied from the displaced phone. |
| Two transfers overlap, network fails, or confirmation expires | A stale confirmation cannot supersede a newer switch. Retry checks ownership first. Sign in again if asked. |
| Reauthenticate to delete | Only the active installation can refresh its sign-in time without a new takeover. Purge removes the device marker along with the deletion job. |

## Account behavior to verify on two phones

| Scenario | Expected outcome |
| --- | --- |
| Fresh install, practice offline, first sign-in as A | Review level, XP, balances, streak and companion count. Keep separate is the primary action. Cancel before transfer and verify both phones are unchanged. Test both choices with fresh installs. |
| A signs out with pending edits | Interrupt Sync and sign out and verify A remains signed in. Sign out anyway retains unsynced edits locally. Guest mode cannot read A’s progress. |
| Keep Guest progress separate | After sign-out the Guest save is still there. It stays local and later logins do not offer it again. Test deletion with and without explicit Guest replacement. |
| Move Guest progress | The local save becomes the account’s only after device approval. No independent Guest copy remains. Repeat with a new Guest and B after restarting. Hide Move for established accounts, purchases and ineligible test saves. |
| Guest plays, then A signs back in | A resumes their own save. Later guest play stays in the guest slot. |
| B signs in on the same device | B starts fresh or restores B’s own cloud save. A’s profile, purchases, equipped items and history must not appear. |
| Network drops during backup or a second device changes the backup during a conflict | Retry sync. A stale version must not replace a more recent backup. Confirm all three conflict choices separately using disposable saves. |
| Fresh phone signs in | Check progression, equipped items, settings, notebook, quests, missions, sessions and balances. Compare a repeated sync to the first one. |
| Register by email, verify, reset password, sign in with Google | Confirm actual email delivery, token refresh and cancellation behavior, including returning from the email app. Check Play signing certificates on a Play-installed build. |
| Delete A while B and a separate guest have progress | Confirm recent sign-in. Preserve the guest unless explicitly replacing it. Verify deletion, including any queued work, on the server and reopen B after restarting. Test both local erase and local retention. |

Merge combines records and takes the higher value for several lifetime counters. Two independently played device saves can have more combined history than the merged XP total. Check offline changes before discarding either save. A zero miss count records a notebook deletion until a newer miss reopens it. Deploy the updated Firestore rules before distributing this client. Older clients may reopen deleted entries.

## Ranking and rewards

See the [purchase and league review](../PLAY_LEAGUE_REVIEW.md) for launch gates. Deploy the updated Worker before sending hashed Play identifiers from the new Android client. Older Workers expect raw account IDs. Do not deploy the historical functions directory alongside the Worker.

Standings require the active verified account. Test all four filters and repeat visits. A visible board refreshes about once a minute. The Worker shares the first 50 scores per week and filter within one running instance for up to 60 seconds. Personal entries and prize receipts are fetched separately. Draining also closes standings reads.

Use Stats → Leaderboard → Play ranked sprint. The account needs a verified email and a synced profile. Only the explicit 60-second medium mixed sprint contributes. Pausing or backgrounding an active run ends ranking. A second start waits until the first submission completes or its 90-second window expires. Local practice and league XP are separate.

The Worker assigns the week at issue time. Weeks start Monday at 00:00 UTC. It accepts answers 60 to 90 seconds after issue and checks the ordered question IDs, timing bounds and answers. Each correct answer earns 7 XP, plus 2 per step in the longest correct streak and 25 bonus XP for at least 90% accuracy across at least 8 attempts. The highest number correct in one sprint determines the division for that week. A promotion moves the whole week’s score.

| Bronze | Silver | Gold |
| --- | --- | --- |
| 1–19 | 20–39 | 40+ |

Rank by weekly XP, then best pace, then descending Firestore document ID. The global view has no separate prize. Each division pays its top three 300 coins and 15 gems, 200 and 10, or 100 and 5. The Monday job runs at minute 10 each hour UTC. The six-hour job also retries unfinished divisions for the previous week. A transaction commits each division’s payouts and settlement marker together. Winners see their prior-week receipt on the board. Sync to refresh the wallet.

## Rollout

1. Run the Android tests and the Worker build and tests. Run firestore.test.js against the Firestore emulator with @firebase/rules-unit-testing and firebase installed. Confirm that even the owner cannot read pending tokens or leaderboard documents directly. Check the authenticated readStandings response for generated aliases and a private prize receipt.
2. Deploy firestore.rules and firestore.indexes.json to the named database configured in firebase.json. Wait for both new indexes to be ready. Verify the app and Worker use the same project and database. Confirm the Worker service account, Auth providers, Play signing certificates and scheduled triggers in staging.
3. Apply the weekly controls above to an isolated test environment. Verify preview, sign-in, email verification, ranked entry and live standings. Test a second start while another phone is playing.
4. Use two devices to test completed, paused, interrupted, repeated and concurrent runs. Verify division promotion, a zero score, a Sunday run submitted on Monday, all nine payouts and a second settlement run. Check a deleted player and a winner with pending offline earnings. Verify the next sync never duplicates a prize.
5. Before opening to everyone, check Play Data safety, public nickname moderation, quotas and abuse monitoring. Server grading cannot prove that a human solved a question. Consider app attestation and review unusually fast runs before offering higher-value prizes.
6. Check league_settlements for all three markers on Monday. If any are missing, review scheduled logs and verify the six-hour recovery pass before the next week starts.

## Closed testing only

Use the Firebase developer testing instructions below. TESTER_COIN_UIDS remains a fallback for accounts without a Firebase tester document. Unapproved grants are held and replaying the same event after approval does not release them. Approved accounts can repeatedly add test coins. Use separate test accounts because the wallet and inventory also sync to the Play package.

Before public release, review enabled dev_testers documents and remove TESTER_COIN_UIDS, verify new grants receive no credit, disable signed-in developer grants and review test balances and inventory. Disabling grants does not remove earlier credits.

## Inventory transition from Android 1.1.12

Treat this change as a coordinated migration. Do not deploy the stricter rules on their own. Older clients submit their own inventory, stars and freeze counts. Their writes may be denied after enforcement. New clients depend on the new Worker to persist purchases. An old Worker paired with the new client can lose unlocks on restore.

1. In staging, use disposable UIDs with a copy of the old client and a new build. Run the rules suite on the demo database and test the Room 22 to 23 upgrade on a copy of a tester save. The Room version is independent of the Android version code.
2. Verify the developer signing secret matches the installed APK. The release job now stops if DEV_KEYSTORE_BASE64 is missing. A newly generated key would break updates.
3. Verify the new Worker first in staging. Use TESTER_COIN_UIDS only for approved testers. The same list authorizes developer inventory uploads. These are stored in testerRewardIds and only restored by developer builds. The old unlockedRewardIds list is preserved. Do not classify historical mixed grants automatically. Existing developer coins still share the account wallet.
4. Exercise Guest transfer, buying a companion offline, using its bonus, then syncing and restoring to another installation. Check that a lost reply, a repeated wallet batch and a stale backup cannot grant another entitlement. Confirm a direct inventory edit fails. Check an old device cannot reclaim a revoked item. Verify that new preview equipment stays out of Play even if the shared profile references it.
5. Before enabling enforcement on the shared project, coordinate a tester update and verify pending old saves have synced. Roll forward the Worker, Android clients and then rules. Retain the previous release artifacts. If recovery is necessary, freeze new spending and review already accepted ledger events before rollback. Do not silently discard a phone's pending progress.
6. Confirm refund-only debt is repaid by practice without an empty return-items dialog. Inspect needsReview records in play_delivery_jobs and play_refund_retry_jobs when Play reports a gone or repeatedly missing order. Resolve against Play order history before changing balances.

Keep checkout and ranked competitions closed through the above checks. Local gameplay statistics and legacy migration inputs remain partly client supplied. Bounds and duplicate-claim checks do not prove offline gameplay took place. A competitive mode should use server-issued challenges. No historical migration for Room versions before 7 has been inferred without an actual schema.

## Potato Rivals private testing

Only the owner-approved accounts may play. Keep the roster in the Worker secret. Never add testers without explicit approval. Previous sync investigations, developer builds and `TESTER_COIN_UIDS` grant no multiplayer access. Set `RIVALS_ACCESS = "closed"` to suspend testing.

The Worker accepts only the exact private setting plus a separate `RIVALS_ROSTER` secret containing a JSON object mapping approved Firebase UIDs to unique six-digit friend codes. The base secret must contain exactly two accounts. The optional RIVALS_THIRD, RIVALS_FOURTH and RIVALS_FIFTH secrets each hold one additional approved UID and a six-digit code separated by a colon. Delete the corresponding secret to revoke a slot. A duplicate UID or malformed entry cannot expand access. Code collisions advance to the next free number. Never put actual IDs, codes, or tokens in this repository. A code identifies a peer within that roster. It cannot grant access. There is no open matchmaking or public setting.

Protocol 2 requires Android 1.1.14 on both devices. Older builds receive a disabled response. The first eligible request migrates legacy friendships, pending requests and device registrations and retires the old room. Finish any active round before deployment. Once migrated, suspend access before any rollback to a legacy Worker to avoid creating two independent rooms.

Invites last 90 seconds. Joining starts a 30-second ready check. Both players confirm within 12 seconds of one another, followed by a five-second countdown. Choose 30, 60 or 90 seconds. Sprint scores +2/−1 and Accuracy scores +2/−3. The server issues four questions at a time and accepts overlapping answer batches by absolute index until the deadline. Weekly rankings never include duels. To test daily rewards set the Worker override RIVALS_REWARDS=true with RIVALS_ACCESS=private and the existing approved roster. Both devices must confirm readiness on 1.1.18 or newer. Both must finish with at least three correct answers. First daily duel gives 30 profile XP and 20 coins, the next two give 10 XP and 5 coins each. Winners receive 5 additional XP on each rewarded duel. Each player can earn up to 65 XP and 30 coins per UTC day. Playing together on three qualifying days earns the weekly Duo badge. Finished matches settle on a player refresh, before a new invite, or on the ten-minute scheduled sweep. A switch of the active device observed during play ends the match without rewards. Preserve the closed leaderboard switches when deploying. Check mobile latency and Firestore volume before any expansion.

Worker-only collections hold the pair link and preferences (rivals_links), active invitation (rivals_invites), round (rivals_matches), last 12 duels within 30 days (rivals_history), pair pointers and recent activity (rivals_players), and active installation registrations (rivals_devices). Results appear directly for two minutes and remain accessible through history. A six-hour sweep removes expired records and registrations unused for 30 days. Account deletion locks access first and retries Rivals cleanup before completing erasure. Remove deleted accounts from the separately managed approval list.

To retire the trial, close access and verify disabled responses, remove the secret and clear the above test collections and any legacy private_rivals/room after retention review. Perform this cleanup before replacing the approved pair. Closing access alone preserves friendships and preferences.

After explicit authorization, verify with two disposable accounts and a third unlisted account in staging. Check both package names, verified sign-in, invite rejection and cancellation, duplicate answers, expired invites, background and foreground delivery, offline reconnect, device takeover, deletion and revocation. Verify FCM permission for the Worker identity, token rotation and denied Android notification permission on a physical device. Recheck that the old account receives no visible alerts after a switch. Keep the test closed if any of these checks fail.

## Closed league

Disable both Firebase flags and set WEEKLY_LEAGUE_ENABLED to draining for outstanding sprints. After 90 seconds deploy the closed defaults. To finish the last active week without reopening any leaderboard endpoints, retain the LEAGUE_FINAL_WEEK override with the closing UTC week number through the next week. This enables legacy settlement during that following week. Due Potato League groups also drain hourly while closed, two at a time. Preserve the reward policy that was active at closure. Clear this override on reopening.

## Group scoring

A player who reaches the weekly target qualifies to climb, even if participation changes. From ten scoring players, the top quarter also qualifies. A target protects against demotion. Ties use best sprint pace followed by the order in which the Worker accepted the score. Legacy scores with no sequence keep their seat order. Prize payouts require at least three human players with 100 XP each and the reward switches enabled. Practice is capped at 2,000 XP per UTC day played. Sprints have a separate 1,000 XP cap per UTC submission day. Same-installation practice can use one of the last eight verified sign-in tickets within its original interval and current week. Leaving invalidates those tickets.

## Potato League trial in 1.1.16

When reopening for mixed versions, the rollout uses Cloudflare overrides `--var WEEKLY_LEAGUE_ENABLED:true --var POTATO_LEAGUE_ENABLED:trial --var LEAGUE_SIMULATED_PLAYERS:true`. Preserve these overrides on redeploy during the trial. Enable potato_league_v3_enabled for both packages. Builds before 27 ignore it. Build 27 uses suggestions and build 28 adds custom nickname entry. The Worker accepts both sprint protocols, routes scores using the stored ticket and disables group payouts and demotion. Play keeps legacy standings. The coordinated transition below applies to full rollout.

Wait for distribution on both builds and a coordinated Monday UTC transition before retiring legacy sprints. The existing live weekly switch was enabled with a Cloudflare override. Preserve its value, all other bindings and both private Rivals secrets when staging a Worker. The checked-in defaults deliberately close all league entry.

1. Confirm 1.1.16 is installed on both packages. Check the legacy league, real-time flag updates and manual refresh. Verify an unlisted account cannot access Rivals.
2. Test the new group mode on a demo database. Set Worker strings WEEKLY_LEAGUE_ENABLED and POTATO_LEAGUE_ENABLED to true. Set LEAGUE_GROUP_SIZE to 20. For closed testing only, opt in to LEAGUE_SIMULATED_PLAYERS. Keep LEAGUE_DEMOTION false. LEAGUE_REWARDS enables actual coin and gem payments. Verify reward eligibility before enabling. Policies are captured at group creation and may be disabled before settlement. Simulations can be removed immediately. The app displays the change on its next fetch.
3. For the shared switch, drain legacy sprint starts at the end of the week, allow 90 seconds for submissions and verify previous prizes. Use the verified Worker variables above. Keep weekly_league_v2_enabled true and publish potato_league_v3_enabled as a Firebase boolean for 1.1.16 and newer. Older clients cannot start a legacy sprint while group scoring is active. Never run both payout systems on the same week. Avoid reverting to legacy scoring midweek.
4. Use Home or Stats → Leaderboard to opt in. Verify guest transfers grant no XP. Verify the group with and without fillers, one payout per eligible human, account removal, duplicate sync and device handoff. A player who leaves forfeits this week's score and can rejoin next week. Only new eligible activity synced before reset qualifies. Server-issued sprints have their own submission window.
5. At reset, the first two minutes allow outstanding sprints to finish. The existing ten-minute deletion tick also settles up to two due groups. Opening the league can settle a pending group. Watch due groups, wallet receipts and deletion retries before expanding. Keep group mode and payout controls in place until settlement finishes. To pause, disable the Firebase group flag and use the weekly draining state before shutting down.

## Optional Android update prompt

Only builds containing the startup prompt can display it. In Firebase Remote Config,
set the numeric target to the Android versionCode available to the intended testers
on Google Play. Confirm the Play rollout first. A GitHub release alone does not
make the update available in Google Play.

| Parameter | Type | Default | Purpose |
| --- | --- | --- | --- |
| update_play_version_code | Number | 0 | Prompt older Play builds |
| update_dev_version_code | Number | 0 | Prompt older developer builds |
| update_title | String | empty | Optional heading, up to 60 characters |
| update_message | String | empty | Optional release notes, up to 240 characters |
| update_reminder_hours | Number | 24 | Interval for the same target, bounded to 24–720 hours |

Publish zero for either target to turn it off. “Open Google Play” opens the
com.byrj.potato listing in both editions. The developer edition has its own package and stays
installed separately. “Skip this version” suppresses that target code on this installation.
“Maybe later” keeps the reminder interval.
The prompt uses the existing config refresh
and is limited to the first few seconds on Home. No Worker deployment is needed.

## Public gift codes

Deploy the Worker before distributing the Android update. Confirm its source fingerprint.
No offer is active by default. In the Firebase console, choose the same named Firestore
database as the Worker and create a top-level collection called `redeem_codes`. Use the
uppercase code as the document ID, for example `LAUNCH-2027`. Use 4–24 ASCII letters,
digits or hyphens. Reserve FRENCHFRIES, GETFREYA and all GETLIMITED codes for developer
builds. Add future developer codes to the server exclusion list and its tests first.

| Field | Firestore type | Example or limit |
| --- | --- | --- |
| enabled | boolean | Start with false and enable after review |
| startsAt | timestamp | First eligible instant |
| expiresAt | timestamp | First ineligible instant |
| maxClaims | number | 1 for a single-use gift or 100 for the first 100 accounts, up to 1,000,000 |
| claimedCount | number | Set to 0 only at creation, then let the Worker manage it |
| coins | number | 500, allowed range 0–99,999 |
| gems | number | 10, allowed range 0–9,999 |
| itemId | string, optional | One approved permanent item |

Enter whole numbers. Include both currency fields even for an item-only gift. At least one
reward must be present. Allowed items are `mascot_mochi`, `mascot_kibo`, `mascot_astro`,
`mascot_bloop`, `hat_headphones`, `hat_beanie`, `hat_visor`, `hat_halo` and `hat_crown`.
An already owned item alone consumes no slot. A mixed offer still credits its currency.
Existing refund debt can reduce the visible increase.

To pause a giveaway, edit only `enabled`. Preserve the counter and use a fresh document ID
for each new promotion. A verified account can claim each code once across devices. A limit
per account cannot prevent one person from using several accounts. Use random single-use
codes for private giveaways. Keep these gifts free.

Test on staging with two accounts via Settings → Redeem Code. Confirm guests reach sign-in,
unverified users reach email verification, and a developer code returns the generic invalid
message without a hold. Retry a valid claim after reconnecting, then sync on another device.
Check one PUBLIC_PROMO entry under the recipient's currency_events and one count increment.
The receipt in claimed_rewards and the event are removed with the account. The anonymous
campaign count remains. App clients have no direct access to campaign documents or receipts.

## Gift Inbox

After the Worker and app update, open the app's named database in Firebase Console.
Add a **top-level** collection called `global_gifts` alongside `users`. Create one
document per gift with a unique ID, for example `launch_2027`. Use 1–64 letters,
digits, underscores or hyphens. Never reuse an ID. A receipt follows the ID even if
the campaign is edited, disabled or recreated.

| Field | Firestore type | Example |
| --- | --- | --- |
| enabled | boolean | false until reviewed, then true |
| title | string | Welcome to Potato Math! (80 characters maximum) |
| message | string | Thanks for joining us at launch. (optional, up to 400 characters) |
| delivery | string | `auto` for immediate credit on inbox check or `claim` for a button |
| audience | string | `all` for all verified signed-in accounts |
| startsAt | timestamp | Start date and time, inclusive |
| expiresAt | timestamp | End date and time, exclusive |
| coins | number | 500 |
| gems | number | 10 |
| itemId | string | Optional, for example `hat_beanie` |

Use the same item list and whole-number reward limits as public codes. For an item-only gift,
set both currencies to 0. An already owned item consumes no slot on its own. With a mixed gift
the player receives the currency and any new item. Existing refund debt may reduce spendable funds.

**Audience options**

- `selected` requires a `uids` array of exact Firebase Authentication UID strings. Use this for compensation.
- `testers` uses the Worker's developer allowlist. For ordinary recipients use `selected` to avoid granting tester privileges.
- `existing` and `new` compare the server creation time of the account's first Firestore save against
  `startsAt` or an optional `cutoff` timestamp. Existing means before the cutoff. New includes the cutoff.
  This measures cloud saves, not installs or Authentication signup dates.

Leave both counters out for everyone to receive a gift. To limit a giveaway, add both
`maxClaims` (whole number from 1 to 1,000,000) and `claimedCount` (number initially 0).
Never reset the counter. Disable expired campaigns to stay within 50 enabled documents,
including scheduled gifts. More than 50 prevents the inbox from loading until corrected.

Test with a fresh ID and `selected` containing your own UID. Sign in, verify email and sync,
then open Settings → Gift Inbox. Check the reward after a second refresh. For launch, use a
new ID, set the intended audience and dates, and enable it. Set `enabled` to false to pause.
Previously delivered rewards stay in place. Avoid changing rewards mid-campaign.

Automatic gifts are delivered on an eligible online inbox check during the active window.
The app checks Home and Settings after sync and about every five minutes while in the foreground.
Opening or refreshing the inbox requests a check immediately when ready. An account that never
connects during the window receives nothing. There is no push notification or bulk offline credit.
Received cards remain visible during the window. Account deletion removes personal claims and
wallet events. Capped campaign totals remain. Review an individual delivery under
`users/{uid}/currency_events/inbox_gift_{documentId}`. No client may read campaign targeting data directly.

## Firebase developer testing

Deploy the updated Worker before testing the new codes. Use the same named Firestore database as the app.
Both collections are top-level, private and managed in Firebase Console. No codes or tester UIDs belong in Git.

### Tester accounts

In Authentication → Users, copy the exact UID. Create `dev_testers/{uid}` with boolean fields.

| Field | Purpose |
| --- | --- |
| enabled | Master switch, including eligibility for tester inbox campaigns |
| allowTestCoins | Accept FRENCHFRIES coin credits during cloud sync |
| allowDevCharacters | Accept legacy tester uploads and DEV- character unlocks |
| allowTestGems | Allow TESTGEMS to credit 100 gems on each new request |

A document overrides the entire legacy entry. Missing flags are false. **To revoke access, set enabled to false.**
Deleting a document restores the Cloudflare TESTER_COIN_UIDS fallback for listed UIDs, which allows
coins and characters only. Legacy guest codes, Freya's original timing rules and local previews are unchanged.
Revocation blocks future server grants and bonuses. It does not claw back earlier currency or wipe offline saves.
Test currency shares the account wallet with Play. Use dedicated accounts. These permissions do not grant Rivals access.

### Developer-only characters

For Rune, use [the tester example](rune.example.json) at `dev_characters/mascot_dev_rune`. Set a unique code before enabling the grant. It includes the ten Shadow Keeper rewards and a 1.25 session coin multiplier.

For Rei, use [the tester example](rei.example.json) at `dev_characters/mascot_dev_rei`. Set a unique code on the server before activation. The document grants Dot with Rei, ten items and a 1.25 session coin multiplier.

For Vespa, use [the example document](vespa.example.json) at `dev_characters/mascot_dev_vespa`. Choose a unique redeem code before enabling the document. Only approved character testers can redeem it. The example grants all ten items and a 1.25 session coin multiplier. Pushing this file does not create a live grant.

In `dev_characters`, create a document whose ID matches a character bundled in the developer app.
For example, a future Luna build could use `mascot_dev_luna` with these fields.

| Field | Type | Example |
| --- | --- | --- |
| enabled | boolean | true |
| testerOnly | boolean | true |
| redeemCode | string | DEV-LUNA |
| coinMultiplier | number | 1.25 |
| includedItems | array of strings | hat_dev_luna, theme_dev_moon |

Use a unique uppercase DEV- code of 5–24 letters, digits and hyphens. Duplicate codes fail closed.
Use lowercase letters, digits and underscores after mascot_dev_ (1–40 characters).
Optional gear IDs start with hat_dev_, fx_dev_, color_dev_, theme_dev_ or title_dev_
and have 1–48 suffix characters. Include up to 30 items. The multiplier defaults to 1 and supports
1 through 2 for session coins. A tester can register up to 30 distinct developer characters.
Use a new permanent ID per character. Never put preview IDs in public price tables.

Bundle new characters and gear inside the developer-only catalog block, following Akari.
Art, rendering, names and custom mechanics still require app changes. Sign in, finish sync, then
enter the code under Settings → Developer Code. Open Studio to equip the character. Sync Now
refreshes grants after edits. Disabled kits disappear on a full restore and lose server bonuses
immediately. Redeeming a code before installing the matching build saves the grant for later.
Rotating a code leaves existing grants intact. To pause the kit, turn off enabled.
Built-in FRENCHFRIES, GETFREYA and GETLIMITED codes use their existing path.
Public giveaway codes cannot use the DEV- prefix or TESTGEMS.

## 1.1.66 recovery-only alternative (not enabled)

Do not enable sales as part of this change. The existing v3 switch is for older apps only. Keep it false. The owner dashboard legacy checkout switch is not the v4 control.

- Without RTDN the default is closed. Keep PLAY_ORDER_LOOKUP and PLAY_RECOVERY_CHECKOUT unset and Firebase play_checkout_v4_enabled false. No additional cron, service, Pub/Sub or billing plan is required. The existing refund scan must finish within 45 minutes. Its cursor substitutes for the notification heartbeat read in explicit recovery mode. It does not prove all callbacks were received.
- Before a separately authorized trial, verify Android Publisher Orders API permissions and test lookup independently of sales. PLAY_ORDER_LOOKUP=true allows a signed-in active device to request an order by GPA number, up to three valid requests per account per 15 minutes. The server obtains the SKU and token from Play, checks the token against Play again, requires the signed-in account, then uses the common credit and consumption transaction. Do not log customer receipts. Protect support records as private data.
- Only after testing, a separate PLAY_RECOVERY_CHECKOUT=true and v4 Remote Config targeting the tested Play cohort can allow new sales without RTDN. The app requests recoveryProtocol 2. Old clients cannot use this readiness path. A configured RTDN subscription still requires a fresh heartbeat. Keep the v4 flag off until the signed Play tests pass. A public client flag is not server authorization.
- Verify all five packs on the Play track with license test instruments. Exercise pending approval, lost callback, force-stop, offline and account-switch cases, repeated recovery, consumed orders, cancellations, partial and full refunds, and second-device sync. Check balances and the delivery retry queue. Recheck both Play price and wallet after every attempt.
- If Play completes an order that never reached the server, delivery may wait for reconnect or manual recovery. Unacknowledged payments may auto-refund after three days. Never grant currency from an order number alone. Stop sales via v4 and the Worker checkout switch, keeping verification, refund jobs and lookup available for prior orders.

### Order history and support in 1.1.66

The Android Store reads up to ten verified receipts from the signed-in owner's receipts collection when they open history or request a page. There is no live listener or scheduled history refresh. The times shown are verification times. Pending transactions come from account reconciliation and can disappear after settlement. For missing records use Google Play order history.

The optional order check displays a verified INR total from the same Google Play lookup, when available. Never substitute today's catalog price for a historical charge. Support email drafts are reviewed locally and can omit the order number. Keep support@potatomath.net monitored for the stated 24-hour first response. Use server records to investigate missing credits, duplicate payments and partial refunds. Never issue currency solely from a message or screenshot.

### Private checkout trial

Testing mode requires recoveryProtocol 2, healthy reconciliation and an exact verified Firebase Gmail address in the private Worker secret PLAY_CHECKOUT_EMAILS. Use comma-separated addresses. Missing, empty or malformed lists close checkout. Case is ignored. Dots and plus tags are significant. Never store real tester addresses in this repository or CI logs. Removing a tester takes effect at the next readiness or launch check in testing mode. Outstanding payments, refunds and receipt recovery stay independent of the sales gate.

This controls checkout in the supported app. It cannot restrict Google Play itself or guarantee which Play account pays. Keep products inactive and both app checkout flags off until license testing is confirmed. Before any separate trial, check the Play billing sheet shows the approved account and a test instrument. Never proceed with a real payment method. Do not enable sales globally.

## Production checkout checklist

- Deploy closed. Missing or unknown PLAY_CHECKOUT_MODE values close sales. Version 1.1.66 speaks protocol 1 and remains recovery-only. Never roll the Worker back to protocol 1 with checkout enabled.
- Keep PLAY_ORDER_LOOKUP independent of sales. Test invalid and valid test receipts. Check potato_commerce_v1 lookup permission and unavailable events. Confirm the owner receives delivery, pending and refund review alerts. Inspect flagged jobs privately. Never retry by hand until Play state, original token ownership, credited amounts and refund history agree. Do not regrant a purchase from email.
- With separate approval set PLAY_CHECKOUT_MODE=testing, configure the private allowlist, confirm a completed scan under 45 minutes old and enable PLAY_RECOVERY_CHECKOUT. Enable v4 only on the new tested Play build. Keep v2 and v3 disabled. Activation exposes Play options regionally. Stop unless the sheet shows a license tester and test instrument.
- Test all five delta rows above, approval, pending to decline and approval, duplicate callback, reconnect, force stop, manual lookup, second device, wrong account rejection, full and quantity refunds, and closure with an offer displayed. Money-only partial adjustments require manual review. Verify support inbox delivery and replies, 24-hour coverage, merchant readiness, Play purchase-history purposes, current policy and website wording. Check quotas before widening access.
- With release approval only, PLAY_CHECKOUT_MODE=public permits verified signed-in accounts without checking the private list. Test mode remains available for rollback. No scheduled jobs are added. Each buy tap adds a rate-limited device-guarded check and one health read. Protocol is a compatibility check. Google Play decides the paying account.
- Emergency stop: set PLAY_CHECKOUT_MODE=closed, disable PLAY_RECOVERY_CHECKOUT and Firebase v4, deactivate affected Play purchase options. Leave lookup, verification, consumption and refund scans running. A launch check can race a switch and a payment sheet already open can complete. Verify a fresh and an already-running client, reconcile outstanding orders and review retry jobs before reopening.
