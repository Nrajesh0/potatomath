// Run separately through firebase emulators:exec --only firestore --project demo-potato-audit.
import { test } from "node:test";
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { build } from "esbuild";

const host = process.env.FIRESTORE_EMULATOR_HOST;
assert.match(host ?? "", /^127\.0\.0\.1:\d+$/, "Requires a local Firestore emulator");
const project = "demo-potato-audit";
const { outputFiles } = await build({
  stdin: {
    contents: 'export { developerCode } from "./developers"; export { leagueBoard, creditPractice, creditSprint, settleGroup, sweepGroups, eraseLeague } from "./potatoLeague"; export { rivals, settleDueDuels, pruneRivals, eraseRival } from "./rivals"; export { readStandings } from "./league"; export { claimDevice, deviceGuard } from "./deviceSession"; export { FirestoreRestClient } from "./firestoreRest"; export { pollPending } from "./playNotifications"; export { handleGiftInbox, handleRedeemCode, handleVerifyPlayPurchase, handleReconcilePlayPurchases, handleSyncCloudWallet, handleDeleteUserAccountData, advanceAccountDeletion } from "./index";',
    resolveDir: fileURLToPath(new URL("../src/", import.meta.url)),
  },
  platform: "neutral", mainFields: ["module", "main"], conditions: ["browser", "import", "default"],
  bundle: true, format: "esm", write: false,
});
const worker = await import("data:text/javascript;base64," + Buffer.from(outputFiles[0].contents).toString("base64"));
const actualFetch = globalThis.fetch;
function fixture(t, uid, play) {
  const authDeletes = [];
  t.mock.method(globalThis, "fetch", async (url, init) => {
    if (url === "https://identitytoolkit.googleapis.com/v1/projects/" + project + "/accounts:delete") {
      authDeletes.push(JSON.parse(init.body).localId);
      return Response.json({});
    }
    const target = new URL(url);
    if (play && target.origin === "https://androidpublisher.googleapis.com") return play(target);
    assert.equal(target.origin, "https://firestore.googleapis.com");
    assert.ok(target.pathname.startsWith("/v1/projects/" + project + "/"));
    return actualFetch("http://" + host + target.pathname + target.search, { ...init, redirect: "error" });
  });
  const db = new worker.FirestoreRestClient(project, "(default)", async () => "owner");
  return { db, authDeletes, user: "users/" + uid };
}

test("wallet commit with a lost reply, a second device update and a retry credits once", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, { userId: uid, syncVersion: 1, sparkCoins: 100, onboardingCompleted: true });
  const events = [{ eventId: "welcome_1", sourceType: "ONBOARDING_WELCOME", direction: "EARN",
    coinsDelta: 60, epochDay: Math.floor(Date.now() / 86400000), createdAtMillis: Date.now() }];
  const sync = backupVersion => worker.handleSyncCloudWallet(db, uid, { backupVersion, events });
  await sync(1);
  await db.updateDoc(user, { syncVersion: 2, xp: 700 });
  await assert.rejects(sync(1), { code: "failed-precondition" });
  const replay = await sync(2);
  assert.deepEqual(replay.acceptedEventIds, ["welcome_1"]);
  assert.equal(replay.sparkCoins, 160);
  assert.equal((await db.getDoc(user)).data().xp, 700);
  assert.equal((await db.queryCollection(user + "/currency_events", [], 5)).length, 1);
});

test("deletion removes nested backup data and leaderboard row while retaining the lock and peer", async t => {
  const uid = crypto.randomUUID();
  const { db, authDeletes, user } = fixture(t, uid);
  const peer = user + "_b";
  const job = "account_deletion_jobs/" + uid;
  const snapshot = user + "/backup_snapshots/save";
  const paths = [snapshot, snapshot + "/sessions/s1", user + "/quests/q1", "weekly_leaderboard/w_" + uid];
  await db.createDoc(user, { displayName: "A" });
  await db.createDoc(peer, { displayName: "B" });
  for (const path of paths) await db.createDoc(path, { userId: uid });
  const accepted = await worker.handleDeleteUserAccountData(db, uid, Math.floor(Date.now() / 1000));
  assert.equal(accepted.continuationRequired, true);
  assert.equal((await db.getDoc(user)).data().deletingAccount, true);
  assert.equal((await db.getDoc(job)).data().nextAttemptMillis, 0);
  assert.deepEqual(authDeletes, []);
  const advance = () => worker.advanceAccountDeletion({ FIREBASE_PROJECT_ID: project }, db, async () => "demo", uid);
  for (let pass = 0; pass < 4; pass++) if ((await advance()).deleted) break;
  assert.deepEqual(authDeletes, [uid]);
  assert.deepEqual((await db.getDoc(user)).data(), { deletingAccount: true });
  assert.ok((await db.getDoc(job)).data().purgeAfterMillis > Date.now());
  for (const row of await db.batchGet(paths)) assert.equal(row.exists, false, row.path);
  assert.deepEqual((await db.getDoc(peer)).data(), { displayName: "B" });
});

