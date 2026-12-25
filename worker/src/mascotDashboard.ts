export const dashboard = `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Potato Math · Operations</title>
<style nonce="NONCE">
*{box-sizing:border-box}body{background:#f4f6fa;color:#1a2741;font:16px/1.5 system-ui;margin:0}
header{background:#172441;color:white;padding:20px 5%;display:flex;justify-content:space-between;flex-wrap:wrap}
main{max-width:1090px;margin:auto;padding:24px}nav,.row{display:flex;gap:10px;flex-wrap:wrap;align-items:center}
button,input,select,textarea{font:inherit;color:inherit;padding:11px 15px;border:1px solid #cad2dd;border-radius:12px;background:white}
button{font-weight:600;cursor:pointer}button:hover{border-color:#4741c7}button:disabled{opacity:.5}
.primary,[aria-pressed=true]{background:#413aba;color:white;border-color:transparent}
.danger{color:#ab2243}section{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(295px,100%),1fr));gap:16px}
article,dialog{border:1px solid #dde2ee;border-radius:20px;padding:22px;background:white;box-shadow:0 4px 12px #13234707}
h1,h2,h3,p{margin:0 0 12px}h1{margin-top:26px;font-size:30px}h2{font-size:22px}p,small{color:#536078}
article b{display:inline-block;padding:4px 11px;border-radius:20px;background:#eef1f7;margin-bottom:10px;font-size:14px}
.live{color:#00664c;background:#daf8ef}.soon{background:#fff0ce;color:#804307}
dialog{width:min(510px,95vw);max-height:90dvh;color:inherit}dialog::backdrop{background:#11193696}
label{display:block;margin-bottom:14px;font-weight:600}input,select,textarea{display:block;width:100%;margin-top:5px;font-weight:400}
#note{margin:12px 0;color:#842745}pre{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit;background:#f1f4fb;padding:14px;border-radius:14px}
a{color:inherit}button:focus-visible{outline:3px solid #e39113}
</style>
<header><strong>Potato Math　 /　 Operations</strong><button hidden id="logout" class="primary">Sign out</button></header>
<main id="login"><article><small>PRIVATE WORKSPACE</small><h1>Manage Potato Math</h1><p>Use your approved Google account. For security, sessions end after 30 minutes.</p><button id="google" class="primary" disabled>Continue with Google</button><p role="status" id="message">Preparing secure sign-in…</p></article></main>
<main hidden id="workspace"><nav></nav><div id="note" role="status"></div><h1>Loading…</h1><p id="hint"></p><section></section></main>
<dialog><form><h2></h2><div id="fields"></div><p id="error" role="alert"></p><div class="row"><button type="button" id="cancel">Cancel</button><button class="primary" id="ok">Review</button></div></form></dialog>
<script nonce="NONCE">
const $=s=>document.querySelector(s), modal=$('dialog'),form=$('form'),fields=$('#fields'),grid=$('section');
const names=['Freya','Rio','Ella','Aurelia','Wukong','Akari','Rei','Vespa'],tabs=['Companions','Calendar','Update prompt','Redeem codes','Gifts','History'];
const date=n=>new Date(n).toLocaleString(),iso=n=>new Date(n-new Date(n).getTimezoneOffset()*60000).toISOString().slice(0,16);
let data,tab=0,busy=false;
function add(parent,tag,label,cls=''){const el=document.createElement(tag);el.textContent=label;el.className=cls;parent.append(el);return el}
function button(parent,label,fn,cls){const el=add(parent,'button',label,cls);el.type='button';el.onclick=fn;return el}
async function request(path,body){
 if(!auth?.currentUser)throw Error('Sign in again.');
 const token=await auth.currentUser.getIdToken();
 const options=body?{method:'POST',headers:{'Content-Type':'application/json','X-Publish':'reviewed'},body:JSON.stringify(body),redirect:'error'}:{redirect:'error'};
 const r=await fetch('/admin/'+path,{...options,credentials:'omit',cache:'no-store',
   headers:{...options.headers,Authorization:'Bearer '+token}});
 if(r.status===403){await clearSession('Access denied or session expired. Sign in with the approved account.');throw Error('Access denied.');}
 if(!r.ok)throw Error(r.status===409?'Someone saved changes. Reload before editing.':'Could not save or load. Check your access, dates and unique campaign ID. Reload to verify.');
 return r.json()
}
async function load(){
 try{
  const result=await request('config');
  if(!auth.currentUser)return;
  data=result;render();$('#login').hidden=true;$('#workspace').hidden=false;$('#logout').hidden=false
 }catch(e){if(auth.currentUser)await clearSession('Unable to load the dashboard. Try again.');}
}
function openForm(title,submit,ok='Review'){
 fields.replaceChildren();$('h2').textContent=title;$('#error').textContent='';$('#ok').textContent=ok;
 form.onsubmit=async e=>{e.preventDefault();if(busy)return;try{await submit()}catch(e){$('#error').textContent=e.message}};
 if(!modal.open)modal.showModal();modal.scrollTop=0
}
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
 try{await request(path,body);modal.close();$('#note').textContent='Saved. Online apps refresh shortly.';await load()}
 finally{busy=false;$('#ok').disabled=false;$('#cancel').disabled=false}
 },'Confirm and publish');
 add(fields,'pre',summary);if(back)button(fields,'Edit draft',back)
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
 review('Before: '+summary(old,i)+'\\nAfter: '+summary(next,i)+'\\nOwners keep all wardrobe access.',{...c,rows},'config',()=>edit(i,next))
 });
 const mode=input('Visibility',i?['hidden','soon','scheduled']:['legacy','hidden','soon','scheduled'],'select');mode.value=r.mode;
 const price=input('Price in coins',r.price,'number',1);
 const start=input('Start · local time',iso(r.start||Date.now()),'datetime-local'),end=input('End · local time',iso(r.end||Date.now()+30*86400000),'datetime-local');
 mode.onchange=()=>{for(const f of [start,end])f.parentNode.hidden=f.disabled=mode.value!=='scheduled'};mode.onchange();
 add(fields,'p','Scheduled launches show a teaser before the start, then open Studio, gear and Store themes. Hidden stops new unlocks. Legacy keeps Freya’s original window.')
}
function promotion(gift,draft={}){
 openForm(gift?'Gift for all synced accounts':'New redeem code',()=>{
 const body={kind:gift?'gift':'code',id:id.value.trim().toUpperCase(),coins:+coins.value,gems:+gems.value,startsAt:new Date(start.value).getTime(),expiresAt:new Date(end.value).getTime(),...(gift?{title:title.value,message:message.value}:{maxClaims:+limit.value})};
 if(!body.coins&&!body.gems||body.expiresAt<=body.startsAt||body.expiresAt<=Date.now()||body.expiresAt-body.startsAt>90*86400000)throw Error('Set a reward and valid dates up to 90 days.');
 review(body.id+' · '+(gift?'All accounts, once per account\\n'+body.title+'\\n'+body.message:body.maxClaims+' total claims, once per account')+'\\n'+body.coins+' coins + '+body.gems+' gems each\\n'+date(body.startsAt)+' → '+date(body.expiresAt)+'\\nClaimed rewards cannot be recalled.',body,'offer',()=>promotion(gift,body))
 });
 const id=input(gift?'Unique gift ID':'Code · 4–24 letters, digits or hyphens',draft.id||'');id.pattern='[a-zA-Z0-9-]{4,24}';
 const title=gift&&input('Title',draft.title||'','text',0,80),message=gift&&input('Message',draft.message||'','text',0,400),limit=!gift&&input('Total claim limit',draft.maxClaims||100,'number',1,1000000);
 const coins=input('Coins',draft.coins||0,'number'),gems=input('Gems',draft.gems||0,'number',0,9999),start=input('Starts · local',iso(draft.startsAt||Date.now()),'datetime-local'),end=input('Expires · local',iso(draft.expiresAt||Date.now()+7*86400000),'datetime-local')
}
function render(){
 const c=data.current;grid.replaceChildren();$('nav').replaceChildren();
 tabs.forEach((t,i)=>button($('nav'),t,()=>{tab=i;render()}).setAttribute('aria-pressed',String(i===tab)));
 $('h1').textContent=tabs[tab];$('#hint').textContent='Revision '+c.version+' · '+Intl.DateTimeFormat().resolvedOptions().timeZone+' · Dashboard changes require confirmation.';
 if(tab<=1){
 const list=c.rows.map((r,i)=>({r,i}));if(tab)list.sort((a,b)=>a.r.start-b.r.start);
 for(const {r,i} of list){
 if(tab&&r.mode!=='scheduled')continue;
 const a=add(grid,'article',''),state=r.mode==='scheduled'?Date.now()<r.start?'soon':Date.now()<r.end?'live':'ended':r.mode==='legacy'?'live':r.mode;
 add(a,'b',state.toUpperCase(),state);add(a,'h3',names[i]);add(a,'p',summary(r,i).split(' · ').slice(1).join(' · '));
 const row=add(a,'div','','row');button(row,'Manage',()=>edit(i,r),'primary');
 if(state==='live'||state==='soon')button(row,'Hide now',()=>review('Stop new unlocks for '+names[i]+'? Existing owners keep access.',{...c,rows:c.rows.map(x=>x===r?{...r,mode:'hidden'}:x)}),'danger')
 }
 if(!grid.children.length)add(grid,'article','No scheduled events. Choose Manage under Companions to schedule one.')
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
 const gift=tab===4;button(grid,gift?'Create gift for everyone':'Create code',()=>promotion(gift),'primary');
 for(const o of data.offers.filter(o=>o.kind===(gift?'gift':'code'))){
 const a=add(grid,'article','');add(a,'h3',o.id);add(a,'p',o.coins+' coins · '+o.gems+' gems · '+(o.title||o.maxClaims+' claims'));add(a,'p',!o.enabled?'Stopped':date(o.startsAt)+' → '+date(o.expiresAt));
 if(o.enabled)button(a,'Stop',()=>review('Stop '+o.id+'? Previous claims are final.',{kind:o.kind,id:o.id,stop:true},'offer'),'danger')
 }
 }else{
 add(grid,'article','Last ten configurations. Restoring changes schedules, prices and update prompts only. Gifts and codes are separate.');
 for(const v of data.history){const a=add(grid,'article','');add(a,'h3','Revision '+v.version);add(a,'p',v.at?date(v.at):'Original defaults');button(a,'Review restore',()=>review(v.rows.map(summary).join('\\n')+'\\nReminder: '+(v.update?.title||'Firebase defaults'),{...v}))}
 }
}
let auth, timer;
const config=/*FIREBASE*/null;
async function clearSession(message){
 clearTimeout(timer);data=null;tab=0;modal.close();fields.replaceChildren();form.onsubmit=null;
 grid.replaceChildren();$('nav').replaceChildren();$('#note').textContent='';
 $('#workspace').hidden=true;$('#logout').hidden=true;$('#login').hidden=false;
 $('#message').textContent=message;
 if(auth)await auth.signOut();
}
async function startLogin(){
 const google=$('#google');
 try{
  const {initializeApp}=await import('https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js');
  const sdk=await import('https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js');
  auth=sdk.initializeAuth(initializeApp(config),{persistence:sdk.inMemoryPersistence,popupRedirectResolver:sdk.browserPopupRedirectResolver});
  const provider=new sdk.GoogleAuthProvider();
  provider.setCustomParameters({prompt:'select_account'});
  $('#logout').onclick=()=>clearSession('Signed out.');
  google.onclick=async()=>{
   google.disabled=true;$('#message').textContent='Waiting for Google…';
   try{
    await sdk.signInWithPopup(auth,provider);
    timer=setTimeout(()=>clearSession('Session expired. Sign in again.'),1800000);
    await load();
   }catch{await clearSession('Sign-in did not finish. Allow pop-ups and try again.')}
   finally{google.disabled=false}
  };
  google.disabled=false;$('#message').textContent='';
  addEventListener('pagehide',()=>clearSession('Sign in again.'));
 }catch{$('#message').textContent='Sign-in unavailable. Check the Firebase web configuration and reload.'}
}
startLogin()
</script></html>`
