# Potato Math Privacy Policy

**Last updated January 2, 2027**

Offline by default. Transparent when you sync.

## 01. Your choices

RuN labs, based in India, provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). You can practise maths, play offline games and track progress without signing in. Cloud backup, competitive play, purchases and crash reporting are optional. Availability varies by version, region and invitation.

Even as a guest, an online device can check features through Firebase Remote Config and fetch this notice when you open it. Firebase Installations uses an installation ID. Firebase Remote Config also collects country code, language, time zone, system and app details to deliver configuration. Your country may be inferred from your IP address. Google and Cloudflare may process IP addresses, device and app information to deliver and secure these requests. Policy checks do not send your practice history or account details.

## 02. Progress on this device

Potato Math stores your nickname, preferences, scores, accuracy, speed, saved mistakes, fact mastery, training sessions, missions, quests, streaks, balances, companion bonds and unlocks in app storage. Clear app storage in Android Settings or uninstall to remove local progress. This does not delete your cloud account. Other people using the same installation may see local progress and settings.

## 03. Accounts and cloud backup

If you sign in with Google or email and password, Firebase Authentication handles sign-in. We use your email address, provider and Firebase user ID to manage your account. Google sign-in may provide a profile name. Potato Math displays your chosen nickname, which can be synced with your game progress. You can use the default nickname instead of entering a name. We keep a hash of an installation key with your account ID, session number and sign-in time to manage the active device.

Cloud Firestore and our Cloudflare Workers API store or process synced progress, including training history, answers saved for review, XP, wallet transactions, receipts, rewards and unlocks. We use these records to restore progress, verify results and prevent duplicate credits. We keep your cloud profile and backups while your account is active.

## 04. Weekly dashboards, League and Private Rivals

Your personal practice statistics are separate from shared rankings. Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.

In Private Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see the first word of your in-app nickname, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically.

Only add people you know. Choosing Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account.

Private Rivals does not read your phone’s address book or import other people’s phone numbers or email addresses. You choose whom to invite by exchanging a game code. We store the request and the connection between the two game accounts so you can play again. Share codes privately.

## 05. Store, purchases and refunds

The Store uses balances and owned items to show what you can unlock. Signed-in purchases and redemptions can update your cloud wallet and inventory. Paid coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.

We keep raw purchase tokens for pending orders and delivery or refund retries. We use receipts and purchase token hashes to prevent duplicate credits. Receipts can include pack credits, refund adjustments, purchase type and the amount and currency confirmed by Google Play. We use these for order history, support and sales and refund reports. When you delete your account, we delete your receipts and remove user IDs, order IDs, purchase type and price details from retained purchase records. We keep those limited records and settlement markers without a fixed expiry. A matching token can be submitted again after an account is deleted. We use the records to prevent a second credit and check refunds. You can ask us to review whether a record still needs to be kept.

If you enter a GPA order number, we send it to our service to check the order with Google Play against your signed-in account. Where available, the check can show the original amount reported by Play. The Store shows verified credits, reversals and pending items. It may not show every charge. Google Play keeps your payment history.

When you report a problem, you can review the email and leave out the order number. If you send it, we receive your email address, message and any details you include, such as the pack, order status, credits, app version and Android version. We use these to investigate and reply. Keep passwords, verification codes, payment details and unrelated receipts out of your message.

## 06. Reminders, invitations and audio

You can enable daily reminders and, where available, private game invitations. For invitations we associate a Firebase Cloud Messaging token with the active installation. Turning alerts off in Rivals removes the server registration. We periodically clear registrations inactive for 30 days. Android notification settings control delivery on this device.

Audio Drill sends generated questions to your Android text-to-speech engine. The app does not record your microphone. Vibration provides optional feedback. If you choose to share results, the receiving app handles the content you select.

## 07. Crash reports and service logs

Share crash reports is off by default. Firebase Crashlytics saves reports locally. If enabled in Settings, saved reports can be sent to Google on a later app start, including reports saved before you opted in. This setting applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next start. It cannot recall uploads already queued or sent.

Reports help diagnose crashes, freezes, local saves, sync, account recovery and Rivals problems. They may contain stack traces, exception messages, device and app details and installation identifiers. We do not add your account ID, nickname or answers to reports. Firebase starts removing crash traces and associated identifiers after 90 days.

