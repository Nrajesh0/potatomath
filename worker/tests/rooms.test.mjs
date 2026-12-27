import test from "node:test";
import assert from "node:assert/strict";
import esbuild from "esbuild";
import {Miniflare} from "miniflare";
import {fileURLToPath} from "node:url";

test("two hibernatable sockets share one durable score with authenticated HTTP fallback",async t=>{
  const script=(await esbuild.build({stdin:{contents:`
    export {DuelRoom} from "./roomWorker";
    import {roomCall,usePass} from "./roomClient";
    import {puzzle} from "./rivalGame";
    const game={mode:"+",level:"Easy",seconds:60,format:"Sprint",start:0,end:0,
      runs:[0,1].map(()=>({answers:[],last:0,score:0})),id:"00000000-0000-4000-8000-000000000000",left:-1,seed:42};
    export default {async fetch(req,env){
      if(!game.start){game.start=Date.now()-5000;game.end=game.start+60000;}
      const path=new URL(req.url).pathname;
      if(path==="/watch" || path==="/lobby")return env.ROOMS.get(env.ROOMS.idFromName("lobby-v1")).fetch(req);
      if(path==="/question")return Response.json(puzzle(game,0));
      if(path==="/admit")return roomCall(env.ROOMS,{game,side:0},{action:"admit",binding:"alice"});
      if(path==="/pass")return (await usePass(env.ROOMS,game.id,req.headers.get("X-Test"),req.headers.get("X-Account")))??new Response(null,{status:403});
      const side=path==="/b"?1:0;
      return roomCall(env.ROOMS,{game,side},req.headers.has("Upgrade")?{action:"connect"}:
        path==="/retry"?{action:"answer",index:0,answers:[puzzle(game,0).answer]}:{action:"state"});
    }}
  `,resolveDir:fileURLToPath(new URL("../src/",import.meta.url)),loader:"ts"},bundle:true,write:false,format:"esm",platform:"browser"})).outputFiles[0].text;
  const mf=new Miniflare({cf:false,workers:[{config:{
    name:"test",compatibilityDate:"2025-04-01",
    manifest:{modulesRoot:"/",mainModule:"index.js",modules:{"index.js":{type:"esm",contents:script}}},
    env:{ROOMS:{type:"durable-object",worker:"test",exportName:"DuelRoom"}},
    exports:{DuelRoom:{type:"durable-object",storage:"sqlite"}}
  }}]});
  t.after(()=>mf.dispose());
  const call=(path,options)=>mf.dispatchFetch("https://example.test/"+path,options);
  const connect=async path=>{
    const r=await call(path,{headers:{Upgrade:"websocket"}});
    assert.equal(r.status,101);
    r.webSocket.accept();
    return r.webSocket;
  };
  const next=ws=>new Promise((resolve,reject)=>{
    const timer=setTimeout(()=>reject(Error("frame timeout")),5000);
    ws.addEventListener("message",e=>{clearTimeout(timer);resolve(JSON.parse(e.data));},{once:true});
  });
  const lobby=async(uid,action,data={},seat=undefined,binding=uid)=>{
    const res=await call("lobby",{method:"POST",body:JSON.stringify({uid,action,binding,data,seat})});
    assert.equal(res.status,200);
    return res.json();
  };
  for(const [uid,code,other] of [["a","123456","654321"],["b","654321","123456"]]){
    await lobby(uid,"register",{},{uid,binding:uid,links:{link:other},code,generation:uid,
      fee:0,left:10,seen:Date.now(),until:Date.now()+35000});
  }
  const request={mode:"+",level:"Easy",code:"654321",linkId:"link",readyWithAction:true,entryVersion:1,entryFee:0};
  assert.equal((await call("watch",{headers:{Upgrade:"websocket","X-Seat":"b","X-Binding":"wrong"}})).status,403);
  const watcher=await call("watch",{headers:{Upgrade:"websocket","X-Seat":"b","X-Binding":"b"}});
  assert.equal(watcher.status,101);
  watcher.webSocket.accept();
  const notice=next(watcher.webSocket);
  const {frame}=await lobby("a","invite",request);
  assert.deepEqual(await notice,{wake:true});
  watcher.webSocket.close();
  assert.equal(frame.phase,"waiting");
  assert.equal((await lobby("b","state",{},undefined,"wrong")).fallback,true);
  assert.equal((await lobby("b","state")).frame.phase,"invited");
  const {start}=await lobby("b","join",{...request,id:frame.id});
  assert.equal(start.joined,true);
  assert.equal(start.locked,true);
  assert.ok((await lobby("b","join",{...request,id:frame.id})).error);
  await lobby("b","abort",{id:frame.id});
  assert.equal((await lobby("a","state")).fallback,true);
  const question=await (await call("question")).json();
  const {socketPass}=await (await call("admit")).json();
  const resume=account=>call("pass",{headers:{Upgrade:"websocket","X-Test":socketPass,"X-Account":account}});
  assert.equal((await resume("bob")).status,403);
  const first=await resume("alice");
  assert.equal(first.status,101);
  const a=first.webSocket,b=await connect("b");
  a.accept();
  assert.equal((await resume("alice")).status,403);
  const renewal=await (await call("admit")).json();
  const renewed=next(a);
  a.send(JSON.stringify({id:"00000000-0000-4000-8000-000000000000",seq:0,action:"renew",ticket:renewal.socketPass}));
  assert.equal((await renewed).result.index,0);
  assert.equal((await usePassForTest()).status,403);
  function usePassForTest(){return call("pass",{headers:{Upgrade:"websocket","X-Test":renewal.socketPass,"X-Account":"alice"}});}
  const ack=next(a),push=next(b);
  a.send(JSON.stringify({id:"00000000-0000-4000-8000-000000000000",seq:1,action:"answer",index:0,answers:[question.answer],side:1,score:999}));
  const {result}=await ack;
  assert.equal(result.score,2);
  assert.equal(result.index,1);
  assert.equal(result.rivalIndex,0);
  assert.equal(result.seed,undefined);
  assert.equal(result.questions[0].answer,undefined);
  assert.equal((await push).peer,2);
  a.close();
  const retry=await (await call("retry")).json();
  assert.equal(retry.score,2);
  assert.equal(retry.index,1);
  const resumed=await connect("a");
  const reply=next(resumed);
  resumed.send(JSON.stringify({seq:2,id:"00000000-0000-4000-8000-000000000000",action:"state"}));
  assert.equal((await reply).result.index,1);
  resumed.close();b.close();
});

