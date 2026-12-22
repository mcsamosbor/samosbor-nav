package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Что мод увидел в мире: этажи и корпуса с внутриигровой карты. Хранится именно увиденное, а правки каждый раз
 * считаются заново, поэтому после изменения карты список не устаревает. Файлы: findings.json и «правки.txt».
 */
@Environment(EnvType.CLIENT)
final class FixList {
   /** С третьей версии этаж помнит посты, с четвёртой корпуса не берутся с застывшей карты. Старое перечитывается из снимков. */
   private static final int FORMAT = 4;
   private static final int FORMAT_POSTS = 3;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
   private static final String HUMAN = "список правок";
   private static final Map<String, Floor> FLOORS = new HashMap<>();
   private static final TreeMap<String, Seen> SEEN = new TreeMap<>();
   private static String loadedMap = "";
   private static MapTrust trust = new MapTrust();

   private FixList() {
   }

   /** @param far прочитан из соседнего корпуса */
   private record Floor(int blockId, int layer, String direction, String checked, FloorRead.Result result, boolean far) {
   }

   /** Корпус с внутриигровой карты: место и этажи, которые были подписаны на каждом слое. */
   static final class Seen {
      final String name;
      final int col;
      final int row;
      final boolean wide;
      final TreeMap<Integer, Integer> floors = new TreeMap<>();

      Seen(String name, int col, int row, boolean wide) {
         this.name = name;
         this.col = col;
         this.row = row;
         this.wide = wide;
      }

      boolean at(MapData.Block b) {
         return b.positionX == this.col && b.positionY == this.row && b.vertical() != this.wide;
      }

      boolean agrees(MapData.Block b) {
         return this.floors.entrySet().stream().anyMatch(e -> b.visibleOn(e.getKey()) && b.displayNumber(e.getKey() - b.layer) == e.getValue());
      }
   }

   /** Этаж вместе с правками относительно текущей карты. */
   record Entry(MapData.Block block, int slot, FloorRead.Result result, boolean far, List<FloorCheck.Finding> findings) {
      String title() {
         return this.block.name + " эт. " + this.block.displayFloor(this.slot) + (this.far ? " · видно из соседнего корпуса" : "");
      }
   }

   private static Path dir() {
      return WorldScan.dir().resolve(GridConfig.mapId);
   }

   private static void load() {
      if (loadedMap.equals(GridConfig.mapId)) {
         return;
      }

      loadedMap = GridConfig.mapId;
      FLOORS.clear();
      SEEN.clear();
      trust = new MapTrust();
      JsonObject o = NavIo.readObject(dir().resolve("findings.json"), HUMAN);
      int format = o == null ? 0 : NavIo.integer(o, "format", 1);
      if (format >= FORMAT_POSTS) {
         for (JsonElement e : o.getAsJsonArray("floors")) {
            JsonObject f = e.getAsJsonObject();
            Floor floor = new Floor(
               f.get("block_id").getAsInt(),
               f.get("layer").getAsInt(),
               f.get("direction").getAsString(),
               f.get("checked").getAsString(),
               result(f.getAsJsonObject("seen")),
               f.has("far") && f.get("far").getAsBoolean()
            );
            FLOORS.put(key(floor.blockId(), floor.layer()), floor);
         }
      }

      if (format == FORMAT) {
         for (JsonElement e : o.getAsJsonArray("blocks")) {
            JsonObject f = e.getAsJsonObject();
            Seen seen = new Seen(f.get("name").getAsString(), f.get("x").getAsInt(), f.get("y").getAsInt(), f.get("wide").getAsBoolean());
            f.getAsJsonObject("floors").entrySet().forEach(v -> seen.floors.put(Integer.valueOf(v.getKey()), v.getValue().getAsInt()));
            SEEN.put(key(seen), seen);
         }
      }
   }

   private static String key(int id, int layer) {
      return id + ":" + layer;
   }

   private static String key(Seen s) {
      return s.name + ":" + s.col + ":" + s.row + ":" + s.wide;
   }

