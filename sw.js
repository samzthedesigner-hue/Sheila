const CACHE="other-side-pwa-v10";
const ASSET_CACHE="other-side-3d-assets-v1";
const FILES=["./","./index.html","./style.css","./game.js","./manifest.webmanifest","./icon.svg"];
self.addEventListener("install",event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(FILES)).then(()=>self.skipWaiting())));
self.addEventListener("activate",event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key=>key!==CACHE&&key!==ASSET_CACHE).map(key=>caches.delete(key)))).then(()=>self.clients.claim())));
self.addEventListener("fetch",event=>{
 const request=event.request;
 if(request.method!=="GET")return;
 const url=new URL(request.url);
 if(url.origin===self.location.origin&&url.pathname==="/api/character"){
  event.respondWith(caches.open(ASSET_CACHE).then(async cache=>{
   const cached=await cache.match(request);
   if(cached)return cached;
   try{
    const response=await fetch(request);
    if(response.ok&&response.headers.get("content-type")?.includes("model/gltf-binary")){
     const copy=response.clone();
     const head=new Uint8Array(await copy.clone().arrayBuffer().slice(0,4));
     if(head[0]===103&&head[1]===108&&head[2]===84&&head[3]===70)await cache.put(request,response.clone());
    }
    return response;
   }catch(error){return cached||Promise.reject(error);}
  }));
  return;
 }
 if(url.origin!==self.location.origin){
  if(url.hostname==="cdn.jsdelivr.net"||url.hostname==="mint.gg"){
   event.respondWith(caches.open(ASSET_CACHE).then(async cache=>{
    const cached=await cache.match(request);
    if(cached)return cached;
    try{const response=await fetch(request);if(response.ok&&response.type!=="opaque")await cache.put(request,response.clone());return response;}
    catch(error){return cached||Promise.reject(error);}
   }));
  }
  return;
 }
 event.respondWith(caches.match(request).then(hit=>hit||fetch(request).then(response=>{
  if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(request,copy));}
  return response;
 }).catch(()=>caches.match("./index.html"))));
});