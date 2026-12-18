import { sha256Hex } from "./catalog";
import type { FirestoreRestClient } from "./firestoreRest";

// A short-lived, read-only capability issued to the authenticated installation.
// The job stores only a digest. Even a valid receipt can answer just one question.
const bytes = new TextEncoder();
async function signingKey(secret: string) {
  if (!secret) throw new Error("Missing Worker configuration");
  const material = await crypto.subtle.importKey("raw", bytes.encode(secret), "HKDF", false, ["deriveKey"]);
  return crypto.subtle.deriveKey({
    name: "HKDF", hash: "SHA-256", salt: bytes.encode("potatomath"),
    info: bytes.encode("deletion-status-v1")
  }, material, {name:"HMAC",hash:"SHA-256",length:256},false,["sign","verify"]);
}

export async function issueReceipt(secret: string, uid: string) {
  const id = Date.now() + "." + crypto.randomUUID();
  const mac = await crypto.subtle.sign("HMAC", await signingKey(secret), bytes.encode(uid + ":" + id));
  return id + "." + Array.from(new Uint8Array(mac), n => n.toString(16).padStart(2,"0")).join("");
}

export async function deletionAccepted(db: FirestoreRestClient, secret: string, uid: unknown, ticket: unknown) {
  if (typeof uid !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(uid) ||
      typeof ticket !== "string" || !/^\d{13}\.[0-9a-f-]{36}\.[0-9a-f]{64}$/.test(ticket)) return false;
  const [time, nonce, hex] = ticket.split(".");
  const age = Date.now() - Number(time);
  if (age < -60000 || age > 65 * 60000) return false;
  const mac = Uint8Array.from(hex.match(/../g)!, pair => parseInt(pair,16));
  if (!await crypto.subtle.verify("HMAC", await signingKey(secret), mac, bytes.encode(uid + ":" + time + "." + nonce))) return false;
  // A positive response authorizes local cleanup on the original phone.
  const [job, profile] = await db.batchGet(["account_deletion_jobs/" + uid, "users/" + uid]);
  return profile.data()?.deletingAccount === true && job.data()?.receiptHash === await sha256Hex(ticket);
}
