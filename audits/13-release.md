# 13 · Release and update compatibility

**Ready with limitations for review.** [GitHub checks](https://github.com/Nrajesh0/potatomath/actions/runs/50225141188) passed on [89a08c7](https://github.com/Nrajesh0/potatomath/tree/89a08c7eb251834819c5e13fcdeaac2e3c50787b). Production rollout remains unverified.

Started from [Batch 12](https://github.com/Nrajesh0/potatomath/tree/ae1f7aa). At review time [v1.1.26](https://github.com/Nrajesh0/potatomath/releases/tag/v1.1.26) and main both pointed to `55727b0`. GitHub listed a developer APK and a Play AAB. This establishes GitHub availability only. The branch retains version 1.1.26, code 37, minimum SDK 24 and Room schema 23. No release, rules deployment, live flag edit or player data access was performed.

## Findings

| ID | Severity | Evidence | Change |
| --- | --- | --- | --- |
| R1 | P1 | A manual Android run could reuse a tag. A code bump could reuse the display version, while a decrease silently skipped builds. | Require increasing code and numeric three-part name against the push base and latest numeric release tag. Reject duplicate or invalid fields and codes above the Play limit. Keep rules and verification modes independent. |
| R2 | P1 | The workflow attached the APK to a public prerelease before the AAB build. A failed bundle could leave a partial release. Only the earlier rules job checked for superseded commits. | Build and verify both first. Android releases wait for both builds before applying rules. Serialize publication, recheck the tag and main SHA and create one release with both files. Only the publishing job has repository write permission in this workflow. |
| R3 | P1 | A valid signature from a replacement key passed verification even if existing developer installs could no longer update. | Check both package identities, version fields, developer flags, backup mappings and signatures. Compare each certificate with its public v1.1.26 SHA-256 fingerprint. The AAB certificate is the upload certificate. Play's device signing certificate requires separate verification. Review legitimate key changes before changing these pins. |
| R4 | P2 | Existing migration assertions counted registered steps. They did not exercise an upgrade with wallet data. | Check the complete 7–23 registration chain and run Room against a synthetic version 20 fixture through version 23. Reopen twice and verify the profile, inventory, receipt, existing journal and exact unrecorded credit and debit. |

## Evidence and limits

The [first run](https://github.com/Nrajesh0/potatomath/actions/runs/50224723021) extracted both public certificate fingerprints. The new test used a Kotlin close helper unavailable for this Room type. Explicit close in a finally block corrected the compile error.

The passing run included Android debug assembly and Robolectric tests, five version tests, two simulated publication tests, workflow lint, 134 Worker tests, 14 Firestore rules tests, 19 emulator tests and three rules deployment checks. Both optimized variants built with synthetic configuration and a temporary key. Production verification rejected that developer certificate as expected. The mock publisher covered a missing bundle, a stale commit, an existing tag, a non-main branch and a failed tag lookup. Real release credentials, production publication and Play submission were not exercised.

The existing prompt tests cover channel keys, target limits, stale flags, cooldown, clock changes and skipping one version. Source review found no reason to change the requested Play destination or per-version skip behavior. A fresh higher target can prompt only during the initial unobstructed Home window. A slow fetch or competing dialog can defer it until another launch.

The fixture starts with current columns and removes the six later indexes and Room identity table. Versions 20–23 share these columns. It exercises real migration SQL and Room validation. No historical phone databases or signed in-place upgrades were used. Retain historical schema exports for future [Room migration testing](https://developer.android.com/training/data-storage/room/migrating-db-versions).

[Android versioning guidance](https://developer.android.com/studio/publish/versioning) requires increasing codes for Play. The numeric name policy also protects this repository's tag convention. [GitHub CLI](https://cli.github.com/manual/gh_release_create) stages assets in a draft before publication. Its requests are separate. A network failure may leave a draft, and a final head check cannot lock main against a simultaneous push. Inspect the draft, tag and source before recovery. Never replace a published build in place.

## Release sequence

1. Promote reviewed changes before bumping the version. Verify production rules on the named database, index readiness and the compatible Worker before distributing Android. The [latest Worker workflow inspected](https://github.com/Nrajesh0/potatomath/actions/runs/49993127912) skipped deployment. The health endpoint returned success without a revision. The Android job dry-runs the Worker. It cannot confirm Cloudflare deployment. Check the active deployment, binding preservation and the [store launch checks](03-store.md#public-launch-gates).
2. Increase both Gradle version fields and add the corresponding Play changelog. Verify the release source, both assets and their certificate identities. Exercise signed upgrades from 1.1.26 and older supported builds with Guest and signed-in saves, interrupted startup, device transfer and pending purchases. Confirm the production signing and Firebase configuration on real devices.
3. Submit the AAB separately. Confirm eligibility in the intended Play track before setting the [update targets](../worker/LAUNCH.md#optional-android-update-prompt). Both editions open the Play listing by design. The developer package installs separately and needs a matching GitHub APK for an in-place developer update. Check current and older installations, offline starts, invite launches, skip and reminder timing. Remote Config values and Play availability were not changed or independently verified.
4. If rollout fails, stop expansion and set the affected update target to zero. Preserve compatible services, data and recovery jobs. Ship fixes under a higher code and a new tag. Check [account recovery](05-accounts.md) and [wallet reconciliation](02-wallet.md) before reverting any backend behavior.
