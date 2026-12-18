# M1 Android crash monitoring

Developer and Play use separate Firebase Android apps. Debug has no Crashlytics runtime. Automatic reporting stays disabled. On process start, including background starts, the installation's opt-in controls whether to send or discard cached reports. Opting in covers saved reports. Queued uploads cannot be recalled. The sample is self-selected and manual submission omits session metrics. Use Play Android vitals for population-level stability. Do not interpret a quiet dashboard as zero crashes.

## Before distribution

1. In Firebase Console > Crashlytics, verify both com.byrj.potato.dev and com.byrj.potato under the existing project. Confirm project alerts and email recipients for new fatal, non-fatal, ANR and regressed issues. Verify inbox delivery and separate developer from Play during triage.
2. Review SDK disclosures, child audience requirements and Play Data safety for crash logs, diagnostics and identifiers. Publish the revised privacy policy on the separately hosted site before rollout. Never attach player data or raw exception messages to handled reports. Audit uncaught exceptions for sensitive text.
3. Check both signed release mapping tasks succeeded on GitHub. Audit builds must skip both uploads and produce both R8 files. Never publish mapping files as public release assets.
4. On an isolated developer installation with synthetic data, opt in and test using Firebase's documented temporary test exception in a private test build with matching mapping. Reopen online, verify the correct edition, version and readable source frames in the console and check email. Remove any temporary trigger before distribution. Repeat with reporting off and after revocation, including offline relaunch. Verify no new upload for those cases. Check Play separately via internal testing. Never force a crash for real users.

## Triage

Filter by package and version. Investigate any startup loop, local progress open failure or purchase-impacting crash immediately. Pause staged rollout if confirmed. Preserve user data, reproduce using synthetic saves, test the fix on GitHub, then verify recovery in the next build. Keep private reports out of public issues. Monitor Play vitals separately for ANRs and crash rates.

[Firebase setup](https://firebase.google.com/docs/crashlytics/android/get-started) · [Report controls](https://firebase.google.com/docs/reference/android/com/google/firebase/crashlytics/FirebaseCrashlytics)
