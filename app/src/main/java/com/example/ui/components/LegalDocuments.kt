package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.SoundEffectEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily

enum class LegalDocumentKind {
    PRIVACY_POLICY,
    TERMS_OF_SERVICE
}

private data class LegalSection(
    val number: String,
    val mascotId: String,
    val title: String,
    val body: String
)

private val privacyPolicySections = listOf(
    LegalSection(
        number = "01",
        mascotId = "mascot_pip",
        title = "Your choices",
        body = "RuN labs, based in India, provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). You can practise maths, play offline games and track progress without signing in. Cloud backup, competitive play, purchases and crash reporting are optional. Availability varies by version, region and invitation.\n\nEven as a guest, an online device can check features through Firebase Remote Config and fetch this notice when you open it. Firebase Installations uses an installation ID. Firebase Remote Config also collects country code, language, time zone, system and app details to deliver configuration. Your country may be inferred from your IP address. Google and Cloudflare may process IP addresses, device and app information to deliver and secure these requests. Policy checks do not send your practice history or account details."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "Progress on this device",
        body = "Potato Math stores your nickname, preferences, scores, accuracy, speed, saved mistakes, fact mastery, training sessions, missions, quests, streaks, balances, companion bonds and unlocks in app storage. Clear app storage in Android Settings or uninstall to remove local progress. This does not delete your cloud account. Other people using the same installation may see local progress and settings."
    ),
    LegalSection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Accounts and cloud backup",
        body = "If you sign in with Google or email and password, Firebase Authentication handles sign-in. We use your email address, provider and Firebase user ID to manage your account. Google sign-in may provide a profile name. Potato Math displays your chosen nickname, which can be synced with your game progress. You can use the default nickname instead of entering a name. We keep a hash of an installation key with your account ID, session number and sign-in time to manage the active device.\n\nCloud Firestore and our Cloudflare Workers API store or process synced progress, including training history, answers saved for review, XP, wallet transactions, receipts, rewards and unlocks. We use these records to restore progress, verify results and prevent duplicate credits. We keep your cloud profile and backups while your account is active."
    ),
    LegalSection(
        number = "04",
        mascotId = "mascot_mochi",
        title = "Weekly dashboards, League and Private Rivals",
        body = "Your personal practice statistics are separate from shared rankings. Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.\n\nIn Private Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see the first word of your in-app nickname, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically.\n\nOnly add people you know. Choosing Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account.\n\nPrivate Rivals does not read your phone’s address book or import other people’s phone numbers or email addresses. You choose whom to invite by exchanging a game code. We store the request and the connection between the two game accounts so you can play again. Share codes privately."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "Store, purchases and refunds",
        body = "The Store uses balances and owned items to show what you can unlock. Signed-in purchases and redemptions can update your cloud wallet and inventory. Paid coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.\n\nWe keep raw purchase tokens for pending orders and delivery or refund retries. We use receipts and purchase token hashes to prevent duplicate credits. Receipts can include pack credits, refund adjustments, purchase type and the amount and currency confirmed by Google Play. We use these for order history, support and sales and refund reports. When you delete your account, we delete your receipts and remove user IDs, order IDs, purchase type and price details from retained purchase records. We keep those limited records and settlement markers without a fixed expiry. A matching token can be submitted again after an account is deleted. We use the records to prevent a second credit and check refunds. You can ask us to review whether a record still needs to be kept.\n\nIf you enter a GPA order number, we send it to our service to check the order with Google Play against your signed-in account. Where available, the check can show the original amount reported by Play. The Store shows verified credits, reversals and pending items. It may not show every charge. Google Play keeps your payment history.\n\nWhen you report a problem, you can review the email and leave out the order number. If you send it, we receive your email address, message and any details you include, such as the pack, order status, credits, app version and Android version. We use these to investigate and reply. Keep passwords, verification codes, payment details and unrelated receipts out of your message."
    ),
    LegalSection(
        number = "06",
        mascotId = "mascot_pip",
        title = "Reminders, invitations and audio",
        body = "You can enable daily reminders and, where available, private game invitations. For invitations we associate a Firebase Cloud Messaging token with the active installation. Turning alerts off in Rivals removes the server registration. We periodically clear registrations inactive for 30 days. Android notification settings control delivery on this device.\n\nAudio Drill sends generated questions to your Android text-to-speech engine. The app does not record your microphone. Vibration provides optional feedback. If you choose to share results, the receiving app handles the content you select."
    ),
    LegalSection(
        number = "07",
        mascotId = "mascot_kibo",
        title = "Crash reports and service logs",
        body = "Share crash reports is off by default. Firebase Crashlytics saves reports locally. If enabled in Settings, saved reports can be sent to Google on a later app start, including reports saved before you opted in. This setting applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next start. It cannot recall uploads already queued or sent.\n\nReports help diagnose crashes, freezes, local saves, sync, account recovery and Rivals problems. They may contain stack traces, exception messages, device and app details and installation identifiers. We do not add your account ID, nickname or answers to reports. Firebase starts removing crash traces and associated identifiers after 90 days.\n\nSeparately, Cloudflare processes operational logs to detect outages, slow requests, failed jobs, reward issues and purchase errors. Our monitoring events use categories, outcomes, status codes, timings and retry ranges. We omit player IDs, purchase tokens and answers from these events. Workers Logs retention is limited by Cloudflare to at most seven days. GitHub Actions checks service health and aggregate alert thresholds without publishing individual event data."
    ),
    LegalSection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Deleting your account",
        body = "Choose Settings → Account → Delete cloud account, or email support@potatomath.net from your registered address, even if you uninstalled the app. We verify ownership before acting. See https://potatomath.net/delete-account for instructions.\n\nOnce the service accepts deletion, it locks your account. Cloudflare Workers remove your sign-in, cloud progress, backups, wallet history, device lock, leaderboard entries, League membership, Rivals relationships and matches, reports under your account and invitation registration. Cleanup includes a 65-minute safety period for sign-in tokens. It can take longer if a service is unavailable or a step needs to be retried.\n\nIf you see an error, cannot confirm your request or still see account data after seven days, email support@potatomath.net with the request date. We can check the status and follow up. Never send a password or verification code. Applicable legal deadlines still apply.\n\nDeletion does not remove local copies you keep, results shared elsewhere, Google Play’s order history or the limited records described in sections 5 and 7. Installation IDs have a separate lifecycle. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems.\n\nBefore deleting your account, check your wallet and resolve any missing orders. Deleting removes your cloud balance and linked purchase history from the app. It does not request a refund from Google Play. Keeping offline progress does not preserve a recoverable cloud wallet."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_bloop",
        title = "Teenagers and families",
        body = "Potato Math is intended for teenagers aged 13 and older and adults. Local rules may require a parent or guardian’s permission for some features. If permission is required, stay offline and do not create an account, share information or make purchases until that requirement is met. A Google Play purchase approval covers the payment only. It does not give consent for other uses of personal data. Use a nickname that does not identify you. Keep contact details out of your profile.\n\nParents can use Google Play purchase controls and Family Link. If you believe a child shared personal information without the required permission, email support@potatomath.net so we can investigate and arrange removal where appropriate.\n\nA parent or guardian can contact us at support@potatomath.net about a purchase, safety concern or deletion. Tell us which feature is involved and how we can reach you. We may need to verify your authority before discussing an account.\n\nSee the Parent’s Guide in the app or at https://potatomath.net/parents for purchase controls, safer play and help."
    ),
    LegalSection(
        number = "10",
        mascotId = "mascot_mochi",
        title = "How we use and protect data",
        body = "RuN labs is responsible for the processing described here. We use data to provide the services you request, fulfil orders, meet legal obligations and pursue legitimate interests such as service reliability, fair play, security and fraud prevention where permitted. We rely on consent where required, including for optional crash reporting. You can withdraw it in Settings without affecting earlier lawful processing.\n\nWe use encrypted connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process information for the services described above. Data may be processed in India and other countries where these providers operate. International transfers are subject to applicable safeguards. Contact us for information about safeguards that apply to you.\n\nWe may disclose limited information when legally required. We may retain specific records for a binding tax, security or preservation obligation, or where necessary to resolve a dispute. The applicable legal period or the duration of the claim determines how long this takes. This does not require keeping a complete player profile.\n\nVisiting potatomath.net is separate from signing into the game. Our web host processes connection details, including your IP address and requested page, to deliver and protect the site. Following a link to Google Play or opening your email app also involves that provider."
    ),
    LegalSection(
        number = "11",
        mascotId = "mascot_pip",
        title = "Your rights and updates",
        body = "Email support@potatomath.net for help with privacy, deletion, purchases or a complaint. Depending on your location, you may request access, a portable copy, correction or deletion, object to processing, ask us to restrict it or complain to your local data protection authority. We may need to verify your identity. We use your message and related records to handle your request and keep them as needed to resolve it and meet legal obligations.\n\nWe publish dated revisions at https://potatomath.net/privacy-policy. Compatible versions check for updates when you open this policy and keep a copy for offline reading. Older versions may show the policy supplied with the app. A policy update does not grant consent. Where required, we will give additional notice or ask permission before a change takes effect.\n\nFor a privacy complaint, use the subject “Privacy request” and describe what you want us to check. If you disagree with a decision, reply in the same thread with the subject “Privacy appeal” and tell us what you want us to reconsider. If you cannot access the thread, start a new email with the date of your first request. You can contact the relevant authority without waiting for our review. See https://potatomath.net/support for help."
    )
)

