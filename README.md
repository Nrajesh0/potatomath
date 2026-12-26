# Potato Math

Potato Math is an Android app for students preparing for banking, government recruitment, and other competitive exams. I built it to make the repetitive part of quant prep more enjoyable and help students get quicker at working out answers in their heads. You can spend a few minutes on a weak topic, learn a shortcut, or play a round of Math Drop when you want a break from regular drills.

## Practice for the exam

- **Speed Sprint** runs for 1, 2, or 5 minutes. Pick from four difficulty levels and ten operation modes, including mixed arithmetic, percentages, squares, roots and cubes, missing numbers, and two-step calculations. Correct streaks raise the pace, and missed questions can come back for another try.
- **Daily Gauntlet** gives you a new two-minute challenge each day. **Endless Surge** keeps going until you run out of lives, and **Smart Drill** picks an operation you’ve been struggling with.
- **Custom Drill Lab** lets you set number ranges, choose operations, and allow negative answers. Presets include two-digit multiplication, squares from 11 to 50, and percentage practice.
- **Exam Tricks Dojo** teaches 16 shortcuts with worked examples and practice. Topics include reverse percentages, Base-100 multiplication, divisibility, alligation, and work-rate problems.
- **Exam MCQ** gives you practice using unit digits and approximation to rule out answers. **Flash & Audio** lets you work from numbers shown in quick succession or questions read aloud by Android.
- **3-Minute Warm-Up** combines recall, mistakes, and a short mixed drill. **Memory Vault** helps you review tables, squares, cubes, and fraction-to-percentage conversions. **Mistake Notebook** saves missed questions and hints so you can try them again.

## Play a round

The **Quest Campaign** has 12 playable chapters and 98 stages. You earn stars, unlock chests, and work up from basic arithmetic to longer rounds that demand both speed and accuracy. Stages include boss rounds and can offer help after repeated attempts.

| Game | How it works |
| --- | --- |
| **Math Drop** | Type answers on the keypad to clear falling equations before they reach the bottom. |
| **True/False Blitz** | Decide whether each equation is correct before time runs out. |
| **Target Matrix** | Find the expressions in a grid that match the target number. |
| **Operator Rush** | Pick the missing operation that makes the equation true. |
| **Target 24** | Combine four numbers with arithmetic to reach 24. |
| **Split Duel** | Play against a friend on the same phone in a race to 10 or 15, or in a 60-second blitz. |

**Bot Arena** has six opponents with different pacing and accuracy. You can build your rating without an internet connection.

## See how you’re doing

- Check questions per minute, accuracy, personal bests, your skill radar, recent trends, and practice history in **Stats**. Share a score through Android if you want to.
- Set a daily practice goal, work through daily and weekly missions, and collect milestone chests. Reminders are optional.
- In **Studio**, unlock companions, coats, hats, effects, and titles. Companions offer small practice perks, and limited events can unlock companion themes. You can also spend coins on streak freezes and prestige stars. Settings offers app colors, keypad layouts, auto-submit, haptics, and five sound packs with separate controls for volume and companion voices.

## Android, privacy, and source

Potato Math runs on Android 7.0 and later. The application ID is `com.byrj.potato`. Core practice and games work offline, with no account or ads. Your progress is saved on your device. Sign in with Google or email for cloud backup. Google Play purchases and weekly rankings are coming soon. [Privacy policy](PRIVACY_POLICY.md) · [Terms of service](TERMS_OF_SERVICE.md)

The app uses Kotlin, Jetpack Compose, and Room. Install JDK 21 and Android SDK 36.1. Place the Firebase configuration for `com.byrj.potato.dev` in `app/src/debug/google-services.json`, then run the following command from the repository root.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

For performance testing, use the optimized developer APK. It inherits the Play build’s R8 and resource shrinking settings and keeps the developer codes and companion previews. The debug and developer variants share the same app ID and signing configuration. Use the same developer keystore to update an existing installation.

```sh
mkdir -p app/src/developer
cp app/src/debug/google-services.json app/src/developer/google-services.json
./gradlew :app:assembleDeveloper
```

The APK is in `app/build/outputs/apk/developer/app-developer.apk`. Use `assembleDebug` for debugger access.

## Android builds in GitHub Actions

The **Android Play and Developer Builds** workflow runs when a push to `main` raises `versionCode` in `app/build.gradle.kts`. You can also run it from the **Actions** tab. Both downloads are attached to the workflow run and its GitHub Release. The developer APK is published first as a prerelease. After the signed Play bundle passes verification, it is attached and the release is marked complete. A signing failure leaves the developer APK available in the prerelease.

| Download | Application ID | Use |
| --- | --- | --- |
| Play bundle (`.aab`) | `com.byrj.potato` | Upload to Play Console. Freya is available during her event window. |
| Developer APK (`.apk`) | `com.byrj.potato.dev` | Test performance and unlock preview companions using developer promo codes on a test account. Cloud coin grants require Worker approval of the tester UID. Installs alongside the Play app. |

Set `FIREBASE_DEV_CONFIG_BASE64` and `FIREBASE_PLAY_CONFIG_BASE64` to the base64-encoded Firebase Android configurations for the two packages. Both must match the Firebase project in `worker/wrangler.toml`.

Cloud requests use the Cloudflare Worker in `worker/`. Run `npm ci && npm run build && npm test` in that directory to check it locally. GitHub Actions runs a dry run. Publishing the Android app does not deploy the Worker or Firestore rules.

See the [account and weekly league launch checks](worker/LAUNCH.md) before shipping. Deploy updated Firestore rules before this client so notebook deletions can sync. The league stays in preview until enabled.

For the Play bundle, add `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` to the repository's Actions secrets. Set `KEY_ALIAS` if the Play upload key uses an alias other than `upload`. Upload the signed bundle from the workflow run in Play Console.

For developer APK updates, set `DEV_KEYSTORE_BASE64` to a separate, persistent developer keystore with alias `androiddebugkey` and the standard Android debug passwords. Without it, each run generates a fresh key and Android will require uninstalling the previous developer build before installing the new one.

Made by RuN labs. The current app code is proprietary. Bundled fonts and other third-party components retain their own terms. [License](LICENSE) · [Privacy policy](PRIVACY_POLICY.md) · [Terms of service](TERMS_OF_SERVICE.md) · [Contact](mailto:support@potatomath.net)
