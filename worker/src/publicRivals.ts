import type {DocData, FirestoreTx} from "./firestoreRest";
import {invalid} from "./rivalGame";
import {sha256Hex} from "./catalog";

const directory=(uid:string)=>"rivals_directory/"+uid;
const lookup=(code:string)=>"rivals_codes/"+code;
const meter=(uid:string)=>"rivals_daily/"+uid;
type Peer={uid:string;code:string};
type Directory={code:string;peers:Peer[]};
const maxPeers=8;
const cap=15;
const day=86400000;

export async function checkGames(tx:FirestoreTx,members:string[],now:number,start:boolean) {
  const today=Math.floor(now/day);
  const rows=await tx.getAll(...members.map(meter));
  const counts=rows.map(row=>{
    const data=row.data();
    if(!data)return 0;
    if(!Number.isSafeInteger(data.day)||Number(data.day)>today||
      !Number.isSafeInteger(data.count)||Number(data.count)<0)invalid("Try again later.");
    return data.day===today?Number(data.count):0;
  });
  if(counts.some(n=>n>=cap))invalid("One player has reached 15 games today. Try again after 00:00 UTC.");
  if(start)members.forEach((uid,i)=>tx.set(meter(uid),{day:today,count:counts[i]+1}));
}

async function register(tx:FirestoreTx,uid:string,reserved:Map<string,string>):Promise<Directory>{
  const saved=(await tx.get(directory(uid))).data() as Directory|undefined;
  if(saved)return saved;
  const fixed=reserved.get(uid);
  for(let attempt=0;attempt<8;attempt++){
    const code=fixed??String(100000+crypto.getRandomValues(new Uint32Array(1))[0]%900000);
    if(!fixed&&[...reserved.values()].includes(code))continue;
    if((await tx.get(lookup(code))).exists)continue;
    const peers:Peer[]=[];
    // Carry over only actual relationships, never the entire tester list.
    if(fixed){
      for(const [other,otherCode] of reserved){
        if(uid===other)continue;
        const pair=await sha256Hex([uid,other].sort().join(":"));
        const link=(await tx.get("rivals_links/"+pair)).data();
        if(link&&(Number(link.from)>=0||Array.isArray(link.prefs)&&link.prefs.some(p=>p.blocked)))
          peers.push({uid:other,code:otherCode});
      }
    }
    tx.create(lookup(code),{uid});
    const row={code,peers};
    tx.create(directory(uid),row);
    return row;
  }
  invalid("Could not reserve a friend code. Please retry.");
}

export async function publicContacts(tx:FirestoreTx,uid:string,data:DocData,reserved:Map<string,string>){
  const [account,session]=await tx.getAll("users/"+uid,"device_sessions/"+uid);
  if(!account.exists||account.data()?.deletingAccount||!session.data()?.generation)return;
  const row=await register(tx,uid,reserved);
  const ids=new Map([[uid,row.code]]);
  for(const p of row.peers)ids.set(p.uid,p.code);
  if(data.action==="add"){
    const code=data.code;
    const unavailable="Check your friend's six-digit code.";
    if(typeof code!=="string"||!/^[1-9][0-9]{5}$/.test(code)||code===row.code)invalid(unavailable);
    const target=(await tx.get(lookup(code))).data()?.uid;
    if(typeof target!=="string"||target===uid)invalid(unavailable);
    const remote=(await tx.get(directory(target))).data() as Directory|undefined;
    if(!remote||remote.code!==code)invalid(unavailable);
    if(!ids.has(target)){
      if(row.peers.length>=maxPeers)invalid("Remove a connection or pending request first.");
      if(remote.peers.length>=maxPeers)invalid(unavailable);
      tx.set(directory(uid),{...row,peers:[...row.peers,{uid:target,code}]});
      tx.set(directory(target),{...remote,peers:[...remote.peers,{uid,code:row.code}]});
      ids.set(target,code);
    }
  }
  return ids;
}

export async function detach(tx:FirestoreTx,uid:string,other:string){
  const entry=(await tx.get(directory(uid))).data() as Directory|undefined;
  if(entry?.peers.some(p=>p.uid===other))
    tx.set(directory(uid),{...entry,peers:entry.peers.filter(p=>p.uid!==other)});
}

export async function erasePublic(tx:FirestoreTx,uid:string){
  const row=(await tx.get(directory(uid))).data() as Directory|undefined;
  if(row){
    for(const peer of row.peers)await detach(tx,peer.uid,uid);
    tx.delete(lookup(row.code));
    tx.delete(directory(uid));
  }
  tx.delete(meter(uid));
}

export async function emptyLobby(tx:FirestoreTx,uid:string,code:string,data:DocData,mascot:string){
  const device="rivals_devices/"+uid;
  const [session,registration]=await tx.getAll("device_sessions/"+uid,device);
  const generation=session.data()?.generation;
  const token=registration.data();
  let alerts=token?.generation===generation&&Number(token?.updated)>Date.now()-30*day;
  if(data.action==="alerts"){
    if(data.token===""){tx.delete(device);alerts=false;}
    else if(typeof data.token==="string"&&/^[a-zA-Z0-9_:-]{40,4096}$/.test(data.token)){
      if(!alerts||token?.token!==data.token||Date.now()-Number(token?.updated)>=day)
        tx.set(device,{token:data.token,generation,updated:Date.now()});
      alerts=true;
    }else invalid("Couldn't enable notifications.");
  }else if(data.action!=="state")invalid();
  return {result:{enabled:true,code,friends:[],mascot,alerts} as DocData,push:null};
}
