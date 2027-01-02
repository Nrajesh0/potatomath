import test from 'node:test';
import { execFileSync } from 'node:child_process';
import { tmpdir } from 'node:os';
import { mkdtempSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import assert from 'node:assert/strict';
import { buildSync } from 'esbuild';

const source = buildSync({stdin:{contents:`
  export {accessAllowed,ownerQuota,default as owner} from './src/owner';
  export {changeSupport,supportView,reports} from './src/adminSupport';
  export {featureFor,guardFeature,emergencyState,setEmergency} from './src/emergency';
  export {paymentReport,purchaseKind,appendRefund} from './src/paymentHistory';
  export {accountHistory,websiteChecks,insights} from './src/adminInsights';
  export {prepareRoster,rosterFor,checkRoster,readRoster,editRoster,forgetSeat} from './src/privateRoster';
  export {claimDevice,deviceGuard} from './src/deviceSession';
  export {audit,verifyRecent} from './src/adminSecurity';
  export {queueAction} from './src/adminQueues';
  export {seasonAction,groupSettings} from './src/potatoLeague';
  export {economyAction,reserve} from './src/adminEconomy';
  export {scopeFor,enforceLimit} from './src/playerLimits';
  export {archiveCheckpoint} from './src/adminArchive';
  export {websiteProposal} from './src/adminWebsite';
  export {snapshot,history} from './src/adminInsights';
  export {seriesAction} from './src/adminEvents';
  export {giftInbox} from './src/giftInbox';
  export {offer,publishNotice,activeNotice,save,plan} from './src/mascotManager';
  export {operations} from './src/adminOperations';
  export {FirestoreRestClient} from './src/firestoreRest';
`,resolveDir:process.cwd()},bundle:true,write:false,platform:'node',format:'esm',target:'node22'}).outputFiles[0].text;
const api=await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'));

test('public gifts need an explicit cap before any reservation or publication',async()=>{
  const b={kind:'gift',id:'SAFE-01',audience:'all',title:'Test',message:'Hello',coins:5000,gems:250,startsAt:Date.now(),expiresAt:Date.now()+60000};
  const writes=new Map();
  const tx={getAll:async()=>[{},{}],get:async()=>({data:()=>undefined}),query:async()=>[],
    create:(p,v)=>writes.set(p,v),set:(p,v)=>writes.set(p,v)};
  for(const maxClaims of [undefined,null,0,-1,1.2,'10',1000001])
    await assert.rejects(api.offer({}, {...b,maxClaims},tx),/Limit|Daily limit/);
  assert.equal(writes.size,0);
  await api.offer({}, {...b,maxClaims:201},tx);
  assert.equal(writes.get('global_gifts/SAFE-01').maxClaims,201);
  assert.deepEqual([...writes].find(([p])=>p.startsWith('admin_budgets/'))[1],{coins:0,gems:0,grants:1});
  assert.equal(writes.get('global_gifts/SAFE-01').claimedCount,0);
});

test('totals include jobs after row 50 and failed counts stay unknown',async()=>{
  const result=await api.operations({
    countCollection:async(path,f)=>{
      if(path==='play_pending_jobs')throw Error();
      return f?.field==='needsReview'?3:f?7:137;
    },
    queryCollection:async path=>{assert.equal(path,'admin_sync_health');return []},
    getDoc:async()=>({exists:false,data:()=>undefined})
  });
  assert.equal(result.queues[0].count,137);
  assert.equal(result.queues[0].review,3);
  assert.equal(result.queues[1].unavailable,true);
  assert.equal(result.queues[1].count,undefined);
});

test('aggregation requires a complete numeric count',async t=>{
  const db=new api.FirestoreRestClient('project','database',async()=>'test');
  let rows=[{result:{aggregateFields:{total:{integerValue:'105'}}}}];
  t.mock.method(globalThis,'fetch',async(url,init)=>{
    assert.match(url,/documents:runAggregationQuery$/);
    assert.deepEqual(JSON.parse(init.body).structuredAggregationQuery.aggregations,[{alias:'total',count:{}}]);
    return Response.json(rows);
  });
  assert.equal(await db.countCollection('play_delivery_jobs'),105);
  rows.push({error:{}});
  await assert.rejects(db.countCollection('play_delivery_jobs'));
  rows=[];
  await assert.rejects(db.countCollection('play_delivery_jobs'));
});
test('Access requires the configured owner, team, audience and a verified application assertion',async t=>{
  const env={ADMIN_ACCESS_ISSUER:'https://example.cloudflareaccess.com',ADMIN_ACCESS_AUD:'app',ADMIN_EMAIL:'owner@example.test'};
  const now=Math.floor(Date.now()/1000);
  const claims={iss:env.ADMIN_ACCESS_ISSUER,aud:['app'],email:env.ADMIN_EMAIL,exp:now+600,iat:now,sub:'owner',type:'app'};
  const key=await crypto.subtle.generateKey({name:'RSASSA-PKCS1-v1_5',modulusLength:2048,publicExponent:new Uint8Array([1,0,1]),hash:'SHA-256'},true,['sign','verify']);
  const pub=await crypto.subtle.exportKey('jwk',key.publicKey);
  let redirect=true;
  t.mock.method(globalThis,'fetch',async (url,options)=>{
    assert.equal(options.redirect,'manual');
    assert.equal(url,env.ADMIN_ACCESS_ISSUER+'/cdn-cgi/access/certs');
    if(redirect)return new Response(null,{status:307,headers:{Location:'https://example.invalid/other'}});
    return Response.json({keys:[{...pub,kid:'test'}]});
  });
  const encode=o=>Buffer.from(JSON.stringify(o)).toString('base64url');
  async function check(change={},corrupt=false){
    const input=encode({alg:'RS256',kid:'test'})+'.'+encode({...claims,...change});
    const signature=Buffer.from(await crypto.subtle.sign('RSASSA-PKCS1-v1_5',key.privateKey,Buffer.from(input)));
    if(corrupt)signature[0]^=1;
    return api.accessAllowed(new Request('https://example.test/admin',{headers:{'Cf-Access-Jwt-Assertion':input+'.'+signature.toString('base64url')}}),env);
  }
  assert.equal(await check(),false);
  redirect=false;
  assert.equal(await check(),true);
  for(const change of [{aud:['other']},{type:'org'},{email:'other@example.test'},{iss:'https://example.test'},{exp:now-5},{nbf:now+200}])assert.equal(await check(change),false);
  assert.equal(await check({},true),false);
  assert.equal((await api.owner.fetch(new Request('https://example.test/admin'),{...env,ADMIN_HOST:'example.test',ADMIN_UID:'test',ADMIN_SERVICE_ACCOUNT_JSON:'invalid'})).status,403);
});

test('owner quota is shared across requests and reopens on the next minute',async()=>{
  let state;
  const db={runTransaction:f=>f({get:async()=>({data:()=>state}),set:(_,s)=>state=s})};
  for(let i=0;i<60;i++)assert.equal(await api.ownerQuota(db,1),true);
  assert.equal(await api.ownerQuota(db,2),false);
  assert.equal(await api.ownerQuota(db,60000),true);
});
test('standalone owner bundle rejects an unconfigured request',async()=>{
  const out=mkdtempSync(join(tmpdir(),'owner-test-'));
  execFileSync(process.execPath,['node_modules/wrangler/bin/wrangler.js','deploy','--dry-run','--config','wrangler.admin.toml','--outdir',out],{env:{...process.env,WRANGLER_SEND_METRICS:'false'}});
  const {default:worker}=await import(pathToFileURL(join(out,'owner.js')).href);
  assert.equal((await worker.fetch(new Request('https://example.test/admin'),{})).status,404);
});
test('case decisions preserve blocks, reject stale changes and stop during deletion',async()=>{
  const docs=new Map([['users/test',{syncVersion:1}],['users/test/player_safety/state',
    {blocks:['private'],ref:'ref',pending:true,league:{label:'old',at:1}}]]);
  const tx={get:async p=>({exists:docs.has(p),data:()=>structuredClone(docs.get(p))}),
    getAll:(...paths)=>Promise.all(paths.map(p=>tx.get(p))),set:(p,v)=>docs.set(p,v),
    create:(p,v)=>{assert(!docs.has(p));docs.set(p,v)}};
  const snapshot=()=>api.supportView(tx,'test','test');
  const first=await snapshot();
  assert.equal(first.tester.enabled,true);
  assert(!JSON.stringify(first).includes('private'));
  const body={uid:'test',operation:crypto.randomUUID(),version:first.version,action:'hide',reason:'Abusive name'};
  await assert.rejects(api.changeSupport(tx,{...body,reason:'free text'},'test'));
  await api.changeSupport(tx,body,'test');
  assert.deepEqual(docs.get('users/test/player_safety/state'),{blocks:['private'],ref:'ref',pending:false,hideNames:true});
  await assert.rejects(api.changeSupport(tx,body,'test'),/Conflict/);
  const apply=async (action,reason,extra={})=>api.changeSupport(tx,{...body,version:(await snapshot()).version,
    operation:crypto.randomUUID(),action,reason,...extra},'test');
  await apply('restore','Appeal accepted');
  await apply('open','Reward');
  assert.equal((await snapshot()).caseType,'Reward');
  await apply('resolve','Resolved');
  assert.equal((await snapshot()).caseType,null);
  await apply('tester','Testing ended',{tester:{enabled:false,coins:false,characters:false,gems:false}});
  assert.equal((await snapshot()).tester.enabled,false);
  const before=await snapshot();
  docs.get('users/test').deletingAccount=true;
  await assert.rejects(api.changeSupport(tx,{...body,version:before.version},'test'),/Conflict/);
});

test('report queue keeps block references private and returns a continuation',async()=>{
  const db={pendingSafety:async()=>Array.from({length:11},(_,i)=>({path:'users/u'+i+'/player_safety/state',
    data:()=>({pending:true,blocks:['secret'],rivals:{label:'Name',at:2}})}))};
  const page=await api.reports(db,'');
  assert.equal(page.next,'u9');
  assert.equal(page.rows.length,10);
  assert(!JSON.stringify(page).includes('secret'));
  await assert.rejects(api.reports(db,'../invalid'));
});
test('pauses spare recovery, privacy, reports, live duels and wallet sync',()=>{
  for(const route of ['verifyPlayPurchase','reconcilePlayPurchases','deleteUserAccountData','syncCloudWallet','claimDevice','readStandings','giftInbox'])
    assert.equal(api.featureFor(route,{}),undefined);
  for(const action of ['answer','state','report','block','cancel','leave']){
    for(const route of ['rivals','potatoLeague'])assert.equal(api.featureFor(route,{action}),undefined);
  }
  assert.equal(api.featureFor('rivals',{action:'invite'}),'rivals');
  assert.equal(api.featureFor('giftInbox',{claimId:'id'}),'gifts');
  assert.equal(api.featureFor('potatoLeague',{action:'join'}),'league');
  assert.equal(api.featureFor('redeemCode',{}),'codes');
  assert.equal(api.featureFor('developerCode',{}),'testing');
  assert.equal(api.featureFor('startLeaderboardChallenge',{}),'challenges');
  assert.equal(api.featureFor('publishWeeklyLeaderboard',{}),'submissions');
});
test('incident changes require fresh enforcement, guard transactions and reject stale decisions',async()=>{
  const docs=new Map();
  const tx={get:async p=>({data:()=>docs.get(p)}),getAll:(...paths)=>Promise.all(paths.map(p=>tx.get(p))),
    set:(p,v)=>docs.set(p,v),create:(p,v)=>{assert(!docs.has(p));docs.set(p,v)}};
  const body={key:'gifts',pause:true,reason:'Incident',revision:0,operation:crypto.randomUUID()};
  await assert.rejects(api.setEmergency(tx,body),/Conflict/);
  docs.set('admin_health/controls',{at:Date.now()});
  await api.setEmergency(tx,body);
  await assert.rejects(api.guardFeature(tx,'gifts'),/paused/);
  await api.guardFeature(tx,'rivals');
  await assert.rejects(api.setEmergency(tx,body),/Conflict/);
  await api.setEmergency(tx,{...body,operation:crypto.randomUUID(),pause:false,revision:1,reason:'Review complete'});
  await api.guardFeature(tx,'gifts');
});
test('announcements expire, preserve launch settings and cannot be resurrected by stale writes',async()=>{
  const docs=new Map();
  const tx={get:async p=>({data:()=>docs.get(p)}),set:(p,v)=>docs.set(p,v),create:(p,v)=>{assert(!docs.has(p));docs.set(p,v)}};
  const start=Date.now()+3000;
  const b={title:'Ready',message:'Welcome',version:0,start,end:start+60000,minBuild:1,maxBuild:200};
  await assert.rejects(api.publishNotice(tx,{...b,maxBuild:0}));
  await api.publishNotice(tx,b);
  const read=()=>api.plan(docs.get('live_config/companions'));
  const saved=read();
  assert.equal(api.activeNotice(saved,start-1),undefined);
  assert.equal(api.activeNotice(saved,start).message,b.message);
  assert.equal(api.activeNotice(saved,b.end),undefined);
  await assert.rejects(api.publishNotice(tx,b),/Conflict/);
  await api.publishNotice(tx,{stop:true,version:1});
  await api.save({}, {...saved,version:2},tx);
  assert.equal(read().notice,undefined);
  assert.deepEqual(read().rows,saved.rows);
});
test('payment history excludes tokens, order IDs, arbitrary text and player identifiers',async()=>{
  const id='b'.repeat(64);
  const doc={id,data:()=>({productId:'pack_gems_starter',quantity:1,refundedQuantity:0,verifiedAt:3,
    orderId:'sensitive',userId:'private-account',purchaseToken:'sensitive',sourceType:'sensitive',syncStatus:'sensitive',tokenHash:id})};
  const db={getDoc:async()=>({data:()=>({earnedCoins:17})}),queryCollection:async()=>[doc],
    batchGet:async paths=>paths.map(path=>({path,exists:true}))};
  const result=await api.accountHistory(db,'private-account');
  assert.equal(result.payments[0].retry,true);
  assert.equal(result.payments[0].delivery,true);
  assert.equal(result.totals[0].coins,17);
  assert(!JSON.stringify(result).includes(id));
  assert.doesNotMatch(JSON.stringify(result),/private-account|sensitive/);
  await assert.rejects(api.accountHistory(db,'../other'));
});

test('health checks are limited to public routes and unavailable metrics stay unknown',async t=>{
  const metrics=await api.insights({countCollection:async path=>{if(path==='users')throw Error();return 2}});
  assert.equal(metrics.metrics[0].value,null);
  assert.equal(metrics.metrics.at(-1).value,2);
  t.mock.method(globalThis,'fetch',async(url,opts)=>{
    assert.equal(new URL(url).origin,'https://potatomath.net');
    assert.equal(opts.redirect,'manual');
    assert.equal(opts.method,'HEAD');
    return new Response(null,{status:url.endsWith('/terms')?503:200});
  });
  const checks=await api.websiteChecks();
  assert.equal(checks.length,6);
  assert.equal(checks.find(p=>p.path==='/terms').status,503);
  assert.equal(checks[0].status,200);
});
test('managed roster imports resolved legacy codes once, stays private and protects unsettled duels',async()=>{
  const [a,b,c,d,e]=['alpha-user','bravo-user','charlie-user','delta-user','echo-user-5'];
  const env={RIVALS_ACCESS:'private',RIVALS_ROSTER_SOURCE:'import',
    RIVALS_ROSTER:JSON.stringify({[a]:'123456',[b]:'654321'}),RIVALS_THIRD:c+':123456',RIVALS_FOURTH:d+':123456'};
  const docs=new Map([a,b,c,d,e].map(uid=>['users/'+uid,{syncVersion:1}]));
  const tx={get:async p=>({exists:docs.has(p),data:()=>docs.get(p)}),
    getAll:(...paths)=>Promise.all(paths.map(p=>tx.get(p))),set:(p,v)=>docs.set(p,v),
    create:(p,v)=>{assert(!docs.has(p));docs.set(p,v)}};
  const db={getDoc:tx.get,setDoc:tx.set,runTransaction:f=>f(tx)};
  const initial=await api.rosterFor(db,env);
  await api.prepareRoster(db,env,Date.now());
  assert.equal((await api.readRoster(tx)).ready,false);
  env.RIVALS_ROSTER_SOURCE='managed';
  await api.prepareRoster(db,env,Date.now());
  assert.deepEqual(await api.rosterFor(db,env),initial);
  assert.equal((await api.rosterFor(db,{...env,RIVALS_ACCESS:'closed'})).size,0);
  const bdy={uid:e,action:'invite',code:'444444',version:1,operation:crypto.randomUUID()};
  await assert.rejects(api.editRoster(tx,{...bdy,code:'123456'}),/Conflict/);
  await api.editRoster(tx,bdy);
  assert.equal((await api.rosterFor(db,env)).size,5);
  await assert.rejects(api.checkRoster(tx,initial));
  const hash=Buffer.from(await crypto.subtle.digest('SHA-256',Buffer.from(a+':'+e))).toString('hex');
  const path='rivals_matches/'+hash;
  docs.set(path,{end:Date.now()-1000});
  const remove={...bdy,action:'remove',version:2,operation:crypto.randomUUID()};
  await assert.rejects(api.editRoster(tx,remove),/Conflict/);
  docs.delete(path);
  await api.editRoster(tx,remove);
  assert.deepEqual(await api.rosterFor(db,env),initial);
  await api.forgetSeat(tx,c);
  await api.prepareRoster(db,{...env,RIVALS_ROSTER_SOURCE:'import'},Date.now());
  assert.equal((await api.rosterFor(db,env)).has(c),false);
});
function recoveryStore(){
  const docs=new Map([['users/test',{syncVersion:1,sparkCoins:110,sparkGems:2,earnedCoins:10,earnedGems:2}],
    ['users/test/admin_support/current',{caseType:'Reward',revision:1}]]);
  const tx={get:async p=>({exists:docs.has(p),path:p,data:()=>structuredClone(docs.get(p))}),
    getAll:(...paths)=>Promise.all(paths.map(p=>tx.get(p))),set:(p,v)=>docs.set(p,v),
    update:(p,v)=>docs.set(p,{...docs.get(p),...v}),create:(p,v)=>{assert(!docs.has(p));docs.set(p,v)}};
  const request=async(action,reason)=>{
    const s=await api.supportView(tx,'test','',true);
    return {uid:'test',action,reason,operation:crypto.randomUUID(),version:s.version,stamp:s.recovery.stamp};
  };
  return {docs,tx,request};
}

test('support grants respect wallet revisions, ownership, budgets and case closure',async()=>{
  const {docs,tx,request}=recoveryStore();
  const b={...await request('grant','Support compensation'),coins:20,gems:3,item:'hat_halo'};
  await assert.rejects(api.changeSupport(tx,b,'',false));
  await assert.rejects(api.changeSupport(tx,{...b,item:'mascot_dev_test'},'',true));
  await assert.rejects(api.changeSupport(tx,{...b,coins:5001},'',true));
  const p=docs.get('users/test');
  p.sparkCoins=111;
  await assert.rejects(api.changeSupport(tx,b,'',true));
  p.sparkCoins=110;
  await api.changeSupport(tx,b,'',true);
  const profile=docs.get('users/test');
  assert.equal(profile.sparkCoins,130);
  assert.equal(profile.sparkGems,5);
  assert.deepEqual(profile.unlockedRewardIds,['hat_halo']);
  assert.equal(profile.syncVersion,2);
  assert.equal(docs.get('users/test/admin_support/current').caseType,null);
  assert.equal(docs.get('users/test/currency_events/support_'+b.operation).coinsDelta,20);
  await assert.rejects(api.changeSupport(tx,b,'',true));
  docs.get('users/test/admin_support/current').caseType='Reward';
  await assert.rejects(api.changeSupport(tx,{...await request('grant','Support compensation'),coins:1,gems:0,item:''},'',true),/Daily limit/);
});

test('support previews gems, respects remaining transfer budget and credits only on approval',async()=>{
  const {docs,tx,request}=recoveryStore();
  const now=Date.now(),day=Math.floor(now/86400000),week=Math.floor((day+3)/7);
  const p=docs.get('users/test');
  Object.assign(p,{heldGems:10,offlineTransferDay:day,offlineTransferGems:999});
  const path='users/test/currency_events/bonus';
  docs.set(path,{userId:'test',eventId:'bonus',direction:'EARN',sourceType:'WEEKLY_ALL_MISSIONS_GEM',
    sourceId:String(week),syncStatus:'HELD',serverCoinsDelta:0,serverGemsDelta:0,
    coinsDelta:0,gemsDelta:10,epochDay:day,createdAtMillis:now});
  tx.query=async()=>[{id:'bonus',path,data:()=>docs.get(path)}];
  for(const suffix of ['1_solve','2_games','3_quests'])
    docs.set('users/test/missions/W_'+week+'_'+suffix,{claimed:true,currentCount:500});
  const preview=async()=>(await api.supportView(tx,'test','',true)).recovery.review;
  assert.equal(await preview(),null);
  p.offlineTransferGems=990;
  assert.equal((await preview()).creditGems,10);
  assert.equal(p.sparkGems,2);
  const body=await request('recover','Verified reward evidence');
  await api.changeSupport(tx,body,'',true);
  const result=docs.get('users/test');
  assert.equal(result.heldGems,0);
  assert.equal(result.sparkGems,12);
  assert.equal(result.offlineTransferGems,1000);
  assert.equal(docs.get(path).serverGemsDelta,10);
  await assert.rejects(api.changeSupport(tx,body,'',true));
});

test('duplicate review is read-only until approval and preserves refund debt',async()=>{
  const {docs,tx,request}=recoveryStore();
  const p=docs.get('users/test');
  Object.assign(p,{heldCoins:15,refundDebtCoins:5,spentCoins:115,sparkCoins:0});
  const row={userId:'test',eventId:'event1',direction:'EARN',sourceType:'MISSION',syncStatus:'HELD',
    heldReason:'Duplicate reward claim blocked (MISSION).',serverCoinsDelta:0,serverGemsDelta:0,
    coinsDelta:10,gemsDelta:0,claimKey:'mission1',epochDay:1,createdAtMillis:10};
  const path='users/test/currency_events/event1';
  docs.set(path,row);
  docs.set('users/test/claimed_rewards/mission1',{userId:'test',eventId:'previous',claimKey:'mission1'});
  tx.query=async()=>[{id:'event1',path,data:()=>row}];
  const body=await request('recover','Verified reward evidence');
  assert.equal(docs.get(path).syncStatus,'HELD');
  await api.changeSupport(tx,body,'',true);
  assert.equal(docs.get(path).syncStatus,'DUPLICATE_IGNORED');
  assert.equal(docs.get('users/test').heldCoins,5);
  assert.equal(docs.get('users/test').refundDebtCoins,5);
  assert.equal(docs.get('users/test').sparkCoins,0);
});

test('device revocation requires a newer sign in, never a missing session',async()=>{
  const {docs,tx,request}=recoveryStore();
  docs.get('users/test/admin_support/current').caseType='Account';
  docs.set('device_sessions/test',{authTime:10,generation:'old'});
  const b=await request('revoke','Lost device');
  await api.changeSupport(tx,b,'',true);
  const session=docs.get('device_sessions/test');
  assert.equal(session.authTime,-2);
  const db={runTransaction:f=>f(tx)},data={deviceKey:'a'.repeat(64)};
  await assert.rejects((await api.deviceGuard('test',10,data.deviceKey))(tx));
  assert.equal((await api.claimDevice(db,'test',session.revokedThrough,data)).status,'reauth');
  assert.equal((await api.claimDevice(db,'test',session.revokedThrough+1,data)).status,'active');
});
test('owner activity checkpoints detect altered and missing entries in the recent window',async()=>{
  const {tx,docs}=recoveryStore();
  for(let i=1;i<=31;i++)await api.audit(tx,{uid:'owner'},'Config revision '+i);
  const head=await api.verifyRecent(tx);
  assert.equal(head.count,30);
  assert.equal(head.sequence,31);
  assert.equal(head.digest.length,44);
  const record=docs.get('admin_activity/record_10');
  record.action='Changed';
  await assert.rejects(api.verifyRecent(tx));
  record.action='Config revision 10';
  docs.delete('admin_activity/record_11');
  await assert.rejects(api.verifyRecent(tx));
});
test('payment retry uses a private session reference, preserves attempts and cannot settle orders',async()=>{
  for(const queue of ['pending','delivery','refund']){
    const secret='1'.repeat(64),session='session',uid='secret-player',token='sensitive-purchase';
    const hash=Buffer.from(await crypto.subtle.digest('SHA-256',Buffer.from(token))).toString('hex');
    const id=hash+(queue==='refund'?'_10':'');
    const path='play_'+(queue==='refund'?'refund_retry':queue)+'_jobs/'+id;
    const job={needsReview:true,attempts:4,nextAttemptMillis:Number.MAX_SAFE_INTEGER,userId:uid,
      productId:'pack_gems_starter',purchaseToken:token,tokenHash:hash,voidedMillis:10};
    const source={userId:uid,purchaseToken:token,productId:job.productId};
    const profile={sparkCoins:15},writes=[];
    const doc={path,id,exists:true,data:()=>job};
    const tx={query:async()=>[doc],get:async p=>{assert.equal(p,path);return doc},
      getAll:async()=>[{exists:true,data:()=>profile},{data:()=>source}],
      update:(p,v)=>{assert.equal(p,path);writes.push(v);Object.assign(job,v)},create:(p,v)=>writes.push(v)};
    const read={queue,action:'read',mode:'review'};
    const r=await api.queueAction(tx,read,session,secret);
    assert(!JSON.stringify(r).includes(hash));
    assert.doesNotMatch(JSON.stringify(r),/secret-player|sensitive-purchase/);
    const b={...read,action:'retry',operation:crypto.randomUUID(),reason:'Incident resolved',handle:r.rows[0].retry};
    await assert.rejects(api.queueAction(tx,b,'other',secret));
    await assert.rejects(api.queueAction(tx,{...b,mode:'all'},session,secret));
    profile.deletingAccount=true;
    await assert.rejects(api.queueAction(tx,b,session,secret));
    delete profile.deletingAccount;
    job.attempts++;
    await assert.rejects(api.queueAction(tx,b,session,secret));
    job.attempts--;
    assert.equal(writes.length,0);
    await api.queueAction(tx,b,session,secret);
    assert.equal(writes.length,2);
    assert.equal(job.needsReview,false);
    assert.equal(job.attempts,4);
    assert.equal(profile.sparkCoins,15);
    assert.doesNotMatch(JSON.stringify(writes),/secret-player|sensitive-purchase/);
    await assert.rejects(api.queueAction(tx,b,session,secret));
    job.needsReview=true;
    job.nextAttemptMillis=Number.MAX_SAFE_INTEGER;
    assert.equal((await api.queueAction(tx,read,session,secret)).rows[0].retry,null);
  }
});

test('deletion pages are private, bounded and never requeued',async()=>{
  const rows=Array.from({length:11},(_,i)=>({id:'private_player_'+i,path:'account_deletion_jobs/private_player_'+i,
    data:()=>({needsReview:true,nextAttemptMillis:Number.MAX_SAFE_INTEGER,attempts:8,purgeAfterMillis:1})}));
  const tx={query:async(path,filters,n,sort,after)=>{assert.equal(n,11);return after?rows.slice(10):rows}};
  const b={action:'read',queue:'deletion',mode:'all'},secret='2'.repeat(64);
  const page=await api.queueAction(tx,b,'session',secret);
  assert.equal(page.rows.length,10);
  assert.equal(page.rows[0].retry,null);
  assert(!JSON.stringify(page).includes('private_player'));
  assert.equal((await api.queueAction(tx,{...b,cursor:page.next},'session',secret)).rows.length,1);
  await assert.rejects(api.queueAction(tx,{...b,action:'retry',handle:page.next},'session',secret));
});
test('League settings affect only next week, honor emergency limits and never expose group identities',async()=>{
  const {tx,docs}=recoveryStore();
  const health={at:Date.now(),enabled:true,trial:false,rewards:true,demotion:true,size:20};
  docs.set('admin_health/league',health);
  tx.query=async()=>[{id:'group',data:()=>({tier:2,rows:[{uid:'sensitive',name:'hidden',xp:123,best:8}],due:Date.now()})}];
  const r=await api.seasonAction(tx,{action:'read'});
  assert.equal(r.groups[0].scores[0].xp,123);
  assert.doesNotMatch(JSON.stringify(r),/sensitive|hidden/);
  const body={action:'schedule',operation:crypto.randomUUID(),week:r.upcoming,version:0,size:14,rewards:true,demotion:false};
  const opts={scheduled:true,size:20,rewards:true,demotion:true,simulated:false};
  for(const change of [{week:r.week},{size:31},{size:9},{size:10.5},{rewards:'yes'}])
    await assert.rejects(api.seasonAction(tx,{...body,...change}));
  health.trial=true;
  await assert.rejects(api.seasonAction(tx,body));
  health.trial=false;
  health.at-=900001;
  await assert.rejects(api.seasonAction(tx,body));
  health.at=Date.now();
  await api.seasonAction(tx,body);
  assert.deepEqual(await api.groupSettings(tx,opts,r.week),opts);
  assert.deepEqual(await api.groupSettings(tx,opts,r.upcoming),{...opts,size:14,demotion:false});
  assert.equal((await api.groupSettings(tx,{...opts,rewards:false},r.upcoming)).rewards,false);
  await assert.rejects(api.seasonAction(tx,body));
  await api.seasonAction(tx,{...body,version:1,operation:crypto.randomUUID(),action:'cancel'});
  assert.deepEqual(await api.groupSettings(tx,opts,r.upcoming),opts);
});
test('daily and monthly ceilings include historical reservations, reject stale approvals and honor zero',async t=>{
  const {tx,docs}=recoveryStore();
  const now=Date.UTC(2026,11,15);
  t.mock.method(Date,'now',()=>now);
  const day=now/86400000;
  docs.set('admin_budgets/'+(day-1),{grants:1,coins:800,gems:2});
  docs.set('admin_budgets/'+(day-16),{grants:1,coins:5000,gems:50});
  const state=await api.economyAction(tx,{action:'read'});
  assert.equal(state.spent.month.coins,800);
  const b={action:'save',date:day,revision:0,operation:crypto.randomUUID(),
    day:{grants:2,coins:300,gems:5},month:{grants:3,coins:1000,gems:7}};
  await assert.rejects(api.economyAction(tx,{...b,day:{...b.day,grants:20}}));
  await api.economyAction(tx,b);
  await assert.rejects(api.economyAction(tx,b));
  await assert.rejects(api.reserve(tx,day,201,0),/Monthly limit/);
  await assert.rejects(api.reserve(tx,day,200,6),/Daily limit/);
  await api.reserve(tx,day,200,5);
  assert.equal((await api.economyAction(tx,{action:'read'})).spent.month.coins,1000);
  await api.economyAction(tx,{...b,revision:1,operation:crypto.randomUUID(),day:{...b.day,grants:0}});
  await assert.rejects(api.reserve(tx,day,0,0));
});

test('shared-budget gifts allow only public inventory and reserve their entire currency component',async()=>{
  const {tx,docs}=recoveryStore();
  tx.query=async()=>[];
  const state=await api.economyAction(tx,{action:'read'});
  assert.equal(state.current.perAccount,true);
  await api.economyAction(tx,{action:'save',revision:0,date:state.day,operation:crypto.randomUUID(),
    perAccount:false,day:state.caps,month:state.monthly});
  assert.equal((await api.economyAction(tx,{action:'read'})).current.perAccount,false);
  const b={kind:'gift',id:'PERK',audience:'all',title:'Prize',message:'Welcome',coins:10,gems:1,
    maxClaims:20,startsAt:Date.now(),expiresAt:Date.now()+60000};
  for(const itemId of ['mascot_dev_alpha','mascot_frost_queen','hat_unknown'])
    await assert.rejects(api.offer({}, {...b,itemId},tx));
  await api.offer({}, {...b,itemId:'hat_halo'},tx);
  const gift=docs.get('global_gifts/PERK');
  assert.equal(gift.itemId,'hat_halo');
  assert.equal(gift.limitedCode,undefined);
  assert.equal([...docs].find(([p])=>p.startsWith('admin_budgets/'))[1].coins,200);
});
test('player limits require an active moderation case, expire, and spare safety and recovery',async t=>{
  const {tx,docs}=recoveryStore();
  const now=Date.now();
  t.mock.method(Date,'now',()=>now);
  docs.set('admin_health/player_limits',{at:now});
  const current=docs.get('users/test/admin_support/current');
  const body=async()=>({uid:'test',action:'restrict',scope:'ranked',days:1,reason:'Unfair play',
    operation:crypto.randomUUID(),version:(await api.supportView(tx,'test','',false,true)).version});
  await assert.rejects(api.changeSupport(tx,await body(),'',false,true));
  current.caseType='Moderation';
  await assert.rejects(api.changeSupport(tx,{...await body(),days:365},'',false,true));
  await assert.rejects(api.changeSupport(tx,{...await body(),scope:'billing'},'',false,true));
  const request=await body();
  await api.changeSupport(tx,request,'',false,true);
  await assert.rejects(api.enforceLimit(tx,'test','ranked'));
  await api.enforceLimit(tx,'test','rivals');
  await assert.rejects(api.changeSupport(tx,request,'',false,true));
  for(const route of ['deleteUserAccountData','verifyPlayPurchase','reconcilePlayPurchases','syncCloudWallet','claimDevice','giftInbox'])
    assert.equal(api.scopeFor(route,{}),undefined);
  for(const action of ['state','answer','report','block','unblock','leave','cancel']){
    for(const route of ['rivals','potatoLeague'])assert.equal(api.scopeFor(route,{action}),undefined);
  }
  assert.equal(api.scopeFor('rivals',{action:'invite'}),'rivals');
  assert.equal(api.scopeFor('redeemCode',{}),'codes');
  assert.equal(api.scopeFor('startLeaderboardChallenge',{}),'ranked');
  Date.now.mock.mockImplementation(()=>now+86400000);
  await api.enforceLimit(tx,'test','ranked');
});

test('a fresh moderation case can lift a restriction without resetting another one',async()=>{
  const {tx,docs}=recoveryStore();
  docs.set('admin_health/player_limits',{at:Date.now()});
  const until=Date.now()+60000;
  docs.set('users/test/admin_support/restrictions',{ranked:until,codes:until});
  docs.get('users/test/admin_support/current').caseType='Moderation';
  const version=(await api.supportView(tx,'test','',false,true)).version;
  await api.changeSupport(tx,{uid:'test',action:'lift',scope:'codes',reason:'Appeal accepted',version,
    operation:crypto.randomUUID()},'',false,true);
  await api.enforceLimit(tx,'test','codes');
  await assert.rejects(api.enforceLimit(tx,'test','ranked'));
});

test('daily gifts reserve every window, pay once and keep receipts after a stop',async()=>{
  const {tx,docs}=recoveryStore(),id='WEEK',startsAt=Date.now()-1000;
  tx.query=async()=>Array.from(docs.keys()).filter(path=>path.startsWith('global_gifts/')&&docs.get(path).enabled)
    .map(path=>({path,id:path.split('/')[1],data:()=>docs.get(path)}));
  const b={action:'create',id,title:'Welcome',message:'Enjoy!',days:3,coins:10,gems:1,maxClaims:2,startsAt,audience:'all'};
  await assert.rejects(api.seriesAction(tx,{...b,maxClaims:1000000}));
  await assert.rejects(api.seriesAction(tx,{...b,days:8}));
  await api.seriesAction(tx,b);
  await assert.rejects(api.seriesAction(tx,b));
  assert.deepEqual((await api.economyAction(tx,{action:'read'})).spent.today,{grants:3,coins:60,gems:6});
  const inbox=request=>api.giftInbox({runTransaction:f=>f(tx)},'test',request,'',true);
  const {gifts}=await inbox({});
  assert.equal(gifts.length,1);
  const claim={claimId:'WEEK-D1',revision:gifts[0].revision};
  assert.equal((await inbox(claim)).result,'granted');
  assert.equal((await inbox(claim)).result,'claimed');
  const {rows}=await api.seriesAction(tx,{action:'status',id});
  assert.deepEqual(rows.map(r=>r.claims),[1,0,0]);
  assert.equal(rows[0].expiresAt,rows[1].startsAt);
  await api.seriesAction(tx,{action:'stop',id});
  assert.equal((await inbox({})).gifts.length,0);
  assert.ok(docs.has('users/test/claimed_rewards/inbox_gift_WEEK-D1'));
  assert.equal(docs.get('users/test').sparkCoins,120);
  await assert.rejects(api.seriesAction(tx,{action:'stop',id}));
});

test('emergency pause prevents automatic payouts on inbox refresh',async()=>{
  const {tx,docs}=recoveryStore();
  docs.set('live_config/emergency',{revision:1,paused:['gifts']});
  tx.query=async()=>[{id:'AUTO',data:()=>({enabled:true,delivery:'auto',title:'Gift',coins:10,gems:0,
    audience:'all',startsAt:1,expiresAt:Date.now()+60000})}];
  const refresh=()=>api.giftInbox({runTransaction:f=>f(tx)},'test',{},'',true);
  assert.deepEqual((await refresh()).gifts,[]);
  assert.equal(docs.get('users/test').sparkCoins,110);
  docs.set('live_config/emergency',{revision:2,paused:[]});
  assert.equal((await refresh()).gifts[0].status,'claimed');
  assert.equal(docs.get('users/test').sparkCoins,120);
});

test('archive verifies incremental batches and rejects rollback, broken links and overwrites',async()=>{
  const {docs,tx}=recoveryStore(),db={runTransaction:f=>f(tx)},store=new Map();
  const bucket={list:async()=>({objects:[...store.keys()].sort().map(key=>({key}))}),
    get:async k=>({json:async()=>JSON.parse(store.get(k))}),
    put:async(k,v,opt)=>{assert.equal(opt.onlyIf.etagDoesNotMatch,'*');assert(!store.has(k));store.set(k,v);return {}}};
  for(let n=0;n<103;n++)await api.audit(tx,{uid:'private-owner'},'private-action');
  const first=await api.archiveCheckpoint(db,bucket);
  assert.equal(first.remaining,3);
  docs.get('admin_activity/record_102').action='edited';
  await assert.rejects(api.archiveCheckpoint(db,bucket));
  docs.get('admin_activity/record_102').action='private-action';
  assert.equal((await api.archiveCheckpoint(db,bucket)).sequence,103);
  assert.equal(store.size,2);
  assert(!JSON.stringify([...store]).includes('private'));
  docs.set('admin_security/activity_head',{sequence:first.sequence,digest:first.digest});
  await assert.rejects(api.archiveCheckpoint(db,bucket));
});
test('snapshot stores bounded aggregate totals with unavailable counts and rejects expired rows',async()=>{
  const {docs,tx}=recoveryStore();
  const db={runTransaction:f=>f(tx),batchGet:p=>tx.getAll(...p),countCollection:async p=>{
    if(p==='dev_testers')throw Error('Offline');
    return 42;
  }};
  await api.snapshot(db);
  const [row]=await api.history(db);
  assert.equal(row.values[0],42);
  assert.equal(row.values.at(-1),null);
  assert(!JSON.stringify(row).includes('test'));
  const v=docs.get('admin_insights/day_'+row.day%90);
  v.day-=90;v.checkedAt-=90*86400000;
  assert.deepEqual(await api.history(db),[]);
});
test('homepage proposal pins the revision, escapes text, and only creates a review branch and draft',async t=>{
  const html="<title>Potato Math — Offline Mental Math App for Android</title>\n<meta name=\"description\" content=\"Potato Math is an offline mental math app for Android. Practice arithmetic with quick games, learn calculation tricks, and review mistakes without ads.\" />\n<h1>Go from math beginner to <span class=\"shimmer-text\">speed pro — the fun way.</span></h1>\n<p class=\"hero-sub\">No dry worksheets. Potato Math builds true calculation instinct through bite-sized sprints, 98 quest stages, 16 exam shortcuts, and 6 arcade games — all offline with zero ads.</p>",calls=[],base='a'.repeat(40);
  t.mock.method(globalThis,'fetch',async(url,opt)=>{
    assert(url.startsWith('https://api.github.com/repos/Nrajesh0/potatomath-website/'));
    assert.equal(opt.redirect,'manual');
    if(opt.method==='GET')return Response.json(url.endsWith('/main')?{object:{sha:base}}:
      {content:Buffer.from(html).toString('base64'),encoding:'base64',sha:'b'.repeat(40)});
    calls.push(JSON.parse(opt.body));return Response.json({number:42});
  });
  const {rows}=await api.websiteProposal('test',{action:'read'});
  const values=rows.map(r=>r.value),operation=crypto.randomUUID();
  const b={operation,action:'propose',values,base};
  await assert.rejects(api.websiteProposal('test',b));
  values[1]='Math " <script> & practice';
  await assert.rejects(api.websiteProposal('test',{...b,base:'c'.repeat(40)}));
  assert.equal(calls.length,0);
  assert.equal((await api.websiteProposal('test',b)).number,42);
  assert.equal(calls.length,3);
  assert.equal(calls[0].ref,'refs/heads/codex/homepage-'+operation);
  assert.equal(calls[1].branch,calls[2].head);
  assert.equal(calls[2].draft,true);
  assert.equal(Buffer.from(calls[1].content,'base64').toString(),html.replace(rows[1].value,'Math &quot; &lt;script&gt; &amp; practice'));
});

test('restore comparison ignores row ordering but rejects missing controls, changed fields and the same database',async t=>{
  const {capture,compare}=await import('../verify-restore.mjs');
  let value=7,missing=false;
  t.mock.method(globalThis,'fetch',async(url,opt)=>{
    assert(url.endsWith('/documents:batchGet'));
    assert.equal(opt.redirect,'manual');
    return Response.json(JSON.parse(opt.body).documents.map((name,i)=>missing||i===1?{missing:name}:
      {found:{name,fields:{revision:{integerValue:String(value)}}}}).reverse());
  });
  const read=db=>capture('example-project',db,'test');
  const base=await read('source');
  compare(base,await read('restored'));
  assert.throws(()=>compare(base,base));
  value=8;const changed=await read('restored');
  assert.throws(()=>compare(base,changed));
  missing=true;await assert.rejects(read('restored'));
});
test('legacy inventory omits recipients and only retires an unchanged uncapped offer',async()=>{
  const {docs,tx}=recoveryStore();
  const path='global_gifts/OLD1';
  docs.set(path,{enabled:true,uids:['hidden']});
  tx.query=async()=>[{id:'OLD1',data:()=>docs.get(path)}];
  const r=await api.economyAction(tx,{action:'inventory',kind:'gift'});
  assert(!JSON.stringify(r).includes('hidden'));
  const b={action:'retire',kind:'gift',id:'OLD1',stamp:r.rows[0].stamp};
  docs.get(path).maxClaims=1;
  await assert.rejects(api.economyAction(tx,b));
  delete docs.get(path).maxClaims;
  await api.economyAction(tx,b);
  assert.equal(docs.get(path).enabled,false);
  await assert.rejects(api.economyAction(tx,b));
});

test("payment reports bound reads and exclude tests, deleted records and unknown prices",async()=>{
  const order="GPA.1234-5678-9012-34567";
  const db={queryCollection:async(path,filters,limit)=>{
    assert.equal(path,"play_purchase_tokens");
    assert.equal(limit,filters.length?2:20);
    const row={userId:"secret",orderId:order,productId:"pack",currency:"INR",paidPaise:3900};
    return [undefined,0,1,2,99].map(type=>({data:()=>({...row,purchaseKind:api.purchaseKind(type)})}))
      .concat([{data:()=>({...row,userId:"__deleted__",purchaseKind:"standard"})}]);
  }};
  const report=await api.paymentReport(db,"");
  assert.equal(report.gross,3900);
  assert.equal(report.tests,1);
  assert.equal(report.rows.length,5);
  assert.ok(!JSON.stringify(report).includes("secret"));
  assert.ok(!JSON.stringify(await api.paymentReport(db,order)).includes(order));
  await assert.rejects(api.paymentReport(db,"../other"));
  const old={coinsAdded:0,gemsAdded:240,refundedQuantity:1,gemsRefunded:80};
  const events=api.appendRefund({},old,2,0,160);
  assert.deepEqual(events.map(e=>e.gems),[240,-80,-80]);
  assert.equal(events[1].legacy,true);
  assert.equal(api.appendRefund({paymentEvents:events},old,2,0,160).length,3);
});
