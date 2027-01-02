# Retention and deletion operations

Reviewed 25 December 2026 for an India-based individual developer. No GST registration or live paid packs were reported. Recheck before enabling payments, expanding social access, changing processors or entering a new market.

## Current controls

- Guest progress stays in app storage until the user clears it. Cloud deletion and the choice to clear local progress are separate. A request locks the profile before asynchronous cleanup. A failed request must not be described as a completed erasure.
- The Worker retries cleanup, removes linked progress, rankings and social records, removes Auth, then waits 65 minutes before purging lock records. It checks the original age of queued jobs every six hours. At 24 hours or a queue above 50 the job reports a failure through existing private monitoring. The check itself only reads job metadata and emits a fixed category. This is an internal escalation threshold. Verify the private monitor is enabled and staffed.
- If alerted, inspect account_deletion_jobs in the restricted console. Check creation time, retry time, phase and attempts, then the profile lock and provider status. Repair the failed dependency and let the normal lease-protected retry finish. Verify the lock and job disappear after purge. Never remove the lock to suppress an alert. Never copy player identifiers, tokens or receipts to GitHub.
- Verify email requests at support@potatomath.net using the registered account or an appropriate alternative. Keep only the minimum case record in restricted support storage. Check the applicable deadline immediately, acknowledge, verify and process through the normal deletion path. Follow up with the requester. Seven days is a support prompt, not permission to defer or a guarantee of completion.
- Rival device registrations and histories age out at 30 days on periodic sweeps. History is capped at 12 matches per pair. Revisit sweep capacity before expanding beyond the five-player roster. Weekly leaderboard cleanup runs weekly on records older than 30 days. League progression survives while the account is active. Check inactive groups and moderation queues before opening access.
- Global purchase records lose the user and order IDs at account deletion. Token hashes and settlement markers currently have no scheduled expiry. Review ongoing necessity and the publisher's refund and duplicate prevention requirements before sales. Do not remove markers without testing duplicate delivery. These records are not tax books.
- Provider retention is separate. Check Workers Logs and any exports, Firebase Auth, Crashlytics and backups when changing plans. A provider backup is not a searchable compliance archive.

## Decisions before launch

1. Confirm the role of the service under India's intermediary rules for user-supplied names and requests. Rule 3(1)(g) and (h) address preservation of specified removed material and registration information for covered intermediaries. Do not equate Firebase's residual deletion window with a verified retention system.
2. Check CERT-In scope with Indian counsel. Individual citizens are excluded, but a service provider, intermediary or commercial sole proprietor may be covered. If covered, establish protected 180-day ICT logs, access and incident procedures. Seven days of platform logs are insufficient by themselves.
3. Before May 2027, map the DPDP Rules 6 and 8(3) to the applicable processing, including processor records and the Seventh Schedule. For records subject to the one-year requirement, plan restricted purpose-specific storage with expiry measured from processing, tested deletion and documented exceptions. This release does not create that archive.
4. Before turning paid packs on, confirm the merchant and GST position. If section 36 applies, retain the required accounts for 72 months from the annual return due date, with longer holds where required. Use restricted accounting records separate from gameplay. Reconcile settlement, cancellation and refund reports.
5. Record each binding hold privately with authority, limited fields, owner, start, review date and expiry. Release promptly once no basis remains. The app has no general legal hold switch. Escalate actual orders promptly before automated deletion. Do not turn a possible future obligation into blanket player retention.

## References

- [CERT-In FAQ, questions 7 and 25](https://www.cert-in.org.in/PDF/FAQs_on_CyberSecurityDirections_May2022.pdf)
- [IT Rules](https://www.meity.gov.in/static/uploads/2026/04/93820275c4f00a64fd82884731b6dec4.pdf)
- [DPDP Rules](https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf)
- [CGST Act](https://cbic-gst.gov.in/pdf/CGST-Act-Updated-31082021.pdf)
- [Google Play account deletion](https://support.google.com/googleplay/android-developer/answer/13327111)

### Play order history and retention

The receipt is the only detailed pack event history. Retain it while the account exists for recovery, payment support and reconciliation. Event IDs are scoped to a receipt. Each reversal uses cumulative refunded quantity and stores only the incremental adjustment. Times indicate server observation. Earlier totals are summaries, never invented event times. No bulk migration.

Deletion drains receipts, pending purchases, account mappings and delivery/refund retry jobs. The global anti-replay marker clears account, order ID, type and price during the same cleanup. Preserve the existing hashed token and settlement fields with no fixed expiry for replay prevention and reconciliation. Reassess necessity on publisher policy changes and deletion inquiries. Do not treat this as a tax archive.

Owner Insights requires existing owner authentication and analytics access. Lookup uses a POST body and reads at most two matching documents. Recent activity reads at most twenty verified records on demand, before deletion filtering. No continuous aggregation. Only standard purchases with verified Google Orders INR totals count toward observed gross. A normal product verification provides no amount. Test, promo, rewarded and unknown transactions contribute nothing. Refund counts describe order states, not rupee amounts. Use Play financial reports for accounting.

Before deployment disclose the amount, currency, purchase classification and receipt history in app and web privacy notices. Roll back UI first if needed. Never restore a deletion handler that retains the new metadata.
