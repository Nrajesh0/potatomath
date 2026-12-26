package com.example.ui.components

import androidx.activity.compose.BackHandler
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
        body = "Your personal practice statistics are separate from shared rankings. Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.\n\nIn Private Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see the first word of your in-app nickname, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically.\n\nOnly add people you know. Choosing Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "Store, purchases and refunds",
        body = "The Store uses balances and owned items to show what you can unlock. Signed-in purchases and redemptions can update your cloud wallet and inventory. Paid coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.\n\nWe keep raw purchase tokens for pending orders and delivery or refund retries. We keep receipts and purchase token hashes to prevent duplicate credits. After deletion we remove user and order IDs from retained purchase records. We retain those limited records and settlement markers for duplicate prevention and refund checks without a fixed expiry."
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
        body = "Choose Settings → Account → Delete cloud account, or email support@potatomath.net from your registered address, even if you uninstalled the app. We verify ownership before acting. See https://potatomath.net/delete-account for instructions.\n\nOnce the service accepts deletion, it locks your account. Cloudflare Workers remove your sign-in, cloud progress, backups, wallet history, device lock, leaderboard entries, League membership, Rivals relationships and matches, reports under your account and invitation registration. Cleanup includes a 65-minute safety period for sign-in tokens. It can take longer if a service is unavailable or a step needs to be retried.\n\nIf you see an error, cannot confirm your request or still see account data after seven days, email support@potatomath.net with the request date. We can check the status and follow up. Never send a password or verification code. Applicable legal deadlines still apply.\n\nDeletion does not remove local copies you keep, results shared elsewhere, Google Play’s order history or the limited records described in sections 5 and 7. Installation IDs have a separate lifecycle. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_bloop",
        title = "Teenagers and families",
        body = "Potato Math is intended for teenagers aged 13 and older and adults. Local rules may require a parent or guardian’s permission for some features. If you need permission, ask before signing up, sharing information or buying anything. Use a nickname that does not identify you. Keep contact details out of your profile.\n\nParents can use Google Play purchase controls and Family Link. If you believe a child shared personal information without the required permission, email support@potatomath.net so we can investigate and arrange removal where appropriate."
    ),
    LegalSection(
        number = "10",
        mascotId = "mascot_mochi",
        title = "How we use and protect data",
        body = "RuN labs is responsible for the processing described here. We use data to provide the services you request, fulfil orders, meet legal obligations and pursue legitimate interests such as service reliability, fair play, security and fraud prevention where permitted. We rely on consent where required, including for optional crash reporting. You can withdraw it in Settings without affecting earlier lawful processing.\n\nWe use encrypted connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process information for the services described above. Data may be processed in India and other countries where these providers operate. International transfers are subject to applicable safeguards. Contact us for information about safeguards that apply to you.\n\nWe may disclose limited information when legally required. We may retain specific records for a binding tax, security or preservation obligation, or where necessary to resolve a dispute. The applicable legal period or the duration of the claim determines how long this takes. This does not require keeping a complete player profile."
    ),
    LegalSection(
        number = "11",
        mascotId = "mascot_pip",
        title = "Your rights and updates",
        body = "Email support@potatomath.net for help with privacy, deletion, purchases or a complaint. Depending on your location, you may request access, a portable copy, correction or deletion, object to processing, ask us to restrict it or complain to your local data protection authority. We may need to verify your identity. We use your message and related records to handle your request and keep them as needed to resolve it and meet legal obligations.\n\nWe publish dated revisions at https://potatomath.net/privacy-policy. Compatible versions check for updates when you open this policy and keep a copy for offline reading. Older versions may show the policy supplied with the app. A policy update does not grant consent. Where required, we will give additional notice or ask permission before a change takes effect."
    )
)

