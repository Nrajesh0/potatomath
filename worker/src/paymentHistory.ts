import type { DocData, FirestoreRestClient } from "./firestoreRest";

// Scope event IDs to the receipt document. At most one grant and ten
// cumulative quantity transitions. Existing settlement remains authoritative.
export function historyFor(record:DocData, at:number, legacy=false) {
  const events = [{id:"purchase", at, coins:Number(record.coinsAdded || 0),
    gems:Number(record.gemsAdded || 0), legacy}];
  const count = Number(record.refundedQuantity || 0);
  if (count) events.push({id:"refund-"+count, at:legacy ? Number(record.refundedAt || 0) : at,
    coins:-Number(record.coinsRefunded || 0), gems:-Number(record.gemsRefunded || 0), legacy});
  return events;
}

export function appendRefund(receipt:DocData, original:DocData, count:number, coins:number, gems:number) {
  const events = Array.isArray(receipt.paymentEvents) ? receipt.paymentEvents
    : historyFor(original, Number(receipt.verifiedAt || 0), true);
  const id = "refund-"+count;
  if (events.some(event=>event?.id===id)) return events;
  return [...events,{id, at:Date.now(), legacy:false,
    coins:Number(original.coinsRefunded || 0)-coins,
    gems:Number(original.gemsRefunded || 0)-gems}];
}

export function purchaseKind(type:unknown) {
  if (type===undefined) return "standard";
  return type===0 ? "test" : type===1 ? "promo" : type===2 ? "rewarded" : "unknown";
}

// No scans or automatic polling. Use existing single-field indexes.
export async function paymentReport(db:FirestoreRestClient, order:string) {
  if (order && !/^GPA[.]\d{4}-\d{4}-\d{4}-\d{5}$/.test(order)) throw Error("Invalid order");
  const docs=await db.queryCollection("play_purchase_tokens",
    order ? [{field:"orderId",op:"EQUAL",value:order}] : [],order?2:20,undefined,order?[]:["verifiedAt"]);
  const rows=docs.flatMap(doc=>{
    const d=doc.data();
    if (!d || !d.userId || d.userId==="__deleted__" || d.accountDeletedAt || (order && d.orderId!==order)) return [];
    const kind=["standard","test","promo","rewarded"].includes(String(d.purchaseKind)) ? String(d.purchaseKind) : "unknown";
    const amount=Number(d.paidPaise);
    const paid=kind==="standard" && d.currency==="INR" && Number.isSafeInteger(amount) && amount>=0 && d.paidPaise===amount ? amount : null;
    const status=d.refunded ? "Refunded" : Number(d.refundedQuantity)>0 ? "Partial refund" : "Verified";
    return [{kind,paid,status,product:String(d.productId),at:Number(d.verifiedAt || 0),
      gems:Number(d.gemsAdded||0)-Number(d.gemsRefunded||0),
      coins:Number(d.coinsAdded||0)-Number(d.coinsRefunded||0)}];
  });
  return {rows, gross:rows.reduce((sum,r)=>sum+(r.paid??0),0),
    priced:rows.filter(r=>r.paid!==null).length, tests:rows.filter(r=>r.kind==="test").length,
    full:rows.filter(r=>r.status==="Refunded").length, partial:rows.filter(r=>r.status==="Partial refund").length};
}