private val termsOfServiceSections = listOf(
    LegalSection(
        number = "01",
        mascotId = "mascot_pip",
        title = "Acceptance & scope",
        body = "RuN labs, an independent developer in India, provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). These Terms apply to offline practice, online features and purchases. By using Potato Math you agree to these Terms. If you do not agree, please do not use the app. Our Privacy Policy at https://potatomath.net/privacy-policy explains how we handle data. Optional permissions remain your choice.\n\nPotato Math is intended for people aged 13 and older. If you are a minor, review these Terms with a parent or guardian and obtain any required permission before creating an account, playing online or making a purchase. Only use a payment method you are authorized to use."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "License & acceptable use",
        body = "RuN labs grants you a personal, non-exclusive, non-transferable, revocable license to use Potato Math for non-commercial mental math practice and gameplay. You agree not to reverse engineer or tamper with the app, Firestore rules, or API endpoints. Do not automate or forge gameplay sessions, currency events, purchase tokens, or leaderboard scores. Do not use offensive or misleading names. Do not impersonate others, harass or threaten players, use hateful or sexual names, disclose private contact details, abuse invitations or interfere with fair play. We may hide names or restrict access for abuse. Use in-app reporting where available or email support@potatomath.net for help or an appeal.\n\nRuN labs and its licensors retain their rights in the software, artwork, characters and learning materials. Unlocking an item does not transfer ownership of that artwork. Nothing here restricts uses that applicable law protects."
    ),
    LegalSection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Optional cloud accounts",
        body = "Core practice drills, quest chapters, arcade games, and companion unlocks work offline without an account. If you choose to create an account or sign in (via Email/Password or Google Sign-In) for Cloud Backup, Weekly Global League leaderboards, or in-app purchases, you are responsible for keeping your login credentials secure and for activity under your account.\n\nKeep your login private. On a shared device, check both the Potato Math account and the Google Play account before buying. If you suspect unauthorized access, secure your sign-in account and contact support@potatomath.net promptly."
    ),
    LegalSection(
        number = "04",
        mascotId = "mascot_mochi",
        title = "Virtual currency & digital items",
        body = "Spark Coins, Spark Gems, companions, coats, hats, visual effects, titles, streak freezes, and prestige stars are virtual in-app items licensed solely for use inside Potato Math. They have no real-world monetary value, cannot be redeemed for cash, and cannot be sold, traded, or transferred between different accounts.\n\nCoin and gem packs are consumable. A completed purchase credits the linked Potato Math account once. Syncing that account restores its current cloud balance. It does not issue another pack or restore currency already spent."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "In-app purchases, refunds & chargebacks",
        body = "Optional Gem and Coin packs are offered through Google Play Billing and are subject to Google Play’s Terms of Service and refund policies. Sign-in is required before purchasing so verified packs can be credited and restored safely. Consumable packs are delivered after server verification with Google Play. We deduct the currency from a canceled, voided or refunded pack only if it was credited. If you spent the refunded currency and your balance falls short, spending pauses until you cover the shortfall. You can keep practicing and sync earned rewards to cover the difference. No new purchase is required.\n\nCheck the pack, quantity, price and paying account on the Google Play screen before confirming. Availability and offers can vary by region, account and time. Promotional prices apply only when shown for your order at checkout. Cancel if the price or account is unexpected.\n\nIf a payment is pending or you were charged without receiving a pack, do not pay again. Reopen the app online with the original account, check Store order history and compare it with Google Play. For missing rewards, duplicate charges or an unauthorized payment, see https://potatomath.net/payment-help or contact support@potatomath.net. Refund requests are subject to Google Play procedures and applicable consumer rights.\n\nFor a confirmed quantity refund, we reverse the credited units that were refunded. If the amount refunded does not match a whole number of packs or you dispute the balance, contact us for review. We check the payment record and wallet history before making corrections."
    ),
    LegalSection(
        number = "06",
        mascotId = "mascot_pip",
        title = "Fair play, wallet verification & leaderboards",
        body = "To keep cloud sync and Weekly Global League leaderboards fair, ranked challenges are graded server-side and offline currency events are validated against official reward catalogs and session records. If automated checks detect tampered requests, duplicate claims, or implausible solve rates, affected rewards or scores may be held, adjusted, or rejected, and repeated abuse may result in cloud access suspension.\n\nIf access is restricted or a reward is held, you can appeal by emailing support@potatomath.net with the feature, approximate date and what happened. We may check account activity and relevant transaction records. Do not send credentials."
    ),
    LegalSection(
        number = "07",
        mascotId = "mascot_kibo",
        title = "Availability & account deletion",
        body = "To request deletion, choose Delete cloud account in Settings or email support@potatomath.net. Account access is locked on acceptance. Cleanup can require retries. If you see an error or need help, contact us. See https://potatomath.net/delete-account for instructions and the Privacy Policy for retention exceptions. While offline features stay available without internet, online features depend on Google Firebase, Cloudflare Workers, and Google Play, and may undergo maintenance, rate limits, or updates.\n\nResolve pending orders and check your balance before deleting your account. Deletion removes the cloud wallet and account-linked unlocks. Creating a new account with the same email does not restore them. Deletion does not automatically refund purchases or erase Google Play records. If the Store closes, you may lose access to unused currency and items that depend on online services. Keep your Play receipts. For an undelivered order or unused paid balance, email support@potatomath.net with the pack and purchase date. We will check your order and explain the available options, including any remedy required by law. A shutdown does not automatically convert currency to cash or limit your statutory rights."
    ),
    LegalSection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Disclaimer & limitation of liability",
        body = "Potato Math is provided 'as is' and 'as available' for educational practice and entertainment. To the fullest extent permitted by applicable law, RuN labs disclaims implied warranties and is not liable for indirect or consequential damages, lost offline progress due to device loss, or exam outcomes.\n\nThese limits apply only where lawful. They do not remove consumer protections or remedies that cannot be waived. You may contact us to resolve a dispute or use a consumer authority or court available to you under applicable law."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_mochi",
        title = "Updates & contact",
        body = "We publish dated updates at https://potatomath.net/terms. Compatible apps check for updates when you open the Terms and can show a saved copy offline. Where required, we will give additional notice or request agreement before material changes apply. For help or complaints, visit https://potatomath.net/support or email support@potatomath.net.\n\nFor a payment complaint, include the pack, approximate purchase time and what went wrong. Our first-response target is 24 hours for payment issues. Resolution may take longer. To appeal, reply in the same thread and explain what you want reviewed. Never send passwords, payment PINs or card details. Parents and guardians can read https://potatomath.net/parents."
    )
)

