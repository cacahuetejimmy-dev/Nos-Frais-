const C="nos-frais-v72";
const FILES=["./","index.html","manifest.webmanifest","icon-192.png","icon-512.png","icon-a-180.png","icon-a-192.png","icon-a-512.png","icon-p-180.png","icon-p-192.png","icon-p-512.png","voiture.png","voiture-hayon.png","voiture-roue1.png","voiture-roue2.png"];
self.addEventListener("install",e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(FILES)));self.skipWaiting()});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C).map(x=>caches.delete(x)))));self.clients.claim()});
// Réseau d'abord (toujours la dernière version), cache seulement hors connexion
self.addEventListener("fetch",e=>{const u=new URL(e.request.url);if(e.request.method!=="GET"||u.origin!==location.origin)return;
  e.respondWith(fetch(e.request,{cache:"no-cache"}).then(res=>{if(res.ok){const cp=res.clone();caches.open(C).then(c=>c.put(e.request,cp))}return res}).catch(()=>caches.match(e.request).then(r=>r||caches.match("index.html"))))});
