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
        title = "What you can use offline",
        body = "By Rj provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). You can practise maths, play offline games and track progress without an account. Cloud backup, ranked play, private duels, purchases and crash reporting are optional.\n\nWhen connected, even without signing in, the app can check feature availability and update settings through Firebase Remote Config. Firebase Installations uses an installation ID. Google and Cloudflare may process IP addresses, device and app information to deliver and secure their services. These checks do not need your practice answers."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "Progress on this device",
        body = "Potato Math stores your nickname, preferences, scores, accuracy, speed, saved mistakes, fact mastery, training sessions, missions, quests, streaks, balances and unlocks in app storage. Clear app storage in Android Settings or uninstall to remove local progress. This does not delete your cloud account. Other people using the same installation may see local progress and settings."
    ),
    LegalSection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Accounts and cloud backup",
        body = "If you sign in with Google or email and password, Firebase Authentication handles sign-in. We use your email address, profile name, provider and Firebase user ID to manage your account. We keep a hash of an installation key with your account ID, session number and sign-in time to manage the active device.\n\nCloud Firestore and our Cloudflare Workers API store or process synced progress, including training history, answers saved for review, XP, wallet transactions, receipts, rewards and unlocks. We use these records to restore progress, verify results and prevent duplicate credits. We keep your cloud profile and backups while your account is active."
    ),
    LegalSection(
        number = "04",
        mascotId = "mascot_mochi",
        title = "League and private Rivals",
        body = "Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.\n\nIn invitation-only Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see your profile first name, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically. Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "Purchases and refunds",
        body = "Coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.\n\nWe keep raw tokens for pending orders and delivery or refund retries. We keep receipts and purchase token hashes to prevent duplicate credits. After deletion we remove user and order IDs from retained purchase records. We retain those limited records and settlement markers for duplicate prevention and refund checks without a fixed expiry."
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
        title = "Security and account deletion",
        body = "We use encrypted network connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process data for the services described above.\n\nUse Delete cloud account in the app, or email support@potatomath.net from your registered address. See https://potatomath.net/delete-account for instructions. We verify ownership and complete email deletion requests within seven days. Once accepted, in-app deletion locks the account. Background cleanup removes the login, cloud profile, backups, device lock, leaderboard entries, league membership, Rivals data, invitation registration and linked wallet records. Cleanup can take multiple attempts and includes a safety period of up to 65 minutes for existing sign-in tokens.\n\nAccount deletion does not erase copies you shared, Google Play order history, the limited records in section 5 or previously submitted diagnostics and operational logs in section 7. Provider backups and installation identifiers have separate lifecycles. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_bloop",
        title = "Children and families",
        body = "Families can use core practice offline without creating an account. Parents and guardians should supervise online features, friend requests and purchases. Use a nickname that does not reveal personal details. Google Play purchase authentication and Family Link can help restrict spending. If a child has shared information without permission, contact support@potatomath.net so we can review the request and arrange deletion."
    ),
    LegalSection(
        number = "10",
        mascotId = "mascot_mochi",
        title = "Contact and updates",
        body = "By Rj is responsible for Potato Math and its handling of personal data. Email support@potatomath.net for privacy, deletion or purchase questions. We publish revisions at https://potatomath.net/privacy-policy and update the date above. Provider information is available at https://firebase.google.com/support/privacy, https://policies.google.com/privacy and https://www.cloudflare.com/privacypolicy/."
    )
)

private val termsOfServiceSections = listOf(
    LegalSection(
        number = "01",
        mascotId = "mascot_pip",
        title = "Acceptance & scope",
        body = "These Terms of Service govern your use of the Potato Math Android application (com.byrj.potato and com.byrj.potato.dev), provided by By Rj. By installing or using Potato Math, or by creating or signing into an optional cloud account, you agree to these Terms and our Privacy Policy. If you do not agree, please do not use the app."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "License & acceptable use",
        body = "By Rj grants you a personal, non-exclusive, non-transferable, revocable license to use Potato Math for non-commercial mental math practice and gameplay. You agree not to reverse engineer or tamper with the app, Firestore rules, or API endpoints; automate or forge gameplay sessions, currency events, purchase tokens, or leaderboard scores; or use offensive or misleading names on the Weekly Global League."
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
        body = "You may stop using Potato Math at any time, or permanently delete your cloud account and associated cloud data using Delete cloud account inside the app, at https://potatomath.net/delete-account.html, or by emailing support@potatomath.net. While offline features stay available without internet, online features depend on Google Firebase, Cloudflare Workers, and Google Play, and may undergo maintenance, rate limits, or updates."
    ),
    LegalSection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Disclaimer & limitation of liability",
        body = "Potato Math is provided 'as is' and 'as available' for educational practice and entertainment. To the fullest extent permitted by applicable law, By Rj disclaims implied warranties and is not liable for indirect or consequential damages, lost offline progress due to device loss, or exam outcomes."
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
    val sections = if (isPrivacy) privacyPolicySections else termsOfServiceSections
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
                            text = if (isPrivacy) "Last updated December 19, 2026" else "Last updated December 13, 2026",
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
                            text = "Potato Math v${BuildConfig.VERSION_NAME} · By Rj",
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
