// Чтение снимков /sbscan: node tools/read-scan.mjs <файл.json.gz> [высота над полом]
import fs from "node:fs";
import zlib from "node:zlib";
import { pathToFileURL } from "node:url";

/** Снимок с функцией at(x, y, z) по мировым координатам: состояние блока или "?", если чанк не был прогружен. */
export function readScan(file) {
  const scan = JSON.parse(zlib.gunzipSync(fs.readFileSync(file)).toString("utf8"));
  if (scan.format !== 1) throw new Error(`Неизвестный формат снимка: ${scan.format}`);
  const [dx, dy, dz] = scan.size;
  const [x0, y0, z0] = scan.from;
  const cells = new Uint16Array(dx * dy * dz);
  let at = 0;
  for (let i = 0; i < scan.runs.length; i += 2) {
    cells.fill(scan.runs[i], at, at + scan.runs[i + 1]);
    at += scan.runs[i + 1];
  }
  if (at !== cells.length) throw new Error(`Блоков ${at}, а должно быть ${cells.length}`);
  scan.at = (x, y, z) => {
    const i = x - x0, j = y - y0, k = z - z0;
    if (i < 0 || j < 0 || k < 0 || i >= dx || j >= dy || k >= dz) return undefined;
    return scan.palette[cells[(j * dz + k) * dx + i]];
  };
  scan.counts = () => {
    const n = new Map();
    for (const c of cells) n.set(scan.palette[c], (n.get(scan.palette[c]) ?? 0) + 1);
    return [...n].sort((a, b) => b[1] - a[1]);
  };
  return scan;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const scan = readScan(process.argv[2]);
  console.log(scan.map, JSON.stringify(scan.place), "размер", scan.size.join("×"), "сущностей", scan.entities.length, "табличек", scan.signs.length, "карта", scan.item_map ? "есть" : "нет");
  for (const [state, n] of scan.counts().slice(0, 25)) console.log(String(n).padStart(7), state);
  const y = scan.from[1] + 1 + Number(process.argv[3] ?? 2);
  console.log(`План на высоте y=${y} (# блок, . пусто, ? не прогружено)`);
  for (let z = scan.from[2]; z < scan.from[2] + scan.size[2]; z++) {
    let line = "";
    for (let x = scan.from[0]; x < scan.from[0] + scan.size[0]; x++) {
      const s = scan.at(x, y, z);
      line += s === "?" ? "?" : /(^|:)(cave_|void_)?air$/.test(s) ? "." : /door|bars|fence|trapdoor/.test(s) ? "+" : "#";
    }
    console.log(line);
  }
}
