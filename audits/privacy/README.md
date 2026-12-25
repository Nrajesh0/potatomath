# Potato Math privacy and Play review

25 December 2026 · privacy review after 1.1.42 · com.byrj.potato

This is a source review and draft declaration. Check every version still distributed under the Play package, including active testing tracks. The developer APK has its own package. No player records, live deletion, payments or Play Console submissions were used. The owner confirmed ages 13–17 and adults. The actual Data safety answers, country list, signed dependency manifest and store listing remain unverified.

## P1 and P5 · Play Console worksheet

Use https://potatomath.net/privacy-policy and https://potatomath.net/delete-account after publishing the reviewed pages. Data collected **yes**. Account creation **email and password** and **OAuth (Google)**. Users can request deletion **yes**. Do not claim a separate partial deletion service or independent security certification without evidence. No ad integration identified. Confirm HTTPS across all shipped SDKs and endpoints before affirming encryption in transit. Check order and account restore after upgrade with test identities.

Each row below proposes **collected**, **not ephemeral** unless marked for verification. Optional means that all users can avoid this collection, including by staying in guest mode. A mandatory use of the same data type makes that type required. Disclose pseudonymous data too.

| Play data type | Choice | Purpose and evidence |
| --- | --- | --- |
| Personal info → Name | Optional | Profile, friend display and League nickname. App functionality and account management. |
| Email address | Optional | Firebase Auth email or Google login. Account management and security. |
| User IDs | Optional | Firebase UID, friend code, Play account hash. Account management, functionality, fraud prevention and security. |
| Financial info → Purchase history | Optional | Product, quantity, receipt, purchase token, order and refund state. Functionality and fraud prevention. Play handles payment details. |
| Contacts | Optional | Friend graph, requests, random block references and moderation state. Functionality. No address book permission required for an in-app graph. |
| App activity → Other actions | Optional | Backups, mistakes, scores, gameplay answers, timing, XP and rewards. Functionality and fraud prevention. |
| App interactions | Review required status | Synced activity, feature requests and operational signals. Functionality and analytics. Check whether guest operational requests record interactions and which signals reach the server. |
| Other user-generated content | Review | Include user reports and submitted names for safety and abuse prevention. Check free-form shared text beyond names. Avoid double counting a name. Verify actual enabled modes. |
| Crash logs | Optional | Opt-in Crashlytics crash traces. Analytics. |
| Diagnostics | Review required status | Opt-in Crashlytics freezes, performance and handled errors, plus automatic Worker latency and failure telemetry. Analytics. Use required if any covered diagnostics cannot be declined. |
| Device or other IDs | Required | Firebase Installations and Remote Config even for online guests. Also FCM, installation lock and opted-in Crashlytics. Functionality, account management, security and analytics. |

For sharing, verify processor relationships for Google Firebase and Cloudflare. Document Play Billing data transfers separately. Only exclude qualifying service-provider transfers and disclosures users reasonably expect from a specific action. Confirm the join and friend screens explain visible fields before sharing. If no exemption applies, declare the relevant type shared and select its actual purpose. Do not select a blanket no by default.

Check IP-derived region use in Firebase, Cloudflare and active Remote Config conditions before answering approximate location. No direct GPS, address book, camera, microphone recording, card handling or ads found in reviewed paths. Check final merged permissions, Firebase Sessions and other transitive SDKs in the Play artifact. Confirm no additional analytics or advertising ID collection. Do not assume an IP alone establishes location collection.

## P2 · Notice parity

The canonical English sections are in PRIVACY_POLICY.md, mirrored in LegalDocuments.kt and docs/privacy-policy.html. Public site source lives separately. Publish the matched privacy and deletion pages before releasing the AAB. Check both canonical URLs and legacy .html redirects in an anonymous browser, including mobile layout, correct developer name, accessible email and working deletion instructions. Confirm the mailbox can receive requests and staff can verify and follow up on delayed deletion. Seven days is a follow-up prompt, never a completion guarantee.

## P3 · Deletion, retention and consent

