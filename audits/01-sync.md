# 01 · Accounts and save synchronization

**Ready with limitations for branch review.** The optimized developer build and hosted suites passed. Keep signed upgrade, two-phone and live network behavior unverified. No production rollout was made.

Baseline [1.1.26](https://github.com/Nrajesh0/potatomath/tree/55727b0). The audit covers account startup, local ownership, backup retries, conflict selection, and the interaction between offline practice and Rivals. All examples below use synthetic data.

## Findings

| ID | Severity | Evidence at baseline | Branch change |
| --- | --- | --- | --- |
| S1 | P1 | A legacy checkpoint without a device generation could skip review whenever only the local revision increased. This bypassed the login-time check even when the current login followed the backup. | Require a matching device session. For older checkpoints require a verified active login dating back to the confirmed backup. |
| S2 | P1 | An absent in-memory snapshot sent incremental backup directly to Combine. A quiet phone with changed remote progress took a similar path. Neither went through the durable history check. | Return the existing version-conflict signal. The account ViewModel repeats its owner and backup inspection before selecting a strategy. Wallet-only refreshes retain their existing path. |
| S3 | P1 | A confirmed 100 XP, 15 further practice XP and 10 independently awarded duel XP previously produced 115 via the higher-total rule. The correct total is 125, crossing the 120 XP level boundary. | Record confirmed XP per account. Only add an independently evidenced delta using the current generation, local revision, cloud reward marker, intervening version count and unseen accepted receipts. Recalculate level. Keep wallet reconciliation separate. |
| S4 | P2 | After a player confirmed a choice, the phone could change while remote collections loaded. The merge and upload paths could then use a newer phone profile than the one displayed. | Recheck the selected profile after network reads. Keep the existing atomic Room comparison at replacement and the server version check before commit. |

S2 and S4 are control-flow findings. They do not establish an incident on any specific player's account. The app never persists a permanent preference to overwrite one save with another.

## Comparisons and decisions

- [Anki sync and conflicts](https://docs.ankiweb.net/syncing.html#conflicts) documents automatic reconciliation of compatible work and explicit decisions for incompatible changes. Keep normal verified sync quiet. Ask when conflicting saves cannot be linked confidently, and retain the option to defer.
- [Android offline-first guidance](https://developer.android.com/topic/architecture/data-layer/offline-first) uses a persistent local source for reads. Potato Math keeps Room available to returning players while the device marker is verified. The Worker remains authoritative for grants. Automatic retries currently depend on foreground use, so do not promise background completion after force-stop.
- [Firestore transactions](https://firebase.google.com/docs/firestore/manage-data/transactions) can rerun under contention. Keep currency grants out of client transaction callbacks and use the same server event ID on retries. The local profile and received events are replaced together in Room.
- [Duolingo's outage recovery](https://blog.duolingo.com/protecting-streaks-from-site-issues/) distinguishes unavailable services from lost progress. Keep ordinary connectivity changes in Cloud Sync and action-required prompts on Home. Audit day-boundary streak repair in Batch 7.

## Compatibility and limitations

The new XP checkpoint uses app-private preferences beside the existing per-account backup version. Account deletion clears it. No Room table migration, remote schema change, rules change, server deployment or retrospective player adjustment is required.

Until a confirmed checkpoint includes XP, or when the receipts, versions or session cannot prove independent earnings, retain the existing higher-total rule. This conservative fallback can undercount genuinely independent edits. Do not sum arbitrary saves or reconstruct historical awards. The proof covers the current Worker contract of one version per qualifying duel, at most 35 XP per receipt. Revisit this check if reward rules change.

The previous account review's interrupted deletion, deferred choice and fresh restore concerns now have separate code paths. Per-account receipts and guest fingerprints protect pending deletion choices. A deferred conflict suspends writes and retains Review saves. Fresh profiles wait for the restore check before onboarding. Full deletion and authentication review remains in Batch 5.

## Evidence matrix

| Scenario | Coverage | Remaining uncertainty |
| --- | --- | --- |
| Returning player, legacy checkpoint, account switch and stale revisions | CloudConflictTest and OfflineSessionTest | No live identity or cross-device sign-in |
| First restore, late sign-in and deferred review | SignInAttemptTest, StoreAndStreakUiTest, account gate source review | No production reinstall or provider UI test |
| Interrupted restore and receipt replay | AccountDatabaseLifecycleTest reopens Room after the atomic replacement | No OS process kill in the middle of a live remote call |
| Wallet reply lost, takeover, concurrent duel settlement | Worker integration tests against the Firestore emulator | No production accounts, payment or real network transitions |
| Delayed verification and repeated retries | BackupRecoveryTest, OfflineSessionTest and Home UI tests | No long-duration outage or battery measurements |
| Cache loss and profile changes mid-fetch | Repository and ViewModel control flow, existing atomic replacement tests | No end-to-end Android Firestore fault injection |

## Follow-up

Batch 2 should trace wallet acknowledgement, delayed rewards and refund events through both automatic and explicit restore. Batch 4 should repeat reward settlement with concurrent answers and reconnection. Batch 13 should verify signed upgrades from earlier builds. Keep the release verdict separate from the state of this branch.

## Reproduction and verification

- [Baseline regression run](https://github.com/Nrajesh0/potatomath/actions/runs/50045059760) added only the legacy-login regression to 1.1.26. The Android run reported 190 tests, 1 failure and 16 skips. The sole failure was `legacyLocalOnlyChangeStillNeedsEvidenceOfTheSameLogin` at the later-login assertion. Worker and rules jobs passed.
- [Fix revision a33f91a](https://github.com/Nrajesh0/potatomath/commit/a33f91a9d7d5d2e7e4dd4e844d79ba177ca7590d) includes the legacy test, interrupted Room restore and receipt replay, independent XP across a level boundary, multiple awards, missing history, wrong device, mismatched amounts and a stale marker.
- [Attempt 1](https://github.com/Nrajesh0/potatomath/actions/runs/50045364327/attempts/1) failed during Robolectric setup. The runner reported a missing Android 16 instrumented Maven POM. Eight classes failed initialization. That run cannot establish Android correctness.
- [Attempt 2](https://github.com/Nrajesh0/potatomath/actions/runs/50045364327/attempts/2) used the same commit on a fresh GitHub runner. Android debug unit and Robolectric tests passed, including the previous failure. The Room test verifies 125 XP at level 2 and 105 coins after reopening and repeating the merge. The optimized developer build, Worker and Firestore checks passed. The normal workflow excludes opt-in Rival and League screenshot captures.
