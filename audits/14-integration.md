# 14 · Integrated production assessment

**Hold public rollout and paid checkout.** The cumulative branch is a candidate for review and controlled validation. The most important unverified paths are upgrade and recovery on real phones, production backend compatibility, and the complete Play payment lifecycle. No player accounts were inspected or modified.

## Final GitHub evidence

Both workflows passed on [5223e8a](https://github.com/Nrajesh0/potatomath/tree/5223e8a05e2af3bd47cd769c629a3bf2e4ed0e46). All builds used GitHub runners and synthetic signing credentials. Production validation rejected the temporary developer certificate as intended.

- [Integrated checks](https://github.com/Nrajesh0/potatomath/actions/runs/50226886371) built debug Android, the optimized developer APK and the Play AAB. Android reported 241 tests, 225 executed, 16 opt-in preview cases skipped, zero failures and zero errors. Workflow lint and the Worker bundle health check passed.
- Worker passed 134 tests, Firestore rules passed 14 and the Worker emulator passed 19. The run also passed seven Android release safeguards, three Firebase deployment checks and eight Cloudflare checks. Deployment tests used mocks.
- [Preview attempt one](https://github.com/Nrajesh0/potatomath/actions/runs/50227027860/attempts/1) stopped during Robolectric setup on a Maven HTTP 429. [Attempt two](https://github.com/Nrajesh0/potatomath/actions/runs/50227027860/attempts/2) passed on the same commit with the 16 opt-in cases enabled. It produced 13 Rivals images and four League images. Visual spot checks covered the landscape duel, promotion and duel results. Both rematch and back buttons fit in the rendered result. Device navigation bars and network behavior remain unverified.

## Release decision

The branch contains all 13 earlier batches in sequence from [1.1.26, code 37](https://github.com/Nrajesh0/potatomath/tree/55727b0). Across all 14 reports the tables record 71 findings (6 P0, 40 P1 and 25 P2). The six P0 findings concern Play orders and account data. The fixes are on the branch. Historical balances, rewards under review and previous deletion outcomes were not investigated or repaired.

| Area | Evidence on the branch | What must happen before expanding access |
| --- | --- | --- |
| [Saves](01-sync.md), [accounts](05-accounts.md), [privacy](10-security.md) | Login and revision checks, Guest fingerprints, deletion locks, retry protection and private-record rules | On signed builds upgrade an existing save, import a Guest, switch phones, interrupt restore and deletion, then reopen both accounts. Verify ordinary sync stays quiet and real conflicts remain recoverable. Review live identity and retention settings. |
| [Wallet](02-wallet.md), [Play orders](03-store.md), [progression](07-progression.md) | The training cap now agrees with the backend. Purchase state, partial refunds, retries, receipts and owner checks have automated coverage. | Keep new paid sales disabled. With Play license testers, verify every pack, delayed and declined payments, duplicate delivery, restart, restore and refunds after spending. Confirm one net grant, the correct owner, delivery notifications and queue recovery. Keep settlement and refund processing running. |
| [Rivals](04-rivals.md), [gameplay](06-gameplay.md), [leagues](08-leagues.md) | Synthetic reconnect, late answer, rematch, reward, timer and league settlement cases | Keep Rivals private and league expansion on hold. Run two phones through network handover, summary-to-summary invitations, reconnect, ready checks and a device transfer. Compare scores, receipts and XP. Test UTC rollover and delayed league settlement. |
| [Capacity](09-backend.md), [performance](11-performance.md), [accessibility](12-accessibility.md) | Bounded sweeps, fewer database calls, retryable startup and large-text Compose tests | Measure realistic backlog, retries, CPU and latency. Check cold startup, low storage, process death, speech, TalkBack, large text and system bars on devices. |
| [Release](13-release.md) | Version, certificate, artifact and superseded-commit checks | Verify the actual signing identity, deployed rules, active Worker, installed upgrade and Play track availability. A GitHub AAB alone does not establish Play eligibility. |

Independent XP can still be undercounted if an older save lacks evidence linking the two histories. Preserve the saves for review. No change here promises recovery of past holds. A passing screen render cannot establish reliable real-time networking.

## Findings at integration

| ID | Severity | Failure path | Branch change |
| --- | --- | --- | --- |
| I1 | P1 | Android publication relied on a Worker dry run. The old health body was identical for incompatible builds. | Include a SHA-256 fingerprint of Worker inputs in the health response header. Check it after activation and before Android publication. Reject missing, unhealthy or different responses. App-only commits do not force another backend deployment. |
| I2 | P1 | Preserving all runtime bindings could preserve a wrong Firebase project, database or Play package. Checking names alone missed that mismatch. | Compare all three target values before upload. Keep live feature overrides and secret bindings. Test the Android endpoint and database against the deployment configuration. |

The fingerprint covers source files, package manifest, dependency lock, TypeScript configuration, Wrangler configuration and the fingerprint helper. It identifies expected inputs, not the exact signed bytes or all live settings. A successful public health response samples one request. Verify full traffic allocation, actual bindings, cron triggers, indexes and feature controls separately. See [Cloudflare versions and deployments](https://developers.cloudflare.com/workers/versions-and-deployments/) and [Google Play license testing](https://developer.android.com/google/play/billing/test/setup).

## Live evidence and next release

At review time GitHub main and [v1.1.26](https://github.com/Nrajesh0/potatomath/releases/tag/v1.1.26) still pointed to `55727b0`. The Worker answered HTTP 200 without a source fingerprint. The latest [Worker run inspected](https://github.com/Nrajesh0/potatomath/actions/runs/49993127912) built a bundle and skipped deployment. GitHub listed the account ID in the production environment and no Cloudflare API token at environment or repository scope. The GitHub deployment route needs its one-time authorization. No credentials were requested, read or changed.

1. Review and separately authorize promotion of the cumulative branch. Keep code 37 for that integration step. Review the rules diff before merging because a rules change on main can deploy automatically. Verify the named database and deployed indexes.
2. Configure the scoped Cloudflare token in the protected environment before using [the Worker workflow](../.github/workflows/worker.yml). Deploy the reviewed Worker from main, verify its active version, health fingerprint, target values and overrides. An old unmarked Worker will stop Android publication. A health failure after activation requires checking Cloudflare immediately. There is no automatic rollback.
3. Bump both Android version fields in a separate change, add release notes and run the signed workflow. If a prior run stopped at the Worker check, verify the target first, then retry publication for the same current commit if the tag remains unused. Never overwrite an existing release.
4. Validate signed installation and upgrade in a closed track. Require the evidence in the table before public distribution. Keep paid checkout, public league access and Rivals rewards separately gated. Confirm actual Play availability before increasing update prompt targets. Both editions intentionally open Google Play.
5. During a staged rollout, monitor failed restores, repeat conflicts, wallet differences, delayed orders, deletion retries, match disconnects, league backlogs and Android vitals. Stop expansion on data loss, unauthorized access, incorrect credits or core regressions. Disable affected new starts, preserve ledgers and retry jobs, and use a compatible backend or a higher-code repair build. Do not reset saves to recover.
