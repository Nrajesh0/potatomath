import test from 'node:test';
import assert from 'node:assert/strict';
import { buildSync } from 'esbuild';

const source = buildSync({stdin:{contents:`
  export {offer} from './src/mascotManager';
  export {operations} from './src/adminOperations';
  export {FirestoreRestClient} from './src/firestoreRest';
`,resolveDir:process.cwd()},bundle:true,write:false,platform:'node',format:'esm',target:'node22'}).outputFiles[0].text;
const api=await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'));

test('public gifts need an explicit cap before any reservation or publication',async()=>{
  const b={kind:'gift',id:'SAFE-01',audience:'all',title:'Test',message:'Hello',coins:5000,gems:250,startsAt:Date.now(),expiresAt:Date.now()+60000};
  const writes=new Map();
  const tx={getAll:async()=>[{},{}],get:async()=>({data:()=>undefined}),query:async()=>[],
    create:(p,v)=>writes.set(p,v),set:(p,v)=>writes.set(p,v)};
  for(const maxClaims of [undefined,null,0,-1,1.2,'10',201])
    await assert.rejects(api.offer({}, {...b,maxClaims},tx),/Limit|Daily limit/);
  assert.equal(writes.size,0);
  await api.offer({}, {...b,maxClaims:200},tx);
  assert.deepEqual([...writes].find(([p])=>p.startsWith('admin_budgets/'))[1],{coins:1000000,gems:50000,grants:1});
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
