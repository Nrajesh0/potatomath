import { ApiError } from "./googleAuth";
import type { DocData } from "./firestoreRest";

export type Settings = { mode: string; level: string; seconds: number; format: string };
export type Invitation = Settings & {id: string; from: number; expires: number; joined: boolean; ready: number[]; sessions: string[]; quotes?:number[]; roomClients?:boolean[]; rewardClients?:boolean[]};
type Run = { score: number; answers: number[]; last: number };
export type Match = Settings & { sessions?:string[]; fees?:number[];entryDay?:number;refunded?:boolean[];voided?:boolean;xpOnly?:boolean; roomV1?:boolean; transferred?:boolean; id: string; seed: number; start: number; end: number; runs: Run[]; left: number; rewards?:boolean; awards?:{xp:number;coins:number;reason:string}[] };

export function invalid(message = "This request has changed. Refresh and try again."): never {
  throw new ApiError("failed-precondition", message);
}

export function settings(data: DocData): Settings {
  const {mode,level,seconds = 60,format = "Sprint"} = data;
  if (typeof mode !== "string" || !["Mixed","+","−","×","÷"].includes(mode) ||
      typeof level !== "string" || !["Easy","Medium","Hard"].includes(level) ||
      typeof seconds !== "number" || ![30,60,90].includes(seconds) ||
      typeof format !== "string" || !["Sprint","Accuracy"].includes(format)) invalid("Check the duel settings.");
  return {mode,level,seconds,format};
}

export function startMatch(invite: Invitation, now: number): Match {
  const start = now + 5000;
  return { ...settings({...invite}), sessions:[...invite.sessions], id: invite.id, start, end: start+invite.seconds*1000,
    seed: crypto.getRandomValues(new Uint32Array(1))[0], left: -1,
    runs: [0,1].map(()=>({score:0,answers:[],last:0})) };
}

// Same sequence on both phones. Rank and display position are randomized separately.
export function puzzle(g: Settings & {seed:number}, index: number) {
  let n = (g.seed + Math.imul(index + 1, 2654435761)) >>> 0;
  const roll = (max: number) => {
    n = (n + 0x6D2B79F5) >>> 0;
    let x = Math.imul(n ^ (n >>> 15), n | 1);
    x ^= x + Math.imul(x ^ (x >>> 7), x | 61);
    return Math.floor(((x ^ (x >>> 14)) >>> 0) / 4294967296 * max);
  };
  const op = g.mode === "Mixed" ? ["+","−","×","÷"][roll(4)] : g.mode;
  const cap = g.level === "Easy" ? 10 : g.level === "Medium" ? 30 : 99;
  const size = op === "×" || op === "÷" ? Math.min(cap,g.level === "Hard" ? 19 : 12) : cap;
  const rank = roll(4);
  let x = 1 + roll(size), y = 1 + roll(size);
  if (op === "−" && x < y) [x,y] = [y,x];
  if (op === "−" && x-y < rank) { y = 1 + roll(size-rank); x = y + rank + roll(size-y-rank+1); }
  if (op === "÷") x = Math.max(x,rank)*y;
  let answer = op === "+" ? x+y : op === "−" ? x-y : op === "×" ? x*y : x/y;
  if (answer < rank) {
    x = rank;
    answer = op === "+" ? x+y : x*y;
  }
  // Use a common progression so the center value is not a giveaway.
  const steps = [1,2,3,5,10,...(op === "×" ? [x,y] : [])].filter(step =>
    step > 0 && step*rank <= answer && step <= Math.max(2,answer/2));
  const step = steps[roll(steps.length)];
  const options = [0,1,2,3].map(i=>answer+(i-rank)*step);
  for (let i=3; i>0; i--) {
    const j = roll(i+1);
    [options[i],options[j]] = [options[j],options[i]];
  }
  return {question:x+" "+op+" "+y,answer,options};
}

export function submit(g: Match, side: number, data: DocData, now: number) {
  if (now >= g.end) return;
  if (now < g.start) invalid("Wait for the countdown.");
  const run = g.runs[side];
  const answers = Array.isArray(data.answers) ? data.answers : [data.answer];
  if (!Number.isSafeInteger(data.index) || Number(data.index)<0 || answers.length<1 || answers.length>4) invalid();
  for (let offset=0;offset<answers.length;offset++) {
    const i = Number(data.index)+offset;
    if (i < run.answers.length) continue; // Lost response or overlapping batch.
    if (i !== run.answers.length) invalid("Reconnecting to your round.");
    if (i >= 360 || i*250 > now-g.start || (offset===0 && now-run.last < 80))
      invalid("Please slow down and try again.");
    const q = puzzle(g,i);
    if (!q.options.includes(answers[offset])) invalid("Answer unavailable.");
    run.answers.push(answers[offset]);
    run.score += answers[offset]===q.answer ? 2 : g.format==="Accuracy" ? -3 : -1;
    run.last = now;
  }
}

export function summary(g: Match, side: number) {
  const me=g.runs[side], peer=g.runs[1-side];
  const penalty=g.format==="Accuracy"?3:1;
  const correct=(run:Run)=>(run.score+run.answers.length*penalty)/(2+penalty);
  return { ...settings({...g}), id:g.id, score:me.score, rival:peer.score, index:me.answers.length,
    correct:correct(me), rivalIndex:peer.answers.length, rivalCorrect:correct(peer),
    ...(g.fees?{entryPaid:g.fees[side],entryReturned:g.refunded?.[side]===true,voided:g.voided===true}:{}),
    transferred:g.transferred===true, rewardRound:g.rewards===true, ...(g.awards?.[side]??{}),
    left:g.left===-1?"":g.left===side?"you":"friend", endedAt:g.end };
}

export function review(g: Match, side: number) {
  return g.runs[side].answers.map((selected,i)=>{
    const {question,answer}=puzzle(g,i);
    return {question,selected,answer};
  });
}

export function liveRound(game:Match,side:number,now:number) {
  const result:DocData={};
  const countdown=now<game.start;
  Object.assign(result,summary(game,side),{phase:countdown?"countdown":"playing",remaining:(countdown?game.start:game.end)-now});
  if (!countdown) {
    const questions=Array.from({length:4},(_,offset)=>{
      const index=game.runs[side].answers.length+offset;
      const {question,options}=puzzle(game,index);
      return {index,question,options};
    });
    Object.assign(result,questions[0],{questions});
  }
  return result;
}