test("account cleanup removes a session even when its snapshot parent is missing", async t => {
  const uid = crypto.randomUUID();
  const { db, authDeletes, user } = fixture(t, uid);
  const job = "account_deletion_jobs/" + uid;
  const orphan = user + "/backup_snapshots/missing/sessions/s1";
  await db.createDoc(user, { deletingAccount: true });
  await db.createDoc(job, { nextAttemptMillis: 0 });
  await db.createDoc(user+"/player_safety/state",{pending:true,blocks:["synthetic"]});
  await db.createDoc(orphan, { userId: uid, score: 10 });
  assert.equal((await db.getDoc(orphan)).exists, true);
  for (let pass = 0; pass < 4; pass++) {
    const result = await worker.advanceAccountDeletion({ FIREBASE_PROJECT_ID: project }, db, async () => "demo", uid);
    if (result.deleted) break;
  }
  assert.deepEqual(authDeletes, [uid]);
  // Advance the scheduled purge without waiting 65 minutes or changing the system clock.
  assert.ok((await db.getDoc(job)).data().purgeAfterMillis > Date.now());
  await db.updateDoc(job, { nextAttemptMillis: 0, purgeAfterMillis: Date.now() - 1 });
  await worker.advanceAccountDeletion({ FIREBASE_PROJECT_ID: project }, db, async () => "demo", uid);
  assert.equal((await db.getDoc(user)).exists, false);
  assert.equal((await db.getDoc(job)).exists, false);
  assert.equal((await db.getDoc(user+"/player_safety/state")).exists,false);
  assert.equal((await db.getDoc(orphan)).exists, false, "Session retained after account deletion");
});

test("tester credits require an approved UID and replay only once", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, { userId: uid, syncVersion: 1, sparkCoins: 100 });
  const grant = (eventId, allowed) => worker.handleSyncCloudWallet(db, uid, { backupVersion: 1, events: [{
    eventId, sourceType: "TESTER_COINS", direction: "EARN", coinsDelta: 99899,
    epochDay: Math.floor(Date.now() / 86400000), createdAtMillis: Date.now()
  }] }, allowed);
  assert.equal((await grant("blocked", uid + "_peer")).sparkCoins, 100);
  assert.equal((await grant("approved", uid)).sparkCoins, 99999);
  assert.equal((await grant("approved", uid)).sparkCoins, 99999);
});

test("two phones spend the same balance, return one item and retry without a second refund", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, { userId: uid, syncVersion: 1, sparkCoins: 1000,
    earnedCoins: 900, spentCoins: 0, streakFreezes: 2 });
  const spend = eventId => worker.handleSyncCloudWallet(db, uid, { backupVersion: 1, events: [{
    eventId, sourceType: "STREAK_FREEZE_BUY", direction: "SPEND", coinsDelta: 650,
    epochDay: Math.floor(Date.now() / 86400000), createdAtMillis: Date.now()
  }] });
  assert.equal((await spend("phone_one")).sparkCoins, 350);
  const conflict = await spend("phone_two");
  assert.equal(conflict.overspendConflict, true);
  assert.equal(conflict.overspendCoins, 300);
  assert.deepEqual(conflict.conflictingEvents.map(item => item.coinsDelta), [650, 650]);
  const resolve = () => worker.handleSyncCloudWallet(db, uid, { revertEventIds: ["phone_two"] });
  const resolved = await resolve();
  assert.equal(resolved.overspendConflict, false);
  assert.equal(resolved.sparkCoins, 350);
  assert.equal((await resolve()).sparkCoins, 350);
  assert.equal((await db.getDoc(user)).data().streakFreezes, 1);
});

test("confirmed takeover is atomic, replayable and invalidates the earlier phone", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  const now = Math.floor(Date.now()/1000);
  const claim = (id, time, extra = {}) =>
    worker.claimDevice(db, uid, time, {deviceKey:id.repeat(64), ...extra});
  const guarded = async (id, time) => new worker.FirestoreRestClient(project, "(default)",
    async () => "owner", await worker.deviceGuard(uid, time, id.repeat(64)));
  const old = await guarded("a", now-10);
  const a = await claim("a", now-10);
  assert.equal(a.status,"active");
  const b = await claim("b", now);
  assert.equal(b.status,"confirm");
  assert.equal(b.generation, a.generation);
  await old.runTransaction(async tx => tx.set(user, {xp:50}));
  assert.equal((await claim("b", now-10, {confirmGeneration:a.generation})).status,"reauth");
  const transferred = await claim("b", now, {confirmGeneration:b.generation});
  assert.equal(transferred.status,"active");
  const boundary=(await db.getDoc("device_sessions/"+uid)).data().generationStartedMillis;
  assert.ok(Number.isSafeInteger(boundary) && boundary>0);
  assert.deepEqual(await claim("b", now, {confirmGeneration:b.generation}), transferred);
  assert.equal((await claim("c", now, {confirmGeneration:a.generation})).status, "confirm");
  assert.equal((await claim("a", now-10, {resume:true})).status, "moved");
  await assert.rejects(old.runTransaction(async tx => tx.update(user,{xp:99})), /no longer active/);
  assert.equal((await db.getDoc(user)).data().xp,50);
  const current = await guarded("b", now);
  await current.runTransaction(async tx => tx.update(user,{xp:51}));
  // A password check for deletion refreshes auth_time on the same phone.
  const renewed = await claim("b", now+1, {resume:true});
  assert.deepEqual(renewed, transferred);
  assert.equal((await db.getDoc("device_sessions/"+uid)).data().generationStartedMillis,boundary);
  await assert.rejects(current.runTransaction(async tx => tx.update(user,{xp:77})), /no longer active/);
  const legacy = await guarded("c", now+1);
  await assert.rejects(legacy.runTransaction(async tx => tx.update(user,{xp:77})), /no longer active/);
  await db.updateDoc(user, {deletingAccount:true});
  assert.equal((await claim("c",now)).status,"deleting");
});

