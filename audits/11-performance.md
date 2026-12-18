# 11 · Performance and stability

**Ready with limitations for review.** [GitHub checks](https://github.com/Nrajesh0/potatomath/actions/runs/50221201012) passed on [168b614](https://github.com/Nrajesh0/potatomath/tree/168b614eb1b98c5664d0b513a28d05d20438b22d). Android debug assembly, unit and Robolectric tests and the optimized developer build passed. The Worker passed 134 tests. All 14 Firestore rules tests, 19 emulator tests and three deployment checks passed.

Started from [Batch 10](https://github.com/Nrajesh0/potatomath/tree/b16fb0c). Reviewed account startup, Room access, Home data, backup and restore, gameplay timers, sound loading and audio drill lifecycle. Checks ran on GitHub against synthetic records. No production telemetry, accounts or releases were involved.

## Findings and changes

| ID | Severity | Evidence | Change |
| --- | --- | --- | --- |
| P1 | P1 | A database-open exception could escape the startup coroutine. Repository initialization ran separately, so the first screen could race profile setup or encounter a failed deferred operation. | Open and initialize the selected save on the I/O dispatcher before composing account content. Preserve cancellation. Offer Retry on failure without resetting storage or switching to Guest. The Compose test injects a failed open, verifies the original screen stays hidden and recovers on the second attempt. |
| P2 | P2 | A repeat initialization issued seven ownership queries. Five passes with an already entitled Freya owner attempted 35 redundant inserts. These were ignored by the uniqueness constraint. | Use one ownership snapshot per initialization and insert only missing starter and gift rewards. The DAO test counts calls and verifies that existing grants remain unchanged. |
| P3 | P2 | Home observed and sorted full mistake records and built a memory fact map to compute two totals. | Observe two integer counts from Room. Preserve detailed data for screens that need it. Check parity against 2,000 synthetic mistakes and 1,000 memory facts including 65% accuracy, streak and response-time boundaries. The counts still scan relevant rows. |
| P4 | P2 | Guest save detection could load eleven record lists. Backup checks materialized pending wallet events simply to see whether any existed. | Use SQL existence checks. Keep the full fingerprint before destructive Guest replacement and preserve detailed wallet reads for uploading. Tests cover starter-only, ledger-only, pending, accepted and cleared states. No Room schema change. |
| P5 | P2 | Cloud record conversion, comparisons and merge work inherited the caller's dispatcher, including UI launches. | Move bulk push, restore and Play reconciliation preparation to the default dispatcher. Preserve account serialization and version checks. The benefit under real network and CPU load is unmeasured. |
| P6 | P2 | An audio question could advance after backgrounding during feedback. A late speech-engine callback could update a disposed tab. | Bind delayed advancement to the resumed lifecycle, stop speech on pause, ignore callbacks after disposal and show the equation when speech is unavailable. Test pause during feedback followed by one advance on resume. |

## Test history

The [baseline](https://github.com/Nrajesh0/potatomath/actions/runs/50220220521) reproduced both redundant ownership checks. The [first revision](https://github.com/Nrajesh0/potatomath/actions/runs/50220525642) passed the database and startup tests. A synthetic pause still allowed one callback in the Compose timing test. That result concerned the delayed callback only. It did not demonstrate audible speech on a physical phone. The revision now uses Android lifecycle cancellation directly and tests an actual lifecycle transition.

## Comparison and remaining evidence

[Room's DAO guidance](https://developer.android.com/training/data-storage/room/accessing-data) supports fetching only required data. [Android coroutine guidance](https://developer.android.com/kotlin/coroutines/coroutines-best-practices) places responsibility for main-thread safety on the operation doing the work. The baseline here measures redundant DAO calls. It does not measure milliseconds, heap savings, battery life or crash frequency.

[The Android Calendar team](https://developer.android.com/topic/performance/baselineprofiles/case-study-android-calendar) uses Macrobenchmark and Baseline Profiles for frequent journeys. Before adopting profiles, measure both [first frame and fully interactive startup](https://developer.android.com/topic/performance/vitals/launch-time) for Guest, returning account, offline startup and upgraded saves. The new startup sequence waits for initialization, so fully interactive time needs a release-device comparison.

Also verify frame timing during a large restore, heap use during repeated account and sound-pack changes, low-storage recovery, process death, speech-engine failure, Bluetooth audio and lock-screen resume. Inspect Android vitals for crashes and unresponsive sessions after a controlled rollout. The existing sound synthesis executor, paused gameplay clock and session save retries were reviewed in source. No physical-device stress test or production stability claim is included.
