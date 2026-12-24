// The menu music, computed: nothing is taken from anybody.
// node tools/menu-music.mjs menu.wav; ffmpeg -i menu.wav -af volume=-6dB -c:a libvorbis -q:a 2 src/client/resources/assets/zenthra/sounds/music/menu.ogg
import fs from 'fs';
const R=44100, BEAT=60/66, BAR=4*BEAT, hz=n=>440*2**((n-69)/12);
// One chord every two bars, in D: notes of the pad, bass, and the notes the bells may use.
const D=[[50,57,62,66,69],[47,54,62,66,73],[43,55,59,62,69],[45,57,61,64,71],[50,57,61,66,69],[52,55,59,62,71],[43,50,59,66,69],[45,52,57,62,64]];
const order=[0,1,2,3,4,1,5,3,0,1,6,7,2,3,0,0], T=order.length*2*BAR+8, N=Math.ceil(T*R);
const L=new Float32Array(N), Q=new Float32Array(N), sendL=new Float32Array(N), sendR=new Float32Array(N);
let seed=7; const rnd=()=>(seed=(seed*16807)%2147483647)/2147483647;
function tone(at,len,note,gain,pan,attack,release,parts,send,detune=0){
  const f=hz(note)*2**(detune/1200), a=Math.max(0,at*R|0), b=Math.min(N,(at+len+release)*R|0), l=Math.cos(pan*Math.PI/2)*gain, r=Math.sin(pan*Math.PI/2)*gain, ph=rnd()*6.28;
  for(let i=a;i<b;i++){const t=i/R-at; let e=t<attack?0.5-0.5*Math.cos(Math.PI*t/attack):1; if(t>len)e*=0.5+0.5*Math.cos(Math.PI*Math.min(1,(t-len)/release));
    let v=0; for(const [k,g,d] of parts) v+=g*(d?Math.exp(-t*d):1)*Math.sin(6.28318530718*f*k*t+ph*k);
    v*=e; L[i]+=v*l; Q[i]+=v*r; sendL[i]+=v*l*send; sendR[i]+=v*r*send; }
}
const pad=[[1,1],[2,0.28],[3,0.1],[4,0.03]], bell=[[1,1,1.6],[2,0.35,2.6],[3.01,0.16,4],[5.4,0.05,7]], bass=[[1,1],[2,0.2]];
order.forEach((c,i)=>{ const at=i*2*BAR, chord=D[c], full=i>=4&&i<14;
  chord.forEach((n,k)=>{ const g=0.05*(k?1:0.8); tone(at-0.6,2*BAR,n,g,0.25+0.12*k,2.2,2.8,pad,0.5,-5); tone(at-0.6,2*BAR,n,g,0.75-0.12*k,2.6,2.8,pad,0.5,5); });
  tone(at,2*BAR-0.6,chord[0]-12<36?chord[0]:chord[0]-12,0.11,0.5,0.25,1.4,bass,0.05);
  if(i<1)return;
  // Bells: a simple figure that breathes, denser in the middle.
  const up=[...chord.slice(1),...chord.slice(2).map(n=>n+12)], steps=full?16:8, w=2*BAR/steps;
  for(let s=0;s<steps;s++){ if(rnd()<(full?0.42:0.45)&&s%4)continue; const n=up[(s*3+i)%up.length]+(s%8==0?12:0); tone(at+s*w+rnd()*0.012,1.2,n<67?n+12:n,(s%4?0.045:0.07),0.2+0.6*rnd(),0.006,1.6,bell,0.7); }
});
// A room: four echoes that feed themselves, softened, crossed left to right.
for(const [src,dst,times] of [[sendL,L,[0.0437,0.0711,0.0973,0.3409]],[sendR,Q,[0.0479,0.0667,0.1031,0.4545]]]) for(const s of times){ const d=s*R|0, buf=new Float32Array(N); let low=0; const fb=s>0.2?0.45:0.8; for(let i=0;i<N;i++){ const p=i>=d?buf[i-d]:0; low+=0.35*(p-low); buf[i]=src[i]+low*fb; dst[i]+=(i>=d?buf[i-d]:0)*(s>0.2?0.22:0.12);} }
let max=0; for(let i=0;i<N;i++){const t=i/R, f=Math.min(1,t/3)*Math.min(1,(T-t)/7); L[i]*=f;Q[i]*=f; max=Math.max(max,Math.abs(L[i]),Math.abs(Q[i]));}
const out=Buffer.alloc(44+N*4); out.write('RIFF',0);out.writeUInt32LE(36+N*4,4);out.write('WAVEfmt ',8);out.writeUInt32LE(16,16);out.writeUInt16LE(1,20);out.writeUInt16LE(2,22);out.writeUInt32LE(R,24);out.writeUInt32LE(R*4,28);out.writeUInt16LE(4,32);out.writeUInt16LE(16,34);out.write('data',36);out.writeUInt32LE(N*4,40);
for(let i=0;i<N;i++){out.writeInt16LE(L[i]/max*26000|0,44+i*4);out.writeInt16LE(Q[i]/max*26000|0,46+i*4);}
fs.writeFileSync(process.argv[2],out); console.log(T.toFixed(1)+' s', max.toFixed(2));