test("stale consent and expired sign-ins cannot switch the account again", async t => {
  const uid = crypto.randomUUID();
  const {db} = fixture(t,uid);
  const now = Math.floor(Date.now()/1000);
  const claim = (id, time, confirmGeneration) =>
    worker.claimDevice(db,uid,time,{deviceKey:id.repeat(64),confirmGeneration});
  const first = await claim("a",now-900);
  assert.equal((await claim("b",now-600,first.generation)).status,"reauth");
  const second = await claim("b",now-1,first.generation);
  const stale = await claim("c",now,first.generation);
  assert.equal(stale.status,"confirm");
  assert.equal(stale.generation,second.generation);
  assert.equal((await claim("c",now,stale.generation)).status,"active");
});

test("shared standings keep identities and prize receipts private across viewers", async t => {
  const a = crypto.randomUUID(), b = crypto.randomUUID();
  const { db, user } = fixture(t, a);
  const now = Date.UTC(2031, 4, 1);
  const week = Math.floor((now / 86400000 + 3) / 7);
  const weekKey = "w_" + week;
  for (const [userId, bestQpm, runnerCode] of [[a, 18, "deadbeef"], [b, 15, "old name"]]) {
    await db.createDoc("weekly_leaderboard/" + weekKey + "_" + userId, {
      userId, weekKey, bestQpm, runnerCode, displayName: "secret", division: "Bronze", weeklyXp: 300
    });
  }
  await db.createDoc(user + "/currency_events/league_w_" + (week - 1), {
    sourceType:"LEAGUE_PRIZE", division:"Gold", rank:1, coinsDelta:300, gemsDelta:15
  });
  const read = t.mock.method(db, "queryCollection");
  const [first, second] = await Promise.all([a,b].map(uid => worker.readStandings(db,uid,"Bronze",now)));
  assert.equal(read.mock.callCount(),1);
  assert.equal(read.mock.calls[0].arguments[2],50);
  assert.deepEqual(first.entries.map(r => r.isMe),[true,false]);
  assert.deepEqual(second.entries.map(r => r.isMe),[false,true]);
  assert.equal(first.own.alias,"Runner DEADBEEF");
  assert.equal(second.own.alias,"Runner");
  assert.equal(first.prize.coins,300);
  assert.equal(second.prize,null);
  for (const text of [a,b,"secret","old name"]) assert(!JSON.stringify([first,second]).includes(text));
  await worker.readStandings(db,a,"Bronze",now+60001);
  assert.equal(read.mock.callCount(),2);
  await assert.rejects(worker.readStandings(db,a,"invalid",now),{code:"invalid-argument"});
  assert.deepEqual((await worker.readStandings(db,a,"Bronze",now+604800000)).entries,[]);
});

test("private duel checks the current device again after an invitation", async t => {
  const a = crypto.randomUUID(), b = crypto.randomUUID();
  const {db} = fixture(t, a);
  const now = Math.floor(Date.now()/1000);
  const roster = new Map([[a,"123456"], [b,"654321"]]);
  const client = async (uid, key, time) => new worker.FirestoreRestClient(project, "(default)",
    async () => "owner", await worker.deviceGuard(uid, time, key.repeat(64)));
  for (const uid of [a,b]) await db.createDoc("users/"+uid, {userId:uid});
  await worker.claimDevice(db,a,now-5,{deviceKey:"a".repeat(64)});
  const original = await worker.claimDevice(db,b,now-5,{deviceKey:"b".repeat(64)});
  const one = await client(a,"a",now-5), two = await client(b,"b",now-5);
  const request=await worker.rivals(one,roster,a,{action:"add",code:"654321"});
  const accepted=await worker.rivals(two,roster,b,{linkId:request.result.friends[0].linkId,action:"accept",code:"123456"});
  const invite = await worker.rivals(one,roster,a,{linkId:accepted.result.friends[0].linkId,action:"invite",code:"654321",mode:"Mixed",level:"Hard"});
  const join = {action:"join",id:invite.result.id};
  await worker.claimDevice(db,b,now,{deviceKey:"c".repeat(64),confirmGeneration:original.generation});
  await assert.rejects(worker.rivals(two,roster,b,join), /no longer active/);
  const current = await client(b,"c",now);
  assert.equal((await worker.rivals(current,roster,b,join)).result.phase,"ready");
  const ready={...join,action:"ready"};
  assert.equal((await worker.rivals(current,roster,b,ready)).result.phase,"ready");
  assert.equal((await worker.rivals(one,roster,a,ready)).result.phase,"countdown");
  assert.equal((await worker.rivals(one,roster,a,{action:"state"})).result.phase,"countdown");
  await worker.handleDeleteUserAccountData(current,b,now);
  assert.deepEqual((await worker.rivals(one,roster,a,{action:"state"})).result.friends,[]);
});

