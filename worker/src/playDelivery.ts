import { commerce, aged } from "./commerceMonitoring";
import { FirestoreRestClient, FirestoreTx } from "./firestoreRest";
import { consumePlayProductPurchase, getPlayProductPurchase } from "./playApi";

export const PLAY_DELIVERY_JOBS = "play_delivery_jobs";

export function queuePlayDelivery(
  tx: FirestoreTx,
  tokenHash: string,
  uid: string,
  productId: string,
  purchaseToken: string
) {
  tx.create(`${PLAY_DELIVERY_JOBS}/${tokenHash}`, {
    userId: uid,
    productId,
    purchaseToken,
    createdMillis: Date.now(),
    nextAttemptMillis: Date.now(),
    attempts: 0,
  });
}

export async function deliverPlayPurchase(
  db: FirestoreRestClient,
  accessToken: string,
  packageName: string,
  jobPath: string,
  productId: string,
  purchaseToken: string
) {
  if (!(await consumePlayProductPurchase(accessToken, packageName, productId, purchaseToken))) {
    const state = await getPlayProductPurchase(accessToken, packageName, productId, purchaseToken);
    // A client or an earlier Worker attempt may have already consumed the purchase.
    // Play may also have canceled the order, which is handled by refund reconciliation.
    if (state.consumptionState !== 1 && state.purchaseState !== 1) {
      throw new Error("Google Play has not confirmed delivery.");
    }
  }
  await db.deleteDocs([jobPath]);
}

import { reviewOrder } from "./playApi";

export async function runPlayDeliveryJobs(
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  packageName: string
) {
  const jobs = await db.queryCollection(
    PLAY_DELIVERY_JOBS,
    [{ field: "nextAttemptMillis", op: "LESS_THAN_OR_EQUAL", value: Date.now() }],
    3
  );
  if (jobs.length === 0) return;
  const accessToken = await getToken();
  for (const job of jobs) {
    const data = job.data()!;
    const delayed = aged(job.createTime, 1) || Date.now() - Number(data.createdMillis) >= 3_600_000;
    try {
      await deliverPlayPurchase(db, accessToken, packageName, job.path, String(data.productId), String(data.purchaseToken));
      commerce("delivery", "cleared", "info");
    } catch (error) {
      const attempts = Number(data.attempts ?? 0) + 1;
      const review = reviewOrder(error, attempts);
      const changed = await db.runTransaction(async (tx) => {
        const existing = await tx.get(job.path);
        if (existing.exists) {
          tx.update(job.path, {
            attempts,
            needsReview: review,
            nextAttemptMillis: review ? Number.MAX_SAFE_INTEGER : Date.now() + Math.min(6 * 60, 10 * 2 ** Math.min(attempts - 1, 6)) * 60_000,
          });
          return true;
        }
        return false;
      });
      if (changed) commerce("delivery", review ? "review" : delayed ? "delayed" : "retry",
        review || delayed ? "error" : "warn", attempts);
    }
  }
}
