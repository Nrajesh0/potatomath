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
        title = "About this policy & offline-first promise",
        body = "This privacy policy applies to Potato Math (Android package com.byrj.potato and developer test package com.byrj.potato.dev), developed and published by By Rj. Potato Math is a mental maths practice app for students and competitive exam aspirants. You can use all core drills, quest chapters, arcade games, and companion unlocks 100% offline on your device without creating an account. Online features such as Cloud Backup, Weekly Global League leaderboards, and In-App Purchases are completely optional."
    ),
    LegalSection(
        number = "02",
        mascotId = "mascot_kibo",
        title = "Information stored on your device",
        body = "When you use Potato Math offline, your chosen nickname, practice history, scores, accuracy, speed (QPM), saved mistake notebook entries, memory vault fact mastery, daily and weekly missions, quest stars, streaks, coins, gems, purchase receipt hashes, unlocked companions/themes, and app preferences stay in Android’s app-private storage on your device. This data runs your training sessions and tracks your progress locally."
    ),
    LegalSection(
        number = "03",
        mascotId = "mascot_astro",
        title = "Optional account, Firebase cloud backup & leaderboards",
        body = "If your device is online at launch or settings refresh, the app checks Firebase Remote Config (and Firebase Installations) for non-personal feature availability flags without sending your scores or nickname. If you choose to create an account or sign in (via Email/Password or Google Sign-In) to back up your progress or join online leaderboards, we use Google Firebase (Firebase Authentication, Cloud Firestore, and Firebase Remote Config) together with our authenticated Cloudflare Workers API gateway. When signed in, we process and store your email address, display nickname, unique authentication ID (UID), and your progress snapshot (streaks, XP, quests, sessions, missions, operation stats, memory mastery, mistakes, wallet ledger, claimed chests, receipts, and unlocked items) so you can sync and restore across devices. To keep one installation active per account, we receive an app installation key and store its hash with your account ID, sign-in time, and session number. For a ranked sprint, we process question IDs, your answers, and response times to calculate your score. We link results and prize records to your account. The original sprint leaderboard shows a generated alias, division, weekly XP, and best pace. If you join Potato League, your group sees your chosen league nickname, mascot, weekly score and podium status. Eligible practice synced after joining contributes to that score. We keep up to 12 weekly results. Your account ID is not shown to other players. A cached score may remain visible for about a minute after removal, and completed weekly boards are pruned after 30 days. If you stay offline or without an account, none of your training data or identity leaves your device."
    ),
    LegalSection(
        number = "04",
        mascotId = "mascot_mochi",
        title = "In-app purchases & Google Play verification",
        body = "Optional coin and gem packs require sign-in. Google Play handles payment. We do not receive your card or bank details. We send Play a hashed account identifier for new orders. Earlier orders may use your Firebase ID. Our server checks the purchase token, product, quantity, order ID, account and payment status with Google Play to credit packs once and apply refunds. We store raw tokens for pending orders and delivery or refund retries. We keep receipts and token hashes to prevent duplicate credits. After account deletion, retained transaction records have the account and order IDs removed."
    ),
    LegalSection(
        number = "05",
        mascotId = "mascot_bloop",
        title = "Third-party services & zero ads",
        body = "Potato Math has no third-party advertising networks, no ad SDKs, no data-broker tracking, and never sells your personal information. We rely only on essential platform services when you use the corresponding feature: Google Firebase (optional sign-in, Cloud Firestore backup, and non-personal Remote Config flags), Cloudflare Workers (potatomath-api.byrj-dev.workers.dev as an encrypted HTTPS API gateway verifying Firebase ID tokens and communicating with Firestore, Firebase Auth, and Google Play APIs), Google Play Services & Google Play Billing (distribution and optional purchases), and Android Text-to-Speech locally on-device for Audio Drill.\n\nOptional diagnostics are off by default. Firebase Crashlytics stores reports locally. If you enable Share crash reports in Settings, on subsequent app starts we ask Google Firebase to process saved reports about crashes, app freezes, local saves, cloud sync, account recovery and Rivals connection or answer confirmation problems to improve reliability. Reports can include stack traces, exception messages, app and device details and installation identifiers. We do not add your account ID, nickname or answers. This choice applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next app start and does not recall reports already sent."
    ),
    LegalSection(
        number = "06",
        mascotId = "mascot_pip",
        title = "Optional permissions & audio",
        body = "Notifications (POST_NOTIFICATIONS) are used only for daily practice reminders that you enable, and can be turned off at any time. Vibration provides optional haptic feedback. Network permissions are used only for optional sign-in, Cloud Backup, leaderboards, Remote Config, and Play Billing. Audio Drill sends generated math problems to your device’s Android text-to-speech engine and never records your microphone. Potato Math never requests camera, microphone, contacts, location, or media file access."
    ),
    LegalSection(
        number = "07",
        mascotId = "mascot_kibo",
        title = "Data security & sharing results",
        body = "Local progress is stored inside Android’s sandboxed app-private storage with OS cloud backup disabled. When you use optional Cloud Backup, sign-in, leaderboards, or purchase verification, all data sent between your device, Cloudflare Workers, and Google Cloud / Firebase is encrypted in transit using HTTPS/TLS and encrypted at rest on Google Cloud servers. If you tap Share on a score card, Android passes only that text to the app you choose."
    ),
    LegalSection(
        number = "08",
        mascotId = "mascot_astro",
        title = "Data retention & complete account deletion",
        body = "Offline data remains on your device until you clear Potato Math’s storage in Android Settings or uninstall the app. If you create an optional cloud account, your cloud backup is retained while your account is active. You can permanently delete your cloud account and personal data at any time using Delete Cloud Account & Data inside the app (which locks further sync immediately, deletes your Firebase Auth user, profile/subcollections, and leaderboard entries via resumable background sweeps every 10 minutes until complete while honoring up to a 65-minute authentication token window, and scrubs personal identifiers from anonymized purchase token hashes kept for anti-replay/refund compliance alongside non-personal weekly settlement markers), or by emailing support@potatomath.net from your registered email address (completed within 7 days) or via https://potatomath.net/delete-account.html. Completed weekly leaderboard archives are pruned after 30 days."
    ),
    LegalSection(
        number = "09",
        mascotId = "mascot_bloop",
        title = "Children & families",
        body = "Potato Math can be used completely offline with a nickname and requires no personal information for core math practice. Parents and guardians can supervise optional cloud sign-in and manage or restrict in-app purchases through Google Play Family Link and Play Store password controls. If a parent or guardian believes a child has created a cloud account without permission, email support@potatomath.net and we will promptly delete the account and its data."
    ),
    LegalSection(
        number = "10",
        mascotId = "mascot_mochi",
        title = "Contact & policy updates",
        body = "By Rj is the data controller for Potato Math. For privacy questions, account/data deletion requests, or purchase support, email support@potatomath.net. When we update this policy to reflect new features, we revise the 'Last updated' date above and publish the updated text in the app, on https://potatomath.net/privacy-policy.html, and on GitHub."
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
        body = "You may stop using Potato Math at any time, or permanently delete your cloud account and associated cloud data using Delete Cloud Account & Data inside the app, at https://potatomath.net/delete-account.html, or by emailing support@potatomath.net. While offline features stay available without internet, online features depend on Google Firebase, Cloudflare Workers, and Google Play, and may undergo maintenance, rate limits, or updates."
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
                            text = if (isPrivacy) "Last updated December 18, 2026" else "Last updated December 13, 2026",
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