   /** @param far прочитан издалека: то, что видели вблизи, такое чтение не заменяет */
   static void put(MapData.Block b, int layer, FloorRead.Result r, boolean far) {
      load();
      Floor old = FLOORS.get(key(b.id, layer));
      if (far && old != null && !old.far()) {
         return;
      }

      if (old == null || old.far() != far || !old.result().equals(r) || !old.direction().equals(b.direction)) {
         FLOORS.put(key(b.id, layer), new Floor(b.id, layer, b.direction, LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(), r, far));
         save();
      }
   }

   /** Корпуса с карты в руке. Возвращает, что с картой не так: застывшей мод не верит. */
   static String see(List<MapRead.Label> labels, int layer) {
      load();
      if (trust.add(new MapTrust.Reading(labels, layer), FixList::signed).stream().map(r -> record(r.labels(), r.layer())).toList().contains(true)) {
         save();
      }

      return trust.stale();
   }

   /** Этаж корпуса на слое, если его слой подтверждён хотя бы одной табличкой и ни одной не опровергнут. */
   private static Integer signed(MapRead.Label label, int layer) {
      for (MapData.Block b : MapData.BLOCKS) {
         if (b.name.equalsIgnoreCase(label.name()) && b.positionX == label.col() && b.positionY == label.row() && b.visibleOn(layer)) {
            List<Floor> floors = FLOORS.values().stream().filter(f -> f.blockId() == b.id && f.result().signFloor() != null).toList();
            boolean sure = !floors.isEmpty() && floors.stream().allMatch(f -> b.visibleOn(f.layer()) && f.result().signFloor() == b.displayNumber(f.layer() - b.layer));
            return sure ? b.displayNumber(layer - b.layer) : null;
         }
      }

      return null;
   }

   /** Записываются только однозначные подписи: на двойном этаже у соседей по два номера. */
   private static boolean record(List<MapRead.Label> labels, int layer) {
      boolean changed = false;

      for (MapRead.Label l : labels) {
         if (l.floors().size() == 1) {
            Seen fresh = new Seen(l.name(), l.col(), l.row(), l.wide());
            Seen seen = SEEN.computeIfAbsent(key(fresh), k -> fresh);
            changed |= !l.floors().getFirst().equals(seen.floors.put(layer, l.floors().getFirst()));
         }
      }

      return changed;
   }

   static List<Entry> entries() {
      load();
      List<Entry> raw = new ArrayList<>();

      for (Floor f : FLOORS.values()) {
         MapData.Block b = MapData.byId(f.blockId());
         if (b != null && b.visibleOn(f.layer())) {
            FloorRead.Result r = b.direction.equals(f.direction())
               ? f.result()
               : b.direction.equals(FloorRead.opposite(f.direction())) ? f.result().opposite() : null;
            if (r != null) {
               raw.add(new Entry(b, f.layer() - b.layer, r, f.far(), List.of()));
            }
         }
      }

      Map<Integer, List<Entry>> blocks = raw.stream().collect(Collectors.groupingBy(e -> e.block().id));
      FloorCheck.Neighbors neighbors = (n, layer, pos) -> sure(blocks, n, layer, pos);
      List<Entry> out = new ArrayList<>();

      for (Entry e : raw) {
         List<Entry> floors = blocks.get(e.block().id);
         String hold = hold(floors);
         boolean turned = floors.stream().anyMatch(f -> f.result().turned());
         Set<String> moved = FloorRead.POSTS.stream()
            .filter(type -> floors.stream().anyMatch(f -> FloorCheck.unmarked(f.block(), f.slot(), f.result(), type)))
            .collect(Collectors.toSet());
         List<FloorCheck.Finding> findings = new ArrayList<>();

         for (FloorCheck.Finding f : FloorCheck.compare(e.block(), e.slot(), e.result(), neighbors, moved)) {
            // Что пост издалека не виден, ещё не значит, что его нет: это проверено только вблизи.
            if (e.far() && f.kind("place") && "remove".equals(f.edit().get("set").getAsString())) {
               continue;
            }

            // Посты привязаны к этажу, а не к сторонам корпуса, поэтому поворот им не мешает.
            String reason = hold != null ? hold : f.kind("turn") ? turnHold(floors) : turned && !f.kind("place") ? "сначала поверните корпус" : null;
            findings.add(reason == null ? f : f.held(reason));
         }

         out.add(new Entry(e.block(), e.slot(), e.result(), e.far(), findings));
      }

      out.sort(Comparator.comparing((Entry e) -> e.block().name).thenComparing(e -> e.block().id).thenComparing(e -> -e.slot()));
      return out;
   }

