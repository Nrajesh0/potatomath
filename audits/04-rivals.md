# 04 · Potato Rivals

**Ready with limitations for private trial review.** This branch starts at [Batch 3](https://github.com/Nrajesh0/potatomath/tree/8479b55). It covers the existing private two- or three-person roster, friendships, invitations, active rounds, reconnects, results and rewards. The service has no public matchmaking. No player records, roster entries, access flags or production services were changed.

## What the reported symptoms mean

- **Connection interruptions.** The app reports repeated timeouts and failed requests. A lost reply can follow a successful commit. The message alone cannot establish that a duel ended or identify the player's network problem. The server clock keeps running. Session changes, a confirmed leave and time expiry are different outcomes.
- **Rematch from results.** The baseline already reused one invitation for simultaneous requests from two open recaps. A separate race remained when one phone opened the rematch before the other received its final answer reply. The second phone could see a stale-request error and miss the result. This is reproducible with synthetic clients.
- **Back button.** The baseline already used safe drawing insets, a fixed header back action, scrolling and bottom padding. The existing portrait test and a new short-landscape test exercise the bottom button after expanding 20 answers. Both passed. Actual OEM navigation bars remain unverified.

## Findings and fixes

| ID | Severity | Finding | Change and evidence |
| --- | --- | --- | --- |
| R1 | P1 | A late indexed answer for a just-archived game was rejected once a rematch existed. An invitation could replace the score before the second player saw their reward. | Check the last match ID for the same accepted pair, return the current invitation and include the previous result for the two-minute discovery window. Android shows the last score and any earned credit alongside the invitation. A foreign ID is rejected. The emulator raced two simultaneous rematch requests, then replayed answers on both phones. There was one invitation, no automatic acceptance and no second payout. |
| R2 | P1 | A switch of active device during a qualifying duel could still pay both players if no request observed it until after the deadline. The scheduled and interactive paths both missed it. | Record the server time of a session generation change. Preserve the time on same-generation authentication renewal. Apply the same transfer check at settlement on either path. Tests distinguish a switch during the round from one after expiry. The former pays neither player and the latter preserves both credits. |
| R3 | P1 | An initial failed poll hid the entry for at least 30 seconds. Control replies could be lost after commit. A leave tap erased queued answers even if the server never received the leave. | Start initial retry at two seconds with bounded backoff. Add coroutine timeouts around authentication and transport, retaining socket timeouts. Read back uncertain controls without repeating them. Pause the answer queue during controls and drop only acknowledged indices for the same game. Discard old answers on a round change or deadline. Unit tests cover partial acknowledgements, stale indices, control retry classification and a new round. |
| R4 | P2 | The old reward refresh depended on observing the result phase. A fast invitation could bypass it. | Derive the earned round ID from either the recap or the prior result on the invitation. Keep the refresh key stable across that transition. Verify the invitation still targets the new round. |

R1 and R2 failed against the prior code. R3 and R4 are source findings with focused Android regression coverage. No test identifies the exact cause of a specific player's session failure.

## Professional comparison

- [Unity Multiplayer session guidance](https://docs.unity.com/en-us/mps-sdk/join-session) describes recovering a joined session by its identity after a disconnection. Rivals discovers the current pair and match on the server and reconciles the absolute answer index. A network retry cannot score the same index twice. Unconfirmed answers exist in memory and can be lost on process death. Preserve server timing and never award late answers from a device clock.
- [Chess.com rematch guidance](https://support.chess.com/en/articles/8614346-what-is-good-etiquette-on-chess-com) treats a rematch as optional. Rivals keeps a single invitation, separate acceptance and a ready check. Both sides still have to opt in. The previous score is available without joining.
- [Android's guidance on system insets](https://developer.android.com/develop/ui/compose/system/insets) explains why controls can be obscured by system UI. The results screen uses safe drawing padding, a scrollable content area and a separate header action. The regression tests exercise both 360 × 640 dp and 640 × 320 dp with the bottom action at least 52 dp high.

## GitHub verification

1. [Reproduction at d51defc](https://github.com/Nrajesh0/potatomath/actions/runs/50056623155) passed 106 Worker tests. Three new tests failed for the rematch overlap and missed transfers through both settlement paths. Both after-expiry controls passed.
2. [Corrected run at e1e19aa](https://github.com/Nrajesh0/potatomath/actions/runs/50057041207) passed 109 Worker tests, 13 Firestore rules tests, 17 Worker emulator tests and three deployment logic tests. Android debug assembly, unit and Robolectric tests, optimized developer assembly and the cloud model mapping check passed.

Existing checks also cover roster restrictions, third-player double booking, session transfer, invitation expiry, overlapping batches, reward limits, blocked friendships, notification privacy, history and cleanup. The emulator checks a live frame uses six document lookups and a repeated answer requires no additional write. A recent rematch can read the pair's history during invitation polling. Measure the added reads and bytes in Batch 9.

## Release limits

- Follow the [private trial procedure](../worker/LAUNCH.md#potato-rivals-private-testing). Deploy the compatible Worker first, preserve the existing private roster and reward switches, then test the matching Android build. No rules or Room migration is required. Older clients ignore the extra summary. Older device records without a generation timestamp cannot prove a past transfer. The latest session marker alone cannot reconstruct several switches spanning the deadline.
- Run a two-phone exercise with delayed replies, Wi-Fi to mobile handover, background and resume, force-stop, expiry during disconnect, concurrent leave and rematch, and two matching ready taps. Verify notification delivery with permissions granted and denied, muted friends, a third player and a transferred device. Confirm the final score, reward receipt, wallet and XP agree after reconnect.
- Test gesture and three-button navigation, enlarged text, rotation and compact screens on physical devices. Track live request latency, timeout frequency, retries and end-of-round settlement delay without logging names, answers, tokens or friend codes. If scoring or rewards diverge, pause the affected feature and preserve history and receipts for investigation.
