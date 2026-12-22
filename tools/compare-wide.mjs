// Сравнение «издалека и вблизи»: node tools/compare-wide.mjs <папка снимков карты> [временная папка]
// Из широкого снимка (wide_*) вырезается каждый соседний этаж, у которого есть обычный снимок, и сравнивается с ним:
// блок в блок и тем же распознаванием (tools/CheckRead.java). Вырезки для распознавания пишутся во временную папку.
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { readScan } from "./read-scan.mjs";

const dir = process.argv[2];
const tmp = process.argv[3] ?? path.join(dir, "..", "_compare");
fs.mkdirSync(tmp, { recursive: true });
// Скрытое античитом нутро стен сервер каждый раз заполняет случайно: такие расхождения не считаются.
const FAKE = /^minecraft:(tnt|barrier|gold_ore|redstone_block|purple_wool|lapis_block|stone)(\[|$)/;
const files = fs.readdirSync(dir).filter((f) => f.endsWith(".json.gz"));
const scans = files.map((f) => ({ f, s: readScan(path.join(dir, f)) }));
const wide = scans.filter((x) => x.f.startsWith("wide_"));
const near = scans.filter((x) => !x.f.startsWith("wide_") && !x.f.startsWith("cell_") && x.s.place.id);
const pairs = [];

for (const w of wide) {
  const [wx, wy, wz] = w.s.from, [wdx, wdy, wdz] = w.s.size;
  for (const n of near) {
    if (n.s.place.id === w.s.place.id || n.s.place.layer !== w.s.place.layer) continue;
    const [nx, ny, nz] = n.s.from, [ndx, ndy, ndz] = n.s.size;
    if (nx < wx || nz < wz || nx + ndx > wx + wdx || nz + ndz > wz + wdz || ny !== wy) continue;
    const kinds = new Map();
    let same = 0, diff = 0, fake = 0, unknown = 0;
    for (let y = ny; y < ny + ndy; y++)
      for (let z = nz; z < nz + ndz; z++)
        for (let x = nx; x < nx + ndx; x++) {
          const a = w.s.at(x, y, z), b = n.s.at(x, y, z);
          if (a === "?" || b === "?") unknown++;
          else if (a === b) same++;
          else if (FAKE.test(a) && FAKE.test(b)) fake++;
          else {
            diff++;
            const k = a.replace(/\[.*/, "") + " → " + b.replace(/\[.*/, "");
            kinds.set(k, (kinds.get(k) ?? 0) + 1);
          }
        }
    const far = Math.hypot(nx + ndx / 2 - w.s.player[0], nz + ndz / 2 - w.s.player[2]);
    // Вырезка того же размера с местом соседа: распознавание прочтёт её как обычный снимок.
    const cut = { ...w.s, place: n.s.place, from: n.s.from, size: n.s.size, player: n.s.player, item_map: undefined };
    // Номер 0 в палитре снимка всегда «не прогружено».
    const palette = ["?"], ids = new Map([["?", 0]]), runs = [];
    let last = -1, len = 0;
    for (let y = ny; y < ny + ndy; y++)
      for (let z = nz; z < nz + ndz; z++)
        for (let x = nx; x < nx + ndx; x++) {
          const st = w.s.at(x, y, z);
          if (!ids.has(st)) { ids.set(st, palette.length); palette.push(st); }
          const id = ids.get(st);
          if (id === last) len++;
          else { if (len) runs.push(last, len); last = id; len = 1; }
        }
    runs.push(last, len);
    const inside = (p) => p[0] >= nx && p[0] < nx + ndx && p[2] >= nz && p[2] < nz + ndz;
    cut.palette = palette; cut.runs = runs;
    cut.signs = w.s.signs.filter((g) => inside(g.pos));
    cut.entities = w.s.entities.filter((e) => inside(e.pos));
    for (const k of ["at", "counts"]) delete cut[k];
    const out = path.join(tmp, "far_" + n.f);
    fs.writeFileSync(out, zlib.gzipSync(JSON.stringify(cut)));
    pairs.push({ name: `${n.s.place.name} эт. ${n.s.place.floor}`, far: Math.round(far), same, diff, fake, unknown, kinds, near: n.f, cut: out,
      signs: [n.s.signs.length, cut.signs.length], ents: [n.s.entities.length, cut.entities.length] });
  }
}

for (const p of pairs.sort((a, b) => a.far - b.far)) {
  const top = [...p.kinds].sort((a, b) => b[1] - a[1]).slice(0, 5).map(([k, c]) => `${k}×${c}`).join(", ");
  console.log(`${p.name} · от игрока ${p.far} бл. · совпало ${p.same}, отличий ${p.diff}, нутро стен ${p.fake}, не прогружено ${p.unknown} · табличек ${p.signs[1]} из ${p.signs[0]} · сущностей ${p.ents[1]} из ${p.ents[0]}${top ? " · " + top : ""}`);
}
console.log(`\nпар «издалека — вблизи»: ${pairs.length}. Для распознавания: CheckRead на файлах far_* в ${tmp} и на их парах`);
fs.writeFileSync(path.join(tmp, "pairs.txt"), pairs.map((p) => p.cut + "\t" + path.join(dir, p.near) + "\n").join(""));
