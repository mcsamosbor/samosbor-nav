// Внутриигровые карты из снимков в один PNG. node tools/map-scan.mjs <куда.png> <файлы.json.gz>
import {readScan} from "./read-scan.mjs";import zlib from "zlib";import fs from "fs";
const out=process.argv[2];const fl=process.argv.slice(3);const Z=5,W=128*Z*fl.length+20*(fl.length-1),H=128*Z;const px=Buffer.alloc(W*H*3,40);
fl.forEach((f,i)=>{const s=readScan(f);const c=Buffer.from(s.item_map.colors,"base64");const h=new Map();for(const v of c)h.set(v,(h.get(v)||0)+1);console.log(s.place.name,s.place.floor,"in_hand",s.item_map.in_hand,"colors",[...h].sort((a,b)=>b[1]-a[1]).slice(0,6).map(x=>x.join("×")).join(" "),"marks",JSON.stringify(s.item_map.marks));
 for(let y=0;y<H;y++)for(let x=0;x<128*Z;x++){const v=c[(y/Z|0)*128+(x/Z|0)];const p=(y*W+x+i*(128*Z+20))*3;const g=v===0?[214,190,150]:(v>>2)===29||(v>>2)===0?[20,20,20]:[0,110,0];px[p]=g[0];px[p+1]=g[1];px[p+2]=g[2]}});
const raw=Buffer.alloc((W*3+1)*H);for(let y=0;y<H;y++)px.copy(raw,y*(W*3+1)+1,y*W*3,(y+1)*W*3);
const T=new Int32Array(256).map((_,n)=>{let c=n;for(let k=0;k<8;k++)c=c&1?0xEDB88320^(c>>>1):c>>>1;return c});const crc=b=>{let c=-1;for(const v of b)c=T[(c^v)&255]^(c>>>8);return (c^-1)>>>0};
const ch=(t,d)=>{const b=Buffer.alloc(12+d.length);b.writeUInt32BE(d.length);b.write(t,4);d.copy(b,8);b.writeUInt32BE(crc(b.subarray(4,8+d.length)),8+d.length);return b};const ih=Buffer.alloc(13);ih.writeUInt32BE(W);ih.writeUInt32BE(H,4);ih[8]=8;ih[9]=2;
fs.writeFileSync(out,Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch("IHDR",ih),ch("IDAT",zlib.deflateSync(raw)),ch("IEND",Buffer.alloc(0))]));
