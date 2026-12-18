# 05 · Authentication, Guest progress and account deletion

**Ready with limitations for review.** This branch builds on [Batch 4](https://github.com/Nrajesh0/potatomath/tree/b931d04). All tests use synthetic data. No player records were inspected and no production systems were changed.

## Findings

| ID | Severity | Failure and effect | Fix and verification |
| --- | --- | --- | --- |
| A1 | P0 | Import compared the Guest profile and unlock summary. A wallet entry arriving after review could silently move into a signed-in account. Deletion recovery could overwrite a new purchase record with the same profile. | Android compares a SHA-256 digest of typed values across all 12 Room tables inside the transaction that assigns or replaces Guest. The save check includes purchases, ledger entries, claims, operation stats, mistakes and mission progress. Unstarted generated missions alone do not trigger it. Tests insert a ledger entry and a pending receipt without changing XP. |
| A2 | P0 | An old deletion journal without a Guest snapshot could overwrite newer progress. When a supposedly empty Guest slot filled before the journal was written, cleanup could discard the account copy the player chose to keep. | Preserve both saves and ask again. This includes older fingerprints that cannot prove which data was reviewed. Explicitly erasing the local account still preserves Guest. Tests cover migration, an occupied slot and an interrupted restart. |
| A3 | P0 | A recovery choice could apply to the first pending account in preference iteration order, or carry over after a retry. A change while the dialog was open could also be treated as approved. | Bind each choice to the account, deletion operation and Guest snapshot that triggered the dialog. Consume it once. Tests cover two accepted journals, a stale decision and another Guest change during review. |
| A4 | P0 | A leftover deletion job could erase an active profile and its data without the deletion lock. A matching receipt alone could also trigger local cleanup. | Require the lock when acknowledging an existing job, confirming a receipt and executing cleanup or purge. Back off an inconsistent job for an hour to let other jobs proceed. Tests cover an unlocked profile, loss of the lock during a page read and receipt replay. |
| A5 | P1 | An expired Worker could reset another worker’s retry time or recreate completed work after Firebase Auth responded. | Assign a unique lease per pass. Check ownership and expiry in the same transaction as each destructive Firestore write. Recheck before the external Auth call. Test takeover during partial cleanup and on both sides of Auth. A failed final commit can retry after Auth removal. |

These are failure modes demonstrated with synthetic state or identified in control flow. They do not establish that any player lost data.

## Sign-in and industry comparison

- The Android sign-in gate serializes provider attempts and hides an in-flight sign-in after the player chooses Guest. Existing tests cover late completion and provider failure. Device access checks ownership before offline resume. Guest import checks the active UID and requires a server read with no cloud save. Existing emulator cases exercise a device transfer and same-phone reauthentication.
- [Firebase account management](https://firebase.google.com/docs/auth/android/manage-users) calls for recent authentication before deletion. The Worker checks signed authentication time against five minutes. Android offers password or Google verification and carries the local-save choice into retry.
- [Firestore deletion guidance](https://firebase.google.com/docs/firestore/manage-data/delete-data) explains why removing a parent document leaves nested data. The emulator checks nested sessions, missing snapshot parents, peer isolation and eventual purge. The Worker retains a write lock for at least 65 minutes after Auth removal. Scheduled sweeps and retries can extend that interval.
- [Supercell’s deletion instructions](https://support.supercell.com/supercell-id/en/articles/gdpr-request-deletion-of-your-personal-data.html) explicitly address paid currency and game progress. Potato Math also offers a private offline copy. Show the player which balances and unlocks remain usable offline and explain the limits on restoring purchases. This copy improvement is separate from the data safeguards.
- [Google Play’s deletion guidance](https://support.google.com/googleplay/android-developer/answer/13327111) covers in-app and external request paths. The repository has an in-app deletion flow and a [web request page](../docs/delete-account.html) with an email option. Verify the published page, Play Console link, support process and retention disclosures separately.

## GitHub evidence

1. [Baseline d14365f](https://github.com/Nrajesh0/potatomath/actions/runs/50060387253) reproduced three Android failures and four Worker failures. The Android failures covered ledger-only import, a late receipt and legacy replacement. The Worker failures covered a missing lock and three takeover points.
2. [Intermediate bc25d24](https://github.com/Nrajesh0/potatomath/actions/runs/50060777227) passed the backend checks. Maven returned HTTP 429 for the Robolectric Android 14 artifact, preventing four UI test classes from starting.
3. [Final 63f5a06](https://github.com/Nrajesh0/potatomath/actions/runs/50061271137) passed 114 Worker tests, 13 Firestore rules tests and 17 emulator tests. Android debug assembly, unit and Robolectric tests, optimized developer assembly and the cloud model mapping check passed. The final run includes the additional occupied-slot, concurrent-journal and missing-lock receipt checks.

## Release limits

- Before rollout, exercise real Google and password sign-in, cancellation, reauthentication, account switching, process death during deletion, offline recovery, upgrade from 1.1.26 and two physical devices. Check support recovery when a confirmation receipt expires. No real provider, Play purchase or production deletion was exercised.
- Auth and Firestore cannot commit together. A request already sent to Auth can still finish after lease loss. The successor must reconcile it. Retain the retry job and lock. Investigate inconsistent jobs without manually forcing deletion. Monitor queue age, retry counts and cleanup cost without logging identifiers or receipts.
- No Room migration or Firestore rule change is required. Include new save tables in the digest. Measure review latency on large saves and the additional transaction reads in Batch 9. Deploy the compatible Worker before distributing Android and drain any old in-flight cleanup passes. No deployment was performed.
