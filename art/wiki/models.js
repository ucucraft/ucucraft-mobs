// UCUCraft wiki model viewer. Every <div class="model-viewer" data-model="…json"> on a page becomes a turnable
// WebGL view of that model with its animations, colours, forms and tack. The JSON is written by art/wiki.py
// in the same shape as the field guide's entries (art/guide.html), and the drawing code is the same.
(() => {
const still = matchMedia('(prefers-reduced-motion:reduce)').matches;
const CLIPS = {spawn:'Appear',idle:'Idle',walk:'Move',chase:'Chase',aggro:'Threaten',swim:'Swim',leap:'Leap',attack:'Attack',rear:'Rear',shoot:'Shoot',carry:'Carry',graze:'Graze',peck:'Peck',root:'Root',look:'Look',run:'Run',sleep:'Sleep',paw:'Paw',sit:'Sit',baby:'Young head',eat:'Eat',jump:'Jump',climb:'Climb',special:'Special',swell:'Fuse',hurt:'Hurt',death:'Death'}, UNDER = {carry:['idle','walk']};
const hex = c => [0,2,4].map(i => parseInt(c.substr(i,2),16));
const cap = s => s[0].toUpperCase() + s.slice(1);
// ---- maths, column vectors, rotations applied x then y then z
const rot=(x,y,z)=>{x*=Math.PI/180;y*=Math.PI/180;z*=Math.PI/180;const a=Math.cos(x),b=Math.sin(x),c=Math.cos(y),d=Math.sin(y),e=Math.cos(z),f=Math.sin(z);return[e*c,e*d*b-f*a,e*d*a+f*b,f*c,f*d*b+e*a,f*d*a-e*b,-d,c*b,c*a]};
const mul=(m,n)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<3;j++)r.push(m[i*3]*n[j]+m[i*3+1]*n[3+j]+m[i*3+2]*n[6+j]);return r};
const app=(m,x,y,z)=>[m[0]*x+m[1]*y+m[2]*z,m[3]*x+m[4]*y+m[5]*z,m[6]*x+m[7]*y+m[8]*z];
const curve=(k,t)=>{for(let i=1;i<k.length;i++)if(t<=k[i][0]){const a=k[i-1],b=k[i],f=Math.max(0,(t-a[0])/Math.max(1e-6,b[0]-a[0]));return[1,2,3].map(n=>a[n]+(b[n]-a[n])*f)}return k[k.length-1].slice(1)};
const FACES=[[[1,1,0],[0,1,0],[1,0,0],[0,0,-1]],[[0,1,1],[1,1,1],[0,0,1],[0,0,1]],[[1,1,1],[1,1,0],[1,0,1],[1,0,0]],[[0,1,0],[0,1,1],[0,0,0],[-1,0,0]],[[0,1,0],[1,1,0],[0,1,1],[0,1,0]],[[0,0,1],[1,0,1],[0,0,0],[0,-1,0]]];
const norm=v=>{const l=Math.hypot(...v)||1;return v.map(x=>x/l)},L1=norm([.2,1,-.7]),L2=norm([-.2,1,.7]),lit=n=>Math.min(1,.4+.6*(Math.max(0,n[0]*L1[0]+n[1]*L1[1]+n[2]*L1[2])+Math.max(0,n[0]*L2[0]+n[1]*L2[1]+n[2]*L2[2])));
function prepare(m){ // bake cubes into bone space once
 m.quads=[];for(const[b,from,to,inf,o,r,glow,uv]of m.cubes){const R=rot(...r),box=[from.map(v=>v-inf),to.map(v=>v+inf)];
  uv.forEach((s,f)=>{if(!s)return;const[A,B,C,N]=FACES[f],at=c=>{const p=app(R,...c.map((k,i)=>box[k][i]-o[i]));return p.map((v,i)=>v+o[i])},a=at(A),q=at(B),c=at(C),e=.01,du=Math.sign(s[2]-s[0])*e,dv=Math.sign(s[3]-s[1])*e;
   m.quads.push([b,[a,c,q,q,c,q.map((v,i)=>v+c[i]-a[i])],app(R,...N),glow,[s[0]+du,s[1]+dv,s[0]+du,s[3]-dv,s[2]-du,s[1]+dv,s[2]-du,s[1]+dv,s[0]+du,s[3]-dv,s[2]-du,s[3]-dv]])})}}