test("Rivals sweep cleans expired items without removing active devices",async t=>{
  const {db}=fixture(t,crypto.randomUUID());
  await db.createDoc("rivals_devices/stale",{updated:1});
  await db.createDoc("rivals_devices/current",{updated:Date.now()});
  await db.createDoc("rivals_history/old",{games:[{end:1}]});
  await worker.pruneRivals(db);
  assert.equal((await db.getDoc("rivals_devices/stale")).exists,false);
  assert.equal((await db.getDoc("rivals_devices/current")).exists,true);
  assert.equal((await db.getDoc("rivals_history/old")).exists,false);
});

test("Potato League stores a shared group privately and settles human prizes once",async t=>{
  const a=crypto.randomUUID(), b=crypto.randomUUID();
  const {db}=fixture(t,a);
  const opts={simulated:true,size:20,rewards:true,demotion:false};
  for(const uid of [a,b]) {
    await db.createDoc("users/"+uid,{userId:uid,earnedCoins:0});
    await db.createDoc("device_sessions/"+uid,{generation:"one",authTime:Math.floor(Date.now()/1000)-60});
    await worker.leagueBoard(db,uid,{action:"join",name:"Rajesh"},opts);
  }
  const board=await worker.leagueBoard(db,a,{action:"read"},opts);
  assert.equal(board.simulated,18);
  assert.equal(new Set(board.entries.map(r=>r.key)).size,20);
  assert.ok(!JSON.stringify(board).includes(b));
  const group=(await db.getDoc("users/"+a+"/potato_league/member")).data().group;
  await db.runTransaction(tx=>worker.creditSprint(tx,a,board.week,board.ticket,500,40,opts));
  await db.runTransaction(tx=>worker.eraseLeague(tx,b));
  assert.ok(!JSON.stringify((await db.getDoc("potato_groups/"+group)).data()).includes(b));
  await worker.settleGroup(db,group,board.ends+130000,opts);
  await worker.settleGroup(db,group,board.ends+140000,opts);
  // After erasure only one scorer remains. Promotion is independent of prizes.
  assert.equal((await db.getDoc("users/"+a)).data().earnedCoins,0);
  assert.equal((await db.getDoc("users/"+a+"/potato_league/member")).data().tier,1);
  assert.equal((await db.getDoc("potato_groups/"+group)).exists,false);
});

test("Two Rivals clients collecting the same result credit each profile once",async t=>{
  const a=crypto.randomUUID(), b=crypto.randomUUID(), roster=new Map([[a,"123456"],[b,"654321"]]);
  const {db}=fixture(t,a);
  let now=Date.now();
  t.mock.method(Date,"now",()=>now);
  for(const uid of [a,b]) {
    await db.createDoc("users/"+uid,{userId:uid,xp:100,level:1,syncVersion:1,earnedCoins:0});
    await db.createDoc("device_sessions/"+uid,{generation:"ok"});
  }
  const call=async(uid,action="state",extra={})=>(await worker.rivals(db,roster,uid,{action,rewardVersion:1,...extra},true)).result;
  const linkId=(await call(a,"add",{code:"654321"})).friends[0].linkId;
  const link=await call(b,"accept",{code:"123456",linkId});
  const {id}=await call(a,"invite",{code:"654321",linkId:link.friends[0].linkId,mode:"+",level:"Easy"});
  await call(b,"join",{id});
  await call(a,"ready",{id});
  await call(b,"ready",{id});
  now+=6500;
  const beforeFull=db.usage.lookups;
  const answers=(await call(a)).questions.map(q=>q.question.split(" + ").map(Number).reduce((x,y)=>x+y));
  // Full lobby also checks moderator name restrictions in the same batch.
  assert.equal(db.usage.lookups-beforeFull,12);
  const beforeLive={...db.usage};
  for(const uid of [a,b]) {
    const frame=await call(uid,"answer",{liveId:id,id,index:0,answers});
    assert.equal(frame.liveOnly,true);
    assert.equal(frame.index,4);
  }
  assert.equal(db.usage.lookups-beforeLive.lookups,12);
  assert.equal(db.usage.committedWrites-beforeLive.committedWrites,2);
  const beforeRetry={...db.usage};
  await call(a,"answer",{liveId:id,id,index:0,answers});
  assert.equal(db.usage.lookups-beforeRetry.lookups,6);
  assert.equal(db.usage.committedWrites,beforeRetry.committedWrites);
  now+=61000;
  const [first,second]=await Promise.all([call(a,"state",{liveId:id}),call(b),worker.settleDueDuels(db,roster,true)]);
  const results=[first,second];
  assert.deepEqual(results.map(r=>r.xp),[30,30]);
  for(const uid of [a,b]){
    const p=(await db.getDoc("users/"+uid)).data();
    assert.deepEqual([p.xp,p.earnedCoins,p.level,p.syncVersion],[130,20,2,2]);
    assert.equal((await db.getDoc("users/"+uid+"/currency_events/rival_"+id)).data().coinsDelta,20);
  }
  const rematch=(uid,recap)=>call(uid,"invite",{id,linkId:recap.friends[0].linkId,
    code:recap.opponent,mode:"+",level:"Easy"});
  const invites=await Promise.all([rematch(a,first),rematch(b,second)]);
  assert.equal(invites[0].id,invites[1].id);
  assert.deepEqual(invites.map(r=>r.phase).sort(),["invited","waiting"]);
  for (const uid of [a,b]) {
    const retry=await call(uid,"answer",{liveId:id,id,index:0,answers});
    assert.equal(retry.id,invites[0].id);
    assert.equal(retry.previousResult.id,id);
    assert.equal(retry.previousResult.score,8);
    assert.equal(retry.previousResult.review,undefined);
    assert.equal((await db.getDoc("users/"+uid)).data().xp,130);
  }
});

