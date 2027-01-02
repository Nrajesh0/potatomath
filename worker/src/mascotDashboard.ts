import {adminStyles} from "./adminStyles";
export const dashboard = `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Potato Math · Operations</title>
<style nonce="NONCE">${adminStyles}</style>
<header><strong>Potato Math Admin</strong><small>OWNER CONSOLE</small><button hidden id="logout" class="primary">Sign out</button></header>
<main id="login"><article><small>PRIVATE WORKSPACE</small><h1>Manage Potato Math</h1><p>Sign in with Google, then verify your administrator passkey. Sessions close after 15 minutes of inactivity or 30 minutes total.</p><button id="google" class="primary" disabled>Continue with Google</button><div id="factor" hidden><label id="seed" hidden>First-time setup secret<input id="secret" type="password" autocomplete="off"></label><button id="key" class="primary">Verify passkey</button></div><p role="status" id="message">Preparing secure sign-in…</p></article></main>
<main hidden id="workspace"><nav aria-label="Operations"></nav><div id="note" role="status"></div><h1 tabindex="-1">Loading…</h1><p id="hint"></p><div id="tools" class="tools"></div><section></section></main>
<dialog aria-labelledby="dialogTitle"><form><h2 id="dialogTitle"></h2><div id="fields"></div><p id="error" role="alert"></p><div class="row"><button type="button" id="cancel">Cancel</button><button class="primary" id="ok">Review</button></div></form></dialog>
<script nonce="NONCE">
const $=s=>document.querySelector(s), modal=$('dialog'),form=$('form'),fields=$('#fields'),grid=$('section');
let names=[];
const tabs=['Companions','Calendar','Update prompt','Redeem codes','Gifts','History','Security','Documents','Overview','Players','App controls','Operations','Moderation','Emergency','Announcements','Insights','Website','Private Rivals','Job investigation','League','Budgets','Reward events','Store manager'];
const tools=$('#tools');
const date=n=>new Date(n).toLocaleString(),iso=n=>new Date(n-new Date(n).getTimezoneOffset()*60000).toISOString().slice(0,16);
let data,tab=0,busy=false;
function add(parent,tag,label,cls=''){const el=document.createElement(tag);el.textContent=label;el.className=cls;parent.append(el);return el}
function button(parent,label,fn,cls){const el=add(parent,'button',label,cls);el.type='button';el.onclick=fn;return el}
async function request(path,body){
 if(!auth?.currentUser)throw Error('Sign in again.');
 const checking=path==='offer'&&body?.op==='recipients';
 const account=auth.currentUser,originalSession=session;
 let token;
 try{token=await account.getIdToken()}catch(e){
   if(!checking)throw e;
   throw Error('Could not verify your sign-in. Check the connection and sign in again. No gift was sent.');
 }
 const options=body?{method:'POST',headers:{'Content-Type':'application/json','X-Publish':'reviewed'},body:JSON.stringify(body)}:{};
 let r;
 for(let attempt=0;attempt<2;attempt++){
   if(auth?.currentUser!==account||session!==originalSession)throw Error('Session changed. Sign in again.');
   try{
     r=await fetch('/admin/'+path,{...options,credentials:'same-origin',cache:'no-store',redirect:'manual',
       headers:{...options.headers,'X-Session':originalSession,Authorization:'Bearer '+token}});
   }catch(e){
     if(!checking)throw Error(body?.op==='finish'?'Connection lost. Check whether the change was saved before retrying.':'Could not reach the dashboard. Check your connection and sign-in.');
     if(attempt||!navigator.onLine)throw Error('Could not reach the recipient check. No gift was sent. Check your connection and try Review again.');
     await new Promise(resolve=>setTimeout(resolve,650));
     continue;
   }
   // Never follow an Access redirect with credentials or a recipient list.
   if(r.type==='opaqueredirect'||(r.status>=300&&r.status<400)){
     throw Error('Cloudflare sign-in required. Open the dashboard in a new tab, sign in, then reload this tab.'+(checking?' No gift was sent.':''));
   }
   break;
 }
 if(checking&&r.status>=500)throw Error('Recipient verification is temporarily unavailable. No gift was sent. Try Review again shortly.');
 if(path==='security'&&!r.ok){
   const ref=r.headers.get('X-Admin-Reference');
   const detail=ref?' Reference '+ref+'.':'';
   const step=body.op==='status'?'Google sign-in completed. Administrator check':'Passkey request';
   const message=step+' failed (HTTP '+r.status+').'+detail+
     (r.status===429?' Wait one minute before retrying.':ref?' Check the Worker live logs.':'');
   if(r.status===403)await clearSession(message);
   throw Object.assign(new Error(message),{adminFailure:true});
 }
 if(r.status===403){await clearSession('Access denied or session expired. Sign in with the approved account.');throw Error('Access denied.');}
 if(r.status===429)throw Error("Too many requests. Wait one minute.");
 if((r.status===422||r.status===409)&&path==='offer'){
  const code=(await r.json()).problem;
  const hints={companion:'Choose a live companion and end the code by the launch closing time.',recipients:'Check every email. Use 1–10 different verified accounts with a completed sync. If an account changed, review again. No partial delivery.',duplicate:'This ID already exists. Check publication before creating another campaign.',window:'Check start and end times, reward amounts and the 90-day maximum.',id:'Choose another ID. Use 4–24 letters, digits or hyphens.',cap:'Use a whole claim limit from 1 to 1,000,000.',budget:'Daily limit reached. Check approval slots and shared budgets in Issuance limits. Resets at 00:00 UTC.',month:'Monthly budget exceeded. Check limits before creating another campaign.',reward:'Maximum per account is 5,000 coins and 250 gems.',copy:'Enter a short title and a message up to 400 characters.',capacity:'Gift capacity reached. Stop an old campaign first.'};
  throw Error(hints[code]||'Review your changes and refresh.')
 }
 if(path==='queue'&&!r.ok)throw Error('Refresh the queue. Check eligibility, account status and whether this job has changed.');
 if(path==='support'&&!r.ok)throw Error('Could not confirm the change. Look up the player again and check case status, daily limits, ownership and wallet holds.');
 if(path==='roster'&&r.status===409)throw Error('Verify the roster again. Check account, duplicate slots, current invitations, matches and API heartbeat.');
 if(path==='flags'&&!r.ok)throw Error('Could not confirm Firebase settings. Close and refresh status before trying again.');
 if(!r.ok)throw Error(r.status===409?'Someone saved changes. Reload before editing.':'Could not save or load. Check your access, dates and unique campaign ID. Reload to verify.');
 return r.json()
}
async function load(){
 try{
  const result=await request('config');
  if(!auth.currentUser)return;
  if(!data)tab=8;data=result;render();$('#login').hidden=true;$('#workspace').hidden=false;$('#logout').hidden=false
 }catch(e){if(auth.currentUser)await clearSession('Unable to load the dashboard. Try again.');}
}
function openForm(title,submit,ok='Review'){
 fields.replaceChildren();$('#dialogTitle').textContent=title;$('#error').textContent='';$('#ok').textContent=ok;
 form.onsubmit=async e=>{e.preventDefault();if(busy)return;try{await submit()}catch(e){$('#error').textContent=e.message}};
 if(!modal.open)modal.showModal();modal.scrollTop=0;$('#dialogTitle').tabIndex=-1;$('#dialogTitle').focus()
}
modal.addEventListener('close',()=>{if(!modal.open){fields.replaceChildren();form.onsubmit=null;$('#error').textContent=''}});
$('#cancel').onclick=()=>modal.close();
function input(label,value,type='text',min=0,max=99999){
 const wrap=add(fields,'label',label),el=add(wrap,type==='select'?'select':'input','');
 if(type==='select')for(const s of value)el.add(new Option(s,s));
 else{el.type=type;el.value=value;if(type==='number'){el.min=min;el.max=max}else el.maxLength=max}
 el.required=true;return el
}
function review(summary,body,path='config',back){
 if(path==='config')body.version=data.current.version;
 openForm('Review changes',async()=>{
 busy=true;$('#ok').disabled=true;$('#cancel').disabled=true;
 try{await approve('admin/'+path,body);modal.close();$('#note').textContent=path==='events'?'Event saved. Check daily claims in Reward events.':path==='season'?'League schedule saved. Refresh the week to verify.':path==='queue'?'Retry queued. Verify the outcome after the next scheduled check.':path==='emergency'?'Incident settings saved. Check affected services.':path==='support'?'Saved. Find the player again to review the new state.':path==='legal'?(body.operation==='draft'?'Private draft saved.':body.operation==='discard'?'Draft discarded.':'Published. Verify the public page after the cache refreshes.'):'Saved. Online apps refresh shortly.';await load()}
 finally{busy=false;$('#ok').disabled=false;$('#cancel').disabled=false}
 },path==='legal'&&body.operation!=='publish'?'Verify passkey and '+(body.operation==='draft'?'save draft':'discard draft'):'Verify passkey and publish');
 add(fields,'pre',summary);if(back)button(fields,'Edit draft',back);
 if(path==='offer'){
  const status=add(fields,'p','');status.setAttribute('role','status');
  button(fields,'Check publication',()=>verifyCampaign(body.kind,body.id,status))
 }
}
modal.oncancel=e=>{if(busy)e.preventDefault()};
function summary(r,i){return names[i]+' · '+r.price+' coins · '+(r.mode==='scheduled'?date(r.start)+' → '+date(r.end):r.mode==='legacy'?'Original 30-day window':r.mode)}
function edit(i,r){
 const c=data.current,old=c.rows[i];
 openForm(names[i]+' · Launch settings',()=>{
 const next={...r,mode:mode.value,price:+price.value,start:new Date(start.value).getTime(),end:new Date(end.value).getTime()};
 if(next.mode!=='scheduled'){next.start=0;next.end=0}
 if(next.mode==='scheduled'&&(!(next.end>next.start)||next.end-next.start>90*86400000))throw Error('Choose a window up to 90 days.');
 const rows=c.rows.slice();rows[i]=next;
 const overlaps=mode.value==='scheduled'?rows.filter((o,j)=>j!==i&&o.mode==='scheduled'&&o.start<next.end&&o.end>next.start).map(o=>names[rows.indexOf(o)]):[];
 review((overlaps.length?'Also scheduled: '+overlaps.join(', ')+'\\n':'')+'Before: '+summary(old,i)+'\\nAfter: '+summary(next,i)+(next.mode==='scheduled'?'\\nUTC: '+new Date(next.start).toISOString()+' → '+new Date(next.end).toISOString():'')+'\\nOwners keep all wardrobe access.',{...c,rows},'config',()=>edit(i,next))
 });
 const mode=input('Visibility',i?['hidden','soon','scheduled']:['legacy','hidden','soon','scheduled'],'select');mode.value=r.mode;
 const price=input('Price in coins',r.price,'number',1);
 const start=input('Start · local time',iso(r.start||Date.now()),'datetime-local'),end=input('End · local time',iso(r.end||Date.now()+30*86400000),'datetime-local');
 mode.onchange=()=>{for(const f of [start,end])f.parentNode.hidden=f.disabled=mode.value!=='scheduled'};mode.onchange();
 add(fields,'p','Scheduled launches show a teaser before the start, then open Studio, gear and Store themes. Hidden stops new unlocks. Legacy keeps Freya’s original window.')
}
const audiences={support:'Specific players',all:'All eligible accounts',testers:'Approved testers',existing:'Cloud profiles created before launch',new:'Cloud profiles created from launch onward'};
const giftItems={mascot_mochi:'Mochi',mascot_kibo:'Kibo',mascot_astro:'Lumi',mascot_bloop:'Byte',hat_headphones:'Headphones',hat_beanie:'Beanie',hat_visor:'Visor',hat_halo:'Halo',hat_crown:'Crown'};
function promotion(gift,draft={}){
 openForm(gift?'Create gift':'New redeem code',async()=>{
 const body={kind:gift?'gift':'code',id:id.value.trim().toUpperCase(),coins:+coins.value,gems:+gems.value,startsAt:new Date(start.value).getTime(),expiresAt:new Date(end.value).getTime(),...(gift?{audience:audience.value,title:title.value,message:message.value,maxClaims:+limit.value,...(prize?.value?{itemId:prize.value}:{})}:{maxClaims:+limit.value,audience:audience.value,...(mascot.value?{itemId:mascot.value}:{})})};
 if(!/^[A-Z0-9-]{4,24}$/.test(body.id)||/^(DEV-|GETLIMITED|TESTGEMS|FRENCHFRIES|GETALLMASCOTS|GETFREYA)/.test(body.id))throw Error('Use a non-reserved ID with 4–24 letters, numbers or hyphens.');
 if(data.offers.some(o=>o.id===body.id&&o.kind===body.kind))throw Error('That ID has already been used.');
 if(body.itemId&&!gift){
   const row=data.current.rows.find(r=>r.id===body.itemId);
   if(!row||launchState(row)!=='live'||(row.mode==='scheduled'&&body.expiresAt>row.end))throw Error('Choose a live companion and end the code by the launch closing time.');
 }
 if(!body.coins&&!body.gems&&!body.itemId||body.expiresAt<=body.startsAt||body.expiresAt<=Date.now()||body.expiresAt-body.startsAt>90*86400000)throw Error('Set a reward and valid dates up to 90 days.');
 if(audience.value!=='support' && (!Number.isSafeInteger(body.maxClaims)||body.maxClaims<1||body.maxClaims>1000000))throw Error('Set a claim limit from 1 to 1,000,000.');
 if(gift&&audience.value==='support'){
   body.emails=addresses();
   if(!body.emails.length||body.emails.length>10||new Set(body.emails).size!==body.emails.length)throw Error('Enter 1 to 10 different account email addresses.');
   if(busy)return;
   busy=true;$('#ok').disabled=true;$('#cancel').disabled=true;
   try{
     const result=await request('offer',{op:'recipients',emails:body.emails});
     if(!data||!modal.open||!result.proof||result.count!==body.emails.length)throw Error('Recipients could not be confirmed. Review again.');
     if(draft.recipientProof&&result.proof!==draft.recipientProof)throw Error('Account changed. Look up the player again.');
     body.proof=result.proof;body.maxClaims=result.count;
   }finally{busy=false;$('#ok').disabled=false;$('#cancel').disabled=false}
 }
 review(body.id+' · '+(gift?audiences[body.audience]+' · '+(body.emails?body.emails.length+' verified · '+body.emails.join(', '):'First '+body.maxClaims+' claims')+' · once per account\\n'+body.title+'\\n'+body.message:audiences[body.audience]+' · '+body.maxClaims+' total claims, once per account'+(body.itemId?' · Permanent companion: '+data.labels[body.itemId]:''))+'\\n'+body.coins+' coins + '+body.gems+' gems each'+(gift&&body.itemId?' · Permanent '+giftItems[body.itemId]+' × '+body.maxClaims:'')+'\\n'+(body.emails?'Total: '+(body.coins*body.maxClaims)+' coins and '+(body.gems*body.maxClaims)+' gems':total.textContent)+'\\n'+date(body.startsAt)+' → '+date(body.expiresAt)+'\\nClaimed rewards cannot be recalled.',body,'offer',()=>promotion(gift,{...body,recipientProof:draft.recipientProof}))
 });
 const id=input(gift?'Gift ID · 4–24 letters, digits or hyphens':'Code · 4–24 letters, digits or hyphens',draft.id||'');id.pattern='[a-zA-Z0-9\\\\-]{4,24}';id.title='4–24 letters, numbers or hyphens. No spaces.';
 const audience=input('Audience',[],'select');
 const prize=gift&&data.economy&&input('Permanent gift item',[],'select');
 if(prize){
   prize.required=false;prize.add(new Option('No item',''));
   for(const [id,name] of Object.entries(giftItems))prize.add(new Option(name,id));
   prize.value=draft.itemId||''
 }
 const mascot=!gift&&input('Limited companion · permanent unlock',[],'select');
 if(!gift){
   for(const key of ['all','new'])audience.add(new Option(audiences[key],key));
   audience.value=draft.audience||'all';
   mascot.required=false;
   mascot.add(new Option('No companion',''));
   for(const row of data.current.rows){
     if(launchState(row)!=='live')continue;
     mascot.add(new Option(data.labels[row.id]+(row.mode==='scheduled'?' · ends '+date(row.end):''),row.id))
   }
   if(draft.itemId&&![...mascot.options].some(o=>o.value===draft.itemId)){
     mascot.add(new Option('Unavailable · choose another companion',draft.itemId))
   }
   mascot.value=draft.itemId||'';
   add(fields,'small','New profiles qualify from the start time. An owned companion alone uses no claim. Added coins or gems can still be claimed.');
 }
 if(gift){for(const [key,label] of Object.entries(audiences))audience.add(new Option(label,key));audience.value=draft.audience||'all'}
 const title=gift&&input('Title',draft.title||'','text',0,80),message=gift&&input('Message',draft.message||'','text',0,400),limit=input('Total claim limit',draft.maxClaims??100,'number',1,1000000);
 const coins=input('Coins per account · up to 5,000',draft.coins||0,'number',0,5000),gems=input('Gems per account · up to 250',draft.gems||0,'number',0,250),start=input('Starts · local',iso(draft.startsAt||Date.now()),'datetime-local'),end=input('Expires · local',iso(draft.expiresAt||Date.now()+7*86400000),'datetime-local')
 const recipients=gift&&add(fields,'label','Verified account emails · up to 10, one per line');
 const entries=gift&&add(recipients,'textarea','');
 function addresses(){return entries.value.split(/[\\s,;]+/).filter(Boolean).map(x=>x.toLowerCase())}
 if(gift){
   entries.rows=3;entries.maxLength=2600;entries.autocomplete='off';entries.spellcheck=false;
   if(draft.recipientProof){entries.readOnly=true;audience.disabled=true}
   entries.value=(draft.emails||[]).join('\\n');
   add(recipients,'small','Use the email from the signed-in account. Check it against the support request. Keep names, emails and case details out of the title and message.');
   audience.onchange=()=>{
     const direct=audience.value==='support';
     recipients.hidden=entries.disabled=!direct;entries.required=direct;
     limit.parentNode.hidden=limit.disabled=direct;
     if(!direct)entries.value='';
     project()
   };
   entries.oninput=project
 }
 const total=add(fields,'p','','preview');total.setAttribute('role','status');
 function project(){
   const direct=gift&&audience.value==='support';
   const n=direct?addresses().length:+limit.value;
   total.textContent=(direct?'Only these players · '+n+(n===1?' recipient':' recipients'):'Maximum payout')+' · '+(n*+coins.value).toLocaleString()+' coins and '+(n*+gems.value).toLocaleString()+' gems'+(prize?.value?' · '+n.toLocaleString()+' × '+giftItems[prize.value]:!gift&&mascot.value?' · up to '+n.toLocaleString()+' × '+data.labels[mascot.value]:'')
 }
 if(prize)prize.onchange=project;
 for(const field of [coins,gems,limit])field.oninput=project;if(gift)audience.onchange();else {mascot.onchange=project;project()}
}

let agendaDays=1;
function calendar(){
 const pane=add(grid,'article','','wide');
 const top=add(pane,'div','','row');
 const month=new Date(selectedDay.getFullYear(),selectedDay.getMonth(),1);
 const shift=n=>{selectedDay=new Date(month.getFullYear(),month.getMonth()+n,1);render();$('#month').focus()};
 button(top,'‹ Previous',()=>shift(-1));
 const heading=add(top,'h3',month.toLocaleDateString(undefined,{month:'long',year:'numeric'}));
 heading.id='month';heading.tabIndex=-1;
 button(top,'Next ›',()=>shift(1));button(top,'Today',()=>{selectedDay=new Date();render();$('#month').focus()});
 const events=[];
 data.current.rows.forEach((r,i)=>{if(r.mode==='scheduled')events.push({name:names[i],index:i,start:r.start,end:r.end,edit:()=>edit(i,r)})});
 for(const o of data.offers.filter(x=>x.enabled))events.push({name:(o.kind==='gift'?'Gift · ':'Code · ')+o.id,start:o.startsAt,end:o.expiresAt,
 edit:()=>o.series?alert('Manage '+o.series+' in Reward events.'):review('Stop '+o.id+'? Previous claims are final.',{kind:o.kind,id:o.id,stop:true},'offer'),offer:true});
 const days=add(pane,'div','','days');
 for(const day of ['Mon','Tue','Wed','Thu','Fri','Sat','Sun'])add(days,'small',day);
 for(let i=0;i<(month.getDay()+6)%7;i++)add(days,'span','');
 const onDay=d=>events.filter(e=>e.start<new Date(d.getFullYear(),d.getMonth(),d.getDate()+1).getTime()&&e.end>d.getTime());
 for(let i=1;i<=new Date(month.getFullYear(),month.getMonth()+1,0).getDate();i++){
  const day=new Date(month.getFullYear(),month.getMonth(),i),count=onDay(day).length;
  const b=button(days,String(i),()=>{selectedDay=day;render();$('#day'+i).focus()},count?'marked':'');
  b.id='day'+i;b.setAttribute('aria-label',day.toDateString()+', '+count+' events');
  b.setAttribute('aria-pressed',String(i===selectedDay.getDate()));
  if(day.toDateString()===new Date().toDateString())b.setAttribute('aria-current','date');
 }
 add(pane,'p','Dots mark scheduled launches and enabled campaigns. Times use '+Intl.DateTimeFormat().resolvedOptions().timeZone+'.');
 const day=new Date(selectedDay.getFullYear(),selectedDay.getMonth(),selectedDay.getDate());
 const start=Math.max(day.getTime(),Date.now());
 add(pane,'h3',day.toLocaleDateString(undefined,{dateStyle:'full'}));
 const actions=add(pane,'div','','row');
 if(start<new Date(day.getFullYear(),day.getMonth(),day.getDate()+1).getTime()){
  button(actions,'Schedule launch',()=>{
    openForm('Choose companion',()=>{
      const i=names.indexOf(which.value);
      edit(i,{...data.current.rows[i],mode:'scheduled',start,end:start+30*86400000})
    },'Set dates');
    const which=input('Companion',names,'select');add(fields,'p','Scheduling replaces the chosen companion’s current window after review.');
  },'primary');
  for(const gift of [true,false])button(actions,gift?'Schedule gift':'Schedule code',()=>promotion(gift,{startsAt:start,expiresAt:start+7*86400000}))
 }
 const range=add(actions,'select','');range.setAttribute('aria-label','Agenda range');
 for(const [label,n] of [['Day',1],['Next 7 days',7],['Next 30 days',30]])range.add(new Option(label,n));
 range.value=String(agendaDays);range.onchange=()=>{agendaDays=+range.value;render();$('#range').focus()};range.id='range';
 const until=new Date(day.getFullYear(),day.getMonth(),day.getDate()+agendaDays).getTime();
 const agenda=events.filter(e=>e.start<until&&e.end>day.getTime()).sort((a,b)=>a.start-b.start);
 if(!agenda.length)add(pane,'p','No campaigns in this period.');
 for(const e of agenda){
  const row=add(pane,'div','','agenda');add(row,'strong',e.name);add(row,'p',date(e.start)+' → '+date(e.end));
  add(row,'small',new Date(e.start).toISOString().slice(0,16).replace('T',' ')+' → '+new Date(e.end).toISOString().slice(0,16).replace('T',' ')+' UTC · end excluded');
  button(row,e.offer?'Stop campaign':'Edit schedule',e.edit,e.offer?'danger':'primary');if(e.index!==undefined&&e.start>Date.now())button(row,'Cancel launch, keep teaser',()=>cancelLaunch(e.index))
 }
}
let selectedDay=new Date();
function legalPanel(){
 for(const kind of ['privacy','terms']){
  const a=add(grid,'article',''),title=kind==='terms'?'Terms of Service':'Privacy Policy';
  add(a,'b','PUBLIC DOCUMENT');add(a,'h3',title);
  add(a,'p','Edit sections, preview a revision or restore an earlier copy. Drafts stay private.');
  const open=button(a,'Open editor',async()=>{
   open.disabled=true;
   try{
    const doc=await request('legal?kind='+kind);
    if(!session||tab!==7)return;
    editor(kind,title,doc,doc.draft?.sections||doc.live.sections)
   }catch(e){if(session)$('#note').textContent=e.message}finally{open.disabled=false}
  },'primary');
  const link=add(a,'a','View public page');link.href='https://potatomath.net/'+(kind==='privacy'?'privacy-policy':'terms');link.target='_blank';link.rel='noopener noreferrer';
 }
}
function editor(kind,title,doc,source){
 const rows=source.map(x=>({...x})),base=doc.live.revision,version=doc.draft?.version||0;
 const back=()=>editor(kind,title,doc,rows);
 function prepare(operation){
  const body={kind,base,version,operation};
  if(operation==='discard')return review('Discard the saved draft? The public copy stays unchanged.',body,'legal',back);
  body.sections=rows;
  if(kind==='terms'&&rows.some(r=>r.body.trimEnd().endsWith(':')))throw Error('A section ends in a colon. Include the missing list before continuing.');
  if(rows.length<(kind==='privacy'?11:9)||rows.length>40||rows.some(r=>!r.title.trim()||!r.body.trim()||/[<>]/.test(r.title+r.body)))throw Error('Use plain text, complete every section and keep the required section count.');
  if(new TextEncoder().encode(JSON.stringify(rows)).length>64000)throw Error('Document exceeds the 64 KB limit.');
  const text=rows.map(r=>r.body).join('\\n');
  const required=['support@potatomath.net'];
  if(kind==='privacy')required.push('Delete cloud account','Rivals','Google Play','https://potatomath.net/delete-account','https://potatomath.net/privacy-policy');
  for(const term of required)if(!text.includes(term))throw Error('Keep this required reference in the body: '+term);
  const publishing=operation==='publish';
  if(publishing&&JSON.stringify(rows)===JSON.stringify(doc.live.sections))throw Error('No changes from the current publication.');
  const changes=rows.filter((r,i)=>JSON.stringify(r)!==JSON.stringify(doc.live.sections[i])).map(r=>r.title);
  review((publishing?'Publish ':'Save private draft of ')+title+' · current revision '+base+'\\nChanged sections: '+changes.join(', ')+'\\n'+
    (publishing?'This updates the public feed. Check any notice or consent obligations before publishing.\\n':'')+
    rows.map((r,i)=>'\\n'+(i+1)+'. '+r.title+'\\n'+r.body).join('\\n'),body,'legal',back)
 }
 openForm(title,()=>prepare('publish'),'Preview publication');
 add(fields,'p','Current revision '+base+' · '+doc.live.date+(doc.draft?.sections?' · Draft saved '+date(doc.draft.at):''));
 add(fields,'p','Plain text only. '+(kind==='privacy'?'11':'9')+'–40 sections. Up to 140 characters per heading and 8,000 per body.');
 const tools=add(fields,'div','','row');
 button(tools,'Save draft',()=>{try{prepare('draft')}catch(e){$('#error').textContent=e.message}});
 if(doc.draft?.sections)button(tools,'Discard saved draft',()=>prepare('discard'),'danger');
 const history=add(fields,'details','');add(history,'summary','Published versions');
 for(const copy of [doc.live,...doc.history])button(history,'Load '+copy.revision+' for editing',()=>{
  if(confirm('Replace unsaved edits with this version?'))editor(kind,title,doc,copy.sections)
 });
 const list=add(fields,'div','');
 function draw(focus){
  list.replaceChildren();
  rows.forEach((r,i)=>{
   const area=add(list,'fieldset','');add(area,'legend','Section '+(i+1));
   for(const key of ['title','body']){
    const label=add(area,'label',key==='title'?'Heading':'Body');
    const el=add(label,key==='title'?'input':'textarea','');el.value=r[key];el.required=true;
    el.maxLength=key==='title'?140:8000;if(key==='body')el.rows=6;
    el.oninput=()=>{r[key]=el.value};
   }
   const controls=add(area,'div','','row');
   for(const n of [-1,1])button(controls,n<0?'Move up':'Move down',()=>{
    rows.splice(i,1);rows.splice(i+n,0,r);draw(i+n)
   }).disabled=!rows[i+n];
   button(controls,'Remove',()=>{if(confirm('Remove this section from the draft?')){rows.splice(i,1);draw(Math.max(0,i-1))}},'danger').disabled=rows.length<=(kind==='privacy'?11:9);
  });
  if(focus!==undefined)list.children[focus]?.querySelector('input').focus()
 }
 draw();
 button(fields,'Add section',()=>{if(rows.length<40){rows.push({title:'',body:''});draw(rows.length-1)}})
}


function stateOf(o,now=Date.now()){
 return !o.enabled?'stopped':now>=o.expiresAt?'ended':now<o.startsAt?'scheduled':'live'
}
function launchState(r,now=Date.now()){
 return r.mode==='scheduled'?now<r.start?'soon':now<r.end?'live':'ended':r.mode==='legacy'?'live':r.mode
}
function go(i){tab=i;$('#note').textContent='';render();$('#workspace h1').focus()}
const browse=new Map();
function chooser(parent,label,choices){
 const el=add(parent,'select','');el.setAttribute('aria-label',label);
 for(const [key,title] of choices)el.add(new Option(title,key));
 return el
}
function filterCards(label,options){
 const items=Array.from(grid.querySelectorAll('[data-state]'));
 const search=add(tools,'input','');search.type='search';search.placeholder=label;search.setAttribute('aria-label',label);search.autocomplete='off';
 const state=chooser(tools,'Filter by status',[['','All statuses'],...options.map(s=>[s,s[0].toUpperCase()+s.slice(1)])]);
 const extra=tab!==0?chooser(tools,'Filter by claim limit',[['','All limits'],['capped','Capped'],['uncapped','Uncapped']]):null;
 const order=chooser(tools,'Sort results',[['','Default order'],['az','Name A–Z'],['za','Name Z–A'],['end','Ends soonest'],['start','Latest start'],['coins',tab===0?'Highest price':'Most coins'],...(extra?[['gems','Most gems'],['limit','Highest limit']]:[])]);
 const count=add(tools,'small','');count.setAttribute('role','status');
 const saved=browse.get(tab)||{};
 let compact=!!saved.compact;
 const toggle=button(tools,'List view',()=>{compact=!compact;apply()});
 button(tools,'Reset',()=>{search.value=state.value=order.value='';if(extra)extra.value='';apply()});
 const empty=items.length?add(tools,'div','','compact'):add(grid,'article','','wide');add(empty,'strong',items.length?'No matches':tab===3?'No redeem codes yet':'No campaigns yet');
 add(empty,'span',items.length?' · Try a shorter search or reset your filters.':'Create a campaign to see its timing and claim limit here.');
 state.value=saved.state||'';order.value=saved.order||'';if(extra)extra.value=saved.extra||'';
 function apply(){
   const key=order.value,q=search.value.toLowerCase().trim();
   const sorted=items.slice().sort((a,b)=>{
     if(!key)return 0;
     if(key==='az'||key==='za')return (key==='az'?1:-1)*a.dataset.name.localeCompare(b.dataset.name,undefined,{numeric:true});
     const x=+a.dataset[key],y=+b.dataset[key];
     if(key==='end'){
       const now=Date.now(),end=n=>n>now?n:Number.MAX_SAFE_INTEGER;
       return end(x)-end(y)
     }
     return y-x
   });
   let n=0;
   for(const el of sorted){
     el.hidden=!!((state.value&&state.value!==el.dataset.state)||(extra?.value&&extra.value!==el.dataset.cap)||!el.dataset.search.includes(q));
     if(!el.hidden)n++;
     grid.append(el)
   }
   count.textContent=n+' of '+items.length;empty.hidden=n>0;
   grid.classList.toggle('compact-list',compact);toggle.textContent=compact?'Card view':'List view';
   browse.set(tab,{state:state.value,order:order.value,extra:extra?.value,compact})
 }
 search.oninput=state.onchange=order.onchange=apply;if(extra)extra.onchange=apply;apply()
}
function timeline(parent,rows,format,label){
 const box=add(parent,'div','','tools');
 const search=add(box,'input','');search.type='search';search.placeholder='Search '+label;search.setAttribute('aria-label',search.placeholder);search.autocomplete='off';
 const sort=chooser(box,'Sort '+label,[['new','Newest first'],['old','Oldest first']]);
 const wallet=label==='wallet events';
 const sources=wallet?chooser(box,'Filter activity',[['','All activities'],...[...new Set(rows.map(r=>r.mode||r.source))].map(v=>[v,v])]):null;
 const age=wallet?chooser(box,'Filter age',[['','All dates'],['recent','Last 24 hours'],['old','Older than 24 hours'],['pending','Pending only'],['repeat','Repeat issues']]):null;
 const pending=r=>['Checking progress','Checking bonus','Needs review','Daily limit'].includes(r.state);
 const repeated=rows.filter(r=>pending(r)||r.resolved).length>1;
 const statuses=[...new Set(rows.map(r=>r.status).filter(Boolean))];
 const status=statuses.length?chooser(box,'Filter '+label,[['','All statuses'],...statuses.map(v=>[v,v])]):null;
 const count=add(box,'small','');count.setAttribute('role','status');
 const out=add(parent,'div','');
 function draw(){
   out.replaceChildren();
   const q=search.value.toLowerCase().trim();
   const visible=rows.filter(r=>(!status?.value||status.value===r.status)&&format(r).toLowerCase().includes(q)&&
     (!sources?.value||sources.value===(r.mode||r.source))&&
     (!age?.value||(age.value==='pending'?pending(r):age.value==='repeat'?repeated&&(pending(r)||r.resolved):
       r.at&&(Date.now()-r.at>=86400000)===(age.value==='old'))));
   visible.sort((a,b)=>!a.at||!b.at?Number(!!b.at)-Number(!!a.at):(sort.value==='old'?1:-1)*(a.at-b.at));
   count.textContent=visible.length+' of '+rows.length;
   if(!visible.length)add(out,'p',rows.length?'No matching records.':'No recorded activity.');
   for(const row of visible){const line=add(out,'div','','ledger');add(line,'span',format(row));add(line,'small',row.at?date(row.at):'Date unknown')}
 }
 search.oninput=sort.onchange=draw;if(status)status.onchange=draw;
 if(sources)sources.onchange=draw;if(age)age.onchange=draw;draw()
}
function simulate(c){
 openForm('Player preview',()=>modal.close(),'Close preview');
 const when=input('Preview time · local',iso(Date.now()),'datetime-local');
 const who=input('Player state',['New player','Existing owner'],'select');
 const out=add(fields,'div','','preview');out.setAttribute('role','status');
 function draw(){
  out.replaceChildren();const at=new Date(when.value).getTime();if(!Number.isFinite(at))return;
  for(const [i,r] of c.rows.entries()){
   const state=launchState(r,at);
   const released=r.mode==='legacy'||c.released?.includes(r.id)||(r.mode==='scheduled'&&r.start<=at&&c.at<r.end);
   const label=who.selectedIndex&&released?'Owned · gear retained':state==='live'?(r.mode==='legacy'?'Personal window · ':'Available · ')+r.price+' coins':state==='soon'?'Coming soon':'Hidden';
   add(out,'p',names[i]+' · '+label)
  }
  add(out,'small','Schedule preview only. Installed assets, actual ownership and device refresh may differ.')
 }
 when.oninput=who.onchange=draw;draw()
}
function today(c){
 const now=Date.now(),live=c.rows.filter(r=>launchState(r,now)==='live'),active=data.offers.filter(o=>stateOf(o,now)==='live');
 const hero=add(grid,'article','','wide hero');
 add(hero,'small','Current configuration','eyebrow');
 add(hero,'h2',live.length?live.map(r=>names[c.rows.indexOf(r)]).join(', ')+' · available':'No open companion launches');
 add(hero,'p',live.some(r=>r.mode==='legacy')?'Legacy launches use a 30-day window for each player. Existing owners keep their gear.':'Check start and end times before announcing a launch.');
 if(data.incident){
   const s=data.incident;
   button(hero,s.ready?(s.paused.length?s.paused.length+' emergency pauses · Review':'Emergency controls'):'Enforcement unverified · Review',()=>go(13))
 }
 const shortcuts=add(hero,'div','','row');
 button(shortcuts,'View calendar',()=>go(1));button(shortcuts,'Create gift',()=>promotion(true),'primary');button(shortcuts,'Preview as player',()=>simulate(c));button(shortcuts,'Refresh',()=>load());
 const quick=add(grid,'div','','wide quick');
 for(const i of [9,11,...(data.reasons?[12]:[]),...(data.announcements?[14]:[]),6])button(quick,tabs[i],()=>go(i));
 const metrics=add(grid,'div','','wide metrics');grid.prepend(metrics);
 for(const [n,t,i] of [[live.length,'Available',0],[c.rows.filter(r=>launchState(r,now)==='soon').length,'Coming soon',0],[active.filter(o=>o.kind==='gift').length,'Active gifts',4],[active.filter(o=>o.kind==='code').length,'Active codes',3]]){
   const b=button(metrics,'',()=>go(i));add(b,'strong',String(n));add(b,'span',t)
 }
 const a=add(grid,'article','');add(a,'h3','Next changes');
 const events=[];
 for(const [i,r] of c.rows.entries())if(r.mode==='scheduled')events.push([r.start,names[i]+' opens',0],[r.end,names[i]+' ends',0]);
 for(const o of data.offers)if(o.enabled)events.push([o.startsAt,o.id+' starts',o.kind==='gift'?4:3],[o.expiresAt,o.id+' ends',o.kind==='gift'?4:3]);
 const upcoming=events.filter(e=>e[0]>now).sort((a,b)=>a[0]-b[0]).slice(0,6);
 if(!upcoming.length)add(a,'p','No scheduled changes in the loaded records.');
 for(const [at,label,i] of upcoming){const row=add(a,'div','','agenda');button(row,label,()=>go(i));add(row,'p',date(at))}
 const checks=add(grid,'article','');add(checks,'h3','Before you publish');
 add(checks,'p',data.keys.length<2?'Add a backup passkey to protect access.':'Backup passkey registered.');
 add(checks,'p',c.update?.targetCode>1?'Update prompt targets builds below '+c.update.targetCode+'. Confirm Play availability.':c.update?'Update reminder suppressed.':'Update reminders use Firebase defaults.');
 add(checks,'p','Campaign counts use saved time windows. Device refresh, eligibility and remaining claims can differ.');
 button(checks,'Security',()=>go(6));button(checks,'Review documents',()=>go(7))
}
async function verifyCampaign(kind,id,el){
 el.textContent='Checking saved campaign…';
 try{
 const v=await request('config?campaign='+encodeURIComponent(id)+'&kind='+kind);
 el.textContent=!v.found?'No saved record found. Refresh before trying again.':(v.enabled?'Saved · enabled':'Saved · stopped')+(v.limit==null?' · No aggregate claim counter':' · '+v.claimed+' of '+v.limit+' claimed');
 }catch(e){el.textContent='Status unavailable. Refresh before retrying.'}
}

function panel(title,description){
 const a=add(grid,'article','','wide');
 add(a,'h2',title);add(a,'p',description,'compact');return a
}
function eventPanel(){
 const card=panel('Reward events','Each 24-hour window offers one inbox claim per eligible account. The full budget is reserved today. Stopping an event leaves earlier claims and reservations intact.');
 const note=add(card,'p',''),list=add(grid,'div','','wide results');
 note.setAttribute('role','status');
 if(data.keys.length<2)add(card,'p','Register a second passkey to schedule or stop events.');
 else button(card,'Schedule event',()=>{
   openForm('Schedule daily gifts',()=>{
     const b={action:'create',id:id.value.trim().toUpperCase(),title:title.value.trim(),message:message.value.trim(),startsAt:new Date(start.value).getTime(),days:+days.value,audience:audience.value,coins:+coins.value,gems:+gems.value,maxClaims:+limit.value};
     const n=b.days*b.maxClaims;
     review([b.id+' · '+b.title,b.message,date(b.startsAt)+' – '+date(b.startsAt+b.days*86400000),b.audience+' · '+b.days+' days · '+b.maxClaims+' claims per day',b.coins+' coins and '+b.gems+' gems per claim','Reserve up to '+n*b.coins+' coins and '+n*b.gems+' gems today.'].join('\\n'),b,'events');
   });
   const id=input('Event ID · letters, digits and hyphens','','text',0,20),title=input('Title','','text',0,60),message=input('Message','','text',0,400);
   id.pattern='[A-Za-z0-9\\\\-]{4,20}';
   const start=input('Start · local time',iso(Date.now()+3600000),'datetime-local'),days=input('Days',3,'number',2,7);
   const audience=input('Audience at event start',['all','new','existing','testers'],'select'),limit=input('Daily claims',10,'number',1,1000000);
   const coins=input('Coins per claim',10,'number',0,5000),gems=input('Gems per claim',0,'number',0,250);
 },'primary');
 button(card,'Verify and list latest 30',()=>inspect());
 const lookup=add(card,'input','');lookup.placeholder='Event ID';lookup.setAttribute('aria-label','Event ID');lookup.maxLength=20;
 button(card,'Check daily claims',()=>inspect(lookup.value.trim().toUpperCase()));
 async function inspect(id){
   if(busy)return;busy=true;list.replaceChildren();
   try{
     const r=await approve('admin/events',id?{action:'status',id}:{action:'list'});
     if(!card.isConnected||!session)return;
     if(!id){
       note.textContent=r.events.length+' recent events';
       for(const e of r.events){
         const a=add(list,'article','');
         add(a,'h3',e.id+' · '+e.title);
         add(a,'p',date(e.startsAt)+' · '+e.days+' days'+(e.stopped?' · Stopped':''));
         button(a,'Daily claims',()=>inspect(e.id));
       }
       return
     }
     const n=r.rows.reduce((sum,row)=>sum+row.claims,0);
     note.textContent=id+' · '+n+' claims · '+n*r.coins+' coins · '+n*r.gems+' gems';
     for(const row of r.rows){
       const a=add(list,'article','');add(a,'h3',row.id+' · '+row.claims+' / '+row.limit);
       add(a,'p',date(row.startsAt)+' – '+date(row.expiresAt)+(row.enabled?'':' · Closed'));
     }
     if(!r.stopped&&data.keys.length>=2&&r.rows.some(row=>row.enabled&&row.expiresAt>Date.now()))
       button(list,'Stop remaining days',()=>review('Stop all remaining gifts for '+id+'? Existing claims and reservations stay final.',{action:'stop',id},'events'),'danger');
   }finally{busy=false}
 }
}
function storePanel(){
 const card=panel('Store manager','New purchases only. Play Console controls final prices and countries. Keep every previously sold ID registered for recovery.');
 const note=add(card,'p','Verify your passkey to load the latest revision.');
 note.setAttribute('role','status');
 const list=add(grid,'article','','wide store-controls');
 button(card,'Load store',async()=>{
   if(busy)return;
   busy=true;
   try{
     const r=await approve('admin/economy',{action:'storeRead'});
     if(!card.isConnected||!session)return;
     const c=structuredClone(r.config);
     const iso=t=>t?new Date(t).toISOString().slice(0,16):'';
     function save(config,rollback=false){
       const body={action:rollback?'storeRollback':'storeSave',revision:r.revision,operation:crypto.randomUUID()};
       if(!rollback)body.config=config;
       const lines=config.rows.map(x=>[x.id,x.title,x.visible?'Visible':'Hidden',x.featured?'Featured':'',iso(x.starts),iso(x.ends)].join(' · '));
       review([rollback?'Restore previous settings':'Publish store revision '+(r.revision+1),
         config.paused?'PAUSE ALL NEW PURCHASES':'Allow eligible purchases',config.message,'Schedule in UTC',...lines].join('\\n'),body,'economy')
     }
     function render(){
       list.replaceChildren();
       note.textContent='Revision '+r.revision+' · '+(r.config.paused?'New purchases paused':'Owner pause off')+
         (r.verificationUntil>Date.now()?' · Verification hold until '+date(r.verificationUntil):'');
       if(data.keys.length<2){add(list,'p','Enroll a backup passkey to edit the store.');return}
       if(!r.config.paused)button(list,'Emergency pause all',()=>save({...r.config,paused:true,message:'Store maintenance in progress.'}),'danger');
       function field(parent,label,type,value,change){
         const el=add(add(parent,'label',label),'input','');
         el.type=type;
         if(type==='checkbox')el.checked=value;else el.value=value;
         el.oninput=()=>change(type==='checkbox'?el.checked:el.value);
         return el
       }
       field(list,'Pause purchases','checkbox',c.paused,v=>c.paused=v);
       field(list,'Maintenance message','text',c.message,v=>c.message=v).maxLength=120;
       add(list,'p','Times are UTC. Leave both blank for no schedule. The end time is exclusive. Play sets all prices.');
       c.rows.forEach((row,i)=>{
         const a=add(list,'fieldset',''),p=r.rewards[row.id];
         add(a,'legend',row.id+' · '+p.gems+' gems · '+p.coins+' coins');
         field(a,'Title','text',row.title,v=>row.title=v).maxLength=48;
         field(a,'Visible','checkbox',row.visible,v=>row.visible=v);
         field(a,'Featured','checkbox',row.featured,v=>row.featured=v);
         for(const k of ['starts','ends'])field(a,k==='starts'?'Start UTC':'End UTC','datetime-local',iso(row[k]),v=>row[k]=v?Date.parse(v+'Z'):0);
         function move(to){c.rows.splice(to,0,...c.rows.splice(i,1));render()}
         if(i)button(a,'Move up',()=>move(i-1));
         if(i<c.rows.length-1)button(a,'Move down',()=>move(i+1))
       });
       button(list,'Review store changes',()=>{
         if(c.rows.some(x=>!x.title.trim()||(x.ends&&x.ends<=x.starts))){note.textContent='Check titles and schedule ranges.';return}
         save(c)
       },'primary');
       if(r.previous)button(list,'Review rollback',()=>save(r.previous,true))
     }
     render()
   }catch{note.textContent='Unable to load store. Verify owner access and retry.'}
   finally{busy=false}
 })
}
function economyPanel(){
 const card=panel('Issuance limits','Inbox gifts (including specific players) and codes allow one claim per account, up to 5,000 coins and 250 gems. Direct wallet grants and events always reserve their full payout. All campaigns count toward approval limits.');
 const note=add(card,'p','');note.setAttribute('role','status');
 const list=add(grid,'div','','wide results');
 async function inspect(kind,after){
   if(busy)return;busy=true;
   try{
     const r=await approve('admin/economy',{action:'inventory',kind,after});
     if(!card.isConnected||!session)return;
     list.replaceChildren();
     note.textContent=r.rows.length+' enabled records on this page · '+r.rows.filter(x=>!x.capped).length+' missing a valid claim limit.';
     for(const row of r.rows){
       const a=add(list,'article','');
       add(a,'h3',row.id);add(a,'b',row.capped?'Limit '+row.limit:'Check limit',row.capped?'live':'soon');
       add(a,'p','Recorded claims · '+(row.claims??'Unknown'));
       add(a,'p',row.expiresAt?'Expires '+date(row.expiresAt):'Expiry unknown');
       if(row.stamp&&data.keys.length>=2)button(a,'Stop uncapped offer',()=>review('Stop '+kind+' '+row.id+'? Existing receipts are preserved. A replacement ID would allow another claim.',{action:'retire',kind,id:row.id,stamp:row.stamp},'economy'),'danger')
     }
     if(r.next)button(list,'Next page',()=>inspect(kind,r.next))
   }finally{busy=false}
 }
 button(card,'Inspect enabled gifts',()=>inspect('gift'));
 button(card,'Inspect enabled codes',()=>inspect('code'));
 button(card,'Verify and check limits',async()=>{
   if(busy)return;busy=true;list.replaceChildren();
   try{
     const r=await approve('admin/economy',{action:'read'});
     if(!card.isConnected||!session)return;
     note.textContent='Checked '+date(r.at)+' · Resets follow UTC. '+(r.current.perAccount?'Gifts and codes use per-account limits only.':'Gifts and codes also reserve their full payout.');
     const keys=['grants','coins','gems'],periods=['day','month'];
     for(const period of periods){
       const a=add(list,'article',''),spent=period==='day'?r.spent.today:r.spent.month;
       add(a,'h3',period==='day'?'Today':'This month');
       for(const key of keys){
         const cap=r.current[period][key],used=spent[key];
         add(a,'p',key+' · '+used.toLocaleString()+' / '+cap.toLocaleString()+' · '+Math.max(0,cap-used).toLocaleString()+' left',used>=cap?'danger':'compact')
       }
     }
     if(data.keys.length<2){add(list,'p','Add a second passkey to edit limits.');return}
     button(list,'Change limits',()=>{
       const fieldsByPeriod={day:{},month:{}};
       let mode;
       openForm('Edit issuance limits',()=>{
         const body={action:'save',operation:crypto.randomUUID(),revision:r.current.revision,date:r.day,day:{},month:{}};
         body.perAccount=mode.value==='Per account';
         const lines=[];
         if(body.perAccount!==Boolean(r.current.perAccount))lines.push('Gifts and codes · '+mode.value);
         for(const period of periods)for(const key of keys){
           const v=+fieldsByPeriod[period][key].value;
           body[period][key]=v;
           if(v!==r.current[period][key])lines.push(period+' · '+key+' · '+r.current[period][key]+' → '+v)
         }
         if(!lines.length)throw Error('Change at least one limit.');
         review(lines.join('\\n')+'\\nApplies to new approvals immediately. Existing campaign claims remain valid.',body,'economy')
       });
       mode=input('Gift and code limits',['Per account','Per account plus shared budget'],'select');
       mode.value=r.current.perAccount?'Per account':'Per account plus shared budget';
       add(fields,'small','Set the number of daily or monthly grants to zero to suspend new approvals. Each campaign or direct grant counts once.');
       for(const period of periods)for(const key of keys)fieldsByPeriod[period][key]=input(period+' · '+key,r.current[period][key],'number',0,(period==='day'?r.caps:r.monthly)[key])
     },'primary')
   }catch{note.textContent='Unable to verify limits. Check your passkey and retry.'}
   finally{busy=false}
 },'primary')
}
function leaguePanel(){
 const a=panel('Weekly competition','Verify with your passkey to view anonymous standings and the next competition window. Only newly created groups in that week use your schedule.');
 const note=add(a,'p','');note.setAttribute('role','status');
 const results=add(grid,'div','','wide results');
 async function loadSeason(after=''){
   if(busy)return;
   busy=true;note.textContent='Confirm your passkey…';
   try{
     const r=await approve('admin/season',{action:'read',after});
     if(!a.isConnected||!session)return;
     results.replaceChildren();
     note.textContent='Week '+r.week+' · Checked '+date(r.checkedAt)+(r.ready?(r.trial?' · Trial':' · Active'):' · Read only. Check API heartbeat and launch settings.');
     const card=add(results,'article','','wide');
     add(card,'h3','Next week · '+date(r.boundary));
     const values=r.plan||r.defaults;
     const describe=v=>v.size+' seats · Rewards '+(v.rewards?'on':'off')+' · Demotion '+(v.demotion?'on':'off');
     add(card,'p',(r.plan?'Scheduled · ':'Defaults · ')+describe(values));
     add(card,'small','The API must allow rewards and demotion at settlement. Trial groups cannot enable either.');
     if(r.ready&&data.keys.length>=2){
       button(card,'Plan next week',()=>{
         openForm('Next League week',()=>{
           const policy={size:+size.value,rewards:rewards.value==='On',demotion:demotion.value==='On'};
           review('Week '+r.upcoming+' · Starts '+date(r.boundary)+'\\n'+describe(values)+' → '+describe(policy)+'\\nNo existing group or prize is changed.',
             {action:'schedule',week:r.upcoming,version:r.version,...policy,operation:crypto.randomUUID()},'season')
         });
         const size=input('Group size',values.size,'number',10,30);
         const toggle=(title,k)=>{
           const field=input(title,r.defaults[k]?['Off','On']:['Off'],'select');
           field.value=r.defaults[k]&&values[k]?'On':'Off';return field
         };
         const rewards=toggle('Allow group rewards','rewards'),demotion=toggle('Allow demotion','demotion')
       },'primary');
       if(r.plan)button(card,'Cancel schedule',()=>review('Restore defaults for week '+r.upcoming+' · '+describe(r.defaults),{action:'cancel',week:r.upcoming,version:r.version,operation:crypto.randomUUID()},'season'))
     }
     const history=add(results,'article','','wide');
     add(history,'h3','Previous weekly leaderboard');
     r.settled.forEach((done,i)=>add(history,'p',['Bronze','Silver','Gold'][i]+' · '+(done?'Settlement recorded':'No settlement marker')));
     add(history,'small','These records cover the weekly leaderboard. Potato League groups settle separately.');
     if(!r.groups.length)add(results,'article','No groups awaiting settlement.');
     for(const g of r.groups){
       const group=add(results,'article','');
       add(group,'h3',g.tier+' · Week '+g.week);
       add(group,'p',g.seats+' / '+g.size+' seats · '+g.active+' scored');
       add(group,'p',(g.due<=r.checkedAt?'Settlement due · ':'Settlement scheduled · ')+date(g.due),g.due<=r.checkedAt?'danger':'compact');
       add(group,'small',g.rewards?(g.prizeThresholdMet?'Score threshold met':'Below prize threshold'):'Group rewards off');
       const table=add(group,'details','');add(table,'summary','Anonymous standings');
       g.scores.forEach((s,i)=>add(table,'p',(i+1)+'.   '+s.xp+' XP · '+s.best+' best QPM'))
     }
     if(r.next)button(results,'Next groups',()=>loadSeason(r.next))
   }catch{results.replaceChildren();note.textContent='League data unavailable. Verify access and refresh.'}
   finally{busy=false}
 }
 button(a,'Verify and refresh',()=>loadSeason(),'primary')
}
function queuePanel(){
 const a=panel('Investigate jobs','Read ten records at a time. A retry returns a flagged payment to its scheduled processor. It never marks an order paid or issues a refund.');
 const controls=add(a,'div','','row');
 const picker=add(controls,'select','');picker.setAttribute('aria-label','Job queue');
 const labels={delivery:'Purchase deliveries',pending:'Pending payments',refund:'Refund retries',deletion:'Account deletions'};
 for(const [k,v] of Object.entries(labels))picker.add(new Option(v,k));
 const mode=add(controls,'select','');mode.setAttribute('aria-label','Which jobs');
 mode.add(new Option('Needs review','review'));mode.add(new Option('All jobs','all'));
 const note=add(a,'p','');note.setAttribute('role','status');
 const list=add(grid,'div','','wide results');
 picker.onchange=mode.onchange=()=>{list.replaceChildren();note.textContent='';if(picker.value==='deletion')mode.value='all';mode.disabled=picker.value==='deletion'};
 async function page(cursor=''){
   if(busy)return;
   const q=picker.value,filter=mode.value;
   busy=true;picker.disabled=mode.disabled=true;note.textContent='Confirm with your passkey…';
   try{
     const r=await approve('admin/queue',{action:'read',queue:q,mode:filter,cursor});
     if(!a.isConnected||!session)return;
     list.replaceChildren();
     note.textContent=(r.rows.length?'Checked '+date(r.checkedAt)+' · Job references expire in 5 minutes.':'No matching jobs.');
     for(const row of r.rows){
       const card=add(list,'article','');
       add(card,'small','Reference '+row.ref,'eyebrow');
       add(card,'h3',row.purge?'Waiting for purge':row.review?'Needs review':row.next===null?'Schedule unknown':row.next<=r.checkedAt?'Due':'Scheduled');
       add(card,'p','Created · '+(row.created?date(row.created):'Unknown'));
       add(card,'p','Attempts · '+(row.attempts??'—'));
       if(row.next&&!row.review)add(card,'p','Next check · '+date(row.next));
       if(row.retry&&data.keys.length>=2)button(card,'Review retry',()=>{
         openForm('Retry one job',()=>{
           review(labels[q]+' · '+row.ref+' · '+reason.value+'\\nReturn to the next scheduled check. Previous attempts are preserved. Google Play remains authoritative.',
             {action:'retry',queue:q,mode:filter,reason:reason.value,handle:row.retry,operation:crypto.randomUUID()},'queue')
         });
         const reason=input('Reason',['Provider status checked','Configuration corrected','Incident resolved'],'select')
       });
       else if(row.review)add(card,'small','View only. Check the retry cooldown and backup passkey.')
     }
     if(r.next)button(list,'Next page',()=>page(r.next))
   }catch{list.replaceChildren();note.textContent='Could not load jobs. Verify your passkey or refresh from the first page.'}
   finally{busy=false;picker.disabled=false;mode.disabled=q==='deletion'}
 }
 button(controls,'Verify and load',()=>page(),'primary')
}
function privateRivals(){
 const a=panel('Private Rivals','Invite-only · Five slots. Review the current list before adding or removing a player.');
 const note=add(a,'p','','compact');
 const list=add(grid,'div','','wide results');
 button(a,'Verify and view roster',async()=>{
   if(busy)return;
   busy=true;list.replaceChildren();note.textContent='Verify with your passkey…';
   try{
     const r=await approve('admin/roster',{action:'read'});
     if(!a.isConnected||!session)return;
     note.textContent=r.seats.length+' / 5 invited · Revision '+r.version+(r.ready?'':' · Read only. Managed roster not confirmed.');
     const changes=(action,uid,code)=>review((action==='invite'?'Invite ':'Remove ')+uid+' · Friend code '+code+
       (action==='remove'?'\\nActive matches and unexpired invitations prevent removal. Remaining codes stay unchanged.':'\\nPrivate access only. Check the account ID and code.'),
       {action,uid,code,version:r.version,operation:crypto.randomUUID()},'roster');
     for(const seat of r.seats){
       const box=add(list,'article','');
       add(box,'h3',seat.code);add(box,'p',seat.uid);
       button(box,'Remove access',()=>changes('remove',seat.uid,seat.code),'danger').disabled=!r.ready
     }
     if(r.ready&&r.seats.length<5)button(list,'Invite player',()=>{
       openForm('Private Rivals invitation',()=>{
         if(r.seats.some(s=>s.uid===uid.value.trim()||s.code===code.value.trim()))throw Error('Account or code already in use.');
         changes('invite',uid.value.trim(),code.value.trim())
       });
       const uid=input('Exact Firebase user ID',''),code=input('Six-digit friend code','','number',100000,999999);
       uid.autocomplete='off';uid.spellcheck=false
     },'primary')
   }catch{note.textContent='Roster unavailable. Verify the migration and your passkey.'}
   finally{busy=false}
 },'primary')
}
function websiteEditor(card){
 const status=add(card,'p','Only homepage text is editable. Changes go to a draft pull request for review.');
 status.setAttribute('role','status');
 button(card,'Edit homepage',async()=>{
   if(busy)return;busy=true;
   try{
     const draft=await approve('admin/website',{action:'read'});
     if(!card.isConnected||!session)return;
     function edit(values){
       openForm('Edit homepage',()=>{
         const next=controls.map(el=>el.value.trim());
         const changed=draft.rows.flatMap((r,i)=>next[i]===r.value?[]:[{label:r.label,before:r.value,after:next[i]}]);
         if(!changed.length)throw Error('Change at least one field.');
         const operation=crypto.randomUUID();
         openForm('Review homepage proposal',async()=>{
           busy=true;$('#ok').disabled=true;$('#cancel').disabled=true;
           try{
             const r=await approve('admin/website',{action:'propose',operation,base:draft.base,values:next});
             if(!card.isConnected||!session)return;
             modal.close();status.textContent='Draft created. ';
             const link=add(status,'a','Review #'+r.number+' on GitHub');
             link.href='https://github.com/Nrajesh0/potatomath-website/pull/'+r.number;
             link.target='_blank';link.rel='noopener noreferrer';
           }catch{
             modal.close();status.textContent='Proposal unconfirmed. Check website pull requests and branch codex/homepage-'+operation+' before reopening the editor.';
           }finally{busy=false;$('#ok').disabled=false;$('#cancel').disabled=false}
         },'Verify and create draft');
         add(fields,'p','The public site stays unchanged until a separate review and release.');
         for(const c of changed){add(fields,'h3',c.label);add(fields,'p','Current · '+c.before);add(fields,'strong','Proposed · '+c.after)}
         button(fields,'Continue editing',()=>edit(next));
       });
       const controls=draft.rows.map((row,i)=>{
         const el=add(add(fields,'label',row.label),'textarea','');
         el.required=true;el.maxLength=row.max;el.rows=row.max>100?4:2;el.value=values[i];return el
       });
     }
     edit(draft.rows.map(r=>r.value));
   }catch{status.textContent='Could not load homepage. Check repository access and template compatibility.'}
   finally{busy=false}
 },'primary');
}
function trendPanel(metrics){
 const a=panel('Compare snapshots','Save fresh totals manually. The latest snapshot replaces today’s UTC entry. Missing readings stay unavailable. Comparison reads 90 daily slots.');
 const note=add(a,'p','');note.setAttribute('role','status');
 const list=add(a,'div','','results');
 button(a,'Verify and save today',async()=>{
   if(busy)return;busy=true;
   try{await approve('admin/snapshot',{});if(a.isConnected&&session)go(15)}
   catch{note.textContent='Could not confirm snapshot. Check history before retrying.'}
   finally{busy=false}
 });
 button(a,'Compare with saved day',async()=>{
   if(busy)return;busy=true;
   try{
     const r=await request('insights?history=1');
     if(!a.isConnected||!session)return;
     list.replaceChildren();note.textContent=r.history.length?'Current counts compared with the selected date.':'Save a snapshot to start comparing.';
     if(!r.history.length)return;
     const select=add(list,'select','');select.setAttribute('aria-label','Snapshot time');
     r.history.forEach((row,i)=>select.add(new Option(date(row.checkedAt),i)));
     const rows=add(list,'div','');
     select.onchange=()=>{
       rows.replaceChildren();
       metrics.forEach((m,i)=>{
         const prior=r.history[+select.value].values[i],now=m.value;
         const diff=Number.isSafeInteger(prior)&&Number.isSafeInteger(now)?(now>prior?'+':'')+(now-prior):'Unavailable';
         const line=add(rows,'div','','ledger');
         add(line,'strong',m.label);add(line,'span',(prior??'—')+' → '+(now??'—'));
         add(line,'b',String(diff));
         if(Number.isSafeInteger(now)&&Number.isSafeInteger(prior)){
           const bar=add(line,'meter','');bar.min=0;bar.max=Math.max(now,prior,1);bar.value=now;
           bar.setAttribute('aria-label',m.label+' current count relative to the larger reading');
         }
       });
     };select.onchange()
   }catch{note.textContent='History unavailable.'}finally{busy=false}
 });
}
function paymentPanel(){
 const a=panel('Play orders','Look up one order or sample the latest 20 verifications. Deleted accounts are omitted. Amounts come from verified INR order lookups only.');
 const input=add(a,'input','');
 input.placeholder='GPA.1234-5678-9012-34567';
 input.autocomplete='off';input.setAttribute('aria-label','Google Play order ID');
 const note=add(a,'p','');note.setAttribute('role','status');
 const list=add(a,'div','','results');
 const money=n=>'₹'+(n/100).toFixed(2);
 async function show(order){
   if(busy)return;
   list.replaceChildren();
   if(order && !/^GPA[.][0-9]{4}-[0-9]{4}-[0-9]{4}-[0-9]{5}$/.test(order)){
     note.textContent='Check the order number.';return;
   }
   busy=true;note.textContent='Checking orders…';
   try{
     const r=await request('insights',{op:'payments',order});
     if(!a.isConnected||!session)return;
     note.textContent=r.rows.length ? r.rows.length+' records · '+r.tests+' tests · '+r.full+' full refunds · '+r.partial+' partial refunds. Known gross before refunds: '+(r.priced?money(r.gross):'unavailable')+' across '+r.priced+' priced standard orders. Not net revenue or payout.' : 'No matching active records.';
     for(const row of r.rows){
       const box=add(list,'article','');
       add(box,'strong',row.product+' · '+row.kind+' · '+row.status);
       add(box,'p',(row.at?date(row.at)+' · ':'')+row.gems+' gems · '+row.coins+' coins net'+(row.paid===null?'':' · original '+money(row.paid)));
     }
   }catch{note.textContent='Order report unavailable.'}finally{busy=false}
 }
 button(a,'Find order',()=>{const id=input.value.trim().toUpperCase();if(id)show(id);else note.textContent='Enter an order number.'});
 button(a,'Latest verifications',()=>show(''));
}
async function insightPanel(site){
 if(!site)paymentPanel();
 const a=panel(site?'Public website':'Cloud activity',site?'Live HTTP checks of the public website. Redirects are shown separately.':'Current database records. Profiles can include accounts being deleted. Token records include reversals and are not sales or revenue. Counts can overlap.');
 const note=add(a,'small','Checking…');note.setAttribute('role','status');
 button(a,'Refresh',()=>go(site?16:15));
 if(site&&data.websiteEditor){
   if(data.keys.length>=2)websiteEditor(a);else add(a,'p','Enroll a backup passkey to edit the homepage.');
 }
 try{
   const result=await request(site?'insights?site=1':'insights');
   if(!a.isConnected)return;
   note.textContent='Last checked · '+date(result.checkedAt);
   if(site){
     for(const item of result.pages){
       const box=add(grid,'article',''),link=add(box,'a',item.path);
       link.href='https://potatomath.net'+item.path;link.target='_blank';link.rel='noopener noreferrer';
       add(box,'h2',item.status?'HTTP '+item.status:'Unavailable',item.status>=200&&item.status<300?'':'danger')
     }
     const links=add(grid,'article','','wide');
     add(links,'h3','Publishing');
     button(links,'Review legal documents',()=>go(7));
     const repo=add(links,'a','Website builds on GitHub');
     repo.href='https://github.com/Nrajesh0/potatomath-website/actions';repo.target='_blank';repo.rel='noopener noreferrer'
   }else{
     if(data.trends)trendPanel(result.metrics);
     for(const row of result.metrics){
       const box=add(grid,'article','');
       add(box,'small',row.label,'eyebrow');
       add(box,'h2',row.value===null?'Unavailable':row.value.toLocaleString(),row.value===null?'danger':'')
     }
   }
 }catch{note.textContent='Unable to verify these checks. Retry after checking access.'}
}
function noticePanel(c){
 const n=c.notice;
 const a=panel('Home announcement','One plain-text card on supported Play builds. No push or device tracking. Dates use your local time. Allow a few minutes for refresh.');
 if(n){
   add(a,'small',Date.now()<n.start?'Scheduled':Date.now()>=n.end?'Ended':'Live','eyebrow');
   add(a,'h3',n.title);add(a,'p',n.message);
   add(a,'p',date(n.start)+' → '+date(n.end)+' · Builds '+n.minBuild+'–'+n.maxBuild);
   button(a,'Remove announcement',()=>review('Remove “'+n.title+'” from Home?',{stop:true,version:c.version},'notice'),'danger')
 }
 function compose(d={}){
   openForm('Home announcement',()=>{
     const body={version:c.version,title:title.value.trim(),message:message.value.trim(),start:new Date(start.value).getTime(),end:new Date(end.value).getTime(),minBuild:+min.value,maxBuild:+max.value};
     if(!body.title||!body.message||body.end<=Math.max(Date.now(),body.start)||body.end-body.start>30*86400000||body.maxBuild<body.minBuild)throw Error('Check the text, build range and dates. Maximum duration is 30 days.');
     review((n?'Replace the current announcement immediately. ':'')+'Public text · Builds '+body.minBuild+'–'+body.maxBuild+'\\n'+date(body.start)+' → '+date(body.end)+'\\n\\n'+body.title+'\\n'+body.message,body,'notice',()=>compose(body))
   });
   add(fields,'small','Only publish public information. No personal details or account instructions.');
   const title=input('Title',d.title||'','text',0,60),message=input('Message',d.message||'','text',0,280);
   const start=input('Start',iso(d.start||Date.now()),'datetime-local'),end=input('End',iso(d.end||Date.now()+86400000),'datetime-local');
   const min=input('Minimum version code',d.minBuild||1,'number',1,2100000000),max=input('Maximum version code',d.maxBuild||2100000000,'number',1,2100000000)
 }
 button(a,n?'Replace announcement':'Create announcement',()=>compose(),'primary')
}
function incidentPanel(){
 const state=data.incident;
 const a=panel('Incident response','Changes apply to new server transactions. Offline activity, payment recovery, account deletion and active matches continue.');
 add(a,'p',state.ready?'Enforcement heartbeat · '+date(state.last):'Enforcement unverified. Check API configuration and scheduled jobs.',state.ready?'compact':'danger');
 button(a,'Refresh status',()=>load());
 button(a,'Checkout and league settings',()=>go(10));
 for(const [key,label] of Object.entries(state.labels)){
   const paused=state.paused.includes(key),card=add(grid,'article','');
   add(card,'small',paused?'Paused':'No incident pause',paused?'danger':'eyebrow');
   add(card,'h3',label);
   const action=paused?'Resume':'Pause';
   button(card,action,()=>{
     openForm(action+' · '+label,()=>{
       review(action+' '+label+' for all accounts · '+reason.value+
         (key==='submissions'&&!paused?' · In-flight scores may expire.':'')+
         (paused?' · All other launch settings still apply.':''),
         {key,pause:!paused,revision:state.revision,reason:reason.value,operation:crypto.randomUUID()},'emergency')
     });
     const reason=input('Reason',paused?['Review complete','Maintenance']:['Incident','Maintenance'],'select')
   },paused?'primary':'danger').disabled=!state.ready
 }
}
function moderation(){
 const card=panel('Name reports','Review League and Rivals reports. Player block lists stay private.');
 const note=add(card,'p','','compact');
 const results=add(grid,'div','','wide results');
 async function readPage(after=''){
   if(busy)return;
   busy=true;note.textContent='Verify your passkey to load reports…';
   try{
     const page=await approve('admin/player',{queue:true,after});
     if(!card.isConnected||!session)return;
     results.replaceChildren();
     note.textContent=page.rows.length?'Reports on this page · '+page.rows.length:'No pending reports on this page.';
     for(const row of page.rows){
       const a=add(results,'article','');
       add(a,'h3','Player …'+row.uid.slice(-6));
       for(const report of row.evidence)add(a,'p',report.mode+' · '+report.label+' · '+date(report.at));
       button(a,'Review player',()=>{go(9);const f=grid.querySelector('.lookup');f.querySelector('input').value=row.uid;f.requestSubmit()},'primary')
     }
     if(page.next)button(results,'Next reports',()=>readPage(page.next))
   }catch{note.textContent='Reports unavailable. Check sign-in and the pending report index.'}
   finally{busy=false}
 }
 button(card,'Verify and refresh',()=>readPage(),'primary')
}
function carePanel(results,p){
 const s=p.care;
 const names={open:'Open case',resolve:'Resolve case',hide:'Hide name',restore:'Restore name',dismiss:'Dismiss report',tester:'Edit tester access'};
 function editCare(action){
   const label=names[action],controls={};
   openForm(label,()=>{
     const body={uid:s.uid,version:s.version,operation:crypto.randomUUID(),action,reason:reason.value};
     let summary=label+' · '+p.email+' · '+reason.value;
     if(action==='tester'){
       body.tester={};
       for(const [key,el] of Object.entries(controls)){
         body.tester[key]=el.value==='On';
         summary+='\\n'+key+' · '+(s.tester[key]?'On':'Off')+' → '+el.value
       }
       if(!body.tester.enabled&&(body.tester.gems||body.tester.coins||body.tester.characters))throw Error('Turn off individual privileges when disabling access.');
       summary+='\\nExisting claims and inventory stay unchanged.'
     }else if(['hide','restore','dismiss'].includes(action)){
       summary+='\\nApplies to League and Rivals. Resolves the displayed reports and preserves player blocks.'
     }
     review(summary,body,'support')
   });
   const reason=input('Reason',data.reasons[action],'select');
   if(action==='tester'){
     add(fields,'small','Tester currency uses the shared wallet. Give access only to approved accounts.');
     for(const key of ['enabled','coins','gems','characters']){
       controls[key]=input(key,['Off','On'],'select');controls[key].value=s.tester[key]?'On':'Off'
     }
   }
 }
 const a=add(results,'article','');
 add(a,'h3',s.caseType?'Open case · '+s.caseType:'Support');
 if(s.recovery){
   const recovery=s.recovery,r=recovery.review;
   if(data.keys.length<2)add(a,'p','Register a second passkey before using account recovery.','danger');
   else {
     function reviewAction(action,summary,reason,extra={}){
       review(p.email+' · '+reason+'\\n'+summary+'\\nThis closes the current case.',
         {uid:s.uid,version:s.version,operation:crypto.randomUUID(),stamp:recovery.stamp,action,reason,...extra},'support')
     }
     if(s.caseType==='Account'&&recovery.device)button(a,'Revoke device session',()=>{
       openForm('Require a new sign-in',()=>reviewAction('revoke','Invalidate the current device session. The next cloud session requires fresh Google authentication. Offline progress is unaffected.',reason.value));
       const reason=input('Reason',data.reasons.revoke,'select')
     },'danger');
     if(s.caseType==='Reward'){
       if(r)button(a,'Review held rewards',()=>reviewAction('recover','Credit '+r.credit+' coins and '+r.creditGems+' gems. '+(r.freeze?'Apply the streak freeze within the inventory limit. ':'')+'Clear '+r.clearedCoins+' held coins and '+r.clearedGems+' held gems, including '+r.duplicates+' duplicate events. Other holds remain.',data.reasons.recover[0]));
       if(recovery.grant)button(a,'Prepare direct grant',()=>{
         openForm('Direct compensation',()=>{
           const c=+coins.value,g=+gems.value,id=item.value==='None'?'':item.value;
           if(!c&&!g&&!id)throw Error('Select a reward.');
           reviewAction('grant','Immediate, permanent credit · '+p.coins+' → '+(p.coins+c)+' coins · '+p.gems+' → '+(p.gems+g)+' gems'+(id?' · '+id:'')+'\\nNo inbox claim is required.',reason.value,{coins:c,gems:g,item:id})
         });
         const reason=input('Reason',data.reasons.grant,'select');
         const coins=input('Coins',0,'number',0,5000),gems=input('Gems',0,'number',0,250);
         const item=input('Permanent unlock',['None','mascot_mochi','mascot_kibo','mascot_astro','mascot_bloop','hat_headphones','hat_beanie','hat_visor','hat_halo','hat_crown'],'select');
         add(fields,'small','One direct grant per player per UTC day. Check pending gifts and receipts first. Owned items cannot be granted again.')
       });
       else if(!r)add(a,'p','No verifiable recovery on this page. Review holds and refund debt before granting rewards.')
     }
   }
 }
 if(s.limits&&data.scopes){
   const access=add(results,'article','');
   add(access,'h3','Feature restrictions');
   if(s.caseType!=='Moderation')add(access,'small','Open a Moderation case and look up the player again to make a change.');
   else if(data.keys.length<2)add(access,'small','Register a second passkey to change restrictions.');
   for(const [scope,title] of Object.entries(data.scopes)){
     const until=s.limits[scope],active=until>Date.now();
     add(access,'p',title+' · '+(active?'Restricted until '+date(until):'Available'),active?'danger':'compact');
     if(s.caseType!=='Moderation'||data.keys.length<2)continue;
     const action=active?'lift':'restrict';
     button(access,active?'Lift restriction':'Restrict',()=>{
       openForm(title,()=>{
         const days=active?0:Number(duration.value);
         review((active?'Restore access':'Restrict for '+days+' day(s)')+' · '+title+'\\n'+p.email+' · '+reason.value+
           '\\nThis closes the case. Reports, blocks, deletion and purchase recovery remain available.',
           {uid:s.uid,version:s.version,operation:crypto.randomUUID(),action,scope,days,reason:reason.value},'support')
       });
       const duration=active?null:input('Days from approval',['1','7','30'],'select');
       const reason=input('Reason',data.reasons[action],'select')
     },active?'primary':'danger')
   }
 }
 const caseAction=s.caseType?'resolve':'open';
 button(a,names[caseAction],()=>editCare(caseAction));
 const m=add(results,'article','');
 add(m,'h3',s.hidden?'Name hidden':'Name visible');
 for(const row of s.evidence)add(m,'p',row.mode+' · '+row.label+' · '+date(row.at));
 for(const action of s.pending?['hide','dismiss']:[s.hidden?'restore':'hide'])button(m,names[action],()=>editCare(action));
 const t=add(results,'article','');
 add(t,'h3','Tester permissions');
 add(t,'p',s.tester.enabled?'Active · '+Object.keys(s.tester).filter(k=>k!=='enabled'&&s.tester[k]).join(' · '):'Disabled');
 button(t,names.tester,()=>editCare('tester'))
}
function players(){
 const a=panel('Find a player','Use the verified email or exact Firebase user ID from a support request. A passkey is required for each lookup.');
 const lookup=add(a,'form','','lookup'),label=add(lookup,'label','Email or Firebase user ID');
 const q=add(label,'input','');q.required=true;q.autocomplete='off';q.spellcheck=false;q.maxLength=255;
 const submit=add(lookup,'button','Verify and find','primary');submit.type='submit';
 const note=add(a,'p','','compact');note.setAttribute('role','status');
 const results=add(grid,'div','','wide results');
 lookup.onsubmit=async e=>{
   e.preventDefault();if(busy||!q.value.trim())return;
   busy=true;submit.disabled=q.disabled=true;results.replaceChildren();note.textContent='Waiting for passkey…';
   try{
     const p=await approve('admin/player',{query:q.value.trim()});
     if(!a.isConnected||!session)return;
     q.value='';note.textContent='Verified account · '+p.email;
     showPlayer(results,p);
   }catch{note.textContent='Lookup did not finish. Check the passkey, verified address or user ID and completed cloud sync.'}
   finally{busy=false;submit.disabled=q.disabled=false}
 };
 q.oninput=()=>{results.replaceChildren();note.textContent=''};
 button(a,'Clear player',()=>{go(9)}).disabled=busy
}
function showLedger(results,ledger){
 if(!ledger){add(results,'article','Payment and wallet history unavailable.','wide danger');return}
 const totals=add(results,'article','','wide');
 add(totals,'h3','Cloud wallet totals');
 for(const row of ledger.totals)add(totals,'p',row.category+' · '+(row.coins??'—')+' coins · '+(row.gems??'—')+' gems');
 const sections=[
   ['Play receipts','Latest 10 verified receipts. Check Google Play for current settlement.',ledger.payments,r=>[r.product,
     'Quantity '+(r.quantity??'—'),r.full?'Fully refunded':'Refunded units '+(r.refunded??'—'),
     r.delivery?'Delivery queued':'',r.retry?'Refund retry queued':r.retry===null?'Retry status unknown':''].filter(Boolean).join(' · ')],
   ['Wallet events','Recent wallet changes and older pending rewards. Search by activity or private reference.',ledger.events,r=>[
     r.mode||r.source,r.status,r.reason,r.originalRef?'Original ref '+r.originalRef:'',
     r.refundCoins||r.refundGems?'Applied to refund '+r.refundCoins+' coins · '+r.refundGems+' gems':'',
     r.requestedCoins!==r.coins||r.requestedGems!==r.gems?'Requested '+r.requestedCoins+' coins · '+r.requestedGems+' gems':'',(r.coins??0)+' coins · '+(r.gems??0)+' gems',
     r.reviewCoins||r.reviewGems?'Outside verified payout '+r.reviewCoins+' coins · '+r.reviewGems+' gems':'',
     r.waitingCoins||r.waitingGems?'Remaining '+r.waitingCoins+' coins · '+r.waitingGems+' gems':'',
     r.next?'Next check '+date(r.next):'',r.resolved?'Settled '+date(r.resolved):'',
     r.at?Math.max(0,Math.floor((Date.now()-r.at)/3600000))+'h ago':'',r.attempt?'Checks '+r.attempt:'',
     r.ref?'Ref '+r.ref:''].filter(Boolean).join(' · ')],
   ['Support history','Latest 10 decisions for this player.',ledger.cases,r=>'Revision '+r.revision+' · '+r.action]
 ];
 for(const [title,hint,rows,format] of sections){
   const a=add(results,'article','','wide'),list=add(a,'details','');
   add(list,'summary',title+' · '+rows.length);add(list,'small',hint);
   if(title==='Wallet events'){
     const open=rows.filter(r=>['Daily limit','Checking progress','Checking bonus','Needs review'].includes(r.state));
     const old=open.filter(r=>r.at&&Date.now()-r.at>=86400000);
     const recovered=rows.filter(r=>r.resolved&&r.at&&r.resolved>=r.at).map(r=>r.resolved-r.at).sort((a,b)=>a-b);
     const percentile=q=>recovered.length?Math.round(recovered[Math.ceil(q*recovered.length)-1]/60000)+' min':'—';
     add(a,'small',open.length+' pending · '+old.length+' over 24h · '+recovered.length+' resolved · Median '+percentile(.5)+' · P95 '+percentile(.95));
   }
   timeline(list,rows,format,title.toLowerCase())
 }
}
function showPlayer(results,p){
 const menu=add(results,'div','','wide quick');
 menu.setAttribute('role','group');menu.setAttribute('aria-label','Player details');
 const tabs=[];
 function group(label){
   const view=add(results,'div','','wide results');
   const btn=button(menu,label,()=>{
     for(const item of tabs){
       item.view.hidden=item.view!==view;
       item.btn.setAttribute('aria-pressed',String(item.view===view))
     }
   });
   tabs.push({view,btn});btn.setAttribute('aria-pressed',String(tabs.length===1));view.hidden=tabs.length>1;
   return view
 }
 const profile=group('Summary');
 const wallet=add(profile,'article','');
 add(wallet,'small','Cloud wallet','eyebrow');
 add(wallet,'h2',(p.coins??'—')+' coins · '+(p.gems??'—')+' gems');
 add(wallet,'p',p.companions.join(' · '));
 add(wallet,'p','Last successful wallet sync · '+(p.lastSync?date(p.lastSync):'Not recorded yet'));
 add(wallet,'p','Last attempt · '+(p.lastAttempt?date(p.lastAttempt):'Unknown')+' · Save version '+p.syncVersion,'compact');
 if(p.care?.pending)add(wallet,'p','Pending safety review. Open the support section.','danger');
 if(p.conflict)add(wallet,'p','Wallet conflict needs review before compensation.','danger');
 if(p.pending)add(wallet,'p','Pending purchases · '+(p.pending>20?'20+':p.pending));
 button(wallet,'Prepare support gift',()=>promotion(true,{audience:'support',emails:[p.email],recipientProof:p.proof}),'primary');
 if(p.care&&data.reasons)carePanel(group(p.care.caseType?'Open support case':'Support & safety'),p);
 if(data.analytics)showLedger(group('Transactions'),p.ledger);
 const progress=add(profile,'article','');
 add(progress,'h3','Cloud progress');
 add(progress,'p','Profile created · '+(p.created?date(p.created):'Unknown'));
 add(progress,'p','Level '+(p.level??'—')+' · '+(p.xp??'—')+' XP · '+(p.streak??'—')+' day streak');
 add(progress,'p',(p.correct??'—')+' correct · '+(p.solved??'—')+' solved · '+(p.inventorySize??'—')+' unlocks');
 const holds=add(profile,'article','');
 add(holds,'h3','Balance review');
 add(holds,'p','Held · '+(p.heldCoins??'—')+' coins · '+(p.heldGems??'—')+' gems');
 add(holds,'p','Refund debt · '+(p.debtCoins??'—')+' coins · '+(p.debtGems??'—')+' gems');
 add(holds,'small','Refund debt is included in holds. A dash means the value was not recorded.');
 const rewards=group('Rewards');
 const gifts=add(rewards,'article','');
 add(gifts,'h3','Unclaimed gifts');
 add(gifts,'small','Current offers only. Check for a pending gift before issuing compensation.');
 if(!p.missed.length)add(gifts,'p','No eligible unclaimed gifts found.');
 for(const g of p.missed)add(gifts,'p',g.id+' · expires '+date(g.expiresAt));
 const history=add(rewards,'article','','wide');add(history,'h3','Reward history');
 add(history,'small','Gift and code claims from the last 25 reward receipts.');
 if(!p.claims.length)add(history,'p','No matching receipts.');
 for(const r of p.claims){
   const line=add(history,'div','','ledger');
   add(line,'strong',r.kind);
   add(line,'span',[r.companion,r.coins?r.coins+' coins':'',r.gems?r.gems+' gems':''].filter(Boolean).join(' · ')||'Receipt recorded');
   add(line,'small',r.at?date(r.at):'Date unavailable')
 }
}
function cancelLaunch(i){
 const c=data.current,r=c.rows[i];
 if(r.mode!=='scheduled'||r.start<=Date.now())return;
 review('Cancel '+names[i]+'’s scheduled launch? Keep Coming soon at '+r.price+' coins. The launch pop-up and unlock window will no longer start automatically. Other companions stay unchanged.',
 {...c,rows:c.rows.map((v,j)=>j===i?{...v,mode:'soon',start:0,end:0}:v)})
}
async function operationsPanel(){
 const a=panel('Production health','Worker and database checks run on demand. Counts cover each full queue. Jobs can move between individual checks.');
 button(a,'Refresh health',()=>go(11));
 if(data.queues)button(a,'Investigate jobs',()=>go(18));
 const note=add(a,'p','Checking production…');note.setAttribute('role','status');
 try{
   const value=await request('operations');
   if(!a.isConnected)return;
   note.textContent='Worker responding · Database reachable · '+date(value.checkedAt)+(value.source?' · '+value.source:'');
   const health=add(grid,'article','','wide');
   add(health,'h3','Wallet sync failures');
   add(health,'p',value.failures.length?'Last server error · '+date(value.failures[0]):'No server errors recorded in the past 24 hours.');
   add(health,'small','Latest recorded failure per hour. Offline device errors are unavailable.');
   if(value.failures.length){const more=add(health,'details','');add(more,'summary','Show affected hours');for(const at of value.failures)add(more,'p',date(at))}
   for(const q of value.queues){
     const card=add(grid,'article','');
     add(card,'small',q.name,'eyebrow');if(q.unavailable){add(card,'h2','Unavailable','danger');continue}
     add(card,'h2',q.count+' queued');
     add(card,'p',q.due+' due · '+q.retries+' retried · '+q.review+' for review',q.review?'danger':'compact')
   }
   const reserve=add(grid,'article','','wide'),b=value.reserved;
   add(reserve,'h3','Campaign reservations · UTC day');
   add(reserve,'p',(b.grants??'—')+' / 10 campaigns · '+(b.coins??'—')+' / 1,000,000 coins · '+(b.gems??'—')+' / 50,000 gems');
   add(reserve,'small','Per-account gifts and codes use a campaign slot only. Currency totals include earlier reservations, direct grants, events and shared-budget offers.');
   const audit=add(grid,'article','','wide');add(audit,'h3','Recent admin activity');
   for(const e of data.activity)add(audit,'p',date(e.at)+' · '+e.action);
   if(!data.activity.length)add(audit,'p','No activity recorded.')
 }catch{note.textContent='Could not verify health. Refresh or check Worker logs.'}
}
async function appControls(){
 const a=panel('App controls','Changes affect all supported Play installs after Firebase refresh. Turning checkout off keeps purchase recovery available.');
 const note=add(a,'p','Checking Firebase and Worker readiness…');note.setAttribute('role','status');
 button(a,'Refresh status',()=>go(10));
 try{
   const result=await request('flags');
   if(!a.isConnected)return;
   note.textContent=result.disabled||'Only global defaults can be edited. Conditional rollouts stay in Firebase.';
   const choices={},labels={weekly:'Weekly leaderboard',league:'Potato League',checkout:'Store checkout'};
   for(const [k,title] of Object.entries(labels)){
     const card=add(grid,'article','');add(card,'h3',title);
     add(card,'p',result.ready[k]?'Worker prerequisite met':k==='checkout'?'Waiting for healthy Play notifications':'Worker launch setting is closed','compact');
     if(!result.values)continue;
     const label=add(card,'label','Firebase setting'),select=add(label,'select','');
     for(const value of ['Off','On'])select.add(new Option(value,value));
     select.value=result.values[k]?'On':'Off';
     if(!result.ready[k]&&!result.values[k])select.options[1].disabled=true;
     choices[k]=select
   }
   if(result.values)button(a,'Review changes',()=>{
     const values={},summary=[];
     for(const k of Object.keys(labels)){
       values[k]=choices[k].value==='On';
       if(values[k]!==result.values[k])summary.push(labels[k]+' → '+choices[k].value)
     }
     if(!summary.length){note.textContent='No changes selected.';return}
     if((values.league&&!values.weekly)||(values.weekly&&values.league!==result.ready.league)){
       note.textContent='Weekly must be enabled for Potato League. Match the league mode configured on the Worker.';return
     }
     review('All supported Play installs · '+summary.join(' · '),{etag:result.etag,values},'flags')
   },'primary')
 }catch{note.textContent='Controls locked. Check Firebase access and conditional rules. Refresh to confirm current values.'}
}

const icons=[
 'M12 3a4 4 0 1 0 .01 8A4 4 0 0 0 12 3M5 21v-3a7 5 0 0 1 14 0v3',
 'M4 5h16v16H4zM8 3v4m8-4v4M4 10h16',
 'M12 20V4m-7 7 7-7 7 7',
 'M8 6l-6 6 6 6m8-12 6 6-6 6',
 'M3 8h18v4H3zM5 12v9h14v-9M12 8v13m0-13C3 8 5-2 12 8c7-10 9 0 0 0',
 'M4 11a8 8 0 1 1 1 6M3 5v6h6m3-4v5l4 2',
 'M12 2l8 4v6q0 6-8 10-8-4-8-10V6zM9 12l2 2 4-5',
 'M5 3h10l4 4v14H5zM9 11h6m-6 5h6',
 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
 'M3 20a6 6 0 0 1 12 0m-6-16a4 4 0 1 0 .01 8A4 4 0 0 0 9 4M16 5a4 4 0 0 1 0 7m1 2q4 1 4 6',
 'M3 7h5m4 0h9M3 17h11m4 0h3M8 5h4v4H8zM14 15h4v4h-4z',
 'M2 12h5l3-8 4 16 3-8h5',
 'M5 21V4h8v2h7v10h-8v-2H5',
 'M12 3l10 18H2zM12 10v4m0 3v.1',
 'M4 9h6l10-5v15l-10-5H4zM7 14l2 6h3l-2-6',
 'M4 20V11m8 9V4m8 16V8',
 'M3 12a9 9 0 1 0 18 0 9 9 0 0 0-18 0m0 0h18M12 3q-8 9 0 18 8-9 0-18',
 'M4 4l16 16M4 20L20 4M4 9V4h5m6 0h5v5',
 'M16 16l5 5M3 10a7 7 0 1 0 14 0 7 7 0 1 0-14 0',
 'M7 4h10v6a5 5 0 0 1-10 0zM12 15v5m-4 0h8M7 6H3q0 6 5 6m9-6h4q0 6-5 6',
 'M3 5h17v15H3zM20 10h-7v5h7',
 'M12 2l3 7 7 1-5 5 1 7-6-4-6 4 1-7-5-5 7-1z'
];
function navIcon(item,i){
 const ns='http://www.w3.org/2000/svg',svg=document.createElementNS(ns,'svg'),p=document.createElementNS(ns,'path');
 svg.setAttribute('viewBox','0 0 24 24');svg.setAttribute('aria-hidden','true');p.setAttribute('d',icons[i]);
 p.setAttribute('stroke','currentColor');p.setAttribute('stroke-width','1.7');p.setAttribute('stroke-linejoin','round');p.setAttribute('stroke-linecap','round');p.setAttribute('fill','none');
 svg.append(p);item.prepend(svg);
}
document.addEventListener('keydown',e=>{
 if(!data||modal.open||e.isComposing||busy)return;
 if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k'){
   e.preventDefault();$('nav input').focus();$('nav input').select();
 }
});
function navigation(){
 const nav=$('nav');nav.classList.remove('searching');nav.scrollTop=0;
 const groups=[
   ['Home',[8,...(data.analytics?[15]:[])]],
   ['Players',[9,...(data.reasons?[12]:[]),...(data.privateRoster?[17]:[])]],
   ['Economy',[4,3,...(data.economy?[22,20]:[])]],['Game',[0,1,...(data.events?[21]:[]),...(data.season?[19]:[])]],['Publishing',[...(data.announcements?[14]:[]),2,7]],
   ['Platform',[10,11,...(data.queues?[18]:[]),...(data.analytics?[16]:[]),5]],['Security',[6,...(data.incident?[13]:[])]]
 ];
 const labels={22:'store checkout payments packs emergency pause prices rollback',0:'price launches schedule',3:'coupons reward',4:'campaign inbox',15:'compare totals snapshots analytics',16:'homepage edit proposal publish',20:'uncapped limits budget inventory',21:'daily events reward campaign',9:'account wallet payments devices testers support',11:'queue health jobs errors',12:'reports names safety',13:'incident pause stop',14:'messages home notice',6:'login passkey audit lock',10:'checkout leaderboard firebase',5:'restore revisions',17:'friends invite',18:'payments refunds retries pending deletion queue'};
 const search=add(nav,'input','');search.type='search';search.placeholder='Find a section';search.title='Search sections (Ctrl or ⌘ K)';search.autocomplete='off';
 search.setAttribute('aria-label','Find a section');
 const mobile=add(nav,'select','');mobile.setAttribute('aria-label','Dashboard section');
 const rows=groups.map(([title,ids])=>{
   const group=add(mobile,'optgroup','');group.label=title;
   const heading=add(nav,'small',title);
   const links=ids.map(i=>{
     const item=button(nav,tabs[i],()=>go(i));navIcon(item,i);if(i===tab)item.setAttribute('aria-current','page');
     item.setAttribute('aria-pressed',String(i===tab));
     group.append(new Option(tabs[i],String(i),false,i===tab));
     return {item,words:(title+' '+tabs[i]+' '+(labels[i]||'')).toLowerCase()}
   });
   return {heading,links}
 });
 mobile.value=String(tab);mobile.onchange=()=>go(+mobile.value);
 if(innerWidth>840){
   const selected=nav.querySelector('[aria-current="page"]');
   if(selected&&selected.offsetTop+selected.offsetHeight>nav.clientHeight)nav.scrollTop=selected.offsetTop-nav.clientHeight/2;
 }
 const empty=add(nav,'p','No matching section.','nav-empty');empty.hidden=true;
 search.oninput=()=>{
   const q=search.value.toLowerCase().trim();
   nav.classList.toggle('searching',!!q);
   for(const group of rows){
     for(const link of group.links)link.item.hidden=!link.words.includes(q);
     group.heading.hidden=group.links.every(l=>l.item.hidden)
   }
   empty.hidden=rows.some(g=>!g.heading.hidden)
 };
 search.onkeydown=e=>{
   if(e.key==='Enter'){e.preventDefault();nav.querySelector('button:not([hidden])')?.click()}
   if(e.key==='Escape'){search.value='';search.oninput()}
 };
}
function render(){
 grid.classList.remove('compact-list');tools.replaceChildren();
 const c=data.current;names=c.rows.map(r=>data.labels?.[r.id]||r.id.replace('mascot_','').split('_').map(word=>word.charAt(0).toUpperCase()+word.slice(1)).join(' '));grid.replaceChildren();$('nav').replaceChildren();
 navigation();
 $('#workspace h1').textContent=tabs[tab];$('#hint').textContent=(location.hostname||'Preview')+' · '+Intl.DateTimeFormat().resolvedOptions().timeZone+' · Revision '+c.version;
 if(data.economy&&tab===22){storePanel()}else if(data.events&&tab===21){eventPanel()}else if(data.economy&&tab===20){economyPanel()}else if(data.season&&tab===19){leaguePanel()}else if(data.queues&&tab===18){queuePanel()}else if(data.privateRoster&&tab===17){privateRivals()}else if(data.analytics&&(tab===15||tab===16)){insightPanel(tab===16)}else if(tab===14&&data.announcements){noticePanel(c)}else if(tab===13&&data.incident){incidentPanel()}else if(tab===12&&data.reasons){moderation()}else if(tab===9){players()}else if(tab===10){appControls()}else if(tab===11){operationsPanel()}else if(tab===8){today(c)}else if(tab===7){legalPanel()}else if(tab===1){calendar()}else if(tab===0){
 const list=c.rows.map((r,i)=>({r,i}));
 for(const {r,i} of list){

 const a=add(grid,'article',''),state=launchState(r);a.dataset.state=state;
 Object.assign(a.dataset,{name:names[i],search:(names[i]+' '+r.id).toLowerCase(),coins:r.price,start:r.start||0,end:r.mode==='scheduled'?r.end:0});
 add(a,'b',state.toUpperCase(),state);add(a,'h3',names[i]);add(a,'p',summary(r,i).split(' · ').slice(1).join(' · '));
 if(r.mode==='legacy')add(a,'p','30 days per player · owners keep gear','compact');
 const row=add(a,'div','','row');button(row,'Manage',()=>edit(i,r),'primary');
 if(r.mode==='scheduled'&&r.start>Date.now())button(row,'Cancel launch, keep teaser',()=>cancelLaunch(i));
 if(state==='live'||state==='soon')button(row,'Hide now',()=>review('Stop new unlocks for '+names[i]+'? Existing owners keep access.',{...c,rows:c.rows.map(x=>x===r?{...r,mode:'hidden'}:x)}),'danger')
 }

 filterCards("Search companions",["live","soon","hidden","ended"])
 }else if(tab===2){
 const a=add(grid,'article',''),u=c.update||{};add(a,'p','Supported from Play build 56 (1.1.45). Set a target only after it is available to all intended players.');
 add(a,'h3',u.title||'Using Firebase defaults');add(a,'p',u.message||'Show a dismissible Google Play reminder to older builds with dashboard support.');
 if(u.targetCode>1)add(a,'p','Below build '+u.targetCode+' · every '+u.reminderHours+' hours');
 button(a,'Set reminder',()=>{openForm('Play update reminder',()=>{
 const update={title:t.value,message:m.value,targetCode:+n.value,reminderHours:+h.value};
 review('Play builds 56 through '+(+n.value-1)+' · '+h.value+'h\\n'+t.value+'\\n'+m.value,{...c,update})});
 const n=input('Published Play version code',u.targetCode>1?u.targetCode:'','number',57,2100000000),t=input('Title',u.title||'Update available','text',0,60),m=input('Message',u.message||'','text',0,240),h=input('Remind after hours',u.reminderHours||24,'number',24,720)},'primary');
 button(a,'Turn off',()=>review('Suppress the Play update reminder.',{...c,update:{targetCode:1,title:'Off',message:'Off',reminderHours:24}}))
 }else if(tab<=4){
 const gift=tab===4;if(gift)button(tools,'Support gift',()=>promotion(true,{audience:'support'}));button(tools,gift?'Create gift':'Create code',()=>promotion(gift),'primary');
 for(const o of data.offers.filter(o=>o.kind===(gift?'gift':'code'))){
 const a=add(grid,'article','');const status=stateOf(o);a.dataset.state=status;
 Object.assign(a.dataset,{name:o.id,search:[o.id,o.title,o.audience,o.itemId].join(' ').toLowerCase(),cap:o.maxClaims?'capped':'uncapped',limit:o.maxClaims||0,coins:o.coins||0,gems:o.gems||0,start:o.startsAt||0,end:o.enabled?o.expiresAt:0});add(a,'b',status.toUpperCase(),status);add(a,'h3',o.id);add(a,'p',o.coins+' coins · '+o.gems+' gems'+(o.title?' · '+o.title:''));add(a,'p',!o.enabled?'Stopped':date(o.startsAt)+' → '+date(o.expiresAt));
 add(a,'p',audiences[o.audience||'all'],'compact');if(o.itemId)add(a,'b','Permanent item · '+(giftItems[o.itemId]||data.labels[o.itemId]||o.itemId));
 const info=add(a,'p',o.maxClaims?'Up to '+o.maxClaims+' claims':'Uncapped · once per eligible account','compact');info.setAttribute('role','status');
 button(a,'Check status',()=>verifyCampaign(o.kind,o.id,info));
 button(a,"Duplicate",()=>promotion(gift,{...o,id:"",startsAt:Date.now(),expiresAt:Date.now()+7*86400000}));if(o.series)add(a,'p','Managed in Reward events · '+o.series);else if(o.enabled)button(a,'Stop',()=>review('Stop '+o.id+'? Previous claims are final.',{kind:o.kind,id:o.id,stop:true},'offer'),'danger')
 }
 filterCards("Search campaigns",["live","scheduled","ended","stopped"])
 }else if(tab===6){
 const keys=add(grid,'article','');add(keys,'h3','Administrator passkeys');
 add(keys,'p','Keep a second key on a separate device or hardware security key. Use a different key to remove one.');
 for(const key of data.keys){
  add(keys,'p','Key …'+key.id.slice(-8)+' · '+date(key.created));
  if(data.keys.length>1)button(keys,'Remove …'+key.id.slice(-8),()=>control('remove','Remove key …'+key.id.slice(-8)+'? Verify with a different key.',{id:key.id}),'danger')
 }
 if(data.keys.length<5)button(keys,'Add backup passkey',()=>control('add','Verify an existing key, then create a backup on a different authenticator.'),'primary');
 const access=add(grid,'article','');add(access,'h3','Session controls');add(access,'p','Only one session can be active. Signing in again replaces it.');
 button(access,'Revoke session',()=>control('revoke','End the active session now?'));
 button(access,'Lock dashboard',()=>control('lock','Block all dashboard access until you unlock it in the Firestore console. Player services will continue.'),'danger');
 const integrity=add(grid,'article','');
 add(integrity,'h3','Activity verification');
 add(integrity,'p','Check the most recent 30 linked records. Save the checkpoint separately for comparison. Older unlinked entries are excluded.');
 const result=add(integrity,'p','','checkpoint');result.setAttribute('role','status');
 if(data.archive)button(integrity,'Verify and archive checkpoint',async()=>{
   if(busy)return;busy=true;
   try{
     const r=await approve('admin/archive',{});
     if(integrity.isConnected&&session)result.textContent='Archived through '+r.sequence+' · '+r.digest+(r.remaining?' · '+r.remaining+' remaining. Verify again to continue.':' · Up to date at verification.');
   }catch{result.textContent='Checkpoint not confirmed. Check archive access and investigate missing or altered activity.'}
   finally{busy=false}
 });
 button(integrity,'Verify recent records',async()=>{
   result.textContent='Checking…';
   try{
     const checkpoint=await request('config?audit=1');
     if(!integrity.isConnected)return;
     result.textContent=checkpoint.count?checkpoint.count+' verified · Sequence '+checkpoint.sequence+' · '+checkpoint.digest:'No linked records yet.'
   }catch{result.textContent='Could not verify history. Check access and compare with an independent checkpoint.'}
 });
 const log=add(grid,'article','','wide');add(log,'h3','Recent activity');
 timeline(log,data.activity,e=>e.action+(e.key?' · …'+e.key:''),'activity');
 }else{
 add(grid,'article','Last ten configurations. Restoring changes schedules, prices and update prompts only. Gifts and codes are separate.');
 for(const v of data.history){const a=add(grid,'article','');add(a,'h3','Revision '+v.version);add(a,'p',v.at?date(v.at):'Original defaults');const changes=v.rows.map((r,i)=>({r,i})).filter(({r,i})=>summary(r,i)!==summary(c.rows[i],i));
  for(const {r,i} of changes){
    const change=summary(c.rows[i],i)+' → '+summary(r,i);
    add(a,'p',change,'compact');
    button(a,'Restore only '+names[i],()=>review(change+'\\nOther launches and update prompts stay unchanged.',{...c,rows:c.rows.map((x,j)=>i===j?r:x)}))
  }
  if(JSON.stringify(c.update)!==JSON.stringify(v.update))add(a,'p','Update reminder will change to '+(v.update?.title||'Firebase defaults'));
  button(a,'Review full restore',()=>review(v.rows.map(summary).join('\\n')+'\\nReminder: '+(v.update?.title||'Firebase defaults'),{...v}))}
 }
}
let auth,timer,idleTimer,session='',first=false,lastTouch=0;
function resetIdle(){
 clearTimeout(idleTimer);
 idleTimer=setTimeout(()=>leave('Idle session closed.'),900000);
}
async function leave(message){
 try{if(session)await request('security',{op:'logout'})}
 catch{message='Signed out locally. Server logout could not be confirmed.'}
 await clearSession(message)
}
async function pass(options,create){
 const credential=create?
   await navigator.credentials.create({publicKey:PublicKeyCredential.parseCreationOptionsFromJSON(options)}):
   await navigator.credentials.get({publicKey:PublicKeyCredential.parseRequestOptionsFromJSON(options)});
 return credential.toJSON()
}
async function approve(action,body){
 const start={op:'begin',action,body};
 const {options}=await request('security',start);
 const response=await pass(options,false);
 return request(action.startsWith('admin/')?action.slice(6):'security',{...start,op:'finish',response});
}
async function enroll(options,secret){
 const response=await pass(options,true);
 await request('security',{op:'finish',action:'enroll',response,secret});
}
function control(action,summary,body){
 openForm('Security confirmation',async()=>{
  busy=true;$('#ok').disabled=true;
  try{
   const result=await approve(action,body);
   if(action==='add')await enroll(result.options);
   modal.close();
   if(action==='lock'||action==='revoke')await clearSession('Dashboard session closed.');
   else await load()
  }finally{busy=false;$('#ok').disabled=false}
 },'Verify passkey');
 add(fields,'pre',summary)
}
for(const type of ['pointerdown','keydown','scroll'])addEventListener(type,e=>{
 if(!session||!e.isTrusted)return;
 resetIdle();
 if(Date.now()-lastTouch>60000){lastTouch=Date.now();request('security',{op:'touch'}).catch(()=>{})}
},{passive:true});
function showFactor(enrollFirst){
 first=enrollFirst;
 $('#seed').hidden=!first;
 $('#secret').disabled=!first;
 $('#secret').value='';
 $('#key').textContent=first?'Create administrator passkey':'Verify passkey';
}
$('#key').onclick=async()=>{
 $('#key').disabled=true;
 try{
  if(first){
   const secret=$('#secret').value;$('#secret').value='';
   const result=await request('security',{op:'begin',action:'enroll',secret});
   await enroll(result.options,secret);
   showFactor(false);
   $('#message').textContent='Passkey registered. Verify it to open the dashboard.';
  }else{
   const result=await approve('login');
   session=result.token;lastTouch=Date.now();resetIdle();await load()
  }
 }catch(e){if(auth.currentUser)$('#message').textContent=e.adminFailure?e.message:'Verification did not finish. Try again with a registered key.'}
 finally{$('#key').disabled=false}
};
const config=/*FIREBASE*/null;
async function clearSession(message){
 browse.clear();session='';clearTimeout(idleTimer);showFactor(false);$('#factor').hidden=true;$('#google').hidden=false;
 clearTimeout(timer);data=null;tools.replaceChildren();tab=0;modal.close();fields.replaceChildren();form.onsubmit=null;
 grid.replaceChildren();$('nav').replaceChildren();$('#note').textContent='';
 $('#workspace').hidden=true;$('#logout').hidden=true;$('#login').hidden=false;
 $('#message').textContent=message;
 if(auth)await auth.signOut();
}
async function startLogin(){
 const google=$('#google');
 try{
  if(!window.PublicKeyCredential?.parseCreationOptionsFromJSON||!PublicKeyCredential.prototype.toJSON){
   $('#message').textContent='Use an updated browser with passkey support.';return
  }
  const {initializeApp}=await import('https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js');
  const sdk=await import('https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js');
  auth=sdk.initializeAuth(initializeApp(config),{persistence:sdk.inMemoryPersistence,popupRedirectResolver:sdk.browserPopupRedirectResolver});
  const provider=new sdk.GoogleAuthProvider();
  provider.setCustomParameters({prompt:'select_account'});
  $('#logout').onclick=()=>leave('Signed out.');
  google.onclick=async()=>{
   google.disabled=true;$('#message').textContent='Waiting for Google…';
   let signedIn=false;
   try{
    await sdk.signInWithPopup(auth,provider);
    signedIn=true;
    timer=setTimeout(()=>clearSession('Session expired. Sign in again.'),1800000);
    const status=await request('security',{op:'status'});
    first=status.first;$('#google').hidden=true;$('#factor').hidden=false;$('#logout').hidden=false;
    showFactor(first);
    $('#message').textContent=first?'Enter the one-time setup secret from your password manager.':'Use your device lock or security key.';
   }catch(e){
    const message=e?.adminFailure?e.message:
      signedIn?'Google sign-in completed. Could not finish the administrator check. Retry or check the network.':
      e?.code==='auth/popup-blocked'?'Allow pop-ups for this dashboard and try again.':
      e?.code==='auth/popup-closed-by-user'?'Google sign-in window closed. Try again.':
      e?.code==='auth/unauthorized-domain'?'Check this hostname in Firebase Authentication authorized domains.':
      e?.code==='auth/network-request-failed'?'Google sign-in could not reach Firebase. Check the connection.':
      'Google sign-in failed. Check the Firebase sign-in settings.';
    if(auth.currentUser)await clearSession(message);
    else $('#message').textContent=message;
   }
   finally{google.disabled=false}
  };
  google.disabled=false;$('#message').textContent='';
  addEventListener('pagehide',()=>clearSession('Sign in again.'));
 }catch{$('#message').textContent='Sign-in unavailable. Check the Firebase web configuration and reload.'}
}
startLogin()
</script></html>`