function bake(m,pose){const act={};for(const[name,t]of pose){const c=m.clips[name];if(!c)continue;const at=c[1]?t%c[0]:Math.min(t,c[0]);for(const[b,ch]of c[2]){act[b]={};for(const k in ch)act[b][k]=curve(ch[k],at)}}
 const done=[],bone=i=>{if(i<0)return[[1,0,0,0,1,0,0,0,1],[0,0,0]];if(done[i])return done[i];const[p,r,parent]=m.bones[i],[M,T]=bone(parent),a=act[i]||{},q=a.r||[0,0,0],s=a.s||[1,1,1],d=a.p||[0,0,0],R=rot(r[0]+q[0],r[1]+q[1],r[2]+q[2]);
  const N=mul(M,R.map((v,k)=>v*s[k%3])),h=app(M,p[0]+d[0],p[1]+d[1],p[2]+d[2]),g=app(N,...p);return done[i]=[N,[0,1,2].map(k=>T[k]+h[k]-g[k])]};
 const out=new Float32Array(m.quads.length*36);let n=0;for(const[b,pts,nm,glow,uv]of m.quads){const[M,T]=bone(b),sh=glow?1:lit(norm(app(M,...nm)));pts.forEach((p,k)=>{const v=app(M,...p);out[n++]=v[0]+T[0];out[n++]=v[1]+T[1];out[n++]=v[2]+T[2];out[n++]=uv[k*2];out[n++]=uv[k*2+1];out[n++]=sh})}return out}
function frame(m){if(m.box)return m.box;const v=bake(m,[['idle',0],...(m.tack||[]).map(k=>[k,0])]),lo=[1e9,1e9,1e9],hi=[-1e9,-1e9,-1e9];for(let i=0;i<v.length;i+=6)for(let k=0;k<3;k++){lo[k]=Math.min(lo[k],v[i+k]);hi[k]=Math.max(hi[k],v[i+k])}
 const float=m.base=='sea creature'?5:0,r=Math.hypot(...lo.map((x,i)=>hi[i]-x))/2;
 if(m.base=='ship')return m.box={lo,hi,mid:[(lo[0]+hi[0])/2,(Math.max(0,lo[1])+hi[1])/2,(lo[2]+hi[2])/2],r,floor:m.water||0};
 return m.box={lo,hi,mid:lo.map((x,i)=>(x+hi[i])/2),r,floor:float?lo[1]-float:m.base=='item'?lo[1]:Math.min(0,lo[1])}}
function slab(b,m){const n=(Math.ceil(Math.max(b.hi[0]-b.lo[0],b.hi[2]-b.lo[2])/32)+(m.base=='sea creature'?0:1))*16-8,x=b.mid[0],z=b.mid[2],y=b.floor,o=[],deep=m.base=='ship'?Math.max(8,y-b.lo[1]+10):8;const q=(P,s,w,h)=>{const[a,r,c]=P,d=r.map((v,i)=>v+c[i]-a[i]);[[a,0,0],[c,0,h],[r,w,0],[r,w,0],[c,0,h],[d,w,h]].forEach(([p,u,v])=>o.push(...p,u,v,s))};const X=[x-n,x+n],Z=[z-n,z+n],d=y-deep;
 q([[X[0],y,Z[0]],[X[1],y,Z[0]],[X[0],y,Z[1]]],1,2*n,2*n);q([[X[1],y,Z[0]],[X[0],y,Z[0]],[X[1],d,Z[0]]],.62,2*n,deep);q([[X[0],y,Z[1]],[X[1],y,Z[1]],[X[0],d,Z[1]]],.62,2*n,deep);q([[X[1],y,Z[1]],[X[1],y,Z[0]],[X[1],d,Z[1]]],.5,2*n,deep);q([[X[0],y,Z[0]],[X[0],y,Z[1]],[X[0],d,Z[0]]],.5,2*n,deep);return new Float32Array(o)}