| Source | Evidence and remaining verification |
| --- | --- |
| AndroidManifest.xml, SettingsScreen.kt and monitored CrashReports.kt | Automatic Crashlytics and messaging startup disabled in manifest. Saved reports sent or discarded at startup. Verify opt-out before first launch, opt-in after a saved report, revocation, offline relaunch and shared installations. Confirm consent before any send, including background restart. Check deobfuscation with a private synthetic build. |
| AuthScreen.kt and worker/src/index.ts | Delete cloud account locks sync. Verify reauthentication, interrupted cleanup, keep or erase local progress, existing guest replacement, paginated backup deletion, device lock, Auth deletion and retry after the token safety window. |
| worker/src/rivals.ts and potatoLeague.ts | eraseRival clears pair paths, profile and device. eraseLeague removes the group entry and named profile. Verify peer visibility, cached standings, invitation opt-out, block, expired games and inactive registrations with synthetic accounts. Confirm separately configured test rosters are removed during offboarding. |
| worker/src/index.ts and commerceMonitoring.ts | Cleanup removes queued purchase work and replaces stored purchase user IDs with a deletion marker and clears order IDs. Verify no raw tokens or identifying fields survive in retained records. Document the basis and periodic review for records without fixed expiry. Check anonymized aggregates separately. |
| Provider retention | Crashlytics begins removing traces and associated IDs after 90 days. Firebase Auth removal from live and backup systems can take 180 days. Installation IDs have separate deletion semantics. Workers Logs cap is seven days. Verify the actual plan and any exports. Keep invocation metadata disabled and verify logs exclude tokens, names and payloads. |

Use isolated synthetic data. Record actual outcomes, app version, date and tester. Never attach raw logs, identifiers, tokens, receipts or private screenshots to this public repository.

## P4 · Teens, social features and purchases

- Match ages 13–15, 16–17 and 18+ to the actual product, countries and store artwork. Do not assume a global age of consent of 13. Review local child definitions and applicable Families obligations before distribution. No age assurance or adult control flow was verified.
- Declare information exchange in the content rating questionnaire. Rivals is restricted by the server roster. Accepted friends can see a first name and presence. RivalLobby allows mute and block. League permits user-chosen names with format and reserved-name checks. Those checks alone do not moderate abuse.
- Before enabling these features broadly, verify terms acceptance, a safety reminder, reporting a player and their displayed content, blocking, response handling and moderation. See the [moderation runbook](moderation.md) for the new reporting path. Verify end-to-end handling with test accounts. Where required for child users, verify adult management and adult action before personal exchange. Keep affected modes restricted until resolved.
- Test Play purchase authentication, approval with a supervised account, exact localized prices, cancellation, duplicate, pending, refund and recovery. Confirm no misleading urgency or confusing real-money versus virtual-currency offers. Family Link is an external control.
- Confirm the parent contact and deletion path works without installing the app. Use no real minors or real payments for tests.

## P6 · Checks and sign-off

GitHub compares the ten sections and date across Android, Markdown and app HTML, and checks key deletion disclosures. The website checks its sections against a pinned public app commit. Advance that pin on policy changes. A pinned check does not detect a newer app revision automatically. Confirm the deployed pages manually. These tests cannot prove delivery, consent behavior, legal compliance or Play approval.

Complete the rows above with evidence before production. Save the Play Console review preview and reconcile any differences privately. Recheck after changes to SDKs, account features, multiplayer, purchases, telemetry or distribution countries.

## References

- [Play Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) and [user data](https://support.google.com/googleplay/android-developer/answer/10144311)
- [Account deletion](https://support.google.com/googleplay/android-developer/answer/13327111)
- [Target audience](https://support.google.com/googleplay/android-developer/answer/9285070), [Families](https://support.google.com/googleplay/android-developer/answer/9893335) and [user-generated content](https://support.google.com/googleplay/android-developer/answer/9876937)
- [Firebase disclosures](https://firebase.google.com/docs/android/play-data-disclosure) and [retention](https://firebase.google.com/support/privacy)
- [Workers Logs](https://developers.cloudflare.com/workers/observability/logs/workers-logs/)
