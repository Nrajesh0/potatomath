# Potato Math Privacy Policy

**Last updated December 18, 2026**

Offline by default. Transparent when you sync.

## 01. About this policy & offline-first promise

This privacy policy applies to Potato Math (Android package `com.byrj.potato`, including developer test package `com.byrj.potato.dev`), developed and published by By Rj. Potato Math is a mental maths practice app for students and competitive exam aspirants. You can use all core drills, quest chapters, arcade games, and companion unlocks 100% offline on your device without creating an account. Online features such as Cloud Backup, private duels, Weekly Global League leaderboards, and In-App Purchases are completely optional.

## 02. Information stored on your device

When you use Potato Math offline, your chosen nickname, practice history, scores, accuracy, speed (QPM), saved mistake notebook entries, memory vault fact mastery, daily and weekly missions, quest stars, streaks, coins, gems, purchase receipt hashes, unlocked companions/themes, and app preferences stay in Android’s app-private storage (SQLite/Room) on your device. This data runs your training sessions and tracks your progress locally.

## 03. Optional account, Firebase cloud backup & leaderboards

If your device is online at launch or settings refresh, the app checks **Firebase Remote Config** (and Firebase Installations) for non-personal feature availability flags without sending your scores or nickname. If you choose to create an account or sign in (via Email/Password or Google Sign-In) to back up your progress or join online leaderboards, we use **Google Firebase** (**Firebase Authentication**, **Cloud Firestore**, and **Firebase Remote Config**) together with our authenticated **Cloudflare Workers** API endpoint. When signed in, we process and store:

- **Account identifiers:** Your email address, display nickname, authentication provider info, and unique Firebase authentication ID (`UID`).
- **Invitation-only Rivals testing.** Approved players use friend codes to send requests. We store account links, requests, private nicknames, mute and block preferences, recent activity, game settings, answers, timing and scores. Accepted friends see each other’s first name from the Potato Math profile, friend code, equipped companion, approximate online status, scores and answer counts. Your individual answer choices stay private. You can review your answers and the last 12 duels within 30 days. Removing or blocking a friend clears the shared history. Optional alerts use a Firebase Cloud Messaging token tied to your active installation. Turning alerts off in Rivals removes that registration. We periodically clear expired games and registrations inactive for 30 days. Account deletion removes your Rivals data.
- **Cloud backup snapshot:** Your streaks, XP/level, quest progress, training sessions, daily/weekly missions, operation stats, memory fact mastery, mistakes, wallet ledger balances and events, receipts, claimed chests, and unlocked companions/themes so you can sync and restore your progress across devices.
- **Active installation:** To keep one installation active per account, we receive an app installation key and store its hash with your account ID, sign-in time, and session number.
- **Weekly league:** Ranked sprints use question IDs, answers and timings to calculate results. The original sprint leaderboard shares a generated alias, division, XP and best pace. Where Potato League is available, joining is optional. Group members can see your chosen league nickname, companion, weekly score, sprint pace and champion status. New qualifying practice after joining contributes to weekly XP when verified during sync. Guest progress is excluded. Test groups can include simulated competitors. We use account IDs privately to manage membership, standings, prizes and progression. Leaving removes your current entry. The league keeps your highest tier, streak and up to 12 recent results until account deletion. Cached standings may take a minute to refresh.

If you stay offline or without an account, none of your training data or identity leaves your device.

## 04. In-app purchases & Google Play verification

Optional coin and gem packs require sign-in. Google Play handles payment. We do not receive your card or bank details. We send Play a hashed account identifier for new orders. Earlier orders may use your Firebase ID. Our server checks the purchase token, product, quantity, order ID, account and payment status with Google Play to credit packs once and apply refunds. We store raw tokens for pending orders and delivery or refund retries. We keep receipts and token hashes to prevent duplicate credits. After account deletion, retained transaction records have the account and order IDs removed.

## 05. Third-party services & zero ads

Potato Math has **no third-party advertising networks, no ad SDKs, no data-broker tracking, and never sells your personal information**. We rely only on essential platform services when you use the corresponding feature:

