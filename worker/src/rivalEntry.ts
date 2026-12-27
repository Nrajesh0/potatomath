import {invalid,type Match} from "./rivalGame";
import {SERVER_TIMESTAMP,type FirestoreDocSnapshot,type FirestoreTx} from "./firestoreRest";
const day=86400000;
export const extraFee=50;
export const price=(used:number)=>used>=5?extraFee:0;
const receipt=(uid:string,id:string)=>"users/"+uid+"/currency_events/rival_entry_"+id;

export function bookEntries(tx:FirestoreTx,game:Match,players:FirestoreDocSnapshot[],
  counts:number[],quotes:number[],now:number){
  const fees=counts.map(price);
  const bookedDay=Math.floor(now/day);
  for(const [i,fee] of fees.entries()){
    if(fee!==quotes[i])invalid("The entry fee changed. Check the price and tap Ready again.");
    if(!fee)continue;
    const player=players[i],p=player.data()!;
    const spent=Number(p.spentCoins??0),balance=Number(p.sparkCoins??100);
    const available=100+Number(p.earnedCoins??0)+Number(p.purchasedCoins??0)-spent;
    if(![spent,balance,available].every(Number.isSafeInteger)||spent<0||available!==balance||
       balance<fee||Number(p.refundDebtCoins??0)>0||p.overspendConflict)
      invalid("One player needs "+fee+" available coins. Sync your wallets before trying again.");
  }
  game.entryDay=bookedDay;
  game.fees=fees;
  for(const [i,fee] of fees.entries()){
    if(!fee)continue;
    const user=players[i],p=user.data()!;
    tx.update(user.path,{spentCoins:Number(p.spentCoins??0)+fee,sparkCoins:Number(p.sparkCoins??100)-fee,updatedAt:SERVER_TIMESTAMP});
    tx.create(receipt(user.id,game.id),{
      userId:user.id,eventId:"rival_entry_"+game.id,direction:"SPEND",sourceType:"RIVALS_ENTRY",
      sourceId:game.id,coinsDelta:fee,gemsDelta:0,syncStatus:"ACCEPTED",epochDay:bookedDay,
      createdAtMillis:now,recordedAt:SERVER_TIMESTAMP
    });
  }
}

// The match deletion, history, counter and reversal commit together.
// A refund cancels the original spend; it never mints earned coins.
export async function reverseEntry(tx:FirestoreTx,g:Match,user:FirestoreDocSnapshot,i:number){
  if(!g.fees||!user.exists||user.data()?.deletingAccount)return;
  const fee=g.fees[i];
  const dir="rivals_directory/"+user.id;
  const row=(await tx.get(dir)).data();
  if(fee){
    const key=receipt(user.id,g.id);
    const charge=(await tx.get(key)).data();
    if(charge?.syncStatus==="REVERTED")return;
    const p=user.data()!,spent=Number(p.spentCoins);
    if(charge?.sourceType!=="RIVALS_ENTRY"||charge.coinsDelta!==fee||charge.syncStatus!=="ACCEPTED"||
      !Number.isSafeInteger(spent)||spent<fee)invalid("Entry requires reconciliation.");
    const balance=100+Number(p.earnedCoins??0)+Number(p.purchasedCoins??0)-(spent-fee);
    tx.update(user.path,{spentCoins:spent-fee,sparkCoins:Math.max(0,balance),updatedAt:SERVER_TIMESTAMP});
    tx.update(key,{syncStatus:"REVERTED",revertedAt:SERVER_TIMESTAMP});
  }
  if(row && row.day===g.entryDay && Number(row.count)>0)tx.update(dir,{count:Number(row.count)-1});
  g.refunded??=[false,false];
  g.refunded[i]=true;
}

export async function reconcileEntries(tx:FirestoreTx,g:Match,players:FirestoreDocSnapshot[]){
  if(!g.fees)return;
  for(const [i,user] of players.entries()){
    if(g.voided || (g.left!==-1 && (g.end<g.start || g.left!==i)))await reverseEntry(tx,g,user,i);
  }
}