function start(root, m){
 const cv=root.querySelector('canvas'),gl=cv.getContext('webgl',{alpha:true,antialias:true});
 if(!gl){root.querySelector('.mv-stage').textContent='This browser cannot show 3D models.';return}
 const land=(m.land||'7db9e8 dcefe0 6ba03f').split(' ');root.style.setProperty('--mv-top','#'+land[0]);root.style.setProperty('--mv-low','#'+land[1]);
 let prog,loc={},clip='idle',t0=0,clock=0,paused=still,yaw=28,pitch=12,zoom=1,drag=null,last=0,form=null,skin=null,aboard=true;const tacked={saddle:true,chest:true};
 const sh=(k,s)=>{const x=gl.createShader(k);gl.shaderSource(x,s);gl.compileShader(x);gl.attachShader(prog,x)};prog=gl.createProgram();
 sh(gl.VERTEX_SHADER,'attribute vec3 p;attribute vec2 t;attribute float s;uniform mat3 V;uniform mat3 R;uniform vec3 T;uniform vec3 c;uniform vec4 k;uniform float z;varying vec2 u;varying float h;void main(){vec3 q=V*(R*p+T-c);float d=k.z-q.z,n=k.z*.15,f=k.z*4.;gl_Position=vec4(q.x*k.x,q.y*k.y,(f+n)/(f-n)*d-2.*f*n/(f-n),d);u=t/z;h=s;}');
 sh(gl.FRAGMENT_SHADER,'precision mediump float;varying vec2 u;varying float h;uniform sampler2D x;uniform float o;void main(){vec4 a=texture2D(x,u);if(a.a<.1)discard;gl_FragColor=vec4(a.rgb*h*o,o);}');
 gl.linkProgram(prog);gl.useProgram(prog);gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());[['p',3,0],['t',2,12],['s',1,20]].forEach(([n,c,o])=>{const a=gl.getAttribLocation(prog,n);gl.enableVertexAttribArray(a);gl.vertexAttribPointer(a,c,gl.FLOAT,false,24,o)});
 for(const n of'VRTckzo')loc[n]=gl.getUniformLocation(prog,n);gl.enable(gl.DEPTH_TEST);gl.enable(gl.CULL_FACE);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
 const at=(x=0,y=0,z=0,a=0)=>{const R=rot(0,a,0);gl.uniformMatrix3fv(loc.R,false,[R[0],R[3],R[6],R[1],R[4],R[7],R[2],R[5],R[8]]);gl.uniform3f(loc.T,x,y,z)};at();
 const tex=(src,wrap)=>{const x=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,x);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,src);for(const p of[gl.TEXTURE_MIN_FILTER,gl.TEXTURE_MAG_FILTER])gl.texParameteri(gl.TEXTURE_2D,p,gl.NEAREST);for(const p of[gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T])gl.texParameteri(gl.TEXTURE_2D,p,wrap?gl.REPEAT:gl.CLAMP_TO_EDGE);return x};
 const skins=new Map,load=png=>{if(!skins.has(png))skins.set(png,{p:new Promise(ok=>{const i=new Image;i.onload=()=>{skins.get(png).ready={x:tex(i),w:i.width};ok()};i.src='data:image/png;base64,'+png})});return skins.get(png)};
 let floor;{const c=document.createElement('canvas');c.width=c.height=64;const d=c.getContext('2d'),rgb=hex(land[2]);let r=7;for(let y=0;y<64;y++)for(let x=0;x<64;x++){r=(r*16807)%2147483647;const f=[.88,.95,1,1.06][r%4]*(x%16==0||y%16==0?.95:1);d.fillStyle='rgb('+rgb.map(v=>Math.min(255,v*f|0))+')';d.fillRect(x,y,1,1)}floor=tex(c,true)}
 // forms
 prepare(m);for(const k in m.coats||{}){m.coats[k]={...m,coats:0,quads:0,box:0,...m.coats[k]};prepare(m.coats[k])}
 if(m.prize){Object.assign(m.prize,{bones:m.bones,clips:{},base:'ship',water:-2});prepare(m.prize)}
 for(const id in m.crewModels||{}){const c=m.crewModels[id];prepare(c);load(c.png)}
 const ship=m.base=='ship',sea=m.base=='sea creature';zoom=m.zoom||(ship?1.5:sea?1.45:1);yaw=m.yaw??(sea||ship?58:28);
 const worn=f=>(f.tack||[]).filter(k=>tacked[k]).map(k=>[k,0]);
 function pose(f,t){const c=f.clips[clip];let a=t-t0;const on=f.clips[clip+'_on'];if(on){const A=c[0],B=clip=='burrow'?.5:Math.max(1.6,on[0]*2),C=clip=='burrow'?f.clips.spawn[0]:.1;a%=A+B+C+.7;const u=[['idle',t]];return a<A?[...u,[clip,a]]:a<A+B?[...u,[clip+'_on',a-A]]:clip=='burrow'?[...u,['spawn',a-A-B]]:u}if(c&&!c[1])a%=c[0]+.9;return[...new Set(UNDER[clip]||['idle'])].map(n=>[n,t]).concat([[clip,a]])}
 function paint(f,s,w,h){gl.viewport(0,0,w,h);gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);const b=frame(f),V=mul(rot(pitch,0,0),rot(0,180+yaw,0)),D=b.r*4.4/zoom,fov=3.6,asp=w/h;
  gl.uniformMatrix3fv(loc.V,false,[V[0],V[3],V[6],V[1],V[4],V[7],V[2],V[5],V[8]]);gl.uniform3fv(loc.c,[b.mid[0],b.mid[1]-b.r*.1,b.mid[2]]);gl.uniform4f(loc.k,fov/Math.max(1,asp),fov*asp/Math.max(1,asp),D,0);
  const go=(v,x,z)=>{gl.bindTexture(gl.TEXTURE_2D,x);gl.uniform1f(loc.z,z);gl.bufferData(gl.ARRAY_BUFFER,v,gl.DYNAMIC_DRAW);gl.drawArrays(gl.TRIANGLES,0,v.length/6)};const isShip=f.base=='ship';gl.uniform1f(loc.o,1);
  if(!isShip)go(f.slab||=slab(b,f),floor,64);go(isShip?f.still||=bake(f,[]):bake(f,[...pose(f,clock),...worn(f)]),s.x,s.w);
  if(isShip&&!form&&aboard&&m.crew){const seen={};for(const[id,x,y,z,a]of m.crew){const c=m.crewModels?.[id],cs=c&&load(c.png).ready;if(!cs)continue;at(-x,y,-z,a);go(seen[id]||=bake(c,[['idle',clock]]),cs.x,cs.w)}at()}
  if(isShip){gl.enable(gl.BLEND);gl.uniform1f(loc.o,.8);go(f.slab||=slab(b,f),floor,64);gl.disable(gl.BLEND)}}
 function draw(){const f=form||m,s=load(skin||f.png).ready,q=Math.min(2,devicePixelRatio||1),w=cv.clientWidth*q|0,h=cv.clientHeight*q|0;if(!s||!w||!h)return;if(cv.width!=w||cv.height!=h){cv.width=w;cv.height=h}paint(f,s,w,h)}
 function tick(now){if(!root.isConnected)return;const dt=Math.min(.1,(now-last)/1e3);last=now;if(!paused){clock+=dt;if(!drag&&!still)yaw+=dt*9}draw();requestAnimationFrame(tick)}
 // controls
 const [forms,clips]=root.querySelectorAll('.mv-bar'),play=root.querySelector('.mv-play');
 const button=(label,on,act,group)=>{const b=document.createElement('button');b.type='button';b.className='mv-chip';b.textContent=label;b.setAttribute('aria-pressed',on);b.onclick=()=>{act(b);if(group)for(const x of group)x.setAttribute('aria-pressed',x==b)};return b};
 const choices=(title,items)=>{const g=[],span=document.createElement('span');span.className='mv-label';span.textContent=title;forms.append(span);for(const[label,on,act]of items){const b=button(label,on,act,g);g.push(b);forms.append(b)}forms.append(document.createElement('br'))};
 if(m.morphs)choices('Colour',Object.entries({normal:m.png,...m.morphs}).map(([k,png],i,all)=>[cap(k)+(i==all.length-1&&i>0?' (rare)':''),i==0,()=>{skin=png;load(png).p.then(draw)}]));
 if(m.coats)choices(m.formsLabel||'Form',Object.entries({[m.first||'normal']:null,...m.coats}).map(([k,f],i)=>[cap(k),i==0,()=>{form=f}]));
 if(m.tack){const label=k=>k=='chest'?(m.base=='mount'?'Chests':'Chest'):m.clips.chest&&m.base!='mount'?'Raft':'Saddle';const span=document.createElement('span');span.className='mv-label';span.textContent='Gear';forms.append(span);for(const k of m.tack)forms.append(button(label(k),tacked[k],b=>{tacked[k]=!tacked[k];b.setAttribute('aria-pressed',tacked[k])}))}
 if(ship){choices('Show',[['Under sail',true,()=>{form=null;crew.hidden=false}],['Captured',false,()=>{form=m.prize;crew.hidden=true}]]);var crew=button('Crew on deck',true,b=>{aboard=!aboard;b.setAttribute('aria-pressed',aboard)});forms.lastChild.before(crew)}
 forms.hidden=!forms.children.length;
 const names={...CLIPS,...Object.fromEntries((m.moves||[]).map(([k,l])=>[k,l]))},keys=Object.keys(names).filter(k=>m.clips[k]&&!(m.tack||[]).includes(k));
 if(keys.length>1){const g=[],span=document.createElement('span');span.className='mv-label';span.textContent='Animation';clips.append(span);for(const k of keys){const b=button(names[k],k==clip,()=>{clip=k;t0=clock;paused=false;label()},g);g.push(b);clips.append(b)}clips.hidden=false}
 const label=()=>{play.textContent=paused?'Play':'Pause'};label();
 play.onclick=()=>{paused=!paused;label()};root.querySelector('[data-z=in]').onclick=()=>zoom=Math.min(2.4,zoom*1.2);root.querySelector('[data-z=out]').onclick=()=>zoom=Math.max(.5,zoom/1.2);
 cv.onpointerdown=e=>{drag=[e.clientX,e.clientY,yaw,pitch];cv.setPointerCapture(e.pointerId)};cv.onpointermove=e=>{if(drag){yaw=drag[2]+(e.clientX-drag[0])*.5;pitch=Math.max(-25,Math.min(70,drag[3]+(e.clientY-drag[1])*.4))}};cv.onpointerup=cv.onpointercancel=()=>drag=null;
 cv.onkeydown=e=>{const k={ArrowLeft:[-12,0],ArrowRight:[12,0],ArrowUp:[0,6],ArrowDown:[0,-6]}[e.key];if(k){yaw+=k[0];pitch=Math.max(-25,Math.min(70,pitch+k[1]));e.preventDefault()}};
 load(m.png).p.then(()=>{root.dataset.ready=1;requestAnimationFrame(tick)});
}

function mount(root){
 if(root.dataset.mounted)return;root.dataset.mounted=1;
 root.innerHTML='<div class="mv-stage"><canvas tabindex="0" aria-label="3D model. Drag or use the arrow keys to turn it."></canvas></div><div class="mv-foot"><span class="mv-hint">Drag or use the arrow keys to turn</span><div class="mv-tools"><button type="button" class="mv-play"></button><button type="button" data-z="in" aria-label="Zoom in">+</button><button type="button" data-z="out" aria-label="Zoom out">−</button></div></div><div class="mv-bar" hidden></div><div class="mv-bar" hidden></div>';
 fetch(root.dataset.model).then(r=>{if(!r.ok)throw r.status;return r.json()}).then(m=>start(root,m)).catch(()=>{root.querySelector('.mv-stage').textContent='This model could not be loaded.'});
}
const scan=()=>document.querySelectorAll('.model-viewer[data-model]').forEach(mount);
if(window.document$)document$.subscribe(scan);else addEventListener('DOMContentLoaded',scan);
})();
