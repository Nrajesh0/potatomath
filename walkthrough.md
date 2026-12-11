# Security Summary

**Reviewed Files**: 28
**Issues Resolved**: 9

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Cloud Currency Tampering | `firestore.rules` | 147 | Account owners could create or update `sparkCoins` and `sparkGems` in `/users/{userId}` with arbitrary values up to 100M / 10M. | High | Fixed | Locked `sparkCoins`/`sparkGems`/`purchasedCoins`/`purchasedGems` on `create` to starter values (`100` coins, `0` gems, `0` purchased) and barred clients from modifying them on `update`; aligned `CloudModels.kt` to omit balances on updates. |
| Purchase Quantity Trust & Token Replay | `functions/src/index.ts` | 57 | `verifyPlayPurchase` trusted client-supplied `quantity`/`orderId` and stored receipts only inside `/users/{uid}/receipts`, allowing inflated quantities or cross-account replay. | High | Fixed | Verified `purchaseState === 0` and `obfuscatedExternalAccountId` via Google Play API, derived quantity strictly from Play (`1..10`), and enforced global SHA-256 token ownership at `/play_purchase_tokens/{tokenHash}`. |
| Inconsistent Purchase Delivery | `app/src/main/java/com/example/billing/PlayBillingManager.kt` | 208 | Signed-out buyers skipped server verification, and signed-in purchases were credited separately on server and client after consumption without local token deduplication. | High | Fixed | Required Google Sign-In in `launchPurchase` and `handlePurchase`, attached `obfuscatedAccountId`, moved local Room persistence (`CreditedPurchaseEntity`) before `consumeAsync`, and reconciled `/users/{uid}/receipts` during cloud sync. |
| Client-Supplied Leaderboard Scores & Lifetime XP | `app/src/main/java/com/example/cloud/LeaderboardRepository.kt` | 79 | Clients wrote scores directly to `/weekly_leaderboard` within broad bounds and submitted lifetime `profile.xp` instead of current-week XP. | High | Fixed | Denied all client writes on `/weekly_leaderboard`, added `publishWeeklyLeaderboard` to validate/deduplicate weekly sessions server-side, and updated UI/DAO queries to compute active-week XP (`epochDay` range). |
| Incomplete Account & Data Deletion | `app/src/main/java/com/example/cloud/CloudSyncRepository.kt` | 377 | `deleteCloudAccountAndData` only deleted quests, sessions, the current week's leaderboard doc, and the user doc, omitting `receipts`, prior leaderboard weeks, and token linkage. | Medium | Fixed | Delegated deletion to `deleteUserAccountData` Cloud Function, using `db.recursiveDelete(userRef)`, batched cleanup of all `weekly_leaderboard` rows across weeks, token identity scrubbing, and Auth account removal. |
| Incomplete Functions Deployment Config | `firebase.json` | 1 | Root `firebase.json` had no `functions` source entry, causing root `firebase deploy --only functions` commands to fail. | Low | Fixed | Added `"functions"` codebase configuration (`"source": "functions"`, TypeScript predeploy build) in `firebase.json` and corrected root-level deployment instructions in `functions/README.md`. |
| Fabricated Leaderboard Gameplay & Session Overwrite | `functions/src/index.ts` | 405 | `publishWeeklyLeaderboard` accepted client-submitted session totals without proof questions were solved, and `.set()` could overwrite previously submitted session docs. | High | Fixed | Added `startLeaderboardChallenge` issuing private server-generated problems, rejected raw client `sessions`, graded timed answers server-side in a read-before-write transaction, and enforced write-once `tx.create` on `leaderboard_sessions`. |
| Non-Atomic Local Purchase Crediting | `app/src/main/java/com/example/data/local/NumSparkDao.kt` | 212 | Recording `CreditedPurchaseEntity` and updating `UserProfileEntity` ran as two separate DAO calls, leaving retries without currency if interrupted between them. | High | Fixed | Combined `insertCreditedPurchase` (`IGNORE` returning `-1L`) and wallet ledger update inside `@Transaction applyVerifiedPlayPurchaseAtomically` in `NumSparkDao`. |
| Unsynced Cloud Earn/Spend Wallet Ledger | `app/src/main/java/com/example/cloud/CloudSyncRepository.kt` | 187 | Cloud updates excluded currency while restore used `maxOf(local, cloud)`, allowing spent gems to reappear on restore and hiding locally earned currency across devices. | High | Fixed | Added monotonic `earnedCoins`/`spentCoins`/`earnedGems`/`spentGems` plus `purchased*Synced` ledger columns (Room `MIGRATION_18_19`), server-side `syncCloudWallet` transaction, and ledger-based merging (`100 + purchased + earned - spent`). |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Global Token Registry, Receipts & Challenges | `firestore.rules` | Client reads/writes on `/play_purchase_tokens/{tokenHash}` and `/users/{userId}/leaderboard_challenges/{challengeId}`, plus client writes on `receipts` and `leaderboard_sessions`, are explicitly denied (`if false`). |
| Database Schema & Atomic Migrations | `app/src/main/java/com/example/data/local/NumSparkDatabase.kt` | Added `credited_purchases` (`MIGRATION_17_18`) and monotonic wallet ledger columns (`MIGRATION_18_19`, `version = 19`) with single-transaction Room crediting. |
| Single-DB Cloud Configuration | `app/src/main/java/com/example/cloud/CloudSyncRepository.kt` | Uses the project's named Firestore database (`R.string.firestore_database_id`) alongside Google Sign-In and Email/Password authentication. |

