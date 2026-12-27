import {watchSeat,lobbyFetch,cleanLobby} from "./rivalLobbyRoom";
import {liveRound, submit, type Match} from "./rivalGame";
import type {DocData} from "./firestoreRest";

// Only the API's namespace binding can enter a room. No public fetch proxy.
export default {fetch(){return new Response(null,{status:404});}};
type Lease = {binding?:string; watch?:boolean; credit?:number;side:number; until:number; last:number; count:number};
const frame=(game:Match,side:number,now:number)=>({
  enabled:true,roomV1:true,liveOnly:true,...liveRound(game,side,now)
});

export class DuelRoom {
  // Ephemeral only. Eviction or a missed handshake falls back to normal admission.
  private passes=new Map<string,{side:number;binding:string;issued:number}>();
  constructor(private ctx: DurableObjectState) {}

  private broadcast(game:Match,side:number,now:number) {
    for(const ws of this.ctx.getWebSockets(String(1-side))){
      const lease=ws.deserializeAttachment() as Lease;
      if(lease.until<=now)continue;
      try { ws.send(JSON.stringify({peer:game.runs[side].score,index:game.runs[side].answers.length,id:game.id})); }
      catch { /* disconnected peer resumes from persisted frame */ }
    }
  }

  // No external calls between reading and writing. Storage input/output gates
  // serialize both players and hold acknowledgements until persistence.
  private async answer(game:Match,side:number,data:DocData,now:number) {
    const before=game.runs[side].answers.length;
    submit(game,side,data,now);
    if(game.runs[side].answers.length!==before){
      await this.ctx.storage.put("game",game);
      this.broadcast(game,side,now);
    }
  }

  private connect(side:number,until:number,binding?:string){
    const tag=String(side);
    for(const old of this.ctx.getWebSockets(tag))old.close(4000,"Replaced");
    const [client,server]=Object.values(new WebSocketPair());
    this.ctx.acceptWebSocket(server,[tag]);
    server.serializeAttachment({side,until,binding,last:0,count:0,credit:4});
    return new Response(null,{status:101,webSocket:client});
  }

  async fetch(request:Request):Promise<Response>{
    if(request.method==="POST")return lobbyFetch(this.ctx,request);
    if(request.headers.has("X-Seat"))return watchSeat(this.ctx,request);
    const ticket=request.headers.get("X-Pass");
    if(ticket){
      const pass=this.passes.get(ticket);
      const now=Date.now();
      if(!pass || pass.binding!==request.headers.get("X-Binding") || now-pass.issued>=5000)
        return new Response(null,{status:403});
      this.passes.delete(ticket);
      const game=await this.ctx.storage.get<Match>("game");
      if(!game||game.end<=Date.now())return new Response(null,{status:410});
      return this.connect(pass.side,Math.min(game.end,pass.issued+35000),pass.binding);
    }
    const {game:initial,side,data}=JSON.parse(decodeURIComponent(request.headers.get("X-Room")!)) as {game:Match;side:number;data:DocData};
    if(side!==0&&side!==1)return new Response(null,{status:403});
    const storage=this.ctx.storage;
    let game=await storage.get<Match>("game");
    const now=Date.now();
    if(!game){
      if(data.action==="snapshot")return new Response(null,{status:410});
      if(now>=initial.end+86400000)return new Response(null,{status:410});
      game=initial;
      await storage.put("game",game);
      await storage.setAlarm(Math.max(now+1,game.end));
    }
    if(game.id!==initial.id || game.seed!==initial.seed)return new Response(null,{status:409});
    if(data.action==="snapshot"){
      if(now<game.end && initial.left===-1)return new Response(null,{status:409});
      return Response.json(game.runs);
    }
    if(now>=game.end)return new Response(null,{status:410});
    if(data.action==="connect")return this.connect(side,Math.min(game.end,now+35000),String(data.binding??""));
    if(data.action==="admit" && typeof data.binding==="string"){
      for(const [key,value] of this.passes)if(value.side===side)this.passes.delete(key);
      const pass=crypto.randomUUID();
      this.passes.set(pass,{side,binding:data.binding,issued:now});
      return Response.json({...frame(game,side,now),socketPass:pass});
    }
    if(data.action==="answer"){
      try {await this.answer(game,side,data,now);}
      catch {return new Response(null,{status:409});}
    }
    return Response.json(frame(game,side,now));
  }

  async webSocketMessage(ws:WebSocket,raw:string|ArrayBuffer){
    const a=ws.deserializeAttachment() as Lease;
    const now=Date.now();
    if(a.watch){ws.close(1008,"Read only");return;}
    const credit=Math.min(4,(a.credit??4)+Math.max(0,now-a.last)/40);
    if(typeof raw!=="string"||raw.length>512||now>=a.until||++a.count>250||
        credit<1||ws.readyState!==1){ws.close(4001,"Refresh");return;}
    a.credit=credit-1;
    a.last=now;
    ws.serializeAttachment(a);
    const game=await this.ctx.storage.get<Match>("game");
    if(!game||now>=game.end){ws.close(4001,"Finished");return;}
    try {
      const msg=JSON.parse(raw);
      if(!Number.isSafeInteger(msg.seq)||msg.id!==game.id||!["state","answer","renew"].includes(msg.action))throw Error();
      if(msg.action==="renew"){
        const pass=this.passes.get(msg.ticket);
        if(!pass || !a.binding || pass.binding!==a.binding || pass.side!==a.side || now-pass.issued>=5000)throw Error();
        this.passes.delete(msg.ticket);
        a.until=Math.min(game.end,pass.issued+35000);
        ws.serializeAttachment(a);
      }
      if(msg.action==="answer")await this.answer(game,a.side,msg,now);
      ws.send(JSON.stringify({seq:msg.seq,result:frame(game,a.side,now)}));
    } catch {ws.close(4002,"Resync");}
  }
  webSocketClose(ws:WebSocket){ws.close(1000);}
  webSocketError(ws:WebSocket){ws.close(1011);}
  async alarm(){
    const game=await this.ctx.storage.get<Match>("game");
    if(!game)return cleanLobby(this.ctx);
    if(Date.now()<game.end){await this.ctx.storage.setAlarm(game.end);return;}
    for(const ws of this.ctx.getWebSockets())ws.close(1000,"Finished");
    if(Date.now()>=game.end+86400000)await this.ctx.storage.deleteAll();
    else await this.ctx.storage.setAlarm(game.end+86400000);
  }
}