test("Three private testers keep pair history separate and cannot double-book a duel",async t=>{
  const [a,b,c]=Array.from({length:3},()=>crypto.randomUUID());
  const roster=new Map([[a,"123456"],[b,"654321"],[c,"456789"]]);
  const {db}=fixture(t,a);
  let now=Date.now();
  t.mock.method(Date,"now",()=>now);
  for(const uid of roster.keys()) {
    await db.createDoc("users/"+uid,{userId:uid,xp:100,level:1,syncVersion:1,earnedCoins:0});
    await db.createDoc("device_sessions/"+uid,{generation:"ok"});
  }
  const call=async(uid,action="state",extra={})=>(await worker.rivals(db,roster,uid,{action,rewardVersion:1,...extra},true)).result;
  const find=(result,id)=>result.friends.find(f=>f.code===roster.get(id));
  const connect=async(u,v)=>{
    const request=find(await call(u,"add",{code:roster.get(v)}),v);
    const accepted=find(await call(v,"accept",{code:roster.get(u),linkId:request.linkId}),u);
    return {code:roster.get(v),linkId:accepted.linkId,mode:"+",level:"Easy"};
  };
  const ab=await connect(a,b),ac=await connect(a,c),bc=await connect(b,c);
  assert.equal((await call(a)).friends.length,2);
  assert.equal((await call(c)).friends.length,2);
  await assert.rejects(call(a,"invite",bc));
  const attempts=await Promise.allSettled([call(a,"invite",ac),call(b,"invite",bc)]);
  assert.equal(attempts.filter(x=>x.status==="fulfilled").length,1);
  const incoming=await call(c);
  assert.equal(incoming.phase,"invited");
  await call(c,"cancel",{id:incoming.id});
  const {id}=await call(a,"invite",ac);
  await assert.rejects(call(b,"join",{id}));
  await assert.rejects(call(a,"invite",ab));
  await call(c,"join",{id});
  await call(a,"ready",{id});
  await call(c,"ready",{id});
  now+=6100;
  assert.equal((await call(b)).phase,undefined);
  const before=db.usage.lookups;
  assert.equal((await call(c,"state",{liveId:id,liveCode:roster.get(a)})).liveOnly,true);
  assert.equal(db.usage.lookups-before,6);
  await assert.rejects(call(b,"answer",{id,liveId:id,index:0,answer:1}));
  now+=61000;
  assert.equal((await call(a)).phase,"result");
  assert.equal((await call(a,"history",ac)).history.length,1);
  assert.equal((await call(a,"history",ab)).history.length,0);
  assert.equal((await call(b,"history",bc)).history.length,0);
  await db.runTransaction(tx=>worker.eraseRival(tx,a));
  assert.equal((await call(c)).friends.length,1);
  assert.equal((await call(b)).friends[0].code,roster.get(c));
});

test("pending order survives app exit and returns a terminal receipt after consumption", async t => {
  const uid = crypto.randomUUID();
  let state = 2, consumed = 0;
  const {db,user} = fixture(t,uid,url => {
    if (url.pathname.endsWith(":consume")) {
      consumed++;
      return new Response(null,{status:204});
    }
    return Response.json({obfuscatedExternalAccountId:uid,purchaseState:state,consumptionState:0});
  });
  await db.createDoc(user,{userId:uid,sparkCoins:100});
  const env = {PLAY_PACKAGE_NAME:"com.byrj.potato"};
  const getToken = async () => "test";
  const verify = (owner, productId, purchaseToken) =>
    worker.handleVerifyPlayPurchase(env,db,getToken,owner,{productId,purchaseToken});
  const {tokenHash} = await verify(uid,"pack_gems_starter",crypto.randomUUID());
  const path = "play_pending_jobs/"+tokenHash;
  await db.updateDoc(path,{nextAttemptMillis:0});
  state = 0;
  await worker.pollPending(db,verify);
  await worker.pollPending(db,verify);
  assert.equal(consumed,1);
  assert.equal((await db.getDoc(path)).exists,false);
  const response = await worker.handleReconcilePlayPurchases(env,db,getToken,uid,{recoverHashes:[tokenHash]});
  assert.equal(response.recoveredOrders[0].gems,80);
  assert.equal(response.serverSparkGems,80);
  assert.equal((await db.getDoc(user+"/pending_purchases/"+tokenHash)).exists,false);
});

