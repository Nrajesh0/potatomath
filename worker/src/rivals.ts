import type { DocData, FirestoreRestClient, FirestoreTx } from "./firestoreRest";
import { ApiError, getGoogleAccessToken, parseServiceAccount } from "./googleAuth";
import type { Env } from "./index";

// A bounded private room. There is deliberately no open-access mode.
const path = "private_rivals/room";
type Player = { id: string; index: number; points: number };
type Match = {
  id: string; a: Player; b: Player; mode: string; level: string;
  expires: number; start: number; seed: number; left: string;
};
type Room = {
  friends: { from: string; to: string; accepted: boolean }[];
  games: Match[];
  alerts: Record<string, { token: string; generation: string }>;
};
function readRoom(doc?: DocData): Room {
  return doc ? JSON.parse(String(doc.state)) : { friends: [], games: [], alerts: {} };
}
function prune(room: Room, keep: (id: string) => boolean) {
  room.friends = room.friends.filter(f => keep(f.from) && keep(f.to));
  room.games = room.games.filter(g => keep(g.a.id) && keep(g.b.id));
  for (const id of Object.keys(room.alerts)) if (!keep(id)) delete room.alerts[id];
}
export async function eraseRival(tx: FirestoreTx, uid: string) {
  const doc = (await tx.get(path)).data();
  if (!doc) return;
  const room = readRoom(doc);
  prune(room, id => id !== uid);
  if (JSON.stringify(room) !== doc.state) tx.set(path, { state: JSON.stringify(room) });
}

export function roster(env: Pick<Env, "RIVALS_ACCESS" | "RIVALS_ROSTER">): Map<string,string> {
  const closed = new Map<string,string>();
  if (env.RIVALS_ACCESS !== "private") return closed;
  try {
    const entries = Object.entries(JSON.parse(env.RIVALS_ROSTER || "{}"));
    if (entries.length > 10 || new Set(entries.map(e => e[1])).size !== entries.length ||
      entries.some(([uid, code]) => !/^[a-zA-Z0-9_-]{10,128}$/.test(uid) ||
        typeof code !== "string" || !/^[1-9][0-9]{5}$/.test(code))) return closed;
    return new Map(entries as [string,string][]);
  } catch { return closed; }
}

function puzzle(g: Match, index: number) {
  let n = (g.seed + Math.imul(index + 1, 2654435761)) >>> 0;
  const roll = (max: number) => {
    n = (Math.imul(n, 1664525) + 1013904223) >>> 0;
    return 1 + Math.floor(n / 4294967296 * max);
  };
  const op = g.mode === "Mixed" ? ["+", "−", "×", "÷"][roll(4)-1] : g.mode;
  const cap = g.level === "Easy" ? 10 : g.level === "Medium" ? 30 : 99;
  const size = op === "×" || op === "÷" ? Math.min(cap, g.level === "Hard" ? 19 : 12) : cap;
  let x = roll(size), y = roll(size);
  if (op === "−" && x < y) [x,y] = [y,x];
  if (op === "÷") x *= y;
  const answer = op === "+" ? x+y : op === "−" ? x-y : op === "×" ? x*y : x/y;
  const options = [answer, answer + 1, answer > 1 ? answer - 1 : answer + 2, answer + roll(6) + 2];
  for (let i = 3; i > 0; i--) {
    const j = roll(i+1)-1;
    [options[i],options[j]] = [options[j],options[i]];
  }
  return { question: x+" "+op+" "+y, answer, options };
}
function invalid(message = "That invitation changed. Refresh and try again."): never {
  throw new ApiError("failed-precondition", message);
}

