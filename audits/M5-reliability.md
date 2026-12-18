# M5 · Save, account and Rivals reliability

These optional Android nonfatal reports use the M1 preference and manual submission on a later launch. Developer and Play builds use the same fixed labels. Debug has no reporter. Check application version, edition and issue label in Crashlytics. No player identifiers, exception causes, free-form messages, save contents or match data are passed to the new reporter.

| Label | What triggers it |
| --- | --- |
| BACKUP_REPEATED_FAILURE | Three failed backup operations in one account view model without a successful sync. |
| SAVE_REVIEW_REPEATED | Another automatic request for a save choice in the same account view model. Refreshing an existing dialog is excluded. Legitimate edits on another device can also cause this. |
| RESTORE_FAILED | The selected save strategy failed outside the ordinary version refresh path. |
| PASSWORD_RESET_FAILED | The password reset request failed outside validation, cancellation or the masked unknown-user path. Delivery to the inbox is unobserved. |
| DELETION_CHECK_FAILED / DELETION_RECOVERY_FAILED | A deletion receipt lookup threw or startup could not complete recovery. A guest save choice is excluded. |
| RIVALS_LIVE_REQUEST_FAILURE | Two consecutive network, timeout or service failures in active countdown or play state/answer requests. |
| RIVALS_OFFLINE_DURING_ROUND | At least five seconds offline while resumed, playing and before the local deadline. |
| RIVALS_ANSWERS_UNCONFIRMED | Queued answers remained when the retry loop hit the deadline. The server may have received them. |

The reporter attempts each label once per process and at most five distinct labels. Counts are sampled by consent and relaunch. No cross-restart conflict tracking or player history is stored. These reports cannot establish data loss, a dropped match or a global failure rate. They do not change retry timing, save decisions, score settlement or authentication behavior.

## Release checks

- With isolated test profiles, verify the first save choice stays quiet, then test concurrent edits, backup failures followed by success, and expired recovery sessions. Preserve both saves during investigation.
- Use two test devices to check network loss during play, reconnect, answer confirmation at timeout, backgrounding and a rematch. Compare M2 Worker errors with app version and time window. Never publish raw reports.
- Confirm the optional reports appear after relaunch with sharing on, and that sharing off prevents new reports. Review the updated policy on the separate website and Play disclosures before distribution. Keep the production approval gate.