test("wallet recovery pages past unrelated holds and pays delayed mastery once", async t => {
  const uid = crypto.randomUUID();
  const {db,user} = fixture(t, uid);
  await db.createDoc(user, {userId:uid, syncVersion:1, sparkCoins:100, heldCoins:20});
  await Promise.all(Array.from({length:20}, (_, i) => db.createDoc(
    user + "/currency_events/earlier_" + i, {userId:uid, direction:"EARN", syncStatus:"HELD",
      coinsDelta:1, gemsDelta:0, heldReason:"Unrelated validation error."})));
  const now = Date.now();
  const expression = "6 + 9";
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(expression));
  const hash = Buffer.from(digest).toString("hex").slice(0,24);
  const event = {eventId:"mastery_original", sourceType:"MISTAKE_MASTERY", sourceId:expression,
    direction:"EARN", coinsDelta:10, gemsDelta:0, epochDay:Math.floor(now / 86400000), createdAtMillis:now};
  const sync = (...events) => worker.handleSyncCloudWallet(db,uid,{backupVersion:1,events});
  assert.equal((await sync(event)).heldCoins,30);
  await db.createDoc(user + "/mistakes/m_" + hash,{expression,mastered:false,masteryEarned:true});
  const repaired = await sync();
  assert.deepEqual(repaired.resolvedRewardIds, [event.eventId]);
  assert.deepEqual(repaired.acceptedEventIds, []);
  assert.equal(repaired.heldCoins,20);
  assert.equal(repaired.sparkCoins,110);
  const retry = await sync(event,{...event,eventId:"mastery_repeated"});
  assert.equal(retry.sparkCoins,110);
  assert.equal(retry.heldCoins,20);
  assert.deepEqual(retry.duplicateEventIds,["mastery_repeated"]);
  assert.equal((await db.getDoc(user + "/currency_events/mastery_original")).data().syncStatus,"ACCEPTED");
});

test("Freya return commits balance, gift, claim and event together across a lost reply", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, {userId:uid, syncVersion:1, unlockedRewardIds:["fx_glacier_palace"]});
  const purchase = {eventId:"freya_01",direction:"SPEND",sourceType:"MASCOT_PURCHASE",
    sourceId:"mascot_frost_queen",coinsDelta:6000,createdAtMillis:Date.now()};
  await worker.handleSyncCloudWallet(db,uid,{backupVersion:1,events:[purchase]});
  const undo = () => worker.handleSyncCloudWallet(db,uid,{revertEventIds:[purchase.eventId]});
  await undo();
  assert.deepEqual((await undo()).revertedEventIds,[]);
  const profile = (await db.getDoc(user)).data();
  assert.equal(profile.sparkCoins,100);
  assert.deepEqual(profile.unlockedRewardIds,["fx_glacier_palace"]);
  assert.equal((await db.getDoc(user+"/claimed_rewards/unlock:mascot_frost_queen")).exists,false);
  assert.equal((await db.getDoc(user+"/currency_events/freya_01")).data().syncStatus,"REVERTED");
});

test("simultaneous checkout and recovery grant once and converge on a partial refund", async t => {
  const uid = crypto.randomUUID();
  const env = {PLAY_PACKAGE_NAME:"com.byrj.potato"};
  const getToken = async () => "test";
  let remaining = 3;
  const {db,user} = fixture(t,uid,() => Response.json({obfuscatedExternalAccountId:uid,
    purchaseState:0,consumptionState:1,quantity:3,refundableQuantity:remaining}));
  await db.createDoc(user,{userId:uid,sparkCoins:100});
  const order = {productId:"pack_bundle_starter",purchaseToken:crypto.randomUUID()};
  const verify = () => worker.handleVerifyPlayPurchase(env,db,getToken,uid,order);
  const recover = () => worker.handleReconcilePlayPurchases(env,db,getToken,uid,{purchases:[order]});
  const [first,second] = await Promise.all([verify(),recover()]);
  assert.equal(Number(!first.alreadyCredited) + second.newlyCreditedCount,1);
  assert.equal((await db.getDoc(user)).data().sparkGems,150);
  remaining = 1;
  const [updated,retry] = await Promise.all([verify(),recover()]);
  assert.equal(retry.failedCount,0);
  assert.equal(updated.totalCoinsForToken,2000);
  assert.equal(updated.totalGemsForToken,50);
  const balance = (await db.getDoc(user)).data();
  assert.equal(balance.sparkCoins,2100);
  assert.equal(balance.sparkGems,50);
  const receipt = (await db.getDoc(user+"/receipts/"+first.tokenHash)).data();
  assert.equal(receipt.refundedQuantity,2);
  assert.equal(receipt.status,"PARTIALLY_REFUNDED");
});

