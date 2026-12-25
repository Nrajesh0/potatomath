# Companion operations

## One-time setup

1. Choose a dedicated hostname in your Cloudflare zone. Create a Cloudflare Access self-hosted application for the **entire hostname** before adding the Worker domain. Use Google sign-in, one exact operator email, MFA at Google, a short session, and no bypass rules. Leave the existing Android API hostname independent.
2. Bind the hostname to the Potato Math Worker. Configure Worker secrets `ADMIN_HOST` (hostname only), `ADMIN_EMAIL` (approved Google email), `ACCESS_TEAM` (team slug only) and `ACCESS_AUD` (the application audience). Keep these values out of Git. Missing settings deny management access.
3. Open `https://<hostname>/admin` after deployment. Verify an incognito browser gets the Access login, a second account is denied, and the public API host returns 403 for /admin and /admin/config. Verify the approved account sees Freya on her original window and Rio coming soon. Use a separate staging Worker and database for write tests. Never test a giveaway against production.
4. Verify the public /companions feed before distributing Android. Only current offers and teasers and the optional update message belong there. The Worker caches for 30 seconds and foreground Play apps poll every 90 seconds. The wallet rechecks purchases against Firestore at sync. Avoid price changes near the end of an event. An offline purchase that arrives after closing or at an old price can be held for reconciliation.

## Operating the dashboard

- **Companions** opens visibility and coin price editing. Legacy preserves Freya's existing player-relative window. A scheduled event shows a teaser before its start, goes live at start and closes at the exclusive end. Times display in the browser's time zone and are stored as UTC milliseconds. Default duration is 30 days, maximum 90. Hide now requires confirmation. It stops new purchases while retaining owner access. Existing accessory costs follow the catalog.
- **Calendar** lists scheduled events. **History** keeps the last ten configurations available to restore as new revisions. Reload after a stale edit warning. Restores do not undo claims or change reward campaigns.
- **Update prompt** controls the dismissible Play prompt starting with version code 56. Set the target only after a newer build is available. Older builds still use Firebase Remote Config. An explicit off setting suppresses reminders on supported clients.
- **Redeem codes** require a unique code and a total claim limit. **Gifts** are claimable once by each eligible synced account, including accounts joining during the window. Both use the existing wallet ledger. Stop expired campaigns to leave room for future ones. Stopping cannot take back rewards. At most 50 gifts may be enabled simultaneously.
- To revoke access remove the operator from the Access policy, revoke their sessions and remove ADMIN_EMAIL. Do not disable authentication for troubleshooting.

[Cloudflare Access JWT validation](https://developers.cloudflare.com/cloudflare-one/access-controls/applications/http-apps/authorization-cookie/validating-json/)
