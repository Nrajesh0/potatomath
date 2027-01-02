// No request, error, identifier, free text or amount belongs in this event.
type Operation = "lookup" | "pending" | "delivery" | "refund" | "credit" | "notification" |
  "checkout" | "reconciliation" | "reward" | "wallet";
type Outcome = "permission" | "unavailable" | "retry" | "review" | "delayed" | "cleared" | "grant_missing" |
  "granted" | "stale" | "failed" | "held" | "transfer_limit" | "adjusted" |
  "training" | "unresolved" | "recovered" | "duplicate_cleared" | "spend_conflict";

export function commerce(operation: Operation, outcome: Outcome,
  level: "info" | "warn" | "error", attempts?: number) {
  try {
    const retries = attempts === undefined ? undefined :
      attempts >= 5 ? "5+" : attempts >= 2 ? "2-4" : "first";
    console[level]({event: "potato_commerce_v1", operation, outcome, retries});
  } catch {
    // Observability cannot influence settlement, retry or acknowledgement.
  }
}

export function aged(createTime: string | undefined, hours: number) {
  return !!createTime && Date.now() - Date.parse(createTime) >= hours * 3_600_000;
}
