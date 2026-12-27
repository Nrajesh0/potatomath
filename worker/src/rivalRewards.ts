import { serverUtcWeekNumber } from "./catalog";
import { SERVER_TIMESTAMP, type DocData, type FirestoreTx, type FirestoreDocSnapshot } from "./firestoreRest";
import { type Match, summary } from "./rivalGame";
import { prizeBalance } from "./potatoLeague";

const day=86400000;
export function rewardProgress(profile:DocData,now:number) {
  const today=Math.floor(now/day);
  const week=serverUtcWeekNumber(now);
  return {
    today,week,
    count:profile.rivalDay===today ? Number(profile.rivalCount??0) : 0,
    days:profile.rivalWeek===week ? Number(profile.rivalDays??0) : 0
  };
}

// Called only when archiving a completed match, inside the same transaction.
// Neither client supplies the result, a reward amount or the accounting date.
export async function awardDuel(tx:FirestoreTx,game:Match,players:FirestoreDocSnapshot[],enabled:boolean) {
  if(!game.rewards) return;
  const reason=!enabled ? "paused" : game.left!==-1 ? "left" :
    players.some((_,i)=>summary(game,i).correct<3) ? "practice" : "";
  if(reason) {
    game.awards=players.map(()=>({reason,xp:0,coins:0}));
    return;
  }
  const eventId="rival_"+game.id;
  const receipts=await tx.getAll(...players.map(p=>p.path+"/currency_events/"+eventId));
  game.awards=players.map((user,i)=>{
    const existing=receipts[i].data();
    if(existing) return {xp:Number(existing.xpAdded),coins:Number(existing.coinsDelta),reason:"earned"};
    const p=user.data()!;
    const {today,week,count,days}=rewardProgress(p,game.end);
    if(count>=(game.xpOnly?10:3) || Number(p.rivalDay??-1)>today) return {xp:0,coins:0,reason:"limit"};
    const won=game.runs[i].score>game.runs[1-i].score;
    const xpBefore=Number(p.xp??0);
    const xp=Math.min(100000000-xpBefore,(count===0?30:10)+(won?5:0));
    const coins=game.xpOnly?0:count===0?20:5;
    const total=xpBefore+xp;
    // GameCatalog uses 120 + 80 * (level - 1) XP for each level.
    const level=Math.floor(Math.sqrt(1+total/40));
    const version=Number(p.syncVersion??1)+1;
    const base=p.rivalRewardVersion===version-1 ? Number(p.rivalBaseXp??xpBefore) : xpBefore;
    tx.update(user.path,{
      ...(coins?prizeBalance(p,coins,0):{}),xp:total,level:Math.max(level,Number(p.level??1)),
      syncVersion:version,...(p.backupSnapshotId?{backupSnapshotVersion:version}:{}),
      rivalRewardVersion:version,rivalBaseXp:base,
      rivalDay:today,rivalCount:count+1,rivalWeek:week,rivalDays:days+(count===0?1:0)
    });
    tx.create(receipts[i].path,{
      userId:user.id,eventId,direction:"EARN",sourceType:"RIVALS_REWARD",sourceId:game.id,
      xpAdded:xp,coinsDelta:coins,gemsDelta:0,syncStatus:"ACCEPTED",
      epochDay:today,createdAtMillis:game.end,recordedAt:SERVER_TIMESTAMP
    });
    return {xp,coins,reason:"earned"};
  });
}