   /** Номер этажа должен хотя бы раз совпасть с табличкой и ни разу не разойтись: иначе у корпуса неверный слой. */
   /** Слой корпуса точно неверен: таблички показывают другие этажи. */
   static String mismatch(MapData.Block b) {
      load();
      return FLOORS.values().stream().anyMatch(f -> f.blockId() == b.id && f.result().signFloor() != null && b.visibleOn(f.layer())
         && f.result().signFloor() != b.displayNumber(f.layer() - b.layer)) ? "номера этажей не совпадают с табличками" : null;
   }

   private static String hold(List<Entry> floors) {
      boolean ok = false;

      for (Entry e : floors) {
         Integer sign = e.result().signFloor();
         if (sign != null) {
            if (sign != e.block().displayNumber(e.slot())) {
               return "номера этажей не совпадают с табличками";
            }

            ok = true;
         }
      }

      return ok || drawn(floors.getFirst().block()) ? null : "нет таблички с этажом, чтобы проверить слой";
   }

   /** Слой подтверждён внутриигровой картой хотя бы на двух этажах, и ни один не расходится. */
   private static boolean drawn(MapData.Block b) {
      return SEEN.values().stream().anyMatch(s -> s.name.equalsIgnoreCase(b.name) && s.at(b) && s.floors.size() >= 2
         && s.floors.entrySet().stream().allMatch(e -> b.displayNumber(e.getKey() - b.layer) == e.getValue()));
   }

   private static String turnHold(List<Entry> floors) {
      if (floors.stream().anyMatch(e -> e.result().leftStairs() || e.result().rightStairs())) {
         return "на другом этаже лестницы стоят как на карте";
      }

      return floors.stream().filter(e -> e.result().turned()).count() >= 2 ? null : "проверьте ещё один этаж этого корпуса";
   }

   private static boolean sure(Map<Integer, List<Entry>> blocks, MapData.Block n, int layer, String pos) {
      for (Seen s : SEEN.values()) {
         if (s.name.equals(n.name) && s.at(n) && s.agrees(n)) {
            return true;
         }
      }

      List<Entry> floors = blocks.get(n.id);
      return floors != null
         && hold(floors) == null
         && floors.stream().anyMatch(e -> e.slot() == layer - n.layer && !e.result().turned() && e.result().exits().get(pos) == FloorRead.Exit.OPEN);
   }

   /** Чего нет на сайте или что стоит не там, по внутриигровой карте. */
   static List<BlockCheck.Fix> blockFixes() {
      load();
      return BlockCheck.check(SEEN.values().stream().map(s -> new BlockCheck.Drawn(s.name, s.col, s.row, s.wide, s.floors)).toList(), MapData.BLOCKS, MapData.LINKS);
   }

   static List<String> blocks() {
      return blockFixes().stream().map(BlockCheck.Fix::text).toList();
   }

   /** То же для корпусов, которые видны на карте прямо сейчас. */
   static List<String> blocks(List<MapRead.Label> labels) {
      return blockFixes().stream().filter(f -> labels.stream().anyMatch(l -> f.names().contains(l.name()))).map(BlockCheck.Fix::text).toList();
   }