test("League rollover atomically pays three winners and places their pending practice by new tier",async t=>{
  const ids=Array.from({length:3},()=>crypto.randomUUID());
  const {db}=fixture(t,ids[0]);
  let now=Date.now()+28*86400000;
  t.mock.method(Date,"now",()=>now);
  const opts={simulated:false,size:10,rewards:true,demotion:true};
  const member=async uid=>(await db.getDoc("users/"+uid+"/potato_league/member")).data();
  const boards=[];
  for(const [i,uid] of ids.entries()) {
    await db.createDoc("users/"+uid,{userId:uid,earnedCoins:0,earnedGems:0});
    await db.createDoc("device_sessions/"+uid,{authTime:Math.floor(now/1000)-60,deviceHash:uid});
    const board=await worker.leagueBoard(db,uid,{action:"join",name:"Runner"+i},opts);
    boards.push(board);
    await db.runTransaction(tx=>worker.creditSprint(tx,uid,board.week,board.ticket,[400,350,100][i],20,opts));
  }
  const group=(await member(ids[0])).group;
  now=boards[0].ends+30000;
  for(const [i,uid] of ids.entries()) {
    const event={createdAtMillis:now,sourceType:"TRAINING_BONUS",direction:"EARN",
      metadata:{solvedCount:i+1,leagueTicket:boards[i].ticket}};
    await db.runTransaction(tx=>worker.creditPractice(tx,uid,{},[event],opts));
  }
  now+=100000;
  await worker.settleGroup(db,group,now,opts);
  await worker.settleGroup(db,group,now,opts);
  for(const [i,uid] of ids.entries()) {
    const m=await member(uid);
    const user=(await db.getDoc("users/"+uid)).data();
    assert.equal(user.earnedCoins,(3-i)*100);
    assert.equal(user.earnedGems,(3-i)*5);
    assert.equal(m.pending,0);
    assert.equal(m.history.length,1);
    const next=(await db.getDoc("potato_groups/"+m.group)).data();
    assert.equal(next.week,boards[i].week+1);
    assert.equal(next.tier,i===2?0:1);
    assert.equal(next.rows.length,i===2?1:2);
    assert.equal(next.rows.find(r=>r.uid===uid).xp,2*(i+1));
  }
});

test("Monday sweep handles six full 30-member groups in at most 39 Firestore requests",async t=>{
  const {db}=fixture(t,crypto.randomUUID());
  const week=2000, now=((week+1)*7-3)*86400000+300000;
  const opts={size:30,simulated:false,demotion:true,rewards:true};
  const entrants=[];
  for(let i=0;i<6;i++) {
    const group=crypto.randomUUID();
    await db.runTransaction(async tx=>{
      const rows=Array.from({length:30},(_,j)=>{
        const uid=crypto.randomUUID();
        entrants.push(uid);
        tx.create("users/"+uid,{earnedCoins:0,earnedGems:0});
        tx.create("users/"+uid+"/potato_league/member",{group,week,joined:1,name:"Runner",
          tier:2,highest:2,history:[],streak:0,pendingWeek:week+1,pending:20});
        return {uid,key:uid,name:"Runner",xp:500-j,best:10};
      });
      tx.create("potato_groups/"+group,{rows,week,tier:2,size:30,due:now-1,demotion:true,rewards:true});
    });
  }
  await db.createDoc("potato_pools/old",{expires:now-1});
  const before={...db.usage};
  await worker.sweepGroups(db,opts,now);
  const requests=db.usage.requests-before.requests;
  console.log("Synthetic league sweep", {requests,lookups:db.usage.lookups-before.lookups,
    writes:db.usage.committedWrites-before.committedWrites});
  assert.ok(requests<=39);
  assert.equal(db.usage.transactions-before.transactions,6);
  const members=await db.batchGet(entrants.map(uid=>"users/"+uid+"/potato_league/member"));
  const groups=await db.batchGet(members.map(doc=>"potato_groups/"+doc.data().group));
  for(const [i,m] of members.entries()) {
    const data=m.data(), g=groups[i].data();
    assert.equal(data.week,week+1);
    assert.equal(data.pending,0);
    assert.equal(data.history.length,1);
    assert.equal(data.tier,i%30<8 ? 3 : i%30>=25 ? 1 : 2);
    assert.equal(g.tier,data.tier);
    assert.ok(g.rows.length<=30);
    assert.equal(g.rows.find(r=>r.uid===entrants[i]).xp,20);
  }
});

test("A report persists only the displayed first name, blocks and honors moderation",async t=>{
  const a=crypto.randomUUID(), b=crypto.randomUUID(), roster=new Map([[a,"123456"],[b,"654321"]]);
  const {db}=fixture(t,a);
  for(const uid of [a,b]) {
    await db.createDoc("users/"+uid,{userId:uid,displayName:"Ravi Kumar"});
    await db.createDoc("device_sessions/"+uid,{generation:"ok"});
  }
  const call=async(uid,action="state",extra={})=>(await worker.rivals(db,roster,uid,{action,...extra})).result;
  const request=await call(a,"add",{code:"654321"});
  const linked=await call(b,"accept",{code:"123456",linkId:request.friends[0].linkId});
  const path="users/"+a+"/player_safety/state";
  await db.createDoc(path,{hideNames:true});
  assert.equal((await call(b)).friends[0].name,"Player");
  await db.updateDoc(path,{hideNames:false});
  const response=await call(b,"report",{linkId:linked.friends[0].linkId,code:"123456"});
  assert.equal(response.friends[0].status,"blocked");
  const report=(await db.getDoc(path)).data();
  assert.equal(report.rivals.label,"Ravi");
  assert.equal(report.pending,true);
  assert.equal(JSON.stringify(report).includes(b),false);
});