- **Google Firebase (Authentication, Cloud Firestore & Remote Config):** Used for optional sign-in, cloud backup storage, and non-personal remote flags under [Google’s Privacy Policy](https://policies.google.com/privacy).
- **Cloudflare Workers (`potatomath-api.byrj-dev.workers.dev`):** Used as an encrypted HTTPS API gateway when signed in to verify Firebase ID tokens, validate wallet updates, grade leaderboard challenges, verify Google Play purchases, and execute account deletion under [Cloudflare’s Privacy Policy](https://www.cloudflare.com/privacypolicy/).
- **Google Play Services & Google Play Billing:** Used for app distribution, updates, and optional in-app purchases under [Google’s Privacy Policy](https://policies.google.com/privacy).
- **Android Text-to-Speech (TTS):** Used locally on your device when you play Audio Drill.

Optional diagnostics are off by default. Firebase Crashlytics stores reports locally. If you enable Share crash reports in Settings, on subsequent app starts we ask Google Firebase to process saved reports about crashes, app freezes, local saves, cloud sync, account recovery and Rivals connection or answer confirmation problems to improve reliability. Reports can include stack traces, exception messages, app and device details and installation identifiers. We do not add your account ID, nickname or answers. This choice applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next app start and does not recall reports already sent.

Each network service processes technical identifiers (such as IP address or Firebase installation/auth tokens) strictly as needed to deliver and protect the requested service.

## 06. Optional permissions & audio

- **Notifications (`POST_NOTIFICATIONS`):** Used for optional daily reminders and private invitations. Turn them off in Settings, Rivals or Android notification settings.
- **Vibration (`VIBRATE`):** Used for optional haptic feedback.
- **Network access (`INTERNET`, `ACCESS_NETWORK_STATE`):** Used only for optional sign-in, Cloud Backup, private duels, Weekly Global League, Remote Config, and Google Play Billing.
- **Audio Drill:** Sends generated math problems to your device’s built-in Android text-to-speech engine to read them aloud and never records your microphone.

Potato Math does not request access to your camera, microphone, contacts, precise/coarse location, or photos/media files.

## 07. Data security & sharing results

Local progress is stored inside Android’s sandboxed app-private storage (`allowBackup` is disabled to avoid unencrypted OS cloud leaks). When you use optional Cloud Backup, sign-in, leaderboards, or purchase verification, all data sent between your device, Cloudflare Workers, and Google Cloud / Firebase is encrypted in transit using HTTPS/TLS and protected at rest with Google Cloud encryption and Firestore Security Rules. If you tap Share on a score card, Android passes only that text to the app you choose.

## 08. Data retention & complete account deletion

Offline data remains on your device until you clear Potato Math’s storage in Android Settings or uninstall the app. If you create an optional cloud account, your cloud backup is retained while your account is active so you can restore your progress. You can permanently delete your cloud account and all personal cloud data at any time using **Delete Cloud Account & Data** inside the app (which locks your account immediately, deletes your Firebase Auth user, `/users/{uid}` profile and all subcollections, and all `/weekly_leaderboard` rows automatically across resumable background sweeps every 10 minutes until complete while honoring up to a 65-minute authentication token expiry safety window, and scrubs user identifiers from anonymized purchase token hashes retained for anti-replay/refund compliance alongside non-personal `league_settlements` markers), or by emailing [support@potatomath.net](mailto:support@potatomath.net) from your registered email address (also documented at https://potatomath.net/delete-account.html). Completed weekly leaderboard archives are pruned after 30 days. Email deletion requests are completed within 7 days.

## 09. Children & families

Potato Math can be used completely offline with a nickname and requires no personal information for core math practice. Parents and guardians can supervise optional cloud sign-in and manage or restrict in-app purchases through Google Play Family Link and Play Store authentication controls. If a parent or guardian believes a child has created a cloud account without permission, email [support@potatomath.net](mailto:support@potatomath.net) and we will promptly delete the account and its data.

## 10. Contact & policy updates

By Rj is the data controller for Potato Math. For privacy questions, account/data deletion requests, or purchase support, email [support@potatomath.net](mailto:support@potatomath.net). When we update this policy to reflect new features, we revise the "Last updated" date above and publish the updated text in the app, on https://potatomath.net/privacy-policy.html, and in this repository.
