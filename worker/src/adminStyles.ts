export const adminStyles = `
:root{--ink:#172f35;--muted:#536970;--teal:#006c5b;--line:#d9e4e2;--paper:white;--wash:#f1f6f5;--soft:#e1f4ed;--rose:#ab2944;--shadow:0 3px 12px #102e3206}
*{box-sizing:border-box} [hidden],.tools:empty,#note:empty{display:none!important}
body{margin:0;background:var(--wash);color:var(--ink);font:15px/1.55 system-ui,sans-serif;font-variant-numeric:tabular-nums}
header{display:flex;align-items:center;flex-wrap:wrap;gap:14px;padding:14px max(4vw,calc((100vw - 1420px)/2));background:var(--paper);border-bottom:1px solid var(--line)}
header strong{display:flex;align-items:center;gap:10px;letter-spacing:-.6px;font-size:19px}
header strong:before{content:'×';background:#ffce73;color:#533612;border-radius:55% 45% 50% 38%;transform:rotate(-12deg);width:34px;line-height:34px;text-align:center;font-size:23px}
header small{margin-right:auto;letter-spacing:1px;font-weight:700}header #logout{margin-left:auto}
main{padding:26px clamp(14px,3vw,38px);margin:auto;max-width:1496px}
#login{max-width:560px;margin:8vh auto}#login article{border-top:4px solid var(--teal);padding:clamp(20px,4vw,38px)}
h1,h2,h3,p{margin:0 0 10px}h1,h2,h3{line-height:1.25;text-wrap:balance}h1{letter-spacing:-1.2px;font-size:clamp(26px,3vw,34px)}
h2{font-size:22px;letter-spacing:-.55px}h3{font-size:18px;letter-spacing:-.3px}
p,small{color:var(--muted)}small,.compact,#hint{font-size:13px}a{color:var(--teal);text-underline-offset:3px}
button,input,select,textarea{max-width:100%;min-width:0;min-height:44px;background:var(--paper);border:1px solid #c9d8d6;border-radius:10px;color:inherit;font:inherit;padding:10px 14px}
button{cursor:pointer;font-size:14px;font-weight:650;line-height:1.35;overflow-wrap:anywhere}
button:disabled{opacity:.55;cursor:wait}button:enabled:hover{border-color:var(--teal);box-shadow:0 2px 8px #153d3914}
button.primary,button[aria-pressed=true]{background:var(--teal);border-color:var(--teal);color:white}
button.primary:enabled:hover{background:#005445}button+button{margin:3px 0 0 4px}
input,select,textarea{width:100%;display:block;margin-top:5px;font-weight:400;font-size:16px}
textarea{resize:vertical}label{display:block;font-weight:630;margin-bottom:14px}
:focus-visible{outline:3px solid #2484ce;outline-offset:2px}
#workspace:not([hidden]){display:grid;grid-template-columns:236px minmax(0,1fr);column-gap:clamp(20px,3vw,42px);align-items:start}
#workspace>*{grid-column:2;min-width:0}
#workspace nav{background:#113338;border-radius:20px;grid-column:1;grid-row:1/12;position:sticky;top:16px;max-height:calc(100dvh - 32px);overflow:auto;scrollbar-width:thin;scrollbar-color:#648284 transparent;display:grid;grid-template-columns:minmax(0,1fr);padding:14px;gap:2px}
nav input{margin:0 0 6px;font-size:14px}
@media(min-width:841px){nav input{position:sticky;top:0;z-index:1;box-shadow:0 -14px 0 12px #113338,0 5px 0 2px #113338}}
meter{width:min(100%,116px);height:16px}.tools>.compact{flex-basis:100%}
nav button{display:flex;align-items:center;gap:10px;background:transparent;border:0;color:#e2eeec;text-align:left;font-weight:520;min-height:39px;padding:9px 12px}
nav button+button,.row button,.quick button,.tools button,.metrics button,.days button{margin:0}
nav button[aria-pressed=true]{background:#c4f2df;color:#104337;font-weight:750}
nav button:not([aria-pressed=true]):hover{background:#25494e}
nav svg{width:18px;height:18px;flex:none}nav select{display:none}
nav small,.eyebrow{display:block;letter-spacing:1.4px;font-size:11px;font-weight:750;text-transform:uppercase;margin:0 0 10px}
nav small{color:#a0c1c2;margin:15px 12px 4px}nav p{color:#e2eeec}
#hint{margin-bottom:22px}#note,#error:not(:empty),.preview,pre{background:var(--soft);padding:14px;border-radius:12px;margin-bottom:14px;color:var(--teal);overflow-wrap:anywhere}
#error:not(:empty){background:#fff0f2;color:var(--rose)}
section,.results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,305px),1fr));gap:16px}
.wide{grid-column:1/-1}.results>*{min-width:0}
article,dialog{background:var(--paper);border:1px solid var(--line);border-radius:17px;box-shadow:var(--shadow);padding:21px;min-width:0;overflow-wrap:anywhere}
article>h3{margin-top:4px}article>a{display:block;margin:10px 0}
article b{display:inline-block;padding:4px 10px;border-radius:8px;background:var(--wash);margin-bottom:12px;font-size:12px;letter-spacing:.45px}
.live{color:#00624b;background:#d8f6e9}.soon{color:#855000;background:#fff0c9}
.ended,.stopped{color:#723f2b;background:#ffefe8}.scheduled{color:#2f5093;background:#e7eeff}
.danger{color:var(--rose)}button.danger:hover{background:#fff2f5;border-color:var(--rose)}
.hero{background:radial-gradient(circle at 95% -25%,#34786d 0%,transparent 55%),#13363b;color:white;padding:clamp(18px,3vw,30px)}
.hero h2{font-size:clamp(22px,2.5vw,28px);max-width:40ch}.hero p,.hero small{color:#d0e8e4}
.hero button{color:#163e3d}.hero .row{margin-top:16px}.hero .primary{color:#183e38;background:#a4f0d3;border-color:#a4f0d3}.hero .primary:hover:enabled{background:#d3faeb}
.metrics{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px}
.metrics button{text-align:left;padding:17px;border-radius:15px;border-color:var(--line);color:var(--muted)}
.metrics strong{display:block;font-size:32px;color:var(--teal);letter-spacing:-1px;margin-bottom:4px}
.row,.quick,.tools,.lookup,.ledger{display:flex;flex-wrap:wrap;align-items:center;gap:9px}
.tools{margin:0 0 15px}.tools input,.tools select{margin:0;flex:1 1 142px;font-size:14px;width:auto}
.tools input{flex:2 1 190px}.tools small{min-width:76px}.tools button{margin:0}
.quick{padding:0}.quick button{flex:auto}.lookup label{flex:1 1 230px;min-width:0}
.ledger,.agenda{padding:13px 0;border-top:1px solid var(--line)}.ledger{justify-content:space-between}.ledger span{flex:1 1 220px}
.agenda strong{display:block}.agenda p{margin:5px 0}.checkpoint{font:13px/1.6 monospace;user-select:all}
.days{display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:5px;margin:18px 0;text-align:center}
.days button{position:relative;padding:8px 0}.days .marked:after{content:"";background:currentColor;position:absolute;bottom:3px;left:48%;border-radius:50%;width:5px;height:5px}
.days [aria-current]{border:2px solid var(--teal)}
dialog{width:min(660px,95vw);max-height:90dvh;color:inherit;padding:clamp(14px,3vw,28px);box-shadow:0 24px 95px #0b252552}
dialog::backdrop{background:#09252bb5}form>.row{position:sticky;bottom:0;background:var(--paper);padding:12px 0 0;border-top:1px solid var(--line);justify-content:flex-end}
.store-controls input[type=checkbox]{display:inline-block;width:22px;height:22px;min-height:0;vertical-align:middle;margin:0 8px;accent-color:#00785c}
.store-controls label{display:block;margin:12px 0}
.store-controls legend{max-width:100%;overflow-wrap:anywhere;font-weight:700}
.store-controls input[type=datetime-local]{min-width:0;max-width:100%;box-sizing:border-box;padding-inline:4px}
fieldset{min-width:0;border:1px solid var(--line);border-radius:14px;margin:14px 0;padding:14px}
legend,summary{font-weight:700}details{margin:10px 0}summary{cursor:pointer;padding:7px 0}pre,.preview{white-space:pre-wrap;font:inherit}
section.compact-list{grid-template-columns:minmax(0,1fr);gap:8px}
.compact-list article[data-state]{display:flex;flex-wrap:wrap;align-items:center;gap:9px;padding:14px 18px}
.compact-list article[data-state]>*{margin:0}.compact-list article[data-state] h3{flex:1 1 140px}
.compact-list article[data-state] p{font-size:13px;flex:1 1 150px}
@media(max-width:960px){.metrics{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:840px){
 #workspace:not([hidden]){display:block}#workspace nav{position:static;max-height:none;padding:8px;margin-bottom:18px;gap:6px;border-radius:14px}
 nav select{display:block;margin:0;font-weight:600}nav input{margin:0;font-size:16px}
 #workspace nav:not(.searching)>button,#workspace nav:not(.searching)>small{display:none}
 #workspace nav.searching{max-height:52vh;overflow:auto}
}
@media(max-width:520px){
 header{padding:12px;gap:6px}header strong{font-size:16px}header small{display:none}
 main{padding:14px}article{padding:15px}.days{gap:3px}.days small{font-size:11px}
 button{padding:10px}.metrics{gap:8px}.metrics button{padding:12px}.metrics strong{font-size:27px}
 .tools input,.tools select{font-size:16px}.tools input{flex-basis:100%}.lookup button{width:100%}
 .row{gap:6px}.row button{max-width:100%}dialog{max-width:96vw}
}
`;
