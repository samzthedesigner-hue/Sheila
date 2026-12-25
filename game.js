import * as THREE from "https://cdn.jsdelivr.net/npm/three@0.180.0/build/three.module.js";
import { GLTFLoader } from "https://cdn.jsdelivr.net/npm/three@0.180.0/examples/jsm/loaders/GLTFLoader.js";
import { clone as cloneSkinned } from "https://cdn.jsdelivr.net/npm/three@0.180.0/examples/jsm/utils/SkeletonUtils.js";

(()=>{
"use strict";
const $=id=>document.getElementById(id),canvas=$("world");
const status=$("objective");
let renderer,scene,camera,clock=new THREE.Clock(),paused=true,modelReady=false,assetFailed=false,raf=0;
const state={x:0,z:0,stamina:100,condition:100,cash:8500,injury:0,day:1,objective:0,enemy:{x:2.5,z:-5,hp:100,stun:0,attack:0},friend:{x:-4,z:-10,met:false}};
const input={x:0,y:0};let keys={},gameTime=16.67,toastTimer=0;
const actors={};const mixers=[];const saveKey="other-side-save-v2";
const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
function msg(t){$("toast").textContent=t;$("toast").classList.add("show");clearTimeout(toastTimer);toastTimer=setTimeout(()=>$("toast").classList.remove("show"),2400);}
function save(){try{localStorage.setItem(saveKey,JSON.stringify({x:state.x,z:state.z,cash:state.cash,injury:state.injury,objective:state.objective,day:state.day}));}catch{}}
function load(){try{const s=JSON.parse(localStorage.getItem(saveKey)||"null");if(s){state.x=s.x||0;state.z=s.z||0;state.cash=s.cash??8500;state.injury=s.injury||0;state.objective=s.objective||0;state.day=s.day||1;}}catch{}}
load();
function mat(color,rough=.8,metal=0){return new THREE.MeshStandardMaterial({color,roughness:rough,metalness:metal});}
const M={asphalt:mat("#343b3c"),concrete:mat("#aaa69a"),sand:mat("#b8a58a"),cream:mat("#d3c2a4"),white:mat("#d6d1c5"),terracotta:mat("#9b624b"),blue:mat("#71858a"),glass:new THREE.MeshStandardMaterial({color:"#38545a",roughness:.24,metalness:.25}),dark:mat("#263033"),roof:mat("#554d43"),leaf:mat("#48644a"),trunk:mat("#594634"),gold:mat("#c49a5d"),paint:mat("#526a68"),tyre:mat("#17191a",.95),rubber:mat("#242728")};
function box(parent,w,h,d,material,x=0,y=0,z=0){const o=new THREE.Mesh(new THREE.BoxGeometry(w,h,d),material);o.position.set(x,y,z);o.castShadow=true;o.receiveShadow=true;parent.add(o);return o;}
function cylinder(parent,r1,r2,h,material,x,y,z,segments=12){const o=new THREE.Mesh(new THREE.CylinderGeometry(r1,r2,h,segments),material);o.position.set(x,y,z);o.castShadow=true;parent.add(o);return o;}
function plane(parent,w,h,material,x,y,z,rx=0){const o=new THREE.Mesh(new THREE.PlaneGeometry(w,h),material);o.position.set(x,y,z);o.rotation.x=rx;parent.add(o);return o;}
function makeBuilding(x,z,w,d,h,wall,seed){
 const g=new THREE.Group();g.position.set(x,0,z);scene.add(g);
 box(g,w,h,d,wall,0,h/2,0);box(g,w+.18,.24,d+.18,M.roof,0,h+.12,0);
 // Roof parapet, water tank and rooftop service details
 for(const side of [-1,1])box(g,w+.22,.42,.12,M.concrete,0,h+.38,side*d/2);
 box(g,.95,.9,.95,M.dark,w*.22,h+.72,-d*.18);
 cylinder(g,.36,.36,.82,M.blue,-w*.22,h+.63,-d*.2,12);
 box(g,w+.12,.16,d+.12,M.concrete,0,.12,0);
 const floors=Math.max(1,Math.floor((h-1)/2.5)),cols=Math.max(2,Math.floor(w/1.45));
 for(let f=0;f<floors;f++){const yy=1.35+f*2.35;if(yy>h-1)continue;
 for(let c=0;c<cols;c++){const xx=-w/2+.65+c*(w-1.3)/(cols-1);
 box(g,.72,1.05,.045,M.glass,xx,yy,d/2+.035);
 box(g,.78,.09,.08,M.white,xx,yy-.58,d/2+.06);
 box(g,.78,.07,.08,M.white,xx,yy+.58,d/2+.06);
 box(g,.055,1.1,.07,M.white,xx-.4,yy,d/2+.07);
 // Sills, lintels and shallow projecting balcony rails add real facade depth
 if(f===0&&c%2===0){
   box(g,.9,.07,.42,M.concrete,xx,yy-.66,d/2+.2);
   box(g,.9,.055,.055,M.dark,xx,yy-.27,d/2+.4);
   for(let rail=-1;rail<=1;rail++)box(g,.045,.28,.045,M.dark,xx+rail*.38,yy-.42,d/2+.4);
 }
 }
 // Side windows
 for(let c=0;c<Math.max(1,Math.floor(d/2));c++){const zz=-d/2+.8+c*(d-1.6)/Math.max(1,Math.floor(d/2)-1);box(g,.05,.95,.7,M.glass,w/2+.03,yy,zz);}
 }
 // Shopfront and shaded awning on ground-floor street side
 box(g,Math.min(w*.72,3.4),1.5,.08,M.glass,0,.92,d/2+.07);
 box(g,Math.min(w*.82,4),.13,.8,seed%2?M.terracotta:M.blue,0,2.05,d/2+.42);
 for(let i=-1;i<=1;i++)box(g,.07,.62,.08,M.gold,i*.95,.9,d/2+.13);
 box(g,w*.45,.11,.16,M.gold,0,2.2,d/2+.12);
 // Visible shop signboard and wall-mounted air-conditioning units
 box(g,Math.min(w*.65,2.8),.38,.12,M.blue,0,2.58,d/2+.16);
 for(const ax of [-1,1]){
   box(g,.48,.32,.32,M.white,ax*(w/2-.36),1.55,-d/2-.18);
   box(g,.34,.08,.34,M.dark,ax*(w/2-.36),1.36,-d/2-.18);
 }
 return g;
}
function makeTree(x,z,scale=1){
 const g=new THREE.Group();g.position.set(x,0,z);g.scale.setScalar(scale);scene.add(g);
 cylinder(g,.18,.27,2,M.trunk,0,1,0,8);
 for(const p of [[0,2.4,0],[.55,2.2,.1],[-.48,2.35,-.12],[.05,2.85,-.1]]){const o=new THREE.Mesh(new THREE.IcosahedronGeometry(.75,1),M.leaf);o.position.set(...p);o.castShadow=true;g.add(o);}
}
function makeLamp(x,z){
 const g=new THREE.Group();g.position.set(x,0,z);scene.add(g);cylinder(g,.045,.06,3.7,M.dark,0,1.85,0,8);
 const arm=box(g,.8,.07,.07,M.dark,.35,3.55,0);arm.rotation.z=-.12;
 const bulb=new THREE.Mesh(new THREE.SphereGeometry(.13,10,8),new THREE.MeshStandardMaterial({color:"#ffe5aa",emissive:"#c58b43",emissiveIntensity:.45}));bulb.position.set(.72,3.43,0);g.add(bulb);
}
function makeCar(x,z,color="#7e3f36"){
 const g=new THREE.Group();g.position.set(x,0,z);scene.add(g);
 const paint=mat(color,.42,.18),glass=new THREE.MeshStandardMaterial({color:"#283d44",roughness:.18,metalness:.25});
 box(g,2.05,.58,4.2,paint,0,.7,0);box(g,1.72,.67,2.15,paint,0,1.22,-.15);
 box(g,1.55,.52,1.85,glass,0,1.25,-.15);
 box(g,2.08,.16,.12,M.dark,0,.48,2.08);box(g,2.08,.16,.12,M.dark,0,.48,-2.08);
 for(const xx of [-1,1])for(const zz of [-1.35,1.35]){const wheel=cylinder(g,.38,.38,.2,M.tyre,xx,.42,zz,16);wheel.rotation.z=Math.PI/2;const hub=cylinder(g,.18,.18,.21,M.concrete,xx,.42,zz,12);hub.rotation.z=Math.PI/2;}
 for(const xx of [-.72,.72]){box(g,.3,.16,.06,M.gold,xx,.75,2.12);box(g,.3,.16,.06,M.terracotta,xx,.75,-2.12);}
 return g;
}
function makeMarketStall(x,z){
 const g=new THREE.Group();g.position.set(x,0,z);scene.add(g);
 for(const xx of [-1,1])for(const zz of [-.7,.7])box(g,.09,2,.09,M.trunk,xx,1,zz);
 const canopy=new THREE.Mesh(new THREE.BoxGeometry(2.4,.12,1.8),M.terracotta);canopy.position.y=2.05;canopy.castShadow=true;g.add(canopy);
 box(g,2.25,.12,.75,M.trunk,0,1,0);
 for(let i=0;i<5;i++){const fruit=cylinder(g,.12,.13,.15,[mat("#b75b3f"),mat("#d5a94d"),mat("#71894f")][i%3],-.75+i*.37,1.2,.05,8);fruit.rotation.x=Math.PI/2;}
}
function buildWorld(){
 scene.background=new THREE.Color("#aebdc0");scene.fog=new THREE.Fog("#aebdc0",38,100);
 const hemi=new THREE.HemisphereLight("#dce8e7","#766b59",2.1);scene.add(hemi);
 const sun=new THREE.DirectionalLight("#ffe2b5",2.25);sun.position.set(-18,28,14);sun.castShadow=true;sun.shadow.mapSize.set(1024,1024);sun.shadow.camera.left=-35;sun.shadow.camera.right=35;sun.shadow.camera.top=35;sun.shadow.camera.bottom=-35;sun.shadow.bias=-.0003;scene.add(sun);
 const ground=new THREE.Mesh(new THREE.PlaneGeometry(150,150),M.sand);ground.rotation.x=-Math.PI/2;ground.position.y=-.08;ground.receiveShadow=true;scene.add(ground);
 // Asphalt carriageway, concrete gutters and pavements
 const road=new THREE.Mesh(new THREE.PlaneGeometry(10,100),new THREE.MeshStandardMaterial({color:"#343b3c",roughness:.98}));road.rotation.x=-Math.PI/2;road.position.set(0,.005,-12);road.receiveShadow=true;scene.add(road);
 for(const x of [-5.25,5.25]){const curb=new THREE.Mesh(new THREE.BoxGeometry(.35,.18,100),M.concrete);curb.position.set(x,.08,-12);curb.receiveShadow=true;scene.add(curb);}
 for(const x of [-7.1,7.1]){const path=new THREE.Mesh(new THREE.PlaneGeometry(3.3,100),M.concrete);path.rotation.x=-Math.PI/2;path.position.set(x,.015,-12);path.receiveShadow=true;scene.add(path);}
 // Broken lane markings and subtle road-side drainage channels
 for(const x of [-4.82,4.82]){
   const drain=new THREE.Mesh(new THREE.BoxGeometry(.16,.025,100),M.dark);drain.position.set(x,.035,-12);scene.add(drain);
   for(let z=-55;z<35;z+=1.2){const slot=new THREE.Mesh(new THREE.BoxGeometry(.18,.018,.055),M.concrete);slot.position.set(x,.05,z);scene.add(slot);}
 }
 for(let z=-55;z<35;z+=7){const line=new THREE.Mesh(new THREE.PlaneGeometry(.12,.0+3.1),M.gold);line.rotation.x=-Math.PI/2;line.position.set(0,.025,z);scene.add(line);}
 // Distinct mixed-use street facades, not block placeholders
 const walls=[M.cream,M.white,M.terracotta,M.blue,mat("#c4b39a"),mat("#a8b3a9")];
 for(let i=0;i<9;i++){const z=16-i*9.2;makeBuilding(-10.3,z,5.2,7.2,6.2+(i%3)*1.3,walls[i%walls.length],i);makeBuilding(10.3,z-3,5.2,7.5,7+(i%4)*1.1,walls[(i+2)%walls.length],i+1);}
 for(let z=12;z>-58;z-=13){makeTree(-6.4,z,1);makeTree(6.4,z-5,.9);makeLamp(-5.7,z-5);makeLamp(5.7,z-10);}
 makeMarketStall(-3.8,-8);makeMarketStall(3.8,-19);
 makeCar(-2.8,-25,"#6d7c75");makeCar(2.7,3,"#8c4c3d");
 // Background rooflines and distant urban silhouettes
 for(let i=0;i<10;i++){makeBuilding(-22-i%2*2,-35+i*8,7,8,10+(i%3)*3,walls[(i+3)%walls.length],i);makeBuilding(22+i%2*2,-42+i*8,7,8,11+(i%4)*2,walls[(i+1)%walls.length],i);}
}
function fitActor(root){const b=new THREE.Box3().setFromObject(root),size=b.getSize(new THREE.Vector3());const s=1.82/Math.max(size.y,.01);root.scale.setScalar(s);const bb=new THREE.Box3().setFromObject(root);root.position.y-=bb.min.y;root.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;if(o.material){o.material.roughness=Math.max(o.material.roughness??.7,.48);}}});}
function addActor(key,position,model,clips){
 const root=cloneSkinned(model);fitActor(root);root.position.set(position.x,0,position.z);scene.add(root);
 const mixer=new THREE.AnimationMixer(root);mixers.push(mixer);
 const lower=s=>s.toLowerCase();
 const find=(terms)=>clips.find(c=>terms.some(t=>lower(c.name).includes(t)));
 const idle=find(["idle","stand","breath"]),walk=find(["walk"]),run=find(["run"]),attack=find(["fight","punch","attack","combat"]),hit=find(["hit"]);
 const actions={};for(const [name,clip] of Object.entries({idle,walk,run,attack,hit})){if(clip)actions[name]=mixer.clipAction(clip);}
 const first=actions.idle||Object.values(actions)[0];if(first)first.play();
 actors[key]={root,mixer,actions,current:first?"idle":null,baseYaw:Math.PI,actionUntil:0};
}
function setAnim(actor,name,force=false){if(!actor)return;const next=actor.actions[name]||actor.actions.idle;if(!next)return;if(!force&&actor.current===name)return;const old=actor.current&&actor.actions[actor.current];if(old&&old!==next)old.fadeOut(.16);next.reset().fadeIn(.16).play();actor.current=name;}
function init3D(){
 renderer=new THREE.WebGLRenderer({canvas,antialias:false,alpha:false,powerPreference:"low-power",stencil:false,depth:true});
 renderer.setPixelRatio(Math.min(devicePixelRatio||1,1.15));renderer.setSize(innerWidth,innerHeight,false);renderer.shadowMap.enabled=true;renderer.shadowMap.type=THREE.PCFSoftShadowMap;
 renderer.outputColorSpace=THREE.SRGBColorSpace;renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=1.12;
 scene=new THREE.Scene();camera=new THREE.PerspectiveCamera(58,innerWidth/innerHeight,.1,130);camera.position.set(0,5.5,9);
 buildWorld();
 const loader=new GLTFLoader();
 const modelUrl="/assets/realistic-man.glb.b64";
 // Fetch explicitly so HTTP, MIME, payload and GLTF parse failures are distinguishable.
 fetch(modelUrl,{method:"GET",headers:{"Accept":"model/gltf-binary, application/octet-stream"}})
 .then(async response=>{
   if(!response.ok){const detail=(await response.text()).slice(0,180);throw new Error("Character API HTTP "+response.status+(detail?": "+detail:""));}
   const encoded=(await response.text()).trim();
   if(encoded.length<16)throw new Error("Bundled character asset is empty or incomplete.");
   let binary;
   try{binary=atob(encoded);}catch(error){throw new Error("Bundled character asset is not valid base64: "+error.message);}
   const bytes=new Uint8Array(binary.length);
   for(let i=0;i<binary.length;i++)bytes[i]=binary.charCodeAt(i);
   if(bytes.byteLength<12)throw new Error("Bundled character asset is too small ("+bytes.byteLength+" bytes)");
   const magic=new TextDecoder().decode(bytes.subarray(0,4));
   if(magic!=="glTF")throw new Error("Bundled character asset is not a GLB (signature: "+JSON.stringify(magic)+")");
   return new Promise((resolve,reject)=>loader.parse(bytes.buffer,"/",resolve,reject));
 })
 .then(gltf=>{
   try{
     const model=gltf.scene;const clips=gltf.animations||[];
     addActor("player",{x:state.x,z:state.z},model,clips);
     addActor("enemy",state.enemy,model,clips);
     addActor("friend",state.friend,model,clips);
     actors.friend.root.traverse(o=>{if(o.isMesh&&o.material&&o.material.color)o.material=o.material.clone();});
     actors.enemy.root.rotation.y=Math.PI;
     modelReady=true;$("engine-status").textContent="3D WORLD READY";$("engine-status").classList.add("ready");
     if(!paused)msg("The city is ready. Find your contact near the market.");
   }catch(error){throw new Error("Character loaded but setup failed: "+(error.message||error));}
 })
 .catch(error=>{
   assetFailed=true;
   const detail=String(error&&error.message||error).slice(0,150);
   $("engine-status").textContent="CHARACTER ERROR: "+detail;
   console.error("Character asset failed:",error);
   msg("Character could not load: "+detail);
 });
}
function resize(){if(!renderer)return;renderer.setPixelRatio(Math.min(devicePixelRatio||1,1.15));renderer.setSize(innerWidth,innerHeight,false);camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();}
addEventListener("resize",resize);
function update(dt){
 if(paused||!modelReady)return;
 gameTime+=dt*.015;if(gameTime>=24)gameTime-=24;
 let dx=input.x,dz=input.y;if(keys.ArrowLeft||keys.a)dx=-1;if(keys.ArrowRight||keys.d)dx=1;if(keys.ArrowUp||keys.w)dz=-1;if(keys.ArrowDown||keys.s)dz=1;
 const mag=Math.hypot(dx,dz),moving=mag>.08,speed=state.stamina<15?1.55:2.6;
 if(moving){dx/=Math.max(1,mag);dz/=Math.max(1,mag);state.x=clamp(state.x+dx*speed*dt,-12,12);state.z=clamp(state.z+dz*speed*dt,-42,14);state.stamina=Math.max(0,state.stamina-5*dt);}else state.stamina=Math.min(100,state.stamina+8*dt);
 const player=actors.player;player.root.position.set(state.x,0,state.z);if(moving){player.root.rotation.y=Math.atan2(dx,dz);setAnim(player,state.stamina<20?"walk":"run");}else setAnim(player,"idle");
 const e=state.enemy,enemy=actors.enemy,dist=Math.hypot(e.x-state.x,e.z-state.z);e.stun=Math.max(0,e.stun-dt);e.attack=Math.max(0,e.attack-dt);
 if(e.hp>0&&dist<9&&e.stun<=0){if(dist>1.55){e.x+=(state.x-e.x)/dist*1.12*dt;e.z+=(state.z-e.z)/dist*1.12*dt;enemy.root.rotation.y=Math.atan2(state.x-e.x,state.z-e.z);enemy.root.position.set(e.x,0,e.z);setAnim(enemy,"walk");}else if(e.attack<=0){e.attack=2.2;setAnim(enemy,enemy.actions.attack?"attack":"idle",true);if(Math.random()<.65){state.injury=Math.min(4,state.injury+1);state.condition=Math.max(25,state.condition-8);msg("You took a hit. Your body is feeling it.");}}}else if(e.hp<=0){enemy.root.visible=false;setAnim(enemy,"idle");}else setAnim(enemy,"idle");
 const f=actors.friend;f.root.position.set(state.friend.x,0,state.friend.z);
 for(const a of [player,enemy,f]){if(a&&a.current==="attack"&&a.actions.attack){if(a.mixer.time-a.actionUntil>1.2){setAnim(a,"idle");a.actionUntil=a.mixer.time;}}}
 if(state.condition<100&&Math.random()<dt*.015)state.condition=Math.min(100,state.condition+.2);
 for(const mixer of mixers)mixer.update(dt);
 const target=new THREE.Vector3(state.x,1.05,state.z-2.2),desired=new THREE.Vector3(state.x,5.0,state.z+8.8);camera.position.lerp(desired,1-Math.exp(-dt*4.2));camera.lookAt(target);
 const sun=scene.children.find(o=>o.isDirectionalLight);if(sun){const night=gameTime<6||gameTime>19;sun.intensity=night?.35:2.25;scene.background.set(night?"#283a4b":"#aebdc0");scene.fog.color.copy(scene.background);}
 $("stamina").style.width=state.stamina+"%";$("condition").textContent=state.injury>=3?"Hurt":state.injury?"Bruised":"Fit";$("injury").textContent=state.injury>=3?"Movement and defence affected":state.injury?"Minor injuries · take care":"No visible injuries";$("cash").textContent="₦"+state.cash.toLocaleString("en-NG");$("clock").textContent=String(Math.floor(gameTime)).padStart(2,"0")+":"+String(Math.floor((gameTime%1)*60)).padStart(2,"0");
}
function render(){if(renderer&&scene&&camera)renderer.render(scene,camera);}
function loop(){raf=requestAnimationFrame(loop);const dt=Math.min(.04,clock.getDelta()||0);update(dt);render();}
function act(name){
 if(paused||!modelReady)return;
 const e=state.enemy,dist=Math.hypot(e.x-state.x,e.z-state.z);
 if(name==="interact"){
 if(!state.friend.met&&Math.hypot(state.friend.x-state.x,state.friend.z-state.z)<2.8){state.friend.met=true;state.objective=1;status.textContent="Help your contact get away safely";msg("Contact: “I didn't want to bring you into this. They took something that belongs to my family.”");save();}
 else if(state.friend.met&&e.hp<=0){state.objective=2;status.textContent="Get home and recover";msg("You have a choice to make. The night is not over.");}
 else if(state.objective>=2){state.cash+=500;status.textContent="A new day begins · explore the neighbourhood";state.day++;state.injury=Math.max(0,state.injury-1);state.condition=Math.min(100,state.condition+18);msg("You rested. Some of the pain has eased. +₦500");save();}
 else msg("Move closer to the person or object to interact.");return;}
 if(name==="dodge"){if(state.stamina<8){msg("Too exhausted to dodge.");return;}state.stamina-=8;state.x-=.75;return;}
 if(dist>2.5){msg("Get closer before striking.");return;}if(e.hp<=0){msg("The confrontation is over.");return;}if(state.stamina<12){msg("You're exhausted. Catch your breath.");return;}
 state.stamina-=name==="kick"?19:12;e.stun=name==="grapple"?.9:.55;e.hp=Math.max(0,e.hp-(name==="punch"?12:name==="kick"?19:8));
 setAnim(actors.player,"attack",true);actors.player.actionUntil=actors.player.mixer.time;
 if(e.hp<=0){actors.enemy.root.visible=false;msg("Opponent down. Check on your contact.");}else{setAnim(actors.enemy,"hit",true);msg(name==="grapple"?"You control the clinch and break their balance.":name==="kick"?"A heavy kick lands. Watch your stamina.":"Your strike connects.");}
 save();
}
document.querySelectorAll("[data-action]").forEach(b=>b.addEventListener("pointerdown",e=>{e.preventDefault();act(b.dataset.action);}));
const stick=$("stick"),knob=$("knob");let activePointer=null;
stick.addEventListener("pointerdown",e=>{activePointer=e.pointerId;stick.setPointerCapture(activePointer);moveStick(e);});stick.addEventListener("pointermove",e=>{if(e.pointerId===activePointer)moveStick(e);});
function moveStick(e){const r=stick.getBoundingClientRect(),x=(e.clientX-r.left-r.width/2)/(r.width*.34),y=(e.clientY-r.top-r.height/2)/(r.height*.34),m=Math.hypot(x,y);input.x=m>1?x/m:x;input.y=m>1?y/m:y;knob.style.transform="translate("+input.x*27+"px,"+input.y*27+"px)";}
function release(){activePointer=null;input.x=input.y=0;knob.style.transform="translate(0,0)";}stick.addEventListener("pointerup",release);stick.addEventListener("pointercancel",release);
addEventListener("keydown",e=>{keys[e.key]=true;if(e.key==="Escape")togglePause(true);});addEventListener("keyup",e=>keys[e.key]=false);
function togglePause(v){paused=v;$("pause-panel").classList.toggle("hidden",!v);}
$("pause").onclick=()=>togglePause(true);$("resume").onclick=()=>togglePause(false);$("reset").onclick=()=>{localStorage.removeItem(saveKey);location.reload();};
$("start").onclick=()=>{$("intro").classList.add("hidden");paused=false;msg(modelReady?"Find your contact near the market.":"Loading the 3D city and character…");};
if("serviceWorker"in navigator&&location.protocol!=="file:")addEventListener("load",()=>navigator.serviceWorker.register("./sw.js").catch(()=>{}));
try{init3D();loop();}catch(err){console.error(err);$("engine-status").textContent="3D ENGINE ERROR";msg("The 3D engine could not start on this browser.");}
})();