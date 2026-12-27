import test from "node:test";
import assert from "node:assert/strict";
import esbuild from "esbuild";
import {Miniflare} from "miniflare";
import {fileURLToPath} from "node:url";

test("two hibernatable sockets share one durable score with authenticated HTTP fallback",async t=>{
  const script=(await esbuild.build({stdin:{contents:`
    export {DuelRoom} from "./roomWorker";
    import {roomCall} from "./roomClient";
    import {puzzle} from "./rivalGame";
    const game={mode:"+",level:"Easy",seconds:60,format:"Sprint",start:0,end:0,
      runs:[0,1].map(()=>({answers:[],last:0,score:0})),id:"fixture",left:-1,seed:42};
    export default {fetch(req,env){
      if(!game.start){game.start=Date.now()-5000;game.end=game.start+60000;}
      const path=new URL(req.url).pathname;
      if(path==="/question")return Response.json(puzzle(game,0));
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
  const question=await (await call("question")).json();
  const a=await connect("a"),b=await connect("b");
  const ack=next(a),push=next(b);
  a.send(JSON.stringify({id:"fixture",seq:1,action:"answer",index:0,answers:[question.answer],side:1,score:999}));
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
  resumed.send(JSON.stringify({seq:2,id:"fixture",action:"state"}));
  assert.equal((await reply).result.index,1);
  resumed.close();b.close();
});
