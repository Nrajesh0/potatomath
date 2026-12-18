import { commerce, aged } from "./commerceMonitoring";
import { PACK_REWARDS, sha256Hex } from "./catalog";
import { FirestoreRestClient } from "./firestoreRest";
import { getPlayProductPurchase, reviewOrder } from "./playApi";

export const PENDING_JOBS = "play_pending_jobs";
export const PLAY_ACCOUNTS = "play_accounts";

export async function playAccountId(uid: string) {
  return "p1." + (await sha256Hex("potatomath:play:v1:" + uid)).slice(0, 60);
}

type Verify = (uid: string, productId: string, purchaseToken: string) => Promise<unknown>;

export async function pollPending(db: FirestoreRestClient, verify: Verify) {
  const jobs = await db.queryCollection(PENDING_JOBS, [
    { field: "nextAttemptMillis", op: "LESS_THAN_OR_EQUAL", value: Date.now() }
  ], 2);
  for (const job of jobs) {
    const uid = String(job.data()!.userId);
    const pending = (await db.getDoc(`users/${uid}/pending_purchases/${job.id}`)).data();
    if (!pending) {
      await db.deleteDocs([job.path]);
      continue;
    }
    try {
      // Verification removes the job atomically on terminal states and reschedules pending ones.
      const result = await verify(uid, String(pending.productId), String(pending.purchaseToken));
      if (aged(job.createTime, 24) && result && typeof result === "object" &&
          "pending" in result && result.pending === true) {
        commerce("pending", "delayed", "warn");
      }
    } catch (error) {
      const changed = await db.runTransaction(async tx => {
        const current = (await tx.get(job.path)).data();
        if (!current || current.nextAttemptMillis !== job.data()!.nextAttemptMillis) return;
        const attempts = Number(current.attempts ?? 0) + 1;
        const needsReview = reviewOrder(error, attempts);
        tx.update(job.path, { attempts, needsReview,
          nextAttemptMillis: needsReview ? Number.MAX_SAFE_INTEGER : Date.now() + 600_000 });
        return { attempts, needsReview };
      });
      if (changed) commerce("pending", changed.needsReview ? "review" : "retry",
        changed.needsReview ? "error" : "warn", changed.attempts);
    }
  }
}

// Pull from a dedicated subscription. A notification is only a hint. Play supplies
// the account binding and the ordinary verification transaction decides the grant.
export async function pullPlayOrders(db: FirestoreRestClient, subscription: string,
  packageName: string, pubsubToken: string, publisherToken: string, verify: Verify) {
  if (!/^projects\/[\w.-]+\/subscriptions\/[\w.-]+$/.test(subscription)) throw Error("Invalid Play subscription");
  async function post(method: string, body: object) {
    const res = await fetch(`https://pubsub.googleapis.com/v1/${subscription}:${method}`, {
      method: "POST", headers: { Authorization: "Bearer " + pubsubToken, "Content-Type": "application/json" },
      body: JSON.stringify(body)
    });
    if (!res.ok) throw Error(`Play notification ${method} failed (${res.status})`);
    return res;
  }
  const response = await post("pull", { maxMessages: 2 });
  const batch = await response.json<{receivedMessages?: {ackId:string; message:{data:string}}[]}>();
  const ackIds: string[] = [];
  let deferred = false;
  for (const {ackId, message} of batch.receivedMessages ?? []) {
    try {
      const event = JSON.parse(atob(message.data));
      const order = event.oneTimeProductNotification;
      if (event.packageName === packageName && order && Object.hasOwn(PACK_REWARDS, order.sku)) {
        const state = await getPlayProductPurchase(publisherToken, packageName, order.sku, order.purchaseToken);
        const id = state.obfuscatedExternalAccountId;
        if (!id || !/^p1\.[a-f0-9]{60}$/.test(id)) throw Error("Missing Play binding");
        const uid = (await db.getDoc(`${PLAY_ACCOUNTS}/${id}`)).data()?.userId;
        if (typeof uid !== "string" || await playAccountId(uid) !== id) throw Error("Unknown Play account");
        await verify(uid, order.sku, order.purchaseToken);
      } else if (event.packageName === packageName && event.voidedPurchaseNotification?.productType === 2) {
        // Voids carry a token but no SKU. Only refresh an existing grant, and
        // never infer the amount from a notification or a delivery count.
        const notice = event.voidedPurchaseNotification;
        const hash = await sha256Hex(notice.purchaseToken);
        const path = "play_purchase_tokens/" + hash;
        const saved = (await db.getDoc(path)).data();
        if (saved && saved.refunded !== true && saved.userId !== "__deleted__") {
          if (typeof saved.userId !== "string" || typeof saved.productId !== "string") throw Error("Missing receipt");
          await verify(saved.userId, saved.productId, notice.purchaseToken);
          const latest = (await db.getDoc(path)).data();
          if (latest?.refunded !== true &&
              (notice.refundType !== 2 || !Number(latest?.refundedQuantity))) {
            throw Error("Refund is not confirmed yet");
          }
        }
      }
      ackIds.push(ackId);
    } catch {
      deferred = true;
      commerce("notification", "retry", "error");
    }
  }
  if (ackIds.length) await post("acknowledge", {ackIds});
  if (!deferred) await db.setDoc("billing_jobs/play_notifications", { subscription, checkedMillis: Date.now() });
}
