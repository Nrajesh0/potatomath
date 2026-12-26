import { sha256Hex, RECENT_AUTH_MAX_AGE_SECONDS } from "./catalog";
import { type DocData, type FirestoreRestClient, type FirestoreTx } from "./firestoreRest";
import { ApiError } from "./googleAuth";

export const devicePath = (uid: string) => `device_sessions/${uid}`;

async function deviceHash(id: unknown) {
  if (typeof id !== "string" || !/^[a-f0-9]{64}$/.test(id)) {
    throw new ApiError("failed-precondition", "Update Potato Math and sign in again on this device.");
  }
  return sha256Hex(id);
}

// The random installation secret stays on the phone. Only a digest and a
// replace-on-transfer generation are persisted by the Worker.
export async function claimDevice(db: FirestoreRestClient, uid: string, authTime: number, data: DocData) {
  const hash = await deviceHash(data.deviceKey);
  const path = devicePath(uid);
  return db.runTransaction(async tx => {
    const [session, account] = await tx.getAll(path, `users/${uid}`);
    const active = session.data();
    if (account.data()?.deletingAccount === true) return { status: "deleting" };
    if (active?.revokedThrough!==undefined) {
      if(authTime<=Number(active.revokedThrough)||Math.floor(Date.now()/1000)-authTime>RECENT_AUTH_MAX_AGE_SECONDS)
        return {status:"reauth"};
    }
    if (active?.deviceHash === hash && active.authTime === authTime) {
      return { status: "active", generation: active.generation };
    }
    if (active && active.revokedThrough===undefined && active.deviceHash !== hash) {
      if (data.resume === true) return { status: "moved" };
      // Consent is for the specific session shown. A concurrent switch must
      // never be silently overridden by a delayed retry.
      if (data.confirmGeneration !== active.generation) {
        return { status: "confirm", generation: active.generation };
      }
      if (Math.floor(Date.now() / 1000) - authTime > RECENT_AUTH_MAX_AGE_SECONDS) {
        return { status: "reauth" };
      }
    }
    // Firebase auth_time has second precision. Never share a timestamp
    // between installations or roll back to an earlier sign-in.
    if (!authTime || (active && authTime <= Number(active.authTime))) return { status: "reauth" };
    const generation = active?.deviceHash === hash && data.resume === true
      ? String(active.generation) : crypto.randomUUID();
    // A renewal of the same generation must not move the transfer boundary.
    const generationStartedMillis = active?.generation === generation
      ? active?.generationStartedMillis : Date.now();
    tx.set(path, { deviceHash: hash, generation, authTime, generationStartedMillis });
    return { status: "active", generation };
  });
}

export async function deviceGuard(uid: string, authTime: number, key: unknown) {
  const hash = typeof key === "string" ? await deviceHash(key) : null;
  return async (tx: FirestoreTx) => {
    const active = (await tx.get(devicePath(uid))).data();
    // Older builds work only up to the first device registration.
    if (active && (active.deviceHash !== hash || active.authTime !== authTime)) {
      throw new ApiError("permission-denied", "This device is no longer active. Sign in again to switch devices.");
    }
  };
}