private val privacyHighlights = listOf(
    "Practise offline without an account. Going online can still send device and network details, even as a guest.",
    "Sign in for cloud backup, competition and purchases. Crash reporting is optional. We don’t sell personal information.",
    "Google Play handles payments. Deleting your cloud account removes your wallet, but limited records remain for refunds and duplicate checks."
)

private val termsHighlights = listOf(
    "You can practise for free. Keep your login private, play fairly and respect other players.",
    "Check the pack, price and account in Google Play. Coins and Gems are for use in Potato Math. You don’t need to buy more to clear a refund shortfall.",
    "If rewards are missing, don’t pay again. Check your orders before deleting an account or clearing app data."
)

private val parentGuide = listOf(
    "Choose how to play" to "Potato Math is for ages 13 and up. For a teenager, review the privacy policy together before going online. Where parental consent is required, keep play offline until it is in place. Practice works without a login. Online guest devices can still contact our service providers.",
    "Set spending controls" to "You don’t need to buy anything to practise. On an eligible supervised account, open Family Link, choose your child, then look under Controls, Google Play and purchase approvals. Choose the approval level you want. Check the paying Google account and final price before approving. Keep your payment PIN private.",
    "Check a charge" to "If a pack is missing, don’t buy it again. Reopen Potato Math online with the original account. Compare Store order history with the paying account’s Google Play order history. Ask Google Play about a refund or an unfamiliar charge promptly. Deleting a game account won’t refund a purchase.",
    "Play safely with friends" to "Choose a nickname that hides your real name, school and location. Share a game code privately with someone you know. If something feels wrong, stop playing with that person, use Report or Block where available and tell a trusted adult.",
    "Review data and get help" to "Review crash reporting on shared devices. To delete cloud data, choose Settings → Account → Delete cloud account. Resolve missing orders first. Email support@potatomath.net for privacy, safety or payment help. Include the feature and approximate time. We may need to verify your authority. Never send a password, verification code, card details or payment PIN."
)

