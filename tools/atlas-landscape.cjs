// Offline silk ground for the atlas. Project a periodic relief, then ink the exposed ridges.
// Local axes are camera right and camera depth, in equal units before foreshortening.
const fs = require('node:fs');
const {createCanvas} = require('@napi-rs/canvas');
const {sin, cos, floor, abs, max, min, PI, sqrt, exp, pow} = Math;
const N = 2048, H = Math.round(N * .59), pitch = H / N, tau = 2 * PI;
const dest = 'src/main/resources/assets/xianmen/textures/gui/atlas/';
let seed = 1049;
const rand = () => ((seed = Math.imul(seed, 1664525) + 1013904223 | 0) >>> 0) / 4294967296;
const clamp = v => min(1, max(0, v));
const smooth = v => (v = clamp(v), v*v*(3-2*v));
const mix = (a,b,t) => a + (b-a)*t;
const rnd = Float32Array.from({length: N*N}, () => rand() - .5);
function noise(x,z,f,d=f) {
    x *= f/N; z *= d/N;
    let i=floor(x), j=floor(z);
    let a=i & (f-1), b=(i+1) & (f-1), c=(j & (d-1))*N, e=((j+1) & (d-1))*N;
    return mix(mix(rnd[c+a],rnd[c+b],smooth(x-i)),mix(rnd[e+a],rnd[e+b],smooth(x-i)),smooth(z-j));
}
const canvas = createCanvas(N,H), g = canvas.getContext('2d');
const paper = g.createImageData(N,H), ink = paper.data;
const field = new Float32Array(N*N);
const elevation = new Float32Array(N*N);
const wet = new Float32Array(N*N);
const pine = [];
// A chain of spurs branching off each summit. The offsets describe a tilted stone face.
const peaks = [];
for (const [x,z,h,w,dir] of [
    [90,320,226,196,1],[410,600,115,120,-1],[690,196,170,146,-1],[960,400,90,126,1],
    [1260,640,210,185,-1],[1580,230,95,138,1],[1860,690,140,140,1],
    [300,1250,182,171,1],[615,1580,230,187,-1],[804,1120,105,137,1],
    [1130,1670,185,170,1],[1610,1410,214,195,-1],[1940,1780,165,146,-1]
]) {
    for(let i=0;i<10;i++) {
        const t=i===0 ? 0 : rand()*2-1;
        peaks.push([x+t*w*1.15,z+t*dir*w*1.22+(i===0?0:(rand()-.5)*w*1.1),
            h*(1-.53*abs(t))*(i===0?1:.48+rand()*.54), w*(i===0?1:.42+rand()*.44), dir]);
    }
}
for(const [px,pz,h,w,dir] of peaks) {
    for(let j=-Math.ceil(w*1.22);j<=w*1.22;j++) {
        for(let i=-Math.ceil(w*1.22);i<=w*1.22;i++){
            let a=(i-.21*j*dir)/w,b=(j-.13*i*dir)/w;
            let r=sqrt(a*a+b*b);
            if(r>1)continue;
            let index=((Math.round(px)+i)&2047)+((Math.round(pz)+j)&2047)*N;
            field[index]=max(field[index], h*pow(1-pow(r,1.15),1.65));
        }
    }
}
for(let z=0,k=0;z<N;z++){
    for(let x=0;x<N;x++,k++){
        let a=noise(x,z,16), b=noise(x,z,32), c=noise(x,z,64), d=noise(x,z,128);
        let u=x+floor(a*63+b*28+c*14+d*6+noise(x,z,512)*2);
        let v=z+floor(48*noise(x+540,z,16)+c*20+9*d);
        let height=field[(u&2047)+(v&2047)*N];
        let bend=tau*x/N;
        let bank=abs(sin(tau*z/N-bend+.38*sin(2*bend)-.24*cos(bend*3)+.74+.09*a+.055*b+.025*c));
        let water=smooth((.235-bank-.12*a-.09*b-.04*c)*9);
        wet[k]=water;
        let stone=clamp(height/65);
        let valley=12+20*a+10*b+7*c+4*d;
        let folds=24*noise(u,v,128,32)+11*noise(u,v,256,64)+5*noise(u,v,512,128);
        elevation[k]=(1-water)*max(0,valley + height*(1.15+.12*c+.07*d)+stone*folds*.73);
    }
}
function heightAt(x,z){return elevation[(x&2047)+(z&2047)*N]}
function pigment(x,y,r,g,b){
    let i=((y+H)%H*N+x)*4;
    ink[i]=r;ink[i+1]=g;ink[i+2]=b;ink[i+3]=255;
}
const shore = new Uint8Array(N*H);
const edge = new Int32Array(N).fill(9999);
// Front-to-back height raster, with an extra period margin for peaks that overlap the seam.
for(let z=N+610;z>=0;z--){
    for(let x=0;x<N;x++){
        let k=x+(z&2047)*N,h=elevation[k], y=Math.round(z*pitch-h);
        let end=edge[x]-1;
        edge[x]=min(y,edge[x]);
        if(y>end || end<0 || y>=H)continue;
        let water=wet[k],stone=smooth((h-14)/102);
        let grad=(heightAt(x+3,z)-heightAt(x-3,z))/6;
        let slope=(heightAt(x,z+4)-heightAt(x,z-4))/8;
        let light=clamp(.44+grad*.35-slope*.19);
        let a=noise(x,z,16),b=noise(x,z,64), c=noise(x,z,256), d=noise(x,z,512);
        let fine=noise(x+8*grad,z,512,128), veins=pow(clamp(.46+fine*1.48),3);
        let tone=7*a+12*b+9*c+6*d+rand()*7-4;
        let ridge=smooth((.22-(slope))*.9)*stone;
        let weight=clamp((.07+.20*(a+.5)+.09*b+.09*c+stone*(.35+.51*(1-light)+.14*veins)+.12*ridge)*(1-water));
        let moss=clamp(.38+.47*a+.65*b-.24*light);
        let glaze=stone*(light*.48+.22*moss);
        let red=mix(245,60+23*light+66*glaze,weight);
        let green=mix(226,82+27*light+42*glaze,weight);
        let blue=mix(186,76+22*light+22*glaze,weight);
        if(water>0){
            let wave=noise(x,z,32,1024);
            let lake=clamp(.31+noise(x,z,8)*.6+wave*.09);
            red=mix(red,241-67*lake,water);
            green=mix(green,224-32*lake,water);
            blue=mix(blue,187-11*lake,water);
            if(water<.98 && water>.85)tone-=17;
        }
        for(let q=max(0,y);q<=min(H-1,end);q++){
            let v=tone-(q===y && (end-y>1 || grad>1.7) ? 12 : 0);
            if(water>.99)shore[q*N+x]=1;
            pigment(x,q,red+v,green+v,blue+v);
        }
        if(water<.1 && slope<.55 && h>14 && rand()<.016 && a+b+c>.23)
            pine.push([x,y,3+rand()*10,.24+stone*.4]);
    }
}
g.putImageData(paper,0,0);
function mark(x,y,dx,dy,w,color){
    g.beginPath();g.moveTo(x,y);g.lineTo(x+dx,y+dy);g.lineWidth=w;g.strokeStyle=color;g.stroke();
}
g.lineCap='round';
function repeat(fn,x,y){
    fn(x,y);
    let dx=x<38?N:x>N-38?-N:0,dy=y<35?H:y>H-35?-H:0;
    if(dx)fn(x+dx,y);
    if(dy)fn(x,y+dy);
    if(dx&&dy)fn(x+dx,y+dy);
}
for(let [u,v,s,opacity] of pine){
    let lean=(rand()-.5)*s*.33;
    g.globalAlpha=opacity;
    repeat((x,y)=>{
        mark(x,y,lean,-s,.92,'#4c442e');
        for(let i=1;i<=5;i++){
            let r=s*(.055+.045*i);
            mark(x+lean-r,y-s+i*s*.115,2*r,-.45-i*.1,r*.72,i%2?'#394d41':'#6b724d');
        }
    },u,v);
}
for(let i=0;i<7600;i++){
    let x=floor(rand()*N),z=floor(rand()*N);
    if(!shore[floor(z*pitch)*N+x])continue;
    let w=3+rand()*28;
    g.globalAlpha=.12+rand()*.39;
    let color=rand()<.62?'#fff2cf':'#808461';
    repeat((x,y)=>mark(x,y,w,.35,.74,color),x,z*pitch);
}
// Broken veils of mist, laid along the depth axis of the valley.
g.globalAlpha=1;
const veil=g.getImageData(0,0,N,H);
for(let y=0,i=0;y<H;y++){
    for(let x=0;x<N;x++,i+=4){
        let z=y/pitch;
        let cloud=noise(x,z+75*sin(x*tau/N),4,16)+.48*noise(x,z,8,32)+.19*noise(x,z,32,128)+.07*noise(x,z,128,512);
        let haze=.08+.66*smooth((cloud+.11)*2);
        let grain=rand()*8-4+noise(x,z,1024,128)*4;
        for(let c=0;c<3;c++)veil.data[i+c]=mix(veil.data[i+c],[249,231,194][c],haze)+grain;
    }
}
g.putImageData(veil,0,0);
fs.mkdirSync(dest,{recursive:true});
fs.writeFileSync(dest+'mist.png',canvas.toBuffer('image/png'));
// White texel for the tinted cuboids of the miniature mounts.
const swatch=createCanvas(2,2), paint=swatch.getContext('2d');
paint.fillStyle='#ffffff';
paint.fillRect(0,0,2,2);
fs.writeFileSync(dest+'lacquer.png',swatch.toBuffer('image/png'));
