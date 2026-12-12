# Legacy Potato Math Cloud Functions

The current Android app uses the [Cloudflare Worker](../worker/). These older functions share the same database and should stay undeployed. The root Firebase configuration only manages Firestore.

These Firebase Cloud Functions (`Node 20`, TypeScript, 2nd Gen) connect directly to Potato Math's Firestore database (`ai-studio-android-potatoma-3c20f765-b19e-425b-9dc3-94909886f158`):

- `verifyPlayPurchase`: Server-side validation of Google Play consumable IAP receipts (`pack_gems_starter`, `pack_gems_scholar`, `pack_gems_sovereign`, `pack_coins_treasury`) via Google Play Android Publisher API v3. Computes rewards exclusively from Google Play's verified product ID and quantity, prevents cross-account token replay via `/play_purchase_tokens/{tokenHash}`, records `/users/{uid}/receipts/{tokenHash}`, and atomically credits `sparkCoins`, `sparkGems`, `purchasedCoins`, and `purchasedGems`.
- `publishWeeklyLeaderboard`: Server-authoritative weekly ranking computation from validated, deduplicated gameplay sessions for the current week (`w_<weekNum>`), preventing fabricated client scores or lifetime XP submissions.
- `deleteUserAccountData`: Complete server-side deletion of `/users/{uid}` and all subcollections (`quests`, `sessions`, `receipts`, `leaderboard_sessions`), all `/weekly_leaderboard` entries across all weeks, scrubbing `/play_purchase_tokens` user linkage, and deleting the Firebase Auth user for Play Store Data Deletion compliance.
- `archiveWeeklyLeaderboard`: Weekly scheduled cleanup removing leaderboard rows older than 30 days.
