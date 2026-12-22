// Поиск примет постов: node tools/find-posts.mjs <снимки.json.gz> — место, одинаковое на всех этажах с одним видом поста.
import {readScan} from "./read-scan.mjs";
const B=await(await fetch("https://ywjyqxjowzaxnqipktfj.supabase.co/rest/v1/blocks?select=id,layer,position_x,position_y,data,map_id&limit=3000",{headers:{apikey:"sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY"}})).json();
const last=new Map();for(const f of process.argv.slice(2)){try{const s=readScan(f);s.file=f.split("/").pop();last.set(s.place.id?s.place.id+":"+s.place.slot:f,s)}catch{}}
const all=[...last.values()];const nm=s=>s.place.name?s.place.name+" "+s.place.floor:s.file.slice(0,20);
const types=s=>{const b=B.find(b=>b.id==s.place.id);return b?(b.data.places||[]).filter(p=>p.floor==parseInt(s.place.floor)).map(p=>p.type):[]};
const short=b=>(b??"?").replace("minecraft:","").replace(/\[.*/,"");const junk=/^(air|cave_air|tnt|barrier|gold_ore|redstone_block|purple_wool|lapis_block|\?|light|stone)$/;
for(const s of all){const[x0,y0,z0]=s.from,[dx,dy,dz]=s.size;s.idx=new Map();for(let y=y0;y<y0+dy;y++)for(let z=z0;z<z0+dz;z++)for(let x=x0;x<x0+dx;x++){const k=short(s.at(x,y,z));if(junk.test(k))continue;let l=s.idx.get(k);if(!l)s.idx.set(k,l=[]);if(l.length<40)l.push([x,y,z])}s.env=new Map()}
const env=(s,p)=>{const key=p.join();let n=s.env.get(key);if(n)return n;n=new Map();for(let a=-4;a<=4;a++)for(let b=-2;b<=3;b++)for(let c=-4;c<=4;c++){const k=short(s.at(p[0]+a,p[1]+b,p[2]+c));if(!junk.test(k))n.set(k,(n.get(k)||0)+1)}s.env.set(key,n);return n};
const sim=(a,b)=>{let i=0,u=0;for(const k of new Set([...a.keys(),...b.keys()])){i+=Math.min(a.get(k)||0,b.get(k)||0);u+=Math.max(a.get(k)||0,b.get(k)||0)}return u<40?0:i/u};
const score=(s,k,e)=>{let m=0;for(const p of s.idx.get(k)||[])m=Math.max(m,sim(e,env(s,p)));return m};
const T=new Map();for(const s of all)for(const t of types(s))T.set(t,[...(T.get(t)||[]),s]);
for(const [t,R] of T){if(R.length<2){console.log("\n"+t,"— один этаж:",nm(R[0]));continue}
 let best=null;for(const r of R)for(const [k,l] of r.idx){if(l.length>8)continue;for(const p of l){const e=env(r,p);const yes=R.filter(q=>q!==r).map(q=>score(q,k,e)).sort((a,b)=>b-a);const hit=yes.filter(v=>v>=.8).length+1;if(hit<2||best&&hit<best.hit)continue;const no=all.filter(s=>!R.includes(s)).map(s=>[nm(s),score(s,k,e)]).sort((a,b)=>b[1]-a[1]);const q=hit*10-no.filter(n=>n[1]>=.8).length*3+yes[hit-2]-(no.find(n=>n[1]<.8)?.[1]??0);if(!best||q>best.q)best={q,hit,k,yes:R.map(q=>nm(q)+" "+score(q,k,e).toFixed(2)),no:no.slice(0,4).map(n=>n[0]+" "+n[1].toFixed(2))}}}
 console.log("\n"+t,best?`— по «${best.k}»: ${best.yes.join(", ")} | ближайшие прочие: ${best.no.join(", ")}`:"— общего места нет: "+R.map(nm).join(", "))}
console.log("\nнеизвестные:");for(const s of all.filter(s=>!s.place.id))console.log(" ",s.file,"карта",s.map,"от",s.from.join(),"размер",s.size.join("×"),"таблички:",[...new Set(s.signs.flatMap(g=>JSON.stringify(g).match(/[А-Я]{1,2}-\d{1,3}/g)||[]))].slice(0,5).join(","));