test("1,000 isolated simulated duels: both sides, replay and recovery across controller recreation",async t=>{
  const {outputFiles}=await esbuild.build({stdin:{contents:`
    export {DuelRoom} from "./roomWorker";
    export {puzzle} from "./rivalGame";
  `,resolveDir:fileURLToPath(new URL("../src/",import.meta.url)),loader:"ts"},
    bundle:true,write:false,format:"esm",platform:"browser"});
  const {DuelRoom,puzzle}=await import("data:text/javascript;base64,"+Buffer.from(outputFiles[0].contents).toString("base64"));
  let at=100000,puts=0,reads=0,messages=0;
  t.mock.method(Date,"now",()=>at);
  for(let id=0;id<1000;id++){
    const game={id:String(id),seed:id+1,start:at,end:at+60000,mode:"+",format:"Sprint",level:"Easy",seconds:60,left:-1,
      runs:[0,1].map(()=>({score:0,answers:[],last:0}))};
    let saved;
    const ctx={getWebSockets:()=>[],storage:{
      async get(){ reads++;return structuredClone(saved); },
      async put(key,value){puts++;saved=structuredClone(value);},
      async setAlarm(){}
    }};
    let room=new DuelRoom(ctx);
    const call=action=>room.fetch({headers:new Headers({"X-Room":encodeURIComponent(JSON.stringify({game,side:0,data:{action}}))})});
    assert.equal((await call("state")).status,200);
    const sockets=[0,1].map(side=>{
      let lease={side,until:at+35000,count:0,last:0};
      return {readyState:1,deserializeAttachment:()=>lease,serializeAttachment:a=>{lease=a;},
        send(raw){messages++;this.reply=JSON.parse(raw).result;},close(){assert.fail("unexpected close");}};
    });
    for(let index=0;index<25;index++){
      at+=1000;
      if(index===12)room=new DuelRoom(ctx);
      const msg=JSON.stringify({seq:index,id:game.id,action:"answer",index,answers:[puzzle(game,index).answer]});
      for(const socket of sockets){
        await room.webSocketMessage(socket,msg);
        assert.equal(socket.reply.index,index+1);
      }
      if(index===4){at+=100;await room.webSocketMessage(sockets[0],msg);}
    }
    at=game.end;
    const runs=await (await call("snapshot")).json();
    assert.deepEqual(runs.map(r=>[r.score,r.answers.length]),[[50,25],[50,25]]);
  }
  t.diagnostic(JSON.stringify({matches:1000,puts,reads,messages}));
  assert.equal(messages,51000);
  assert.equal(puts,51000);
});