private val termsOfServiceSections = listOf(
    LegalSection(
        number = "01",
        mascotId = "mascot_pip",
        title = "Acceptance & scope",
        body = "These Terms of Service govern your use of the Potato Math Android application (com.byrj.potato and com.byrj.potato.dev), provided by RuN labs. By installing or using Potato Math, or by creating or signing into an optional cloud account, you agree to these Terms and our Privacy Policy. If you do not agree, please do not use the app."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "License & acceptable use",
        body = "RuN labs grants you a personal, non-exclusive, non-transferable, revocable license to use Potato Math for non-commercial mental math practice and gameplay. You agree not to reverse engineer or tamper with the app, Firestore rules, or API endpoints; automate or forge gameplay sessions, currency events, purchase tokens, or leaderboard scores; or use offensive or misleading names. Do not impersonate others, harass or threaten players, use hateful or sexual names, disclose private contact details, abuse invitations or interfere with fair play. We may hide names or restrict access for abuse. Use in-app reporting where available or email support@potatomath.net for help or an appeal."
    ),
    LegalSection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Optional cloud accounts",
        body = "Core practice drills, quest chapters, arcade games, and companion unlocks work offline without an account. If you choose to create an account or sign in (via Email/Password or Google Sign-In) for Cloud Backup, Weekly Global League leaderboards, or in-app purchases, you are responsible for keeping your login credentials secure and for activity under your account."
    ),
    LegalSection(
        number = "04",
        mascotId = "mascot_mochi",
        title = "Virtual currency & digital items",
        body = "Spark Coins, Spark Gems, companions, coats, hats, visual effects, titles, streak freezes, and prestige stars are virtual in-app items licensed solely for use inside Potato Math. They have no real-world monetary value, cannot be redeemed for cash, and cannot be sold, traded, or transferred between different accounts."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "In-app purchases, refunds & chargebacks",
        body = "Optional Gem and Coin packs are offered through Google Play Billing and are subject to Google Play’s Terms of Service and refund policies. Sign-in is required before purchasing so verified packs can be credited and restored safely. Consumable packs are delivered after server verification with Google Play. We deduct the currency from a canceled, voided or refunded pack only if it was credited. If you already spent it, future rewards in that currency first cover the shortfall. You can keep practicing and sync earned rewards to cover the difference. No new purchase is required."
    ),
    LegalSection(
        number = "06",
        mascotId = "mascot_pip",
        title = "Fair play, wallet verification & leaderboards",
        body = "To keep cloud sync and Weekly Global League leaderboards fair, ranked challenges are graded server-side and offline currency events are validated against official reward catalogs and session records. If automated checks detect tampered requests, duplicate claims, or implausible solve rates, affected rewards or scores may be held, adjusted, or rejected, and repeated abuse may result in cloud access suspension."
    ),
    LegalSection(
        number = "07",
        mascotId = "mascot_kibo",
        title = "Availability & account deletion",
        body = "To request deletion, choose Delete cloud account in Settings or email support@potatomath.net. Account access is locked on acceptance. Cleanup can require retries. If you see an error or need help, contact us. See https://potatomath.net/delete-account for instructions and the Privacy Policy for retention exceptions. While offline features stay available without internet, online features depend on Google Firebase, Cloudflare Workers, and Google Play, and may undergo maintenance, rate limits, or updates."
    ),
    LegalSection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Disclaimer & limitation of liability",
        body = "Potato Math is provided 'as is' and 'as available' for educational practice and entertainment. To the fullest extent permitted by applicable law, RuN labs disclaims implied warranties and is not liable for indirect or consequential damages, lost offline progress due to device loss, or exam outcomes."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_mochi",
        title = "Updates & contact",
        body = "We may update these Terms as Potato Math evolves by revising the 'Last updated' date and publishing the updated text in the app, on https://potatomath.net/terms.html, and on GitHub. For questions about these Terms, purchases, or account support, email support@potatomath.net."
    )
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
                            text = "Last updated ${notice.first?.date ?: "December 26, 2026"}\n${notice.second}",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(sections.size) { index ->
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
                                .padding(vertical = 22.dp),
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
                                Text(
                                    text = section.body,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