@Composable
fun LegalDocumentFullScreenPage(
    kind: LegalDocumentKind,
    backContentDescription: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val isPrivacy = kind == LegalDocumentKind.PRIVACY_POLICY
    val context = LocalContext.current.applicationContext
    val reader = if (isPrivacy) PolicyUpdates else TermsUpdates
    val notice = produceState<Pair<PolicyCopy?, String>>(
        null to "Included with the app · Checking for updates", context, kind
    ) {
        val local = reader.cached(context)
        if (local != null) value = local to "Saved copy · Checking for updates"
        val remote = reader.refresh(context)
        value = when {
            remote != null -> remote to "Checked online"
            local != null -> local to "Saved copy · Unable to check for updates"
            else -> null to "Included with the app · Unable to check for updates"
        }
    }.value
    val fallback = if (isPrivacy) privacyPolicySections else termsOfServiceSections
    val sections = notice.first?.entries?.mapIndexed { i, entry ->
        LegalSection((i + 1).toString().padStart(2, '0'),
            fallback[i % fallback.size].mascotId, entry.first, entry.second)
    } ?: fallback
    val pageTag = if (isPrivacy) "privacy_policy_page" else "terms_of_service_page"
    val backTag = if (isPrivacy) "privacy_back_button" else "terms_back_button"
    val itemPrefix = if (isPrivacy) "privacy_pledge_" else "terms_section_"

    var showGuide by rememberSaveable(kind) { mutableStateOf(false) }
    var expanded by rememberSaveable(kind) { mutableStateOf(arrayListOf<Int>()) }
    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(pageTag),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        SoundEffectEngine.playTap()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(backTag)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 4.dp, bottom = 52.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 26.dp)
                    ) {
                        Text(
                            text = if (isPrivacy) "PRIVACY POLICY" else "TERMS OF SERVICE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp
                            ),
                            color = palette.emeraldDeep
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isPrivacy) {
                                "Offline by default. Transparent when you sync."
                            } else {
                                "Clear rules for practice, cloud sync, and Play purchases."
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 34.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Last updated ${notice.first?.date ?: "January 2, 2027"}\n${notice.second}",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if ((notice.first?.revision ?: reader.BUNDLED) == reader.BUNDLED) {
                            Text(if (isPrivacy) "Your privacy in brief" else "The rules in brief",
                                style = MaterialTheme.typography.titleLarge)
                            for (point in if (isPrivacy) privacyHighlights else termsHighlights) {
                                Text("•  $point", style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp))
                            }
                        }
                        TextButton(onClick = { showGuide = !showGuide },
                            modifier = Modifier.testTag("legal_parents")) {
                            Text(if (showGuide) "Close Parent’s Guide" else "Read the Parent’s Guide")
                        }
                        if (showGuide) {
                            for ((heading, paragraph) in parentGuide) {
                                Text(heading, style = MaterialTheme.typography.titleMedium)
                                Text(paragraph, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp))
                            }
                            TextButton(onClick = { showGuide = false }) { Text("Close guide") }
                        }
                        Text(if (isPrivacy) "Full privacy policy" else "Full terms of service",
                            style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = {
                            expanded = if (expanded.size == sections.size) arrayListOf() else ArrayList(sections.indices.toList())
                        }, modifier = Modifier.testTag("legal_expand_all")) {
                            Text(if (expanded.size == sections.size) "Collapse all" else "Expand all")
                        }
                    }
                }

                items(sections.size) { index ->
                    val open = index in expanded
                    val section = sections[index]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("$itemPrefix${section.number}")
                    ) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.45f),
                            thickness = 0.8.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                                .clickable(role = Role.Button) {
                                    expanded = ArrayList(expanded).apply {
                                        if (open) removeAll { it == index } else add(index)
                                    }
                                }
                                .padding(vertical = 18.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            MascotAvatar2D(
                                mascotId = section.mascotId,
                                mood = PipMood.IDLE,
                                size = 50.dp,
                                animated = false,
                                modifier = Modifier.padding(top = 2.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = section.number,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = palette.emeraldDeep
                                    )
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Text(if (open) "−  Hide" else "+  Read", color = palette.emeraldDeep,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (open) {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(text = section.body, modifier = Modifier.padding(bottom = 22.dp),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.45f),
                            thickness = 0.8.dp
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = "Potato Math v${BuildConfig.VERSION_NAME} · RuN labs",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}