Separately, Cloudflare processes operational logs to detect outages, slow requests, failed jobs, reward issues and purchase errors. Our monitoring events use categories, outcomes, status codes, timings and retry ranges. We omit player IDs, purchase tokens and answers from these events. Workers Logs retention is limited by Cloudflare to at most seven days. GitHub Actions checks service health and aggregate alert thresholds without publishing individual event data.

## 08. Deleting your account

Choose Settings → Account → Delete cloud account, or email support@potatomath.net from your registered address, even if you uninstalled the app. We verify ownership before acting. See https://potatomath.net/delete-account for instructions.

Once the service accepts deletion, it locks your account. Cloudflare Workers remove your sign-in, cloud progress, backups, wallet history, device lock, leaderboard entries, League membership, Rivals relationships and matches, reports under your account and invitation registration. Cleanup includes a 65-minute safety period for sign-in tokens. It can take longer if a service is unavailable or a step needs to be retried.

If you see an error, cannot confirm your request or still see account data after seven days, email support@potatomath.net with the request date. We can check the status and follow up. Never send a password or verification code. Applicable legal deadlines still apply.

Deletion does not remove local copies you keep, results shared elsewhere, Google Play’s order history or the limited records described in sections 5 and 7. Installation IDs have a separate lifecycle. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems.

Before deleting your account, check your wallet and resolve any missing orders. Deleting removes your cloud balance and linked purchase history from the app. It does not request a refund from Google Play. Keeping offline progress does not preserve a recoverable cloud wallet.

## 09. Teenagers and families

Potato Math is intended for teenagers aged 13 and older and adults. Local rules may require a parent or guardian’s permission for some features. If permission is required, stay offline and do not create an account, share information or make purchases until that requirement is met. A Google Play purchase approval covers the payment only. It does not give consent for other uses of personal data. Use a nickname that does not identify you. Keep contact details out of your profile.

Parents can use Google Play purchase controls and Family Link. If you believe a child shared personal information without the required permission, email support@potatomath.net so we can investigate and arrange removal where appropriate.

A parent or guardian can contact us at support@potatomath.net about a purchase, safety concern or deletion. Tell us which feature is involved and how we can reach you. We may need to verify your authority before discussing an account.

See the Parent’s Guide in the app or at https://potatomath.net/parents for purchase controls, safer play and help.

## 10. How we use and protect data

RuN labs is responsible for the processing described here. We use data to provide the services you request, fulfil orders, meet legal obligations and pursue legitimate interests such as service reliability, fair play, security and fraud prevention where permitted. We rely on consent where required, including for optional crash reporting. You can withdraw it in Settings without affecting earlier lawful processing.

We use encrypted connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process information for the services described above. Data may be processed in India and other countries where these providers operate. International transfers are subject to applicable safeguards. Contact us for information about safeguards that apply to you.

We may disclose limited information when legally required. We may retain specific records for a binding tax, security or preservation obligation, or where necessary to resolve a dispute. The applicable legal period or the duration of the claim determines how long this takes. This does not require keeping a complete player profile.

Visiting potatomath.net is separate from signing into the game. Our web host processes connection details, including your IP address and requested page, to deliver and protect the site. Following a link to Google Play or opening your email app also involves that provider.

## 11. Your rights and updates

Email support@potatomath.net for help with privacy, deletion, purchases or a complaint. Depending on your location, you may request access, a portable copy, correction or deletion, object to processing, ask us to restrict it or complain to your local data protection authority. We may need to verify your identity. We use your message and related records to handle your request and keep them as needed to resolve it and meet legal obligations.

We publish dated revisions at https://potatomath.net/privacy-policy. Compatible versions check for updates when you open this policy and keep a copy for offline reading. Older versions may show the policy supplied with the app. A policy update does not grant consent. Where required, we will give additional notice or ask permission before a change takes effect.

For a privacy complaint, use the subject “Privacy request” and describe what you want us to check. If you disagree with a decision, reply in the same thread with the subject “Privacy appeal” and tell us what you want us to reconsider. If you cannot access the thread, start a new email with the date of your first request. You can contact the relevant authority without waiting for our review. See https://potatomath.net/support for help.