---

## PoC Verification

### 1. Client-Side Cloud Currency Tampering

#### Summary
| Field | Value |
|---|---|
| Issue Type | Broken Client-Server Trust Boundary (Currency Manipulation) |
| Impact | High |
| Affected File | `firestore.rules:147` |
| Test Scenario | Signed-in user attempts `.set({ ..., sparkGems: 5000 })` or `.update({ sparkCoins: 50000 })` on `/users/{uid}`. |

#### How It Was Fixed
`firestore.rules` restricts `allow create` to starter balances (`sparkCoins == 100`, `sparkGems == 0`, `purchasedCoins == 0`, `purchasedGems == 0`) and forbids `sparkCoins`, `sparkGems`, `purchasedCoins`, and `purchasedGems` from `affectedKeys()` on `allow update` while asserting their values remain equal to `existing()`. Only Cloud Functions using the Admin SDK can increment purchased balances.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Malicious client sends `update({ sparkCoins: 50000, updatedAt })` to `/users/alice_uid_101`. | Request reaches `match /users/{userId}` `allow update` in `firestore.rules:148`. |
| 2 | Rules check `incoming().sparkCoins == existing().sparkCoins` (line 151) and `affectedKeys().hasOnly([...])` (line 155, omitting `sparkCoins`/`sparkGems`). | Both checks evaluate to `false`. |
| 3 | Firestore emulator test suite (`firestore.test.js`, Test 2) asserts rejection via `assertFails`. | **Blocked with PERMISSION_DENIED** |

#### Conclusion
**Fix Verified** - Account owners can no longer modify their cloud coin or gem balances directly from the client.

---

### 2. Inflated Purchase Quantity & Cross-Account Token Replay

#### Summary
| Field | Value |
|---|---|
| Issue Type | Unverified IAP Quantity & Missing Global Replay Guard |
| Impact | High |
| Affected File | `functions/src/index.ts:57` |
| Test Scenario | Account B calls `verifyPlayPurchase({ productId: "pack_gems_starter", purchaseToken: "<Account A token>", quantity: 999 })`. |

#### How It Was Fixed
`verifyPlayPurchase` ignores client `quantity` and `orderId`, looks up the SHA-256 `tokenHash` in `/play_purchase_tokens/{tokenHash}` first, verifies `purchaseState === 0` and `obfuscatedExternalAccountId` against `request.auth.uid` via Google Play Android Publisher v3, and credits `PACK_REWARDS[productId] * verifiedQuantity` in a Firestore transaction writing `/play_purchase_tokens`, `/users/{uid}/receipts`, and `/users/{uid}`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Account B invokes `verifyPlayPurchase` with Account A's `purchaseToken` and a forged `quantity: 999`. | Enters `verifyPlayPurchase` (`functions/src/index.ts:57`). |
| 2 | Server hashes `purchaseToken` (`hashPurchaseToken`) and checks `/play_purchase_tokens/{tokenHash}` (`index.ts:75-83`) and `obfuscatedExternalAccountId` (`index.ts:116-122`). | `tokenData.userId` (`uidA`) does not equal `uidB`. |
| 3 | Client-supplied `quantity` is never read; if a new valid purchase arrives for owner `uid`, `verifiedQuantity` is parsed strictly from `verification.data.quantity` (`1..10`) at `index.ts:125-134`. | **Blocked with permission-denied** |

