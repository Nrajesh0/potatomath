# Potato Math owner console

## Deployment boundary

The existing app Worker continues serving installed apps. The separate owner entry point is dormant until provisioned. Do not publish it through the production API upload workflow. That workflow preserves the API's existing bindings and triggers. The owner service has no scheduled triggers, preview URL or workers.dev URL.

| Asset | Threat | Check |
| --- | --- | --- |
| Owner session | Stolen Google session or assertion | Access application JWT, active Firebase user, exact UID and email, passkey, 15 minute idle and 30 minute login limits |
| Administrative write | Replay, stale editor or double submit | Single-use challenge tied to the session and body, transaction and revision checks |
| Campaign budget | Unbounded claims | Reserve full capped exposure on creation. Claim transaction checks remaining count and receipt. No budget refunds on stop |
| Player support | Excess exposure | Require passkey per lookup, expose selected fields only, never put account details into operations metrics |
| Public API | Alternate route to admin | Remove admin bindings from API after cutover and set ADMIN_EXTERNAL_ONLY=true |

## Before rollout

1. Record deployment hashes, exact existing WebAuthn hostname, Firebase project and named database, current read/write volumes, queue age, active uncapped offers and current IAM role inventory privately. Never copy credentials, player identifiers or claims into Actions logs. Compare deployed API revision with the build and verify the owner has two independent working passkeys.
2. Review and stop or replace remaining uncapped campaigns deliberately. Existing uncapped gifts are unchanged. Old claims remain valid and a new campaign ID allows another claim, so check the audience before reissuing.
3. In an isolated staging project build with npm ci, npm run build, npm test and npx wrangler deploy --dry-run --config wrangler.admin.toml in GitHub Actions. Use synthetic accounts. Verify rate limits, sign-out, logout on expiry, stale edits and account deletion. Use an isolated hostname and separate passkeys for staging.
4. Provision a dedicated account with the minimum Firestore document and Firebase Authentication user lookup permissions, no Play or infrastructure administration. Review database-level IAM separately. Server credentials bypass client rules. Use ADMIN_SERVICE_ACCOUNT_JSON for this identity. Provide FIREBASE_PROJECT_ID, FIRESTORE_DATABASE_ID, FIREBASE_WEB_API_KEY, ADMIN_HOST, ADMIN_EMAIL, ADMIN_UID, ADMIN_ACCESS_ISSUER (https://TEAM.cloudflareaccess.com) and ADMIN_ACCESS_AUD. Keep ADMIN_REMOTE_CONFIG_JSON separate and optional. Verify production readiness mirrors for WEEKLY_LEAGUE_ENABLED, POTATO_LEAGUE_ENABLED, PLAY_RTDN_SUBSCRIPTION and legacy TESTER_COIN_UIDS before enabling associated features. Keep remote publishing off if those values cannot be kept current.
5. Protect the existing admin host with a Cloudflare Access self-hosted application limited to the owner. Require an identity provider with MFA, no bypass policies. Apply an edge rate limit. Verify the Access cookie survives same-origin dashboard requests and the Firebase sign-in popup. Keep Google login and passkey checks enabled. Set ADMIN_SETUP_SECRET only for first enrollment in an empty environment and remove it afterward.
6. After explicit deployment approval, deploy the owner bundle privately, set ADMIN_EXTERNAL_ONLY=true on the app service before routing the existing admin host to the owner Worker. Verify old host routes are closed, public health, legal and app APIs still work, and check queue counts against Firebase. Remove legacy admin-only credentials from the public service after verification.
7. During incidents set ADMIN_LOCKDOWN=true on the owner Worker through the provider console, revoke the Access session, disable compromised identities and preserve audit records. Roll back to a tested owner build behind Access. Keep the API admin routes closed. Never reset passkey state to fix routing errors.

## Residual risks

Firestore access is still privileged. App and owner services share a database. Do not describe activity history as tamper-proof or enable destructive support actions until an independent backup restore and audit integrity check have been demonstrated. Queue aggregates use separate reads and may differ during concurrent changes. A failed count is unknown. Track Firestore index read cost and monitor throttling before increasing refresh rates.
## Player care

Deploy the player_safety.pending collection group index and confirm it is ready before setting ADMIN_SUPPORT_V1=true on the owner Worker only. Leave the switch unset until the API deletion cleanup is running and the legacy tester allowlist has been reconciled. Close any prior dashboard session when changing this flag. Support records live under the player and are removed during account deletion. Activity summaries omit player IDs, submitted names and email. A moderation decision clears the current evidence, so future reports can capture fresh evidence. No block list is exposed. Tester changes override the legacy fallback and do not reverse previous grants.
## Emergency switches

After testing on staging, enable EMERGENCY_V1 on the API before ADMIN_EMERGENCY_V1 on the owner service. Wait for an API heartbeat at minute 6 of each ten-minute interval. A heartbeat older than 15 minutes blocks changes and does not undo pauses. A heartbeat is evidence of a recent scheduled invocation, not a guarantee for every deployed version. Confirm the whole API deployment uses the expected build before enabling this UI. Each guarded transaction reads one additional document. Keep the API flag enabled while any pause is active. Disable the UI first during retirement. Resume each paused feature explicitly before turning off enforcement.

Avoid pausing submissions while weekly challenges are still open. Prefer pausing new challenges first. Existing Android builds may display a generic retry message. League join controls do not change ongoing scoring or existing memberships. The dedicated checkout control remains a Firebase switch subject to client refresh. Never interrupt purchase verification or refund jobs.
## Announcements

ADMIN_ANNOUNCEMENTS_V1=true enables the editor on the owner service. Enable it only after the API understands the notice field and a compatible Play build is available. A single message is public during its window. Build filtering happens on the device and is not confidentiality protection. The public feed caches for 30 seconds. Android drops messages on failed refresh, expiry or after three minutes without refresh. Dismissal lasts for the saved Home screen state. No notification permission, tracking, external links or new transport is used.
## Insights

ADMIN_INSIGHTS_V1=true enables on-demand aggregate metrics, six public website reachability checks and redacted account timelines. Validate the safety index first. Count index reads against the Firestore budget. There is no recurring dashboard polling. An account history view adds bounded receipt, event, refund, support and delivery lookups. The totals describe stored cloud records only. They do not measure offline usage, actual Play revenue, active devices or unique installations.
## Private Rivals migration

Keep RIVALS_ACCESS=private. First migrate on staging. Set RIVALS_ROSTER_SOURCE=import on the API for the scheduled job at minute 8 of each ten-minute interval. It creates one versioned document only when absent, using the existing slot resolution logic. Any missing or deleting profile stops import. Keep the legacy settings intact while comparing every UID and friend code through the passkey-only read screen with ADMIN_ROSTER_V1=true on the owner service. Do not include this roster in logs, tickets or build artifacts.

After verifying the exact list, set RIVALS_ROSTER_SOURCE=managed on the API. Wait for a fresh managed heartbeat before editing. Missing managed data never falls back to the legacy list. The private roster supports at most five seats and needs two players to play. Pending invites and unresolved matches prevent seat removal. Removing a seat revokes eligibility and retains historical records. Account deletion also cleans the managed seat. Remove obsolete legacy values after verification. Do not revert to stale legacy settings or import deleted accounts. Additional reads are scoped to private Rivals and scheduled settlement. Verify a real two-device invitation, game, block and settlement before enabling changes in production.
## Guarded recovery

Keep ADMIN_RECOVERY_V1 unset until a backup restore has succeeded independently, two passkeys are registered, the updated device claim handler is deployed and support cases are enabled. Exercise all actions on staging first. Reward cases allow one bounded permanent correction per player per UTC day against the shared creation budget. A correction requires a clean wallet. Never compensate a pending order or outstanding support gift. Verified reward reconciliation handles only the same evidence and duplicates as normal sync. A review covers one bounded page. There is no arbitrary release of held currency, forced refund, raw balance overwrite or removal of purchased items. Account cases can require fresh cloud authentication. This invalidates the active installation session and does not disable the Firebase identity, revoke Google access or erase local data.
## Activity verification

Use Security → Verify recent records to recompute the latest 30 linked administrative records within one transaction. The sequence and digest are emitted to the owner Worker log on explicit verification. Preserve checkpoints outside the Firebase project under separate access control. Earlier unlinked entries stay visible. A matching recent window alone does not prove completeness or prevent an administrator with database access rewriting the head. Missing checkpoints, sequence regression and mismatches require investigation. The log contains authorization decisions for external operations, with separate confirmation for successful Remote Config publication. Recheck Firebase itself after a lost response.