export async function rivals(db: FirestoreRestClient, ids: Map<string,string>, uid: string, data: DocData) {
  const code = ids.get(uid);
  if (!code) return { result: { enabled: false }, push: "" };
  return db.runTransaction(async tx => {
    const [saved, account, session] = await tx.getAll(path, "users/"+uid, "device_sessions/"+uid);
    const generation = session.data()?.generation;
    if (!generation || !account.exists || account.data()?.deletingAccount) return { result: { enabled: false }, push: "" };
    const now = Date.now();
    const room = readRoom(saved.data());
    const before = JSON.stringify(room);
    prune(room, id => ids.has(id));
    room.games = room.games.filter(g => g.expires > now);
    const other = (g: Match) => g.a.id === uid ? g.b : g.a;
    const current = (id: string) => room.games.find(g => g.a.id === id || g.b.id === id);
    let game = current(uid);
    const action = data.action;
    let push = "";
    if (action === "alerts") {
      if (data.token === "") delete room.alerts[uid];
      else if (typeof data.token === "string" && /^[a-zA-Z0-9_:-]{40,4096}$/.test(data.token))
        room.alerts[uid] = { token: data.token, generation: String(generation) };
      else invalid("Couldn't enable notifications.");
    } else if (["add","accept","remove","invite"].includes(String(action))) {
      const target = [...ids].find(e => e[1] === data.code)?.[0];
      if (!target || target === uid) invalid("Check your friend's six-digit code.");
      const [peer, device] = await tx.getAll("users/"+target, "device_sessions/"+target);
      const link = room.friends.find(f => (f.from === uid && f.to === target) || (f.to === uid && f.from === target));
      if (action === "remove") {
        if (game && other(game).id === target && game.start && now < game.start+60000) invalid("Finish your duel first.");
        room.friends = room.friends.filter(f => f !== link);
        if (game && other(game).id === target) room.games = room.games.filter(g => g !== game);
      } else {
        if (!peer.exists || peer.data()?.deletingAccount || !device.exists) invalid("Friend unavailable.");
        if (action === "add") {
          if (link) invalid("Already added or waiting for a reply.");
          room.friends.push({ from: uid, to: target, accepted: false });
        } else if (action === "accept") {
          if (!link || link.to !== uid) invalid();
          link.accepted = true;
        } else {
          if (!link?.accepted) invalid("Add each other before playing.");
          if (![ "Mixed","+","−","×","÷" ].includes(String(data.mode)) ||
            !["Easy","Medium","Hard"].includes(String(data.level))) invalid("Choose a mode and difficulty.");
          const busy = (g: Match) => !g.left && (!g.start || now < g.start+60000);
          if (room.games.some(g => busy(g) && [g.a.id,g.b.id].some(p => p === uid || p === target))) invalid("A duel is already open.");
          room.games = room.games.filter(g => ![g.a.id,g.b.id].some(p => p === uid || p === target));
          const player = (id: string) => ({ id, index: 0, points: 0 });
          room.games.push({ id: crypto.randomUUID(), a: player(uid), b: player(target),
            mode: String(data.mode), level: String(data.level), expires: now+90000, start: 0,
            seed: crypto.getRandomValues(new Uint32Array(1))[0], left: "" });
        }
        const alert = room.alerts[target];
        if (action !== "accept" && alert && alert.generation === device.data()?.generation) push = alert.token;
      }
    } else if (action !== "state") {
      if (!game || data.id !== game.id) invalid();
      const mine = game.a.id === uid ? game.a : game.b;
      if (action === "join" && !game.start && game.b.id === uid) {
        game.start = now + 5000;
        game.expires = game.start + 180000;
      } else if (action === "cancel" && !game.start) {
        room.games = room.games.filter(g => g !== game);
      } else if (action === "leave" && game.start) {
        if (!game.left && now < game.start+60000) game.left = uid;
      } else if (action === "answer" && game.start && !game.left && now >= game.start && now < game.start+60000) {
        if (mine.index === data.index) {
          const q = puzzle(game, mine.index);
          if (!q.options.includes(data.answer as number)) invalid();
          mine.points += data.answer === q.answer ? 2 : -1;
          mine.index++;
        }
      } else invalid();
    }
    const state = JSON.stringify(room);
    if (before !== state) tx.set(path, { state });
    game = current(uid);
    const friends = room.friends.filter(f => f.from === uid || f.to === uid).map(f => ({
      code: ids.get(f.from === uid ? f.to : f.from), status: f.accepted ? "friend" : f.from === uid ? "sent" : "received"
    }));
    const base = { enabled: true, code, friends, alerts: room.alerts[uid]?.generation === generation };
    if (!game) return { result: base, push };
    const peer = other(game);
    const me = game.a.id === uid ? game.a : game.b;
    const phase = !game.start ? (game.a.id === uid ? "waiting" : "invited") :
      game.left || now >= game.start+60000 ? "result" : now < game.start ? "countdown" : "playing";
    const q = phase === "playing" ? puzzle(game, me.index) : null;
    return { result: { ...base, phase, id: game.id, opponent: ids.get(peer.id), level: game.level,
      mode: game.mode, score: me.points, rival: peer.points, index: me.index,
      left: game.left ? (game.left === uid ? "you" : "friend") : "",
      remaining: (game.start ? game.start + (phase === "countdown" ? 0 : 60000) : game.expires) - now,
      ...(q ? { question: q.question, options: q.options } : {}) }, push };
  });
}

export async function notifyRival(env: Env, token: string) {
  try {
    const access = await getGoogleAccessToken(parseServiceAccount(env.GOOGLE_SERVICE_ACCOUNT_JSON),
      ["https://www.googleapis.com/auth/firebase.messaging"]);
    const response = await fetch("https://fcm.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/messages:send", {
      method: "POST", headers: { Authorization: "Bearer "+access, "Content-Type":"application/json" },
      body: JSON.stringify({message:{token, data:{rivals:"refresh"}, android:{ttl:"60s",priority:"high"}}})
    });
    if (!response.ok) console.warn("Private invitation delivery failed", response.status);
  } catch { console.warn("Private invitation delivery unavailable"); }
}