#### Conclusion
**Fix Verified** - Replay across accounts is rejected and rewards always match Google Play's verified quantity.

---

### 3. Signed-Out Purchase Skip & Interrupted Delivery Consistency

#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Sign-In Enforcement & Non-Idempotent Delivery |
| Impact | High |
| Affected File | `app/src/main/java/com/example/billing/PlayBillingManager.kt:208` |
| Test Scenario | User attempts purchase while signed out, or retries delivery after an interrupted `consumeAsync` call for an already-credited token. |

#### How It Was Fixed
`PlayBillingManager` requires `Firebase.auth.currentUser?.uid` in both `launchPurchase` (redirecting to Google Sign-In) and `handlePurchase` (no unverified consumption), attaches `setObfuscatedAccountId(uid)`, awaits Room persistence (`NumSparkRepository.applyVerifiedPlayPurchase`, backed by unique primary key `tokenHash` in `credited_purchases`) before `consumePurchaseToken`, and triggers `billingManager.refreshPurchases()` upon sign-in.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Purchase retry triggers `handlePurchase` for an already-applied `purchaseToken` or signed-out state. | Checks `Firebase.auth.currentUser?.uid` (`PlayBillingManager.kt:280`); blocks if signed out. |
| 2 | Signed-in retry calls `verifyPlayPurchase` (returns `alreadyCredited: true` + `tokenHash`), then invokes `applyVerifiedPlayPurchase`. | `dao.insertCreditedPurchase` (`OnConflictStrategy.IGNORE`) returns `-1L` (`NumSparkRepository.kt:73`). |
| 3 | App skips double-crediting and proceeds to `consumePurchaseToken(purchase.purchaseToken)` to clear Play's pending queue. | **Handled Idempotently** |

#### Conclusion
**Fix Verified** - Verified purchases are tied to an authenticated account, persisted before consumption, and never double-credited on retry or cloud sync.

---

### 4. Leaderboard Score Manipulation & Lifetime XP Mismatch

#### Summary
| Field | Value |
|---|---|
| Issue Type | Direct Client Leaderboard Write & Incorrect Weekly Metric |
| Impact | High |
| Affected File | `app/src/main/java/com/example/cloud/LeaderboardRepository.kt:79` |
| Test Scenario | Client tries direct write `weekly_leaderboard/{weekKey}_{uid}.set({ weeklyXp: 1500000 })`, or legitimate player with 9,999 lifetime XP and 250 active-week XP views/syncs leaderboard. |

#### How It Was Fixed
`firestore.rules:252` denies all client creates, updates, and deletes on `/weekly_leaderboard`. `LeaderboardRepository.publishCurrentUserScore` submits current-week local sessions (`getSessionsForWeekOnce`) to the `publishWeeklyLeaderboard` Cloud Function, which deduplicates sessions, validates/bounds per-session XP using `DIFFICULTY_BASE_XP` and QPM (`<= 200`), and writes `serverWeeklyXp`. UI displays `observeCurrentWeekXp()` (`$weeklyXp Weekly XP`).

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Client attempts direct `.set()` or `.update()` on `/weekly_leaderboard/{weekKey}_{uid}`. | Hits `allow create, update, delete: if false;` (`firestore.rules:252`). |
| 2 | Legitimate sync calls `publishWeeklyLeaderboard` with `weekSessions` (`LeaderboardRepository.kt:80`); `observeCurrentWeekXp()` sums `xpEarned` only within `[weekStart, weekEnd]`. | Server validates bounds/deduplication (`functions/src/index.ts:286-376`) and UI shows `250` instead of `9999`. |
| 3 | Verified by `firestore.test.js` (Test 4) and `NumSparkRepositoryTest.observeCurrentWeekXp_countsOnlyActiveWeekAndExcludesPriorWeeks`. | **Client Cheating Blocked & Weekly XP Accurate** |

