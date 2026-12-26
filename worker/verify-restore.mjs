// Run in a trusted recovery environment with a temporary read-only Google token.
// Never log the reference, credentials, project names, raw fields or document IDs.
import {createHash} from 'node:crypto';
import {readFile,writeFile} from 'node:fs/promises';
import {pathToFileURL} from 'node:url';
import {deepStrictEqual} from 'node:assert';

const paths=['live_config/companions','live_config/emergency','live_config/issuance_limits','admin_security/activity_head'];
function normalize(value){
  if(Array.isArray(value))return value.map(normalize);
  if(value&&typeof value==='object')return Object.fromEntries(Object.keys(value).sort().map(k=>[k,normalize(value[k])]));
  return value;
}
export async function capture(project,database,token){
  if(!/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(project)||!/^([a-z][a-z0-9-]{2,61}[a-z0-9]|\(default\))$/.test(database)||!token)throw Error('Configuration');
  const root='projects/'+project+'/databases/'+database+'/documents/';
  const names=paths.map(path=>root+path);
  const res=await fetch('https://firestore.googleapis.com/v1/'+root.slice(0,-1)+':batchGet',{
    method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},
    redirect:'manual',signal:AbortSignal.timeout(15000),body:JSON.stringify({documents:names})});
  if(!res.ok)throw Error('Read failed');
  const rows=await res.json();
  if(!Array.isArray(rows)||rows.length!==paths.length)throw Error('Incomplete');
  const hashes=names.map((name,i)=>{
    const row=rows.find(r=>r.found?.name===name||r.missing===name);
    if(!row)throw Error('Incomplete');
    if(row.missing===name&&i!==0&&i!==3)return null;
    if(!row.found?.fields||!Object.keys(row.found.fields).length)throw Error('Missing controls');
    return createHash('sha256').update(JSON.stringify(normalize(row.found.fields))).digest('hex');
  });
  return {version:1,project,database,hashes};
}
export function compare(reference,restored){
  if(reference.project===restored.project&&reference.database===restored.database)throw Error('Same database');
  deepStrictEqual(reference.version,restored.version);
  deepStrictEqual(reference.hashes,restored.hashes);
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  try{
    const [, ,mode,file]=process.argv;
    if(!['capture','verify'].includes(mode)||!file)throw Error('Arguments');
    const {CHECK_PROJECT,CHECK_DATABASE,CHECK_READ_TOKEN}=process.env;
    const state=await capture(CHECK_PROJECT,CHECK_DATABASE,CHECK_READ_TOKEN);
    if(mode==='capture')await writeFile(file,JSON.stringify(state),{flag:'wx',mode:0o600});
    else compare(JSON.parse(await readFile(file,'utf8')),state);
    console.log(mode==='capture'?'Reference recorded.':'Restored control documents match the reference.');
  }catch{console.error('Control verification failed. Check access, reference, restore target and snapshot time.');process.exitCode=1}
}
