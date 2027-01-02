import { ApiError } from "./googleAuth";

export class PlayQueryError extends ApiError {
  constructor(readonly playStatus: number, operation: string) {
    super(playStatus === 404 ? "not-found" : "failed-precondition", `${operation} failed (${playStatus}).`);
  }
}

// Preserve evidence for review rather than repeatedly retrying a missing order.
export function reviewOrder(error: unknown, attempts: number) {
  return error instanceof PlayQueryError && (error.playStatus === 410 || (error.playStatus === 404 && attempts >= 3));
}

export interface PlayProductPurchase {
  purchaseType?: number;
  orderId?: string;
  purchaseState?: number;
  consumptionState?: number;
  quantity?: number;
  refundableQuantity?: number;
  obfuscatedExternalAccountId?: string;
}

export interface PlayVoidedPurchase {
  purchaseToken?: string;
  voidedQuantity?: number;
  voidedTimeMillis?: string | number;
}

export interface VoidedPurchasesResponse {
  voidedPurchases?: PlayVoidedPurchase[];
  tokenPagination?: { nextPageToken?: string };
}

export async function getPlayProductPurchase(
  accessToken: string,
  packageName: string,
  productId: string,
  purchaseToken: string
): Promise<PlayProductPurchase> {
  const url =
    `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/` +
    `${encodeURIComponent(packageName)}/purchases/products/` +
    `${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}`;
  const res = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok) {
    throw new PlayQueryError(res.status, "Google Play verification");
  }
  return (await res.json()) as PlayProductPurchase;
}

export async function consumePlayProductPurchase(
  accessToken: string,
  packageName: string,
  productId: string,
  purchaseToken: string
): Promise<boolean> {
  const url =
    `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/` +
    `${encodeURIComponent(packageName)}/purchases/products/` +
    `${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}:consume`;
  const res = await fetch(url, {
    method: "POST",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  return res.ok;
}

export async function listPlayVoidedPurchases(
  accessToken: string,
  packageName: string,
  startTimeMs: number,
  endTimeMs: number,
  pageToken?: string
): Promise<VoidedPurchasesResponse> {
  const params = new URLSearchParams({
    startTime: String(startTimeMs),
    endTime: String(endTimeMs),
    maxResults: "100",
    includeQuantityBasedPartialRefund: "true",
  });
  if (pageToken) params.set("token", pageToken);

  const url =
    `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/` +
    `${encodeURIComponent(packageName)}/purchases/voidedpurchases?${params.toString()}`;
  const res = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok) {
    throw new PlayQueryError(res.status, "Play voidedpurchases query");
  }
  return (await res.json()) as VoidedPurchasesResponse;
}

export async function deleteFirebaseAuthUser(
  accessToken: string,
  projectId: string,
  uid: string
): Promise<void> {
  const url = `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/accounts:delete`;
  const res = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ localId: uid }),
  });
  if (res.ok) return;
  // A retry can follow a successful Auth deletion with a lost acknowledgement.
  // Only an explicit provider result warrants advancing the purge journal.
  if (res.status === 400 || res.status === 404) {
    const body = await res.json<{error?: {message?: string}}>().catch(() => null);
    if (body?.error?.message === "USER_NOT_FOUND") return;
  }
  throw new ApiError("internal", `Failed to delete Firebase Auth user (${res.status}).`);
}
