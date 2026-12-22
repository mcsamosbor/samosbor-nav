// Черновик распознавания: сверяет снимки /sbscan с базой карты (только чтение).
// node tools/check-scan.mjs [--all] <файлы.json.gz>   (--all — показать и совпадения)
import { readScan } from "./read-scan.mjs";

const URL_ = "https://ywjyqxjowzaxnqipktfj.supabase.co/rest/v1";
const KEY = "sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY";
const get = async (p) => (await fetch(URL_ + p, { headers: { apikey: KEY } })).json();

const AIR = /(^|:)(cave_|void_)?air$/;
const SOFT = /carpet|snow\[|_sign|button|tripwire|:light|torch|_pressure_plate|lever|:vine|glow_lichen|short_grass|fern|_rail|:rail|redstone_wire|cobweb|:water(\[|$)|:ladder|structure_void|skull|_head|banner|coral_wall_fan|coral_fan|candle|sculk_vein|hanging_roots|seagrass|:kelp|_trapdoor\[.*open=true|_bars(\[|$)/;
const soft = (s) => s !== undefined && s !== "?" && (AIR.test(s) || SOFT.test(s));
const door = (s) => s !== undefined && /_door\[|fence_gate/.test(s);

/** Координаты выходов и пролётов в корпусе 66×33, смотрящем вверх; остальные направления получаются поворотом. */
const EXITS = { up_left: [16.5, 0], up_right: [49.5, 0], right: [66, 16.5], down_right: [49.5, 33], down_left: [16.5, 33], left: [0, 16.5] };
const TURN = { up: (u, v) => [u, v], down: (u, v) => [66 - u, 33 - v], right: (u, v) => [33 - v, u], left: (u, v) => [v, 66 - u] };
const BACK = { up: (x, z) => [x, z], down: (x, z) => [66 - x, 33 - z], right: (x, z) => [z, 33 - x], left: (x, z) => [66 - z, x] };
const ORIGIN = { main: [-16, -16], pve: [17, 17] };

export function analyse(s, b) {
  const d = b.data, dir = d.direction;
  const [ox, oz] = ORIGIN[s.map];
  const x0 = ox + b.position_x * 33, z0 = oz - (b.position_y + 1) * 33, y0 = s.from[1];
  const wide = dir === "up" || dir === "down", W = wide ? 66 : 33, H = wide ? 33 : 66;
  const key = (x, y, z) => `${x},${y},${z}`;
  const free = (x, y, z) => [0, 1].every((h) => soft(s.at(x, y + h, z)) || door(s.at(x, y + h, z)));
  const stand = (x, y, z) => free(x, y, z) && s.at(x, y - 1, z) !== undefined && !soft(s.at(x, y - 1, z));
  /** Заливка от всей оси коридора, как ходил бы игрок: шаг вверх на блок, вниз до трёх. */
  const flood = (doors) => {
    const seen = new Map(), q = [];
    for (let u = 12; u <= 54; u++) for (const v of [15.5, 16.5, 17.5]) {
      const [a, c] = TURN[dir](u + 0.5, v), x = Math.floor(x0 + a), z = Math.floor(z0 + c);
      for (const y of [y0 + 1, y0 + 2]) if (stand(x, y, z)) { q.push([x, y, z]); break; }
    }
    q.forEach((c) => seen.set(key(...c), c));
    while (q.length) {
      const [x, y, z] = q.shift();
      for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (const dy of [0, 1, -1, -2, -3]) {
        const n = [x + dx, y + dy, z + dz];
        if (seen.has(key(...n)) || !stand(...n)) continue;
        if (!doors && [0, 1].some((h) => door(s.at(n[0], n[1] + h, n[2])))) continue;
        if (dy > 0 && !soft(s.at(x, y + 2, z))) continue;
        if (dy < 0) { let ok = true; for (let h = n[1] + 2; h <= y + 1; h++) if (!soft(s.at(n[0], h, n[2]))) ok = false; if (!ok) continue; }
        seen.set(key(...n), n); q.push(n);
      }
    }
    return [...seen.values()];
  };
  const walk = flood(false);
  /** Рамка дверного проёма: своя пара терракоты — дверь закрыта, своя и соседская — корпуса соединены. */
  const frameAt = (X, Z) => {
    let frame = 0;
    for (let dx = -5; dx <= 4; dx++) for (let dz = -5; dz <= 4; dz++) if (/brown_glazed_terracotta/.test(s.at(Math.floor(X) + dx, y0 + 1, Math.floor(Z) + dz) ?? "")) frame++;
    return frame >= 4 ? "open" : frame >= 2 ? "gate" : "closed";
  };
  // Особый этаж: вместо коридора зал или глухая перегородка, по пролётам там судить нельзя.
  let hall = 0;
  for (let u = 12; u <= 54; u++) { const [a, c] = TURN[dir](u + 0.5, 16.5); if ([1, 2].some((h) => stand(Math.floor(x0 + a), y0 + h, Math.floor(z0 + c)))) hall++; }
  const special = hall < 26;
  const exits = {};
  for (const [pos, uv] of Object.entries(EXITS)) {
    const [a, c] = TURN[dir](...uv), X = x0 + a, Z = z0 + c;
    const out = walk.some(([x, , z]) => Math.abs(x + 0.5 - X) <= 3.5 && Math.abs(z + 0.5 - Z) <= 3.5 && (x < x0 || x >= x0 + W || z < z0 || z >= z0 + H));
    exits[pos] = out ? "open" : frameAt(X, Z);
  }
  const up = [];
  for (const [x, y, z] of walk) if (y >= y0 + 7) {
    const [u, v] = BACK[dir](x + 0.5 - x0, z + 0.5 - z0);
    if (!up.some((c) => Math.abs(c[0] - u) < 10 && Math.abs(c[1] - v) < 10)) up.push([Math.round(u), Math.round(v)]);
  }
  // Пролёт свободен, если из коридора можно войти в его клетку; названия — как в базе.
  const flights = {};
  for (const [name, u0] of [["left_flight", 2], ["right_flight", 56]]) flights[name] = walk.some(([x, , z]) => {
    const [u, v] = BACK[dir](x + 0.5 - x0, z + 0.5 - z0);
    return u >= u0 && u <= u0 + 8 && v >= 2 && v <= 9;
  }) ? "free" : "blocked";
  return { exits, up, flights, special, cells: walk.length };
}

if (process.argv[1]?.endsWith("check-scan.mjs")) {
  const all = process.argv.includes("--all");
  const files = process.argv.slice(2).filter((a) => !a.startsWith("--"));
  const BL = await get("/blocks?select=id,layer,position_x,position_y,data&limit=3000"), TR = await get("/transitions?select=*&limit=3000");
  const sum = { exitOk: 0, exitBad: 0, defOk: 0, defBad: 0, trOk: 0, trBad: 0, flOk: 0, flBad: 0, fdOk: 0, fdBad: 0 }, ups = [];
  for (const f of files) {
    const s = readScan(f), b = BL.find((b) => b.id === s.place.id);
    if (!b) continue;
    const r = analyse(s, b), slot = s.place.slot, fd = b.data.floors_data?.[slot] ?? {}, pd = fd.passages_data ?? {};
    const lines = [];
    for (const pos of Object.keys(EXITS)) {
      const real = r.exits[pos] !== "closed";
      const tr = TR.some((t) => (t.from_block_id === b.id && t.from_floor === slot && t.from_position === pos) || (t.to_block_id === b.id && t.to_floor === slot && t.to_position === pos));
      const marked = pd[pos] !== undefined || tr, map = tr || (pd[pos] ?? (pos === "left" || pos === "right" ? "normal" : "noway")) !== "noway";
      const ok = real === map;
      if (tr) sum[ok ? "trOk" : "trBad"]++; else if (marked) sum[ok ? "exitOk" : "exitBad"]++; else sum[ok ? "defOk" : "defBad"]++;
      if (all || (!ok && marked)) lines.push(`    ${ok ? "ok " : "НЕ "} ${pos.padEnd(10)} мир ${r.exits[pos].padEnd(6)} карта ${tr ? "переход" : (pd[pos] ?? "не отмечено")}`);
    }
    for (const k of ["left_flight", "right_flight"]) {
      const type = b.data[k]?.type; if (!type || type === "elevator" || r.special) continue;
      const st = fd.flight_statuses?.[k], ok = r.flights[k] === (st ?? "free");
      sum[st ? (ok ? "flOk" : "flBad") : ok ? "fdOk" : "fdBad"]++;
      if (all || !ok) lines.push(`    ${ok ? "ok " : "НЕ "} ${k} мир ${r.flights[k]} карта ${st ?? "не отмечено (free)"}`);
    }
    ups.push({ name: b.data.name, floor: s.place.floor, up: r.up, L: b.data.left_flight?.type, R: b.data.right_flight?.type, M: b.data.middle_flight?.type, st: fd.flight_statuses });
    console.log(`${b.data.name} эт ${s.place.floor} (слот ${slot}, ${b.data.direction}) клеток ${r.cells}${r.special ? " ОСОБЫЙ" : ""} | вверх ${r.up.map((u) => u.join("/")).join(" ") || "-"} | L ${b.data.left_flight?.type ?? "-"} R ${b.data.right_flight?.type ?? "-"} M ${b.data.middle_flight?.type ?? "-"} ${JSON.stringify(fd.flight_statuses ?? {})}`);
    lines.forEach((l) => console.log(l));
  }
  console.log(`\nПереходы: совпало ${sum.trOk}, нет ${sum.trBad} · отмеченные вручную: совпало ${sum.exitOk}, нет ${sum.exitBad} · не отмеченные (значение по умолчанию): совпало ${sum.defOk}, нет ${sum.defBad}\nПролёты лестниц: отмеченные совпало ${sum.flOk}, нет ${sum.flBad} · не отмеченные: свободны ${sum.fdOk}, в мире перекрыты ${sum.fdBad}`);
}
