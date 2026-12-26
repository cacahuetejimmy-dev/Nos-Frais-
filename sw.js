// À CHANGER à chaque mise en ligne (avec « Version de l'appli » dans index.html) : c'est ce qui prévient les téléphones.
const C="nos-frais-v81";
// Gros fichiers et polices : gardés d'une version à l'autre (changer le nom si ces fichiers changent)
const KEEP="nos-frais-fixe-1";
const FILES=["./","qr.js","manifest.webmanifest","icon-192.png","icon-512.png","icon-a-180.png","icon-a-192.png","icon-a-512.png","icon-p-180.png","icon-p-192.png","icon-p-512.png"];
const CSS_WAIT=1500; // attente maximum de la feuille de polices, seulement tant qu'elle n'est pas encore gardée

self.addEventListener("install",e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(FILES.map(f=>new Request(f,{cache:"no-cache"})))));self.skipWaiting()});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!==KEEP).map(x=>caches.delete(x)))).then(()=>self.clients.claim()))});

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
