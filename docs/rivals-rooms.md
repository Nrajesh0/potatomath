# Rivals room pilot

Keep production switches off until a free-tier capacity review and two-device test. No public route is needed for the room service. Never point the client directly at that service.

## Activation order

1. Verify Workers Free, Spark, billing disabled, and current quota headroom. Use an isolated test project without real wallets. Run the GitHub Worker and Android checks. The room emulator test uses local binding configuration in CI.
2. Deploy the private SQLite class with worker/rooms.toml from a reviewed GitHub job. Do not copy Firebase secrets to it. Only the API Worker should have the RIVAL_ROOMS namespace binding to DuelRoom on potatomath-rival-rooms. Preserve the existing public API and owner bindings. The normal API publisher preserves an existing room binding and does not bootstrap or migrate the private class.
3. Deploy the API with the binding, leaving RIVAL_ROOMS_V1 and RIVAL_FEES_V1 unset. The public 10-game limit applies at API rollout. RIVALS_REWARDS controls XP. Existing clients may show older reward copy. Require the new app before enabling fees.
4. In the isolated environment set RIVAL_ROOMS_V1=true. Test two new clients, one legacy client, missing device authorization, background/resume, lost acknowledgement, clock expiry, simultaneous results, device transfer and offline recovery. A socket is scoped to one side for at most 35 seconds. Android reconnects with fresh authorization and falls back to authenticated HTTP. Existing room matches must always use the same namespace, even while draining.
5. Separately set RIVAL_FEES_V1=true in test only. Confirm 5 free games per player and 50 coins per game thereafter. Check daily UTC rollover, charge mismatches, a quit on either side, a failed countdown, a temporary outage and an unrecoverable room. Verify balances, counters, receipts and XP after restart on both phones.
6. Before production, compare Firestore lookup and committed write counters across complete game sessions with actual quota-day monitoring. Include idle lobby calls, invitation delivery, retries, XP wallet sync, and unrelated app activity. Never log tokens, player IDs, device keys or answer content.

## Capacity gate

The synthetic 1,000-match test exercises room handlers with fake storage and time. It is neither a load test nor a billing estimate. It omits the lobby, real authentication and settlement. A separate two-socket Miniflare test exercises the actual WebSocket upgrade. The separate Durable lobby budgets test instruments transaction lookups, writes and deletes across 100 simulated pairs playing ten consecutive games each. It includes one cold opening per pair, one renewal per player per game and successful receipt sharing. Admission and final snapshots are stubbed. Additional friends, missed passes, expired leases, retries, wallet sync and other app activity consume extra quota. The 30-read stretch goal remains open.

Leave RIVAL_LOBBY_V1 off until RIVAL_ROOMS_V1, the private RIVAL_ROOMS binding and compatible clients are verified. Both players must open the lobby and authenticate. Invitations and ready signals use the coordinator only while both leases are valid. Firestore checks both device generations, friendship, limits and fees at start. A committed settlement permits a short rematch window. Test fallback, session replacement, cancellation and simultaneous settlement on two phones before rollout. Measure total Worker and Durable Object requests, duration, SQLite row changes and alarms separately before projecting free capacity.

## Drain

Disable new fee and room negotiation first. Keep the namespace, room code, and compatible API online through all active matches and outstanding settlement retries. A missing snapshot cancels the match. Temporary room errors can retry for five minutes after the bell, then reconciliation returns both entries. Room storage expires 24 hours after the scheduled end. Never roll back to a Worker that ignores room markers while unsettled matches exist.