#### Conclusion
**Fix Verified** - Direct client score writes are rejected and rankings reflect validated current-week gameplay XP.

---

### 5. Incomplete Account & Data Deletion

#### Summary
| Field | Value |
|---|---|
| Issue Type | Residual User Data on Account Deletion |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/cloud/CloudSyncRepository.kt:377` |
| Test Scenario | User requests account deletion after accumulating `receipts`, `leaderboard_sessions`, `play_purchase_tokens`, and multiple weeks of `weekly_leaderboard` rows. |

#### How It Was Fixed
`CloudSyncRepository.deleteCloudAccountAndData` now invokes the `deleteUserAccountData` Cloud Function, which executes `db.recursiveDelete(userRef)` (removing all nested subcollections), queries and batch-deletes all `weekly_leaderboard` documents matching `userId == uid`, scrubs `userId`/`orderId` from `/play_purchase_tokens`, and calls `getAuth().deleteUser(uid)`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User confirms account deletion, triggering `CloudSyncRepository.deleteCloudAccountAndData()`. | Calls `Firebase.functions.getHttpsCallable("deleteUserAccountData")` (`CloudSyncRepository.kt:380`). |
| 2 | Cloud Function runs `db.recursiveDelete(userRef)` and paginated batch deletes/scrubs (`functions/src/index.ts:456-488`). | Deletes `quests`, `sessions`, `receipts`, `leaderboard_sessions`, and all weeks' leaderboard entries. |
| 3 | Cloud Function calls `getAuth().deleteUser(uid)` (`index.ts:491`) and app signs out locally (`NumSparkApp.kt`). | **Complete Cleanup** |

#### Conclusion
**Fix Verified** - Account deletion removes all user-owned Firestore documents, subcollections, leaderboard history, and Auth credentials.

---

### 6. Incomplete Functions Deployment Configuration

#### Summary
| Field | Value |
|---|---|
| Issue Type | Broken Deployment Config |
| Impact | Low |
| Affected File | `firebase.json:1` |
| Test Scenario | Running `firebase deploy --only functions --project gen-lang-client-0320073518` from workspace root. |

#### How It Was Fixed
Added the `"functions"` array pointing `"source": "functions"` with TypeScript predeploy build hooks to root `firebase.json` while preserving the single named Firestore database entry, and updated `functions/README.md` to run build/deploy commands from project root.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Developer runs `firebase deploy --only functions` from workspace root. | Firebase CLI reads `firebase.json` `"functions"` array (`"source": "functions"`). |
| 2 | CLI runs predeploy `npm --prefix "$RESOURCE_DIR" run build` and deploys `verifyPlayPurchase`, `publishWeeklyLeaderboard`, `deleteUserAccountData`, and `archiveWeeklyLeaderboard`. | **Deployment Configured Correctly** |

#### Conclusion
**Fix Verified** - Root `firebase.json` and `functions/README.md` align with Firebase CLI Functions deployment requirements.

---

### 7. Fabricated Leaderboard Gameplay & Session Overwrite

#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Challenge Verification & Mutable Session Write |
| Impact | High |
| Affected File | `functions/src/index.ts:405` |
| Test Scenario | Malicious client calls `publishWeeklyLeaderboard({ sessions: [{ sessionId: "fake", correctCount: 40, ... }] })` or attempts to resubmit/overwrite a completed challenge. |

#### How It Was Fixed
`startLeaderboardChallenge` issues 150–220 server-generated arithmetic questions stored privately under `/users/{uid}/leaderboard_challenges/{challengeId}` (`allow read, write: if false;` in `firestore.rules`). `publishWeeklyLeaderboard` rejects raw client `sessions` arrays with `invalid-argument` and validates timed answer submissions inside a read-before-write transaction: checking `!consumed`, `!sessionSnap.exists`, server wall-clock elapsed duration (`>= 5000ms`), monotonic timestamps, QPM cap (`<= 180`), server-side answer grading, and write-once `tx.create` on `leaderboard_sessions`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Client sends fabricated `sessions` array directly to `publishWeeklyLeaderboard`. | Rejected immediately (`HttpsError("invalid-argument")`) because raw client session stats are no longer accepted. |
| 2 | Client submits a valid `challengeId` + `answers` once, then replays the same `challengeId`. | First run writes `consumed: true` and `tx.create(sessionDocRef)`; replay fails `!challengeData.consumed` / `sessionSnap.exists` (`already-exists`). |
| 3 | Firestore rules block client reads/writes to `/users/{uid}/leaderboard_challenges/{challengeId}` (`firestore.test.js` Test 3). | **Fabricated XP & Session Overwrites Blocked** |

#### Conclusion
**Fix Verified** - Weekly leaderboard XP can only be earned by solving server-issued challenge questions within real elapsed time, and each session is strictly write-once.

---

### 8. Non-Atomic Local Purchase Crediting

#### Summary
| Field | Value |
|---|---|
| Issue Type | Split-Operation Purchase Delivery Race |
| Impact | High |
| Affected File | `app/src/main/java/com/example/data/local/NumSparkDao.kt:212` |
| Test Scenario | App terminates between `insertCreditedPurchase` and `upsertProfile`, followed by purchase retry on next launch. |

#### How It Was Fixed
`NumSparkRepository.applyVerifiedPlayPurchase` now delegates to a single Room `@Transaction` method (`dao.applyVerifiedPlayPurchaseAtomically`), which executes `insertCreditedPurchase` (`OnConflictStrategy.IGNORE`, exiting early if `-1L`) and `upsertProfile` atomically inside one SQLite transaction.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `PlayBillingManager` verifies purchase and calls `repository.applyVerifiedPlayPurchase(...)`. | Calls `dao.applyVerifiedPlayPurchaseAtomically(...)` (`NumSparkRepository.kt:69`). |
| 2 | SQLite transaction inserts `CreditedPurchaseEntity` and updates `purchased*Synced` + `sparkCoins`/`sparkGems` together. | Either both commit or both roll back together; partial state is impossible. |
| 3 | Duplicate retry with same `tokenHash` sees `-1L` and returns `false` cleanly (`NumSparkRepositoryTest.walletLedger_tracksEarnSpendAndAtomicPurchaseReconciliation`). | **Handled Atomically & Idempotently** |

#### Conclusion
**Fix Verified** - Interrupted purchases can no longer record a token without delivering the corresponding currency.

---

### 9. Unsynced Cloud Earn/Spend Wallet Ledger

#### Summary
| Field | Value |
|---|---|
| Issue Type | Non-Reconciled Local/Cloud Currency Drift |
| Impact | High |
| Affected File | `app/src/main/java/com/example/cloud/CloudSyncRepository.kt:187` |
| Test Scenario | Player spends gems locally and restores/syncs from cloud, or earns coins on Device A and signs into Device B. |

#### How It Was Fixed
Added monotonic wallet ledger columns (`purchasedCoinsSynced`, `earnedCoins`, `spentCoins`, `purchasedGemsSynced`, `earnedGems`, `spentGems`) to `UserProfileEntity` (non-destructive Room `MIGRATION_18_19`), updated every earn/spend repository method to increment `earned*`/`spent*`, added server-side `syncCloudWallet` Cloud Function to compute progression-bounded `earned*`, monotonic `spent*`, and authoritative `sparkCoins`/`sparkGems`, and updated `CloudSyncRepository.mergeProfiles` to derive balances from `100 + purchased + earned - spent` rather than `maxOf(local, cloud)`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Player earns coins and spends coins/gems locally; `earned*` and `spent*` increase monotonically. | All 15 repository earn/spend paths update ledger counters (`NumSparkRepositoryTest`). |
| 2 | `CloudSyncRepository.pushBackupToCloud` uploads profile and calls `syncCloudWallet` callable (`CloudSyncRepository.kt:193`). | Server merges `max(server, client)` `spent*` and progression-bounded `earned*`, preserves server `purchased*`, and reconciles Room. |
| 3 | Device B syncs/merges via `mergeProfiles` (`CloudSyncRepository.kt:428`). | Final balance equals `100 + purchased + max(earned) - max(spent)`, so spent gems do not return and earned currency syncs. |

#### Conclusion
**Fix Verified** - Spent currency cannot be restored via cloud merge, and locally earned currency synchronizes cleanly across devices.

