# Potato Math production audit

The review starts at [Android 1.1.26, code 37](https://github.com/Nrajesh0/potatomath/tree/55727b0500411c6f0363f1b8b0f0dab766395bc2). Reports distinguish a source finding, an automated reproduction, and evidence from a released app. Changes on an audit branch have no effect on installed versions.

| Batch | Area | Status |
| --- | --- | --- |
| 01 | [Accounts and save synchronization](01-sync.md) | Ready with limitations |
| 02 | [Currency and reward reconciliation](02-wallet.md) | Ready with limitations |
| 03 | [Store and Play delivery](03-store.md) | Ready with limitations |
| 04 | [Rivals connectivity and results](04-rivals.md) | Ready with limitations |
| 05 | [Authentication, Guest import and deletion](05-accounts.md) | Ready with limitations |
| 06 | [Arithmetic, scoring and game modes](06-gameplay.md) | Ready with limitations |
| 07 | [Learning, retention and progression](07-progression.md) | Ready with limitations |
| 08 | [Leagues and competition](08-leagues.md) | Ready with limitations |
| 09 | [Backend consistency, capacity and cost](09-backend.md) | Ready with limitations |
| 10 | [Security and privacy](10-security.md) | Ready with limitations |
| 11 | [Performance and stability](11-performance.md) | Ready with limitations |
| 12 | [Interface and accessibility](12-accessibility.md) | Ready with limitations |
| 13 | [Release and update compatibility](13-release.md) | Ready with limitations |
| 14 | [Integrated production assessment](14-integration.md) | Audit complete · Hold public rollout |

## Evidence and release criteria

Use a separate branch for each batch and carry forward verified fixes. Run automated checks on GitHub with synthetic data. Do not put player records, credentials or raw production logs in these reports. Record the exact revision and workflow for each verdict. Keep prior failed runs when a rerun succeeds and investigate the difference.

P0 covers data loss, incorrect financial outcomes and unauthorized access. P1 covers material failures of core features. P2 covers recoverable reliability or usability problems. P3 covers minor polish. Track optional enhancements separately. Treat any open P0 or in-scope P1 as a release blocker. Missing device, upgrade or payment evidence must remain visible in the final assessment.