test("concurrent last-slot redemptions commit one receipt and one payout", async t => {
  const id = crypto.randomUUID().replaceAll("-", "").slice(0, 20).toUpperCase();
  const { db } = fixture(t, id);
  const users = [id + "a", id + "b"];
  for (const uid of users) await db.createDoc("users/" + uid, { userId: uid, syncVersion: 1 });
  const path = "redeem_codes/" + id;
  await db.createDoc(path, { enabled: true, startsAt: new Date(0), expiresAt: new Date(Date.now() + 60000),
    coins: 20, gems: 3, claimedCount: 0, maxClaims: 1 });
  const redeem = uid => worker.handleRedeemCode(db, { uid, emailVerified: true }, { code: id });
  const replies = await Promise.all(users.map(redeem));
  assert.deepEqual(replies.map(r => r.status).sort(), ["granted", "invalid"]);
  const winner = users[replies.findIndex(r => r.status === "granted")];
  assert.equal((await redeem(winner)).status, "claimed");
  assert.equal((await db.getDoc(path)).data().claimedCount, 1);
  for (const uid of users) {
    const user = "users/" + uid;
    assert.equal((await db.getDoc(user)).data().earnedCoins ?? 0, uid === winner ? 20 : 0);
    for (const name of ["claimed_rewards", "currency_events"]) {
      assert.equal((await db.queryCollection(user + "/" + name, [], 5)).length, uid === winner ? 1 : 0);
    }
  }
});

test("concurrent retries from one account consume only one slot and reject stale devices", async t => {
  const uid = crypto.randomUUID();
  const code = uid.replaceAll("-", "").slice(0, 20).toUpperCase();
  const { db, user } = fixture(t, uid);
  const time = Math.floor(Date.now() / 1000);
  await worker.claimDevice(db, uid, time, { deviceKey: "a".repeat(64) });
  const redeem = async key => {
    const guard = await worker.deviceGuard(uid, time, key.repeat(64));
    const client = new worker.FirestoreRestClient(project, "(default)", async () => "owner", guard);
    return worker.handleRedeemCode(client, { uid, emailVerified: true }, { code });
  };
  await db.createDoc(user, { userId: uid, syncVersion: 1 });
  const path = "redeem_codes/" + code;
  await db.createDoc(path, { enabled: true, startsAt: new Date(0), expiresAt: new Date(Date.now() + 120000),
    coins: 0, gems: 4, claimedCount: 0, maxClaims: 100 });
  await assert.rejects(redeem("b"), { code: "permission-denied" });
  const results = await Promise.all([redeem("a"), redeem("a")]);
  assert.deepEqual(results.map(r => r.status).sort(), ["claimed", "granted"]);
  assert.equal((await db.getDoc(path)).data().claimedCount, 1);
  assert.equal((await db.getDoc(user)).data().sparkGems, 4);
});

test("gift inbox uses server save creation time and reconciles duplicate automatic and manual requests", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, { userId: uid, syncVersion: 1 });
  const id = "bonus_" + uid;
  const offer = { enabled: true, startsAt: new Date(0), expiresAt: new Date(Date.now() + 120000),
    title: "Thank you", delivery: "auto", coins: 80, gems: 1, audience: "existing",
    cutoff: new Date(Date.now() + 30000) };
  await db.createDoc("global_gifts/" + id, offer);
  await db.createDoc("global_gifts/new_" + uid, { ...offer, audience: "new" });
  await db.createDoc("global_gifts/manual_" + uid, { ...offer, delivery: "claim", audience: "selected",
    uids: [uid], maxClaims: 1, claimedCount: 0 });
  const load = (data = {}) => worker.handleGiftInbox(db, { uid, emailVerified: true }, data);
  const [a, b] = await Promise.all([load(), load()]);
  assert.equal(a.gifts.length, 2);
  assert.equal(b.gifts.find(g => g.id === id).status, "claimed");
  assert.equal((await db.getDoc(user)).data().sparkCoins, 180);
  const manual = a.gifts.find(g => g.delivery === "claim");
  const claim = () => load({ claimId: manual.id, revision: manual.revision });
  assert.deepEqual((await Promise.all([claim(), claim()])).map(r => r.result).sort(), ["claimed", "granted"]);
  assert.equal((await db.getDoc(user)).data().sparkCoins, 260);
  assert.equal((await db.getDoc("global_gifts/" + manual.id)).data().claimedCount, 1);
  assert.equal((await db.queryCollection(user + "/currency_events", [], 10)).length, 2);
});

test("developer access uses Firebase overrides and one receipt per gem request", async t => {
  const uid = crypto.randomUUID();
  const { db, user } = fixture(t, uid);
  await db.createDoc(user, { userId: uid, syncVersion: 1 });
  const tester = "dev_testers/" + uid;
  const code = "DEV-" + uid.slice(0, 8).toUpperCase();
  await db.createDoc("dev_characters/mascot_dev_luna", { enabled: true, testerOnly: true,
    redeemCode: code, includedItems: ["hat_dev_crown"], coinMultiplier: 1.25 });
  const redeem = data => worker.developerCode(db, uid, data, uid);
  assert.equal((await redeem({ code })).status, "character");
  await db.createDoc(tester, { enabled: true, allowTestGems: true, allowDevCharacters: false });
  assert.deepEqual((await redeem({ action: "restore" })).kits, []);
  const request = { code: "TESTGEMS", requestId: crypto.randomUUID() };
  await Promise.all([redeem(request), redeem(request)]);
  assert.equal((await db.getDoc(user)).data().sparkGems, 100);
  await db.updateDoc(tester, {enabled: false});
  assert.equal((await redeem({ code })).status, "invalid");
  assert.equal((await redeem({ ...request, requestId: crypto.randomUUID() })).status, "invalid");
});
