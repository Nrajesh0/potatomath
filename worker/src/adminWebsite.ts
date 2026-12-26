// Only five fixed plain-text regions of the existing homepage can be proposed.
const root="https://api.github.com/repos/Nrajesh0/potatomath-website";
const content="/contents/public/index.html";
const fields=[
  ["Page title","<title>","</title>",100],
  ["Search description",'<meta name="description" content="','" />',240],
  ["Headline","<h1>",' <span class="shimmer-text">',90],
  ["Highlighted words",'<span class="shimmer-text">','</span></h1>',90],
  ["Introduction",'<p class="hero-sub">',"</p>",400]
] as const;
const entities:Record<string,string>={"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"};
function transform(html:string,values?:unknown){
  if(values!==undefined&&(!Array.isArray(values)||values.length!==fields.length))throw Error("Conflict");
  const rows=fields.map(([label,start,end,max],i)=>{
    const offset=html.indexOf(start),left=offset+start.length,right=html.indexOf(end,left);
    if(offset<0||right<left||html.lastIndexOf(start)!==offset)throw Error("Conflict");
    const raw=html.slice(left,right);
    if(/[<>"]|&(?!amp;|lt;|gt;|quot;)/.test(raw))throw Error("Conflict");
    const value=raw.replaceAll("&lt;","<").replaceAll("&gt;",">").replaceAll("&quot;",'"').replaceAll("&amp;","&");
    if(Array.isArray(values)){
      const next=values[i];
      if(typeof next!=="string"||!next.trim()||next!==next.trim()||next.length>max||/[\u0000-\u001f\u202a-\u202e\u2066-\u2069]/.test(next))throw Error("Conflict");
      html=html.slice(0,left)+next.replace(/[&<>"]/g,(c:string)=>entities[c])+html.slice(right);
    }
    return {label,value,max};
  });
  return {html,rows};
}
function encode(text:string){
  let bytes="";
  for(const n of new TextEncoder().encode(text))bytes+=String.fromCharCode(n);
  return btoa(bytes);
}
const sha=(v:unknown)=>typeof v==="string"&&/^[0-9a-f]{40}$/.test(v);
export async function websiteProposal(token:string,b:any){
  async function github(path:string,method="GET",body?:unknown){
    const response=await fetch(root+path,{method,redirect:"manual",signal:AbortSignal.timeout(9000),
      headers:{Authorization:"Bearer "+token,"User-Agent":"Potato-Math-Owner",Accept:"application/vnd.github+json","Content-Type":"application/json"},
      body:body?JSON.stringify(body):undefined});
    if(!response.ok)throw Error("Website");
    return response.json<any>();
  }
  if(!token||!["read","propose"].includes(b?.action))throw Error("Conflict");
  const base=(await github("/git/ref/heads/main")).object?.sha;
  if(!sha(base)||b.action==="propose"&&base!==b.base)throw Error("Conflict");
  const file=await github(content+"?ref="+base);
  if(!sha(file.sha)||file.encoding!=="base64"||typeof file.content!=="string"||file.content.length>400000)throw Error("Website");
  const html=new TextDecoder().decode(Uint8Array.from(atob(file.content),c=>c.charCodeAt(0)));
  if(encode(html)!==file.content.replace(/\s+/g,""))throw Error("Website");
  if(b.action==="read")return {base,rows:transform(html).rows};
  const next=transform(html,b.values).html;
  if(next===html||!Array.isArray(b.values)||typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw Error("Conflict");
  const branch="codex/homepage-"+b.operation;
  await github("/git/refs","POST",{ref:"refs/heads/"+branch,sha:base});
  await github(content,"PUT",{message:"Update homepage copy for review",branch,sha:file.sha,content:encode(next)});
  const pr=await github("/pulls","POST",{base:"main",head:branch,draft:true,title:"Review Potato Math homepage copy",
    body:"Prepared through the owner dashboard. Verify the text, search metadata and website build before publishing."});
  if(!Number.isSafeInteger(pr.number)||pr.number<1)throw Error("Website");
  return {number:pr.number};
}
