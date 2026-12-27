import {settings,type Invitation} from "./rivalGame";
import type {DocData} from "./firestoreRest";

// Private, short-lived routing state. Only the API binding can issue commands.
// One coordinator serializes overlapping invites across different pairs.
export type Seat={uid:string;binding:string;code:string;generation:string;links:Record<string,string>;
  fee:number;left:number;until:number;seen:number};
export type Offer=Invitation & {members:string[];bindings:string[];codes:string[];link:string;locked?:boolean};
type Message={uid:string;binding:string;action:string;seat?:Seat;data:DocData};
type Active={id:string;end:number;peer:string;generation:string;link:string;code:string};
type Row={active?:Active;settling?:number;cached?:{until:number;frame:DocData};seat:Seat;offer?:Offer;window:number;invites:number;controls:number;delivery?:DocData};
export type Reply={fallback?:boolean;error?:string;frame?:DocData;start?:Offer};
const expired="Invitation closed. Refresh and try again.";
const key=(uid:string)=>"seat:"+uid;
const codeKey=(code:string)=>"code:"+code;
type Store=Pick<DurableObjectTransaction,"get"|"put"|"delete">;

export async function routeLobby(store:Store,msg:Message,now:number):Promise<Reply>{
  const {uid,binding,action,data}=msg;
  const id=key(uid);
  const me=await store.get<Row>(id);
  if(action==="register" && msg.seat){
    const seat=msg.seat;
    const keep=me?.seat.binding===binding && me.seat.generation===seat.generation;
    if(keep && me.active && me.active.end>now)return {fallback:true};
    const row:Row={seat,window:me?.window??now,invites:me?.invites??0,controls:me?.controls??0};
    if(keep && me.offer && me.offer.expires>now && seat.links[me.offer.link])row.offer=me.offer;
    await store.put(id,row);
    await store.put(codeKey(seat.code),{uid,until:seat.until});
    return {frame:{lobbyV1:true}};
  }
  if(!me || me.seat.binding!==binding)return {fallback:true};
  if(action==="finish"){
    const a=me.active;
    if(!a || a.id!==data.id || a.end>now || now>a.end+15000)return {fallback:true};
    if(me.cached && me.cached.until>now)return {frame:me.cached.frame};
    const peer=await store.get<Row>(key(a.peer));
    if(peer?.active?.id!==a.id || peer.active.peer!==uid)return {fallback:true};
    if((peer.settling??0)>now)return {frame:{wait:true}};
    me.settling=now+2000;
    await store.put(id,me);
    return {fallback:true};
  }
  if(action==="settled"){
    const a=me.active;
    if(!a || a.id!==data.id || a.peer!==data.peer || a.link!==data.link || a.end>now || now>a.end+15000)return {};
    const peer=await store.get<Row>(key(a.peer));
    if(peer?.active?.id!==a.id || peer.seat.generation!==data.generation || peer.active.peer!==uid)return {};
    peer.cached={until:now+5000,frame:data.frame as DocData};
    for(const row of [me,peer]){
      const frame=(row===peer?data.frame:data.self) as DocData;
      row.seat.until=Math.min(now+30000,Number(frame.gamesResetAt));
      row.seat.links={[a.link]:row.active!.code};
      row.seat.left=Number(frame.gamesLeft);
      row.seat.fee=Number(frame.entryFee??0);
      delete row.delivery;delete row.settling;
      await store.put(key(row.seat.uid),row);
      await store.put(codeKey(row.seat.code),{uid:row.seat.uid,until:row.seat.until});
    }
    return {frame:{lobbyV1:true}};
  }
  if(action==="publish" || action==="abort"){
    const offer=me.offer;
    if(!offer?.locked || offer.id!==data.id)return {};
    for(const [i,member] of offer.members.entries()){
      const r=await store.get<Row>(key(member));
      if(r?.offer?.id!==offer.id)continue;
      delete r.offer;delete r.cached;delete r.settling;
      if(action==="publish")r.active={id:offer.id,end:Number(data.end),peer:offer.members[1-i],generation:offer.sessions[i],link:offer.link,code:offer.codes[1-i]};
      if(action==="publish" && member!==uid && r.seat.binding===offer.bindings[i]){
        r.delivery=data.frame as DocData;
        r.seat.until=now+8000;
      }else r.seat.until=0;
      await store.put(key(member),r);
    }
    return {};
  }
  if(me.delivery && me.seat.until>now && action==="state"){
    const frame=me.delivery;
    delete me.delivery;me.seat.until=0;
    await store.put(id,me);
    const elapsed=now-Number(frame.sentAt);
    if(elapsed>4000)return {fallback:true};
    return {frame:{...frame,remaining:Math.max(0,Number(frame.remaining)-elapsed)}};
  }
  if(me.seat.until<=now)return {fallback:true};
  let g=me.offer;
  if(g?.locked)return g.expires>now ? {error:"Starting duel. Please wait."}:{fallback:true};
  if(g && g.expires<=now)return {fallback:true};
  if(action==="state" && !g){
    if(data.frameId || data.forceRefresh)return {fallback:true};
    return {frame:{idleLobby:true}};
  }
  if(action==="invite" && g)return {error:"A duel is already open."};
  if(!g && action!=="invite")return {fallback:true};
  const link=g?.link??String(data.linkId);
  if(!me.seat.links[link] || (action==="invite" && me.seat.links[link]!==data.code))return {fallback:true};
  const target=(await store.get<{uid:string}>(codeKey(me.seat.links[link])))?.uid;
  if(!target || target===uid)return {fallback:true};
  const peer=await store.get<Row>(key(target));
  if(!peer || peer.seat.until<=now || peer.seat.links[link]!==me.seat.code ||
      peer.seat.code!==me.seat.links[link])return {fallback:true};
  const members=[uid,target].sort();
  const side=members.indexOf(uid),other=1-side;
  const rows=side===0?[me,peer]:[peer,me];
  if(g && (peer.offer?.id!==g.id || g.members[other]!==target ||
      rows.some((r,i)=>r.seat.binding!==g!.bindings[i])))return {fallback:true};
  if(action!=="state"){
    if(now-me.window>=60000){me.window=now;me.invites=0;me.controls=0;}
    if(action==="invite"?++me.invites>6:++me.controls>45)return {error:"Too many requests. Try again later."};
    await store.put(id,me);
  }
  if(!g){
    if(peer.offer && peer.offer.expires>now)return {error:"Your friend has a duel open."};
    if(!me.seat.left||!peer.seat.left)return {error:"One player has reached the daily limit."};
    g={...settings(data),id:crypto.randomUUID(),link,members,from:side,joined:false,expires:Math.min(now+90000,me.seat.until,peer.seat.until),
      sessions:rows.map(r=>r.seat.generation),bindings:rows.map(r=>r.seat.binding),codes:rows.map(r=>r.seat.code),
      ready:[0,0],quotes:[-1,-1],roomClients:[true,true],rewardClients:[false,false]};
  }else if(action!=="state" && data.id!==g.id)return {error:expired};
  if(action==="cancel"){
    delete me.offer;delete peer.offer;me.seat.until=0;peer.seat.until=0;
    await store.put(id,me);await store.put(key(target),peer);
    return {frame:{lobbyCancelled:true}};
  }
  if(action==="join"){
    if(g.joined||g.from===side)return {error:expired};
    g.joined=true;g.expires=Math.min(now+30000,me.seat.until,peer.seat.until);
  }
  const fast=(action==="invite"||action==="join") && data.readyWithAction===true && me.seat.fee===0;
  if(action==="ready"||fast){
    if((action==="ready"&&!g.joined)||data.entryVersion!==1||data.entryFee!==me.seat.fee)
      return {error:"Review the current entry price before getting ready."};
    g.ready[side]=now+12000;g.quotes![side]=me.seat.fee;g.rewardClients![side]=data.rewardVersion===1;
  }
  if(action!=="state"){
    if(g.joined && g.ready.every(t=>t>now)){g.locked=true;g.expires=Math.min(...g.ready);}
    me.offer=g;peer.offer=g;
    await store.put(id,me);await store.put(key(target),peer);
    if(g.locked)return {start:g};
  }
  return {frame:{...settings({...g}),enabled:true,lobbyV1:true,lobbyFrame:true,frameLink:g.link,
    id:g.id,opponent:peer.seat.code,phase:g.joined?"ready":g.from===side?"waiting":"invited",
    remaining:g.expires-now,ready:g.ready[side]>now,peerReady:g.ready[other]>now,entryFee:me.seat.fee}};
}

