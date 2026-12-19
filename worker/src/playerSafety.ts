import type { FirestoreTx } from "./firestoreRest";
import { ApiError } from "./googleAuth";

// Only Worker transactions and project moderators access these documents.
// A random reference keeps the other account's UID out of block lists.
export type Safety = {
  ref?: string;
  blocks?: string[];
  hideNames?: boolean;
  pending?: boolean;
  league?: { label: string; at: number };
  rivals?: { label: string; at: number };
};
export const safetyPath = (uid:string) => "users/"+uid+"/player_safety/state";

export function flag(state:Safety, mode:"league"|"rivals", label:string) {
  // Coalesce duplicates without allowing another report to overwrite evidence.
  if (!state[mode]) state[mode] = {label, at:Date.now()};
  state.pending = true;
}

export async function rivalProfile(tx:FirestoreTx, uid:string, profile?:Record<string,unknown>) {
  const state = (await tx.get(safetyPath(uid))).data();
  return state?.hideNames === true ? {...profile, displayName:"Player"} : profile;
}

export async function leagueSafety<T extends {uid:string;key:string;name:string}>(tx:FirestoreTx, rows:T[],
  uid:string, action:string, key:unknown) {
  const docs = await tx.getAll(...rows.map(r=>safetyPath(r.uid)));
  const states = docs.map(d=>structuredClone(d.data() ?? {}) as Safety);
  const mine = states[rows.findIndex(r=>r.uid===uid)];
  if (["block","unblock","report"].includes(action)) {
    const index = rows.findIndex(r=>r.key===key && r.uid && r.uid!==uid);
    const invalid = () => new ApiError("failed-precondition","Refresh the league and try again.");
    if (index<0) throw invalid();
    const target = rows[index], peer = states[index];
    const user = await tx.get("users/"+target.uid);
    if (!user.exists || user.data()?.deletingAccount) throw invalid();
    const blocked = new Set(mine.blocks ?? []);
    if (action==="unblock") {
      if (!peer.ref || !blocked.delete(peer.ref)) throw invalid();
    } else {
      if (peer.hideNames || (peer.ref && blocked.has(peer.ref)) ||
          (mine.ref && peer.blocks?.includes(mine.ref))) throw invalid();
      peer.ref ??= crypto.randomUUID();
      if (blocked.size >= 5000) throw new ApiError("failed-precondition","Contact support to manage blocked players.");
      blocked.add(peer.ref);
      if (action==="report") flag(peer,"league",target.name);
      tx.set(safetyPath(target.uid),peer);
    }
    mine.blocks = [...blocked];
    tx.set(safetyPath(uid),mine);
  }
  return rows.map((row,i)=>{
    const peer=states[i];
    const blocked=!!peer.ref && !!mine.blocks?.includes(peer.ref);
    const hidden=blocked || !!peer.hideNames || (!!mine.ref && !!peer.blocks?.includes(mine.ref));
    return {...row,blocked,hidden,name:hidden ? "Player" : row.name};
  });
}
