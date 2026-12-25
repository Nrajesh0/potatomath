# Companion operations

## One-time setup

1. Choose a permanent HTTPS hostname. The existing potatomath-api.byrj-dev.workers.dev hostname can be used. A dedicated admin subdomain attached to the Worker is preferable for isolation. Changing hostnames requires new passkey enrollment. No Cloudflare Zero Trust plan is required.
2. In the existing Firebase project, enable Authentication → Sign-in method → Google. Register a web app in Project settings → General. Add the exact hostname under Authentication → Settings → Authorized domains. Use its public Firebase Web API key with the appropriate HTTPS referrer and Firebase Auth API restrictions. The browser sees this public key by design. Never expose a service-account key.
3. Sign into Potato Math once with your intended Google account. In Firebase Authentication → Users confirm the Google provider and copy the UID of that exact account. Secure Google, Cloudflare and GitHub with strong MFA and offline recovery codes. The Worker service account needs firebaseauth.users.get to check revocation and disabled accounts. Do not grant project Owner.
4. Under Workers & Pages → potatomath-api → Settings → Variables and Secrets add ADMIN_HOST (hostname only), ADMIN_EMAIL, ADMIN_UID, FIREBASE_WEB_API_KEY and ADMIN_SETUP_SECRET. Generate the setup secret with a password manager, at least 32 random characters. Store it separately from the Google account. Do not commit it or send it in chat. Keep the existing FIREBASE_PROJECT_ID and service bindings. ADMIN_LOCKDOWN=true denies all administrative requests. Leave it unset normally.
5. Deploy the reviewed Worker. Open https://<hostname>/admin in an updated browser with WebAuthn JSON support. Sign in with Google, enter the setup secret and create the first passkey. Verify it to sign in. Prefer a hardware key or a passkey held outside the same Google account. Remove ADMIN_SETUP_SECRET from Cloudflare immediately after registration. The server rejects further bootstrap enrollment while any key exists.
6. Open Security → Add backup passkey. Verify an existing key, then register a separate device or hardware key. Test the backup in a fresh browser session before removing any key. Up to five credentials are supported. To remove a credential approve with another registered key.
7. Check unsigned /admin/config returns 403 and the wrong Google account cannot load management data. Test publish and rollback against an isolated staging project first. Verify Freya and Rio remain unchanged. The public login screen is expected.

## Security and recovery

- One active server-side session. A new login invalidates the previous session. Idle timeout 15 minutes, absolute limit 30 minutes from Google sign-in. Each operation checks Firebase account status. Writes require user verification of a single-use 90-second challenge tied to the operation and exact payload. The Security tab shows the latest 30 activity records. No authenticator secrets or bearer tokens are logged.
- The Worker throttles admin requests per IP per isolate and enforces a shared owner challenge limit in Firestore. Add an edge rate limit on /admin/* if available. The public app endpoints must remain accessible.
- Revoke session signs out the active session. Lock dashboard blocks all dashboard sessions. If locked out or a device is lost, set ADMIN_LOCKDOWN=true in Cloudflare and deploy. Revoke compromised Google/Firebase sessions. In the Worker's named Firestore database, open admin_security/owner. Set session to an empty string, remove issued, and clear locked only when safe. Preserve keys. Remove the Cloudflare lockdown flag and sign in with the backup. Remove the missing key using the backup.
- If all keys are lost, keep lockdown enabled, verify Google and infrastructure accounts are secure, rotate ADMIN_SETUP_SECRET and clear the keys array only in admin_security/owner along with the session and pending challenge. Do not delete audit records. Clear lockdown for the supervised bootstrap, enroll two keys, then remove the setup secret.
- Reward guardrails apply at creation. At most 5,000 coins and 250 gems per recipient, 10 campaigns per UTC day. A daily budget of 1,000,000 coins and 50,000 gems counts each code at its maximum claim count and each global gift once. A gift has no recipient cap. Check its total expected cost before publishing. Stopping an offer does not refund the budget.

## Operating the dashboard

- **Companions** opens visibility and coin price editing. Legacy preserves Freya's existing player-relative window. A scheduled event shows a teaser before its start, goes live at start and closes at the exclusive end. Times display in the browser's time zone and are stored as UTC milliseconds. Default duration is 30 days, maximum 90. Hide now requires confirmation. It stops new purchases while retaining owner access. Existing accessory costs follow the catalog.
- **Calendar** lists scheduled events. **History** keeps the last ten configurations available to restore as new revisions. Reload after a stale edit warning. Restores do not undo claims or change reward campaigns.
- **Update prompt** controls the dismissible Play prompt starting with version code 56. Set the target only after a newer build is available. Older builds still use Firebase Remote Config. An explicit off setting suppresses reminders on supported clients.
- **Redeem codes** require a unique code and a total claim limit. **Gifts** are claimable once by each eligible synced account, including accounts joining during the window. Both use the existing wallet ledger. Stop expired campaigns to leave room for future ones. Stopping cannot take back rewards. At most 50 gifts may be enabled simultaneously.

[Firebase Google sign-in](https://firebase.google.com/docs/auth/web/google-signin) · [Verify Firebase ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens)

## Troubleshooting administrator sign-in

Open the production potatomath-api Worker’s live log stream before retrying sign-in. Match the dashboard reference to an admin_security_failure event. Only share the reason, numeric status and upstream status. Never copy request headers, keys, tokens or setup secrets.

- uid_mismatch or email_mismatch means the signed-in identity differs from the configured owner. Verify the selected account and the Firebase Authentication user in the configured project.
- service_token means the Worker could not obtain its Google access token. Check the service account binding. For firebase_lookup with upstream 403, check the actual service account's firebaseauth.users.get permission and Identity Toolkit API access.
- owner_changed or locked means the stored security record prevented access. Follow the recovery procedure above. Do not delete the record or disable verification.
- status_storage means the account check passed and the security state operation failed. Check the named Firestore database and its access.
- A missing reference can indicate a failure before the Worker handled the request. Check the HTTP status and active Worker deployment.
