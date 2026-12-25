# Companion operations

## One-time setup

1. In the app's existing Firebase project, enable Authentication → Sign-in method → Google. In Project settings → General register a Web app for the dashboard. Use its public web API key, never a service account key. Keep the existing Android registration unchanged.
2. Choose the exact Worker hostname, e.g. `potatomath-api.byrj-dev.workers.dev`, or a dedicated custom hostname bound to that Worker. In Firebase Authentication → Settings → Authorized domains add only that hostname. Use HTTPS. Allow the Google popup. Use a dedicated web API key restricted to this site's referrer and the required Firebase Authentication APIs. Keep Google two-step verification enabled.
3. Sign in to Potato Math with the intended Google account first. In Firebase Authentication → Users verify the Google provider, email and exact UID. Configure Worker secrets `ADMIN_HOST` (hostname only), `ADMIN_EMAIL`, `ADMIN_UID`, `FIREBASE_WEB_API_KEY`. The Worker uses its existing FIREBASE_PROJECT_ID. The web key is visible to browsers by design. No Google client secret, Cloudflare Access subscription or payment method is needed for this authentication flow.
4. After deployment visit https://<hostname>/admin. A public sign-in screen is expected. Verify unsigned requests to /admin/config and /admin/offer return 403, another Google account cannot load data and the approved Google account sees the roster. Signing out clears dashboard state. Reloading requires Google sign-in. The Worker accepts tokens only within 30 minutes of authentication. Use staging for writes.
5. Verify the public /companions feed before distributing Android. Only current offers and teasers and the optional update message belong there. The Worker caches for 30 seconds and foreground Play apps poll every 90 seconds. The wallet rechecks purchases against Firestore at sync. Avoid price changes near the end of an event. An offline purchase that arrives after closing or at an old price can be held for reconciliation.

## Operating the dashboard

- **Companions** opens visibility and coin price editing. Legacy preserves Freya's existing player-relative window. A scheduled event shows a teaser before its start, goes live at start and closes at the exclusive end. Times display in the browser's time zone and are stored as UTC milliseconds. Default duration is 30 days, maximum 90. Hide now requires confirmation. It stops new purchases while retaining owner access. Existing accessory costs follow the catalog.
- **Calendar** lists scheduled events. **History** keeps the last ten configurations available to restore as new revisions. Reload after a stale edit warning. Restores do not undo claims or change reward campaigns.
- **Update prompt** controls the dismissible Play prompt starting with version code 56. Set the target only after a newer build is available. Older builds still use Firebase Remote Config. An explicit off setting suppresses reminders on supported clients.
- **Redeem codes** require a unique code and a total claim limit. **Gifts** are claimable once by each eligible synced account, including accounts joining during the window. Both use the existing wallet ledger. Stop expired campaigns to leave room for future ones. Stopping cannot take back rewards. At most 50 gifts may be enabled simultaneously.
- To revoke access immediately remove ADMIN_UID from the Worker and deploy the changed binding. Revoke the account's Firebase sessions as well. Already-issued ID tokens are checked locally and can otherwise remain valid during the 30-minute session window.

[Firebase Google sign-in](https://firebase.google.com/docs/auth/web/google-signin) · [Verify Firebase ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens)