// Only generic invalidations cross this channel. All game data still goes through authenticated state.
export async function watchSeat(ctx:DurableObjectState,request:Request){
  const uid=request.headers.get("X-Seat");
  const row=uid && await ctx.storage.get<Row>(key(uid));
  if(!row || row.seat.until<=Date.now() || row.seat.binding!==request.headers.get("X-Binding"))
    return new Response(null,{status:403});
  const tag="w:"+row.seat.binding;
  for(const ws of ctx.getWebSockets(tag))ws.close(1000,"Replaced");
  const [client,server]=Object.values(new WebSocketPair());
  ctx.acceptWebSocket(server,[tag]);
  server.serializeAttachment({watch:true,until:row.seat.until});
  return new Response(null,{status:101,webSocket:client});
}

export async function lobbyFetch(ctx:DurableObjectState,request:Request){
  const msg=await request.json<Message>();
  const notify=["invite","join","ready","cancel","publish","abort"].includes(msg.action);
  const {answer,other}=await ctx.storage.transaction(async tx=>{
    const before=notify ? (await tx.get<Row>(key(msg.uid)))?.offer : undefined;
    const answer=await routeLobby(tx,msg,Date.now());
    const offer=before??(notify && !answer.error ? (await tx.get<Row>(key(msg.uid)))?.offer : undefined);
    return {answer,other:offer?.bindings.find(b=>b!==msg.binding)};
  });
  if(other && !answer.error && !answer.fallback && !answer.start){
    for(const ws of ctx.getWebSockets("w:"+other)){
      try{if(ws.deserializeAttachment()?.until>Date.now())ws.send('{"wake":true}');}
      catch{/* Polling reconciles a disconnected seat. */}
    }
  }
  if(msg.action==="register" && await ctx.storage.getAlarm()===null)
    await ctx.storage.setAlarm(Date.now()+120000);
  return Response.json(answer);
}

export async function cleanLobby(ctx:DurableObjectState){
  // Page over private lobby keys only. Recheck within the same transaction.
  const more=await ctx.storage.transaction(async tx=>{
    const after=await tx.get<string>("!cursor")??"!";
    const entries=await tx.list<Row|{until:number}>({startAfter:after,limit:100});
    let last=after;
    for(const [k,v] of entries){
      if(k==="!cursor")continue;
      last=k;
      const until="seat" in v?Math.max(v.seat.until,v.window+60000,v.active?.end??0):v.until;
      if(until<Date.now()-15000)await tx.delete(k);
    }
    if(entries.size===100)await tx.put("!cursor",last);
    else await tx.delete("!cursor");
    return entries.size===100?1000:entries.size?120000:0;
  });
  if(more)await ctx.storage.setAlarm(Date.now()+more);
}
