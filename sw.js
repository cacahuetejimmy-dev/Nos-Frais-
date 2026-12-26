// À CHANGER à chaque mise en ligne (avec « Version de l'appli » dans index.html) : c'est ce qui prévient les téléphones.
const C="nos-frais-v84";
// Gros fichiers et polices : gardés d'une version à l'autre (changer le nom si ces fichiers changent)
const KEEP="nos-frais-fixe-1";
const MEMOS="nos-frais-memos"; // mémos en attente et adresse de l'espace commun, écrits par index.html
const FILES=["./","qr.js","manifest.webmanifest","icon-192.png","icon-512.png","icon-a-180.png","icon-a-192.png","icon-a-512.png","icon-p-180.png","icon-p-192.png","icon-p-512.png"];
const CSS_WAIT=1500; // attente maximum de la feuille de polices, seulement tant qu'elle n'est pas encore gardée

self.addEventListener("install",e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(FILES.map(f=>new Request(f,{cache:"no-cache"})))));self.skipWaiting()});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!==KEEP&&x!==MEMOS).map(x=>caches.delete(x)))).then(()=>self.clients.claim()))});

async function save(name,key,res){if(res.ok&&!res.redirected){try{await (await caches.open(name)).put(key,res.clone())}catch(e){}}return res}

// Le téléphone d'abord : l'appli s'ouvre sans attendre le réseau.
self.addEventListener("fetch",e=>{
  const r=e.request,u=new URL(r.url);if(r.method!=="GET")return;
  if(u.origin==="https://fonts.googleapis.com"||u.origin==="https://fonts.gstatic.com"){e.respondWith(font(e,u));return}
  if(u.origin!==location.origin)return;
  const root=new URL("./",self.registration.scope),page=u.pathname===root.pathname||u.pathname===root.pathname+"index.html";
  if(page){
    // La page gardée tout de suite, puis rafraîchie en arrière-plan pour la prochaine ouverture
    const net=fetch(root.href,{cache:"no-cache"}).then(res=>save(C,root.href,res));
    e.waitUntil(net.catch(()=>{}));
    e.respondWith(caches.open(C).then(c=>c.match(root.href)).then(hit=>hit||net));
    return;
  }
  const name=/\/ocr\/|\/jsqr\.js$/.test(u.pathname)?KEEP:C;
  e.respondWith(caches.open(name).then(c=>c.match(r)).then(hit=>hit||fetch(r,{cache:"no-cache"}).then(res=>save(name,r,res))));
});

async function font(e,u){
  const hit=await (await caches.open(KEEP)).match(u.href);if(hit)return hit;
  const net=fetch(u.href,{mode:"cors",credentials:"omit"}).then(res=>save(KEEP,u.href,res));
  if(u.hostname!=="fonts.googleapis.com")return net;
  // Cette feuille bloque l'affichage : au-delà du délai, on affiche avec les polices du téléphone
  e.waitUntil(net.catch(()=>{}));
  const none=()=>new Response("",{headers:{"Content-Type":"text/css"}});
  return Promise.race([net.catch(none),new Promise(ok=>setTimeout(()=>ok(none()),CSS_WAIT))]);
}

// Alerte reçue appli fermée : elle arrive sans texte, on demande à l'espace commun ce qui est nouveau.
// Une alerte doit toujours s'afficher, même sans réseau, sinon l'iPhone retire l'autorisation.
self.addEventListener("push",e=>{e.waitUntil(news().catch(()=>null).then(n=>self.registration.showNotification("Notre budget",{body:n||"Du nouveau dans vos mémos",icon:"icon-192.png",badge:"icon-192.png",tag:"memo",renotify:true})))});
async function news(){
  const q=await (await caches.open(MEMOS)).match("qui");if(!q)return null;const s=await q.json();
  const h={"Content-Type":"application/json",apikey:s.k};if(/^eyJ/.test(s.k))h.Authorization="Bearer "+s.k;
  const ac=new AbortController(),t=setTimeout(()=>ac.abort(),5000);
  const r=await fetch(s.u.replace(/\/+$/,"")+"/rest/v1/rpc/nf_memo_list",{method:"POST",headers:h,body:JSON.stringify({p_foyer:s.f}),signal:ac.signal});clearTimeout(t);
  if(!r.ok)return null;const l=await r.json(),m=l.find(x=>x.dev!==s.dev&&!x.ecoute);
  if(m)return (m.auteur||"Votre partenaire")+" vous a laissé un mémo vocal ("+m.duree+" s)";
  const a=l.find(x=>x.dev===s.dev&&x.reponse);return a?(a.reponse_par||"Votre partenaire")+" a répondu : "+a.reponse:null;
}
self.addEventListener("notificationclick",e=>{e.notification.close();e.waitUntil(self.clients.matchAll({type:"window",includeUncontrolled:true}).then(l=>l.length?l[0].focus():self.clients.openWindow("./#frigo")))});
