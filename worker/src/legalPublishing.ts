import type { FirestoreTx, FirestoreRestClient } from "./firestoreRest";

// Initial editor copies from the reviewed website. Only a verified publish writes a public document.
export const original = {
  "privacy": {
    "document": "potato-math-privacy-v1",
    "revision": 2026122602,
    "date": "December 26, 2026",
    "sections": [
      {
        "title": "Your choices",
        "body": "RuN labs, based in India, provides Potato Math for Android (com.byrj.potato and com.byrj.potato.dev). You can practise maths, play offline games and track progress without signing in. Cloud backup, competitive play, purchases and crash reporting are optional. Availability varies by version, region and invitation.\n\nEven as a guest, an online device can check features through Firebase Remote Config and fetch this notice when you open it. Firebase Installations uses an installation ID. Firebase Remote Config also collects country code, language, time zone, system and app details to deliver configuration. Your country may be inferred from your IP address. Google and Cloudflare may process IP addresses, device and app information to deliver and secure these requests. Policy checks do not send your practice history or account details."
      },
      {
        "title": "Progress on this device",
        "body": "Potato Math stores your nickname, preferences, scores, accuracy, speed, saved mistakes, fact mastery, training sessions, missions, quests, streaks, balances, companion bonds and unlocks in app storage. Clear app storage in Android Settings or uninstall to remove local progress. This does not delete your cloud account. Other people using the same installation may see local progress and settings."
      },
      {
        "title": "Accounts and cloud backup",
        "body": "If you sign in with Google or email and password, Firebase Authentication handles sign-in. We use your email address, provider and Firebase user ID to manage your account. Google sign-in may provide a profile name. Potato Math displays your chosen nickname, which can be synced with your game progress. You can use the default nickname instead of entering a name. We keep a hash of an installation key with your account ID, session number and sign-in time to manage the active device.\n\nCloud Firestore and our Cloudflare Workers API store or process synced progress, including training history, answers saved for review, XP, wallet transactions, receipts, rewards and unlocks. We use these records to restore progress, verify results and prevent duplicate credits. We keep your cloud profile and backups while your account is active."
      },
      {
        "title": "Weekly dashboards, League and Private Rivals",
        "body": "Your personal practice statistics are separate from shared rankings. Ranked sprints use question IDs, answers and response times. The weekly leaderboard shows an alias, division, XP and pace. If you join Potato League, group members can see your league nickname, companion, score, pace and champion status. Verified practice can count toward weekly XP. Test groups may include simulated competitors. Leaving removes your current entry. We keep tier, streak and up to 12 recent results until account deletion. Weekly leaderboard archives are pruned after 30 days.\n\nIn Private Rivals, we use account links, friend codes, requests, nicknames, block and mute settings, activity, game settings, answers, timing and scores to run matches. Accepted friends can see the first word of your in-app nickname, friend code, companion, approximate online status, scores and answer counts. Individual answers are private. You can review up to 12 recent duels within 30 days. Removing or blocking a friend clears shared match history. Expired records are removed periodically.\n\nOnly add people you know. Choosing Report and block sends the current visible name or a request marker, mode and time to our moderation team under the reported account. We keep one unresolved item per mode for review. Moderators can hide names across both modes. League blocks use random references and hide names both ways. We clear reports on review or account deletion. Block settings last until you unblock or delete your account."
      },
      {
        "title": "Store, purchases and refunds",
        "body": "The Store uses balances and owned items to show what you can unlock. Signed-in purchases and redemptions can update your cloud wallet and inventory. Paid coin and gem packs require sign-in. Google Play processes payments. We do not receive card or bank details. We send Play a hashed account identifier for new orders. Older orders may use a Firebase ID. Our server verifies product, quantity, purchase token, order ID, account and payment status with Play to deliver purchases, prevent fraud and apply refunds.\n\nWe keep raw purchase tokens for pending orders and delivery or refund retries. We keep receipts and purchase token hashes to prevent duplicate credits. After deletion we remove user and order IDs from retained purchase records. We retain those limited records and settlement markers for duplicate prevention and refund checks without a fixed expiry."
      },
      {
        "title": "Reminders, invitations and audio",
        "body": "You can enable daily reminders and, where available, private game invitations. For invitations we associate a Firebase Cloud Messaging token with the active installation. Turning alerts off in Rivals removes the server registration. We periodically clear registrations inactive for 30 days. Android notification settings control delivery on this device.\n\nAudio Drill sends generated questions to your Android text-to-speech engine. The app does not record your microphone. Vibration provides optional feedback. If you choose to share results, the receiving app handles the content you select."
      },
      {
        "title": "Crash reports and service logs",
        "body": "Share crash reports is off by default. Firebase Crashlytics saves reports locally. If enabled in Settings, saved reports can be sent to Google on a later app start, including reports saved before you opted in. This setting applies to everyone using this installation. Turning it off requests deletion of pending local reports on the next start. It cannot recall uploads already queued or sent.\n\nReports help diagnose crashes, freezes, local saves, sync, account recovery and Rivals problems. They may contain stack traces, exception messages, device and app details and installation identifiers. We do not add your account ID, nickname or answers to reports. Firebase starts removing crash traces and associated identifiers after 90 days.\n\nSeparately, Cloudflare processes operational logs to detect outages, slow requests, failed jobs, reward issues and purchase errors. Our monitoring events use categories, outcomes, status codes, timings and retry ranges. We omit player IDs, purchase tokens and answers from these events. Workers Logs retention is limited by Cloudflare to at most seven days. GitHub Actions checks service health and aggregate alert thresholds without publishing individual event data."
      },
      {
        "title": "Deleting your account",
        "body": "Choose Settings → Account → Delete cloud account, or email support@potatomath.net from your registered address, even if you uninstalled the app. We verify ownership before acting. See https://potatomath.net/delete-account for instructions.\n\nOnce the service accepts deletion, it locks your account. Cloudflare Workers remove your sign-in, cloud progress, backups, wallet history, device lock, leaderboard entries, League membership, Rivals relationships and matches, reports under your account and invitation registration. Cleanup includes a 65-minute safety period for sign-in tokens. It can take longer if a service is unavailable or a step needs to be retried.\n\nIf you see an error, cannot confirm your request or still see account data after seven days, email support@potatomath.net with the request date. We can check the status and follow up. Never send a password or verification code. Applicable legal deadlines still apply.\n\nDeletion does not remove local copies you keep, results shared elsewhere, Google Play’s order history or the limited records described in sections 5 and 7. Installation IDs have a separate lifecycle. Firebase may take up to 180 days to remove deleted authentication records from live and backup systems."
      },
      {
        "title": "Teenagers and families",
        "body": "Potato Math is intended for teenagers aged 13 and older and adults. Local rules may require a parent or guardian’s permission for some features. If you need permission, ask before signing up, sharing information or buying anything. Use a nickname that does not identify you. Keep contact details out of your profile.\n\nParents can use Google Play purchase controls and Family Link. If you believe a child shared personal information without the required permission, email support@potatomath.net so we can investigate and arrange removal where appropriate."
      },
      {
        "title": "How we use and protect data",
        "body": "RuN labs is responsible for the processing described here. We use data to provide the services you request, fulfil orders, meet legal obligations and pursue legitimate interests such as service reliability, fair play, security and fraud prevention where permitted. We rely on consent where required, including for optional crash reporting. You can withdraw it in Settings without affecting earlier lawful processing.\n\nWe use encrypted connections and access controls. We do not sell personal information or use third-party advertising networks. Google Firebase, Google Play and Cloudflare process information for the services described above. Data may be processed in India and other countries where these providers operate. International transfers are subject to applicable safeguards. Contact us for information about safeguards that apply to you.\n\nWe may disclose limited information when legally required. We may retain specific records for a binding tax, security or preservation obligation, or where necessary to resolve a dispute. The applicable legal period or the duration of the claim determines how long this takes. This does not require keeping a complete player profile."
      },
      {
        "title": "Your rights and updates",
        "body": "Email support@potatomath.net for help with privacy, deletion, purchases or a complaint. Depending on your location, you may request access, a portable copy, correction or deletion, object to processing, ask us to restrict it or complain to your local data protection authority. We may need to verify your identity. We use your message and related records to handle your request and keep them as needed to resolve it and meet legal obligations.\n\nWe publish dated revisions at https://potatomath.net/privacy-policy. Compatible versions check for updates when you open this policy and keep a copy for offline reading. Older versions may show the policy supplied with the app. A policy update does not grant consent. Where required, we will give additional notice or ask permission before a change takes effect."
      }
    ]
  },
  "terms": {
    "document": "potato-math-terms-v1",
    "revision": 2026122602,
    "date": "December 26, 2026",
    "sections": [
      {
        "title": "Acceptance & scope",
        "body": "These Terms of Service govern your use of the Potato Math Android application (com.byrj.potato and com.byrj.potato.dev), provided by RuN labs. By installing or using Potato Math, or by creating or signing into an optional cloud account, you agree to these Terms and our Privacy Policy. If you do not agree, please do not use the app."
      },
      {
        "title": "License & acceptable use",
        "body": "RuN labs grants you a personal, non-exclusive, non-transferable, revocable license to use Potato Math for non-commercial mental math practice and gameplay. You agree not to reverse engineer or tamper with the app, Firestore rules, or API endpoints; automate or forge gameplay sessions, currency events, purchase tokens, or leaderboard scores; or use offensive or misleading names. Do not impersonate others, harass or threaten players, use hateful or sexual names, disclose private contact details, abuse invitations or interfere with fair play. We may hide names or restrict access for abuse. Use in-app reporting where available or email support@potatomath.net for help or an appeal."
      },
      {
        "title": "Optional cloud accounts",
        "body": "Core practice drills, quest chapters, arcade games, and companion unlocks work offline without an account. If you choose to create an account or sign in (via Email/Password or Google Sign-In) for Cloud Backup, Weekly Global League leaderboards, or in-app purchases, you are responsible for keeping your login credentials secure and for activity under your account."
      },
      {
        "title": "Virtual currency & digital items",
        "body": "Spark Coins, Spark Gems, companions, coats, hats, visual effects, titles, streak freezes, and prestige stars are virtual in-app items licensed solely for use inside Potato Math. They have no real-world monetary value, cannot be redeemed for cash, and cannot be sold, traded, or transferred between different accounts."
      },
      {
        "title": "In-app purchases, refunds & chargebacks",
        "body": "Optional Gem and Coin packs are offered through Google Play Billing and are subject to Google Play’s Terms of Service and refund policies. Sign-in is required before purchasing so verified packs can be credited and restored safely. Consumable packs are delivered after server verification with Google Play. We deduct the currency from a canceled, voided or refunded pack only if it was credited. If you already spent it, future rewards in that currency first cover the shortfall. You can keep practicing and sync earned rewards to cover the difference. No new purchase is required."
      },
      {
        "title": "Fair play, wallet verification & leaderboards",
        "body": "To keep cloud sync and Weekly Global League leaderboards fair, ranked challenges are graded server-side and offline currency events are validated against official reward catalogs and session records. If automated checks detect tampered requests, duplicate claims, or implausible solve rates, affected rewards or scores may be held, adjusted, or rejected, and repeated abuse may result in cloud access suspension."
      },
      {
        "title": "Availability & account deletion",
        "body": "To request deletion, choose Delete cloud account in Settings or email support@potatomath.net. Account access is locked on acceptance. Cleanup can require retries. If you see an error or need help, contact us. See https://potatomath.net/delete-account for instructions and the Privacy Policy for retention exceptions. While offline features stay available without internet, online features depend on Google Firebase, Cloudflare Workers, and Google Play, and may undergo maintenance, rate limits, or updates."
      },
      {
        "title": "Disclaimer & limitation of liability",
        "body": "Potato Math is provided 'as is' and 'as available' for educational practice and entertainment. To the fullest extent permitted by applicable law, RuN labs disclaims implied warranties and is not liable for indirect or consequential damages, lost offline progress due to device loss, or exam outcomes."
      },
      {
        "title": "Updates & contact",
        "body": "We may update these Terms as Potato Math evolves by revising the 'Last updated' date and publishing the updated text in the app, on https://potatomath.net/terms.html, and on GitHub. For questions about these Terms, purchases, or account support, email support@potatomath.net."
      }
    ]
  }
};
type Kind = keyof typeof original;
const size=(value:unknown)=>new TextEncoder().encode(JSON.stringify(value)).length;
function kindOf(value:unknown):Kind {
  if(value!=="privacy" && value!=="terms")throw Error("Document");
  return value;
}
export function sectionsOf(kind:Kind,rows:unknown){
  if(!Array.isArray(rows)||rows.length<(kind==="privacy"?11:9)||rows.length>40)throw Error("Sections");
  const sections=rows.map(({title,body})=>{
    if(typeof title!=="string"||typeof body!=="string"||!title.trim()||!body.trim()||
       title.length>140||body.length>8000||/[<>\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(title+body))throw Error("Plain text");
    return {title,body};
  });
  if(kind==="terms" && sections.some(s=>s.body.trimEnd().endsWith(":")))throw Error("Incomplete section");
  const text=sections.map(s=>s.body).join("\n");
  const required=["support@potatomath.net"];
  if(kind==="privacy")required.push("Delete cloud account","Rivals","Google Play","https://potatomath.net/delete-account","https://potatomath.net/privacy-policy");
  if(required.some(term=>!text.includes(term))||size(sections)>64000)throw Error("Document requirements");
  return sections;
}
export async function readEditor(db:FirestoreRestClient,raw:unknown){
  const kind=kindOf(raw);
  const [live,draft,history]=await Promise.all([db.getDoc("legal_live/"+kind),db.getDoc("legal_drafts/"+kind),
    db.queryCollection("legal_live/"+kind+"/history",[],5,undefined,["revision"])]);
  return {live:live.data()||original[kind],draft:draft.data()||null,history:history.map(x=>x.data())};
}
export async function writeDocument(tx:FirestoreTx,b:any,now=new Date()){
  const kind=kindOf(b.kind);
  const path="legal_live/"+kind,draftPath="legal_drafts/"+kind;
  const [doc,saved]=await tx.getAll(path,draftPath);
  const live=doc.data()||original[kind],version=Number(saved.data()?.version||0);
  if(b.base!==live.revision||b.version!==version)throw Error("Conflict");
  const next={version:version+1};
  if(b.operation==="discard"){tx.set(draftPath,next);return next;}
  const sections=sectionsOf(kind,b.sections);
  if(b.operation==="draft"){
    tx.set(draftPath,{...next,sections,at:now.getTime()});
    return next;
  }
  if(b.operation!=="publish")throw Error("Operation");
  const day=Number(now.toISOString().slice(0,10).replaceAll("-",""))*100;
  const revision=Math.max(day+1,Number(live.revision)+1);
  if(revision>=day+100)throw Error("Revision");
  const date=now.toLocaleDateString("en-US",{month:"long",day:"numeric",year:"numeric",timeZone:"UTC"});
  tx.create(path+"/history/"+live.revision,{...live});
  tx.set(path,{document:original[kind].document,revision,date,sections});
  tx.set(draftPath,next);
  return {revision};
}
export async function publicDocument(db:FirestoreRestClient,kind:Kind){
  const data=(await db.getDoc("legal_live/"+kind)).data();
  if(!data)return new Response(null,{status:404});
  return Response.json({document:original[kind].document,revision:data.revision,date:data.date,sections:sectionsOf(kind,data.sections)},
    {headers:{"Cache-Control":"public, max-age=60","X-Content-Type-Options":"nosniff"}});
}
