# Potato Math Privacy Policy

**Last updated December 19, 2026**

Offline by default. Transparent when you sync.

## 01. What you can use offline

By Rj provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). You can practise maths, play offline games and track progress without an account. Cloud backup, ranked play, private duels, purchases and crash reporting are optional.

When connected, even without signing in, the app can check feature availability and update settings through Firebase Remote Config. Firebase Installations uses an installation ID. Google and Cloudflare may process IP addresses, device and app information to deliver and secure their services. These checks do not need your practice answers.

## 02. Progress on this device

Potato Math stores your nickname, preferences, scores, accuracy, speed, saved mistakes, fact mastery, training sessions, missions, quests, streaks, balances and unlocks in app storage. Clear app storage in Android Settings or uninstall to remove local progress. This does not delete your cloud account. Other people using the same installation may see local progress and settings.

## 03. Accounts and cloud backup

If you sign in with Google or email and password, Firebase Authentication handles sign-in. We use your email address, profile name, provider and Firebase user ID to manage your account. We keep a hash of an installation key with your account ID, session number and sign-in time to manage the active device.

Cloud Firestore and our Cloudflare Workers API store or process synced progress, including training history, answers saved for review, XP, wallet transactions, receipts, rewards and unlocks. We use these records to restore progress, verify results and prevent duplicate credits. We keep your cloud profile and backups while your account is active.

## 04. League and private Rivals

Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.

In invitation-only Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see your profile first name, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically. Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account.

## 05. Purchases and refunds

Coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.

We keep raw tokens for pending orders and delivery or refund retries. We keep receipts and purchase token hashes to prevent duplicate credits. After deletion we remove user and order IDs from retained purchase records. We retain those limited records and settlement markers for duplicate prevention and refund checks without a fixed expiry.

## 06. Reminders, invitations and audio

You can enable daily reminders and, where available, private game invitations. For invitations we associate a Firebase Cloud Messaging token with the active installation. Turning alerts off in Rivals removes the server registration. We periodically clear registrations inactive for 30 days. Android notification settings control delivery on this device.

Audio Drill sends generated questions to your Android text-to-speech engine. The app does not record your microphone. Vibration provides optional feedback. If you choose to share results, the receiving app handles the content you select.

## 07. Crash reports and service logs

Share crash reports is off by default. Firebase Crashlytics saves reports locally. If enabled in Settings, saved reports can be sent to Google on a later app start, including reports saved before you opted in. This setting applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next start. It cannot recall uploads already queued or sent.

Reports help diagnose crashes, freezes, local saves, sync, account recovery and Rivals problems. They may contain stack traces, exception messages, device and app details and installation identifiers. We do not add your account ID, nickname or answers to reports. Firebase starts removing crash traces and associated identifiers after 90 days.

Separately, Cloudflare processes operational logs to detect outages, slow requests, failed jobs, reward issues and purchase errors. Our monitoring events use categories, outcomes, status codes, timings and retry ranges. We omit player IDs, purchase tokens and answers from these events. Workers Logs retention is limited by Cloudflare to at most seven days. GitHub Actions checks service health and aggregate alert thresholds without publishing individual event data.

## 08. Security and account deletion

We use encrypted network connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process data for the services described above.

Use Delete cloud account in the app, or email support@potatomath.net from your registered address. See https://potatomath.net/delete-account for instructions. We verify ownership and complete email deletion requests within seven days. Once accepted, in-app deletion locks the account. Background cleanup removes the login, cloud profile, backups, device lock, leaderboard entries, league membership, Rivals data, invitation registration and linked wallet records. Cleanup can take multiple attempts and includes a safety period of up to 65 minutes for existing sign-in tokens.

Account deletion does not erase copies you shared, Google Play order history, the limited records in section 5 or previously submitted diagnostics and operational logs in section 7. Provider backups and installation identifiers have separate lifecycles. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems.

## 09. Children and families

Families can use core practice offline without creating an account. Parents and guardians should supervise online features, friend requests and purchases. Use a nickname that does not reveal personal details. Google Play purchase authentication and Family Link can help restrict spending. If a child has shared information without permission, contact support@potatomath.net so we can review the request and arrange deletion.

## 10. Contact and updates

By Rj is responsible for Potato Math and its handling of personal data. Email support@potatomath.net for privacy, deletion or purchase questions. We publish revisions at https://potatomath.net/privacy-policy and update the date above. Provider information is available at https://firebase.google.com/support/privacy, https://policies.google.com/privacy and https://www.cloudflare.com/privacypolicy/.