   private static void save() {
      JsonObject root = new JsonObject();
      root.addProperty("format", FORMAT);
      root.addProperty("map", GridConfig.mapId);
      JsonArray floors = new JsonArray();
      FLOORS.values().stream().sorted(Comparator.comparing(Floor::blockId).thenComparing(Floor::layer)).forEach(f -> {
         MapData.Block b = MapData.byId(f.blockId());
         JsonObject o = new JsonObject();
         o.addProperty("block_id", f.blockId());
         o.addProperty("block", b == null ? "?" : b.name);
         o.addProperty("layer", f.layer());
         o.addProperty("direction", f.direction());
         o.addProperty("checked", f.checked());
         if (f.far()) {
            o.addProperty("far", true);
         }

         o.add("seen", json(f.result()));
         floors.add(o);
      });
      root.add("floors", floors);
      JsonArray blocks = new JsonArray();
      SEEN.values().forEach(s -> {
         JsonObject o = new JsonObject();
         o.addProperty("name", s.name);
         o.addProperty("x", s.col);
         o.addProperty("y", s.row);
         o.addProperty("wide", s.wide);
         JsonObject f = new JsonObject();
         s.floors.forEach((layer, floor) -> f.addProperty(layer.toString(), floor));
         o.add("floors", f);
         blocks.add(o);
      });
      root.add("blocks", blocks);
      NavIo.writeAtomic(dir().resolve("findings.json"), GSON.toJson(root), HUMAN);
      NavIo.writeAtomic(dir().resolve("правки.txt"), text(), HUMAN);
   }

   private static String text() {
      List<Entry> floors = entries();
      StringBuilder out = new StringBuilder(
         "Карта: " + GridConfig.mapName() + ". Проверено этажей: " + floors.size() + ". Стороны — как корпус виден на карте сайта.\n"
      );
      List<String> blocks = blocks();
      if (!blocks.isEmpty()) {
         out.append("\nКорпуса (по внутриигровой карте)\n");
         blocks.forEach(s -> out.append("  - ").append(s).append('\n'));
      }

      String last = "";

      for (Entry e : floors) {
         List<String> lines = lines(e);
         if (!lines.isEmpty()) {
            if (!e.block().name.equals(last)) {
               last = e.block().name;
               out.append('\n').append(last).append('\n');
            }

            out.append("  эт. ").append(e.block().displayFloor(e.slot())).append(e.result().special() ? " (без коридора, проверены только двери)" : "").append('\n');
            lines.forEach(s -> out.append("    - ").append(s).append('\n'));
         }
      }

      return out.toString();
   }

   private static List<String> lines(Entry e) {
      List<String> out = new ArrayList<>();
      e.findings().stream().filter(f -> f.level() == FloorCheck.Level.FIX).forEach(f -> out.add(f.text()));
      String ends = e.findings().stream().filter(f -> f.level() == FloorCheck.Level.END).map(FloorCheck.Finding::text).collect(Collectors.joining(", "));
      if (!ends.isEmpty()) {
         out.add("глухие торцы: " + ends);
      }

      e.findings().stream().filter(f -> f.level() == FloorCheck.Level.INFO).forEach(f -> out.add("(" + f.text() + ")"));
      return out;
   }

   static String summary() {
      List<Entry> floors = entries();
      long fix = floors.stream().flatMap(e -> e.findings().stream()).filter(f -> f.level() == FloorCheck.Level.FIX).count();
      long end = floors.stream().flatMap(e -> e.findings().stream()).filter(f -> f.level() == FloorCheck.Level.END).count();
      return "проверено этажей: "
         + floors.size()
         + " · расхождений: "
         + fix
         + " · глухих торцов: "
         + end
         + " · корпусов к правке: "
         + blocks().size()
         + " · "
         + dir().resolve("правки.txt");
   }

   /** Подобрать этажи из старых снимков, которых ещё нет в списке. Возвращает, сколько добавлено. */
   static int importScans() {
      load();
      Map<String, Path> latest = new LinkedHashMap<>();
      List<Path> all = new ArrayList<>();
      List<Path> wide = new ArrayList<>();

      try (Stream<Path> files = Files.isDirectory(dir()) ? Files.list(dir()) : Stream.empty()) {
         files.filter(p -> p.getFileName().toString().endsWith(".json.gz"))
            .sorted(Comparator.comparing(p -> p.getFileName().toString().replaceAll(".*_(\\d{8}-\\d{6})\\.json\\.gz", "$1")))
            .forEach(p -> {
               if (p.getFileName().toString().startsWith("wide_")) {
                  wide.add(p);
                  return;
               }

               all.add(p);
               latest.put(p.getFileName().toString().replaceAll("_\\d{8}-\\d{6}\\.json\\.gz", ""), p);
            });
      } catch (Exception exception) {
         NavIo.warn("снимки не прочитались", exception);
      }

      int added = 0;
      List<MapTrust.Reading> maps = new ArrayList<>();

      for (Path p : all) {
         try (InputStreamReader in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(p)), StandardCharsets.UTF_8)) {
            JsonObject scan = JsonParser.parseReader(in).getAsJsonObject();
            JsonObject place = scan.getAsJsonObject("place");
            int layer = place.get("layer").getAsInt();
            MapTrust.Reading map = map(scan, layer);
            if (map != null) {
               maps.add(map);
            }

            MapData.Block b = !latest.containsValue(p) ? null : place.has("id") ? MapData.byId(place.get("id").getAsInt()) : null;
            if (b != null && !FLOORS.containsKey(key(b.id, layer))) {
               FLOORS.put(key(b.id, layer), new Floor(b.id, layer, b.direction, scan.get("time").getAsString(), read(scan, b), false));
               added++;
            }
         } catch (Exception exception) {
            NavIo.warn("снимок " + p.getFileName() + " не прочитался", exception);
         }
      }

      // Широкие снимки: соседние корпуса на той же высоте.
      for (Path p : wide) {
         try (InputStreamReader in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(p)), StandardCharsets.UTF_8)) {
            JsonObject scan = JsonParser.parseReader(in).getAsJsonObject();
            int layer = scan.getAsJsonObject("place").get("layer").getAsInt();
            int[] from = ints(scan.getAsJsonArray("from"));
            int[] size = ints(scan.getAsJsonArray("size"));

            for (MapData.Block b : MapData.BLOCKS) {
               WorldScan.Area a = b.visibleOn(layer) ? WorldScan.area(b, layer) : null;
               Floor old = a == null ? null : FLOORS.get(key(b.id, layer));
               if (a != null && (old == null || old.far()) && a.x() >= from[0] && a.z() >= from[2] && a.x() + a.dx() <= from[0] + size[0] && a.z() + a.dz() <= from[2] + size[2]) {
                  FLOORS.put(key(b.id, layer), new Floor(b.id, layer, b.direction, scan.get("time").getAsString(), read(scan, b), true));
                  added += old == null ? 1 : 0;
               }
            }
         } catch (Exception exception) {
            NavIo.warn("снимок " + p.getFileName() + " не прочитался", exception);
         }
      }

      // Карты — после этажей: застывшую выдают корпуса, подтверждённые табличками.
      boolean changed = added > 0;
      MapTrust past = new MapTrust();

      for (MapTrust.Reading map : maps) {
         for (MapTrust.Reading r : past.add(map, FixList::signed)) {
            changed |= record(r.labels(), r.layer());
         }
      }

      if (changed) {
         save();
      }

      return added;
   }

   /** Внутриигровая карта из снимка: читается по тем же правилам, что и в руке. */
   private static MapTrust.Reading map(JsonObject scan, int layer) {
      JsonObject map = scan.has("item_map") ? scan.getAsJsonObject("item_map") : null;
      JsonArray player = scan.getAsJsonArray("player");
      double floor = GridConfig.y0 + (layer - GridConfig.layer0) * GridConfig.floorH;
      if (map != null && map.get("in_hand").getAsBoolean() && player.get(1).getAsDouble() - floor < 2.5) {
         for (JsonElement e : map.getAsJsonArray("marks")) {
            JsonObject mark = e.getAsJsonObject();
            if (mark.get("sprite").getAsString().equals("minecraft:player")) {
               JsonArray at = mark.getAsJsonArray("at");
               return new MapTrust.Reading(
                  MapRead.read(
                     Base64.getDecoder().decode(map.get("colors").getAsString()),
                     player.get(0).getAsDouble() - at.get(0).getAsDouble() / 2.0 - 64.0,
                     player.get(2).getAsDouble() - at.get(1).getAsDouble() / 2.0 - 64.0,
                     (int)Math.round(GridConfig.x0),
                     (int)Math.round(GridConfig.z0)
                  ),
                  layer
               );
            }
         }
      }

      return null;
   }

   private static FloorRead.Result read(JsonObject scan, MapData.Block b) {
      int[] from = ints(scan.getAsJsonArray("from"));
      int[] size = ints(scan.getAsJsonArray("size"));
      JsonArray palette = scan.getAsJsonArray("palette");
      byte[] kinds = new byte[palette.size()];

      for (int i = 1; i < kinds.length; i++) {
         kinds[i] = FloorRead.classify(palette.get(i).getAsString());
      }

      byte[] cells = new byte[size[0] * size[1] * size[2]];
      JsonArray runs = scan.getAsJsonArray("runs");
      int at = 0;

      for (int i = 0; i < runs.size(); i += 2) {
         int to = at + runs.get(i + 1).getAsInt();
         Arrays.fill(cells, at, to, kinds[runs.get(i).getAsInt()]);
         at = to;
      }

      List<FloorRead.Sign> signs = new ArrayList<>();

      for (JsonElement e : scan.getAsJsonArray("signs")) {
         int[] pos = ints(e.getAsJsonObject().getAsJsonArray("pos"));
         StringBuilder text = new StringBuilder();
         e.getAsJsonObject().getAsJsonArray("text").forEach(line -> text.append(line.getAsString()));
         signs.add(new FloorRead.Sign(pos[0], pos[1], pos[2], text.toString()));
      }

      WorldScan.Area a = WorldScan.area(b, scan.getAsJsonObject("place").get("layer").getAsInt());
      return FloorRead.read(
         new FloorRead.Grid(from[0], from[1], from[2], size[0], size[1], size[2], cells).crop(a.x(), a.z(), a.dx(), a.dz()),
         b.direction,
         (int)Math.round(WorldGuess.xMinD(b)),
         (int)Math.round(WorldGuess.zMinD(b)),
         from[1] + 1,
         signs
      );
   }

   private static int[] ints(JsonArray a) {
      int[] out = new int[a.size()];

      for (int i = 0; i < out.length; i++) {
         out[i] = a.get(i).getAsInt();
      }

      return out;
   }

   private static JsonObject json(FloorRead.Result r) {
      JsonObject o = new JsonObject();
      JsonObject exits = new JsonObject();
      r.exits().forEach((pos, exit) -> exits.addProperty(pos, exit.name().toLowerCase()));
      o.add("exits", exits);
      o.addProperty("left_free", r.leftFree());
      o.addProperty("right_free", r.rightFree());
      o.addProperty("left_stairs", r.leftStairs());
      o.addProperty("right_stairs", r.rightStairs());
      o.addProperty("left_lift", r.leftLift());
      o.addProperty("right_lift", r.rightLift());
      o.addProperty("far_left", r.farLeft());
      o.addProperty("far_right", r.farRight());
      o.addProperty("special", r.special());
      JsonArray posts = new JsonArray();
      r.posts().forEach(posts::add);
      o.add("posts", posts);
      o.addProperty("hall", r.hall().name().toLowerCase());
      o.addProperty("sign_floor", r.signFloor());
      o.addProperty("sign_name", r.signName());
      return o;
   }

   private static FloorRead.Result result(JsonObject o) {
      Map<String, FloorRead.Exit> exits = new LinkedHashMap<>();
      FloorRead.EXITS.keySet().forEach(pos -> exits.put(pos, FloorRead.Exit.valueOf(o.getAsJsonObject("exits").get(pos).getAsString().toUpperCase())));
      return new FloorRead.Result(
         exits,
         o.get("left_free").getAsBoolean(),
         o.get("right_free").getAsBoolean(),
         o.get("left_stairs").getAsBoolean(),
         o.get("right_stairs").getAsBoolean(),
         o.get("left_lift").getAsBoolean(),
         o.get("right_lift").getAsBoolean(),
         o.get("far_left").getAsBoolean(),
         o.get("far_right").getAsBoolean(),
         o.get("special").getAsBoolean(),
         o.getAsJsonArray("posts").asList().stream().map(JsonElement::getAsString).toList(),
         // В записях до 1.5.1 коридор не проверялся: о нём судим, когда игрок пройдёт там снова.
         o.has("hall") ? FloorRead.Hall.valueOf(o.get("hall").getAsString().toUpperCase()) : FloorRead.Hall.UNKNOWN,
         o.get("sign_floor").isJsonNull() ? null : o.get("sign_floor").getAsInt(),
         o.get("sign_name").isJsonNull() ? null : o.get("sign_name").getAsString()
      );
   }
}
