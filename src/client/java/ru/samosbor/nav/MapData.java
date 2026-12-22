package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpClient.Version;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

@Environment(EnvType.CLIENT)
public final class MapData {
   /** Пролёт посреди коридора: у корпуса он не общий, а свой на каждой паре этажей. */
   public static final String HALL = "hall_flight";
   /** Низ и верх такой лестницы: на нижнем и на верхнем этаже они в разных половинах коридора. */
   static final String HALL_FOOT = "hall_foot";
   static final String HALL_TOP = "hall_top";
   private static final String API = "https://ywjyqxjowzaxnqipktfj.supabase.co";
   private static final String KEY = "sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY";
   private static final int PAGE = 64;
   private static final int HARD_CAP = 20000;
   private static final int MAX_PAGES = 400;
   private static final int MAX_FLOORS = 400;
   private static final long FRESH_MS = 60000L;
   private static final long STALL_MS = 60000L;
   private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
      Thread thread = new Thread(r, "samosbor-map");
      thread.setDaemon(true);
      return thread;
   });
   private static final HttpClient HTTP = HttpClient.newBuilder()
      .version(Version.HTTP_1_1)
      .connectTimeout(Duration.ofSeconds(8L))
      .followRedirects(Redirect.NORMAL)
      .executor(POOL)
      .build();
   public static final List<MapData.Block> BLOCKS = new ArrayList<>();
   private static final Map<Integer, MapData.Block> BLOCKS_BY_ID = new HashMap<>();
   public static final List<MapData.Link> LINKS = new ArrayList<>();
   private static final Map<Long, List<MapData.Door>> DOORS = new HashMap<>();
   public static volatile boolean ready;
   public static volatile String error = "";
   private static volatile boolean fetching;
   private static volatile long fetchAt;
   private static volatile int epoch;
   private static volatile int version;
   private static long lastOkAt;
   private static long nextTryAt;
   private static int failStreak;
   private static String lastSig = "";
   private static final List<Consumer<Boolean>> WAIT = new ArrayList<>();

   private MapData() {
   }

   public static MapData.Block byId(int id) {
      return BLOCKS_BY_ID.get(id);
   }

   public static int unrecordedDoors(MapData.Block b) {
      if (b == null) {
         return 0;
      }

      int i = 0;

      for (Entry<Integer, Map<String, String>> entry : b.passages.entrySet()) {
         for (Entry<String, String> entry1 : entry.getValue().entrySet()) {
            String s = norm(entry1.getValue());
            if ("normal".equals(s) || "stairs_up".equals(s) || "stairs_down".equals(s)) {
               String s1 = posOf(entry1.getKey());
               boolean flag = false;

               for (MapData.Link mapdata$link : LINKS) {
                  if (mapdata$link.fromId == b.id && mapdata$link.fromFloor == entry.getKey() && s1.equals(mapdata$link.fromPos)
                     || mapdata$link.toId == b.id && mapdata$link.toFloor == entry.getKey() && s1.equals(mapdata$link.toPos)) {
                     flag = true;
                     break;
                  }
               }

               if (!flag) {
                  i++;
               }
            }
         }
      }

      return i;
   }

   public static int version() {
      return version;
   }

   public static void reindex() {
      BLOCKS_BY_ID.clear();

      for (MapData.Block mapdata$block : BLOCKS) {
         BLOCKS_BY_ID.put(mapdata$block.id, mapdata$block);
      }

      reindexExits();
      version++;
   }

   public static void reindexExits() {
      DOORS.clear();

      for (MapData.Link mapdata$link : LINKS) {
         MapData.Block mapdata$block = byId(mapdata$link.fromId);
         MapData.Block mapdata$block1 = byId(mapdata$link.toId);
         if (mapdata$block != null && mapdata$block1 != null) {
            double[] adouble = Geom.shared(mapdata$block, mapdata$link.fromPos, mapdata$block1, mapdata$link.toPos);
            addDoor(mapdata$block, mapdata$link.fromFloor, mapdata$link.fromPos, mapdata$block1.id, mapdata$link.toFloor, adouble);
            addDoor(mapdata$block1, mapdata$link.toFloor, mapdata$link.toPos, mapdata$block.id, mapdata$link.fromFloor, adouble);
         }
      }
   }

   public static void sampleDoor(MapData.Block here, int floor, String pos, MapData.Block other) {
      double[] adouble = Geom.door(here, pos);
      if (adouble != null && here != null && other != null) {
         addDoor(here, floor, pos, other.id, floor, adouble);
      }
   }

   private static void addDoor(MapData.Block here, int floor, String pos, int otherId, int otherFloor, double[] cell) {
      int i = here.id;
      String s = Geom.onBorder(here, cell) ? Geom.sideOf(here, cell) : "";
      if (s.isEmpty()) {
         cell = Geom.face(here, byId(otherId));
         s = Geom.sideOf(here, cell);
      }

      if (!s.isEmpty()) {
         List<MapData.Door> list = DOORS.computeIfAbsent(pack(i, floor), k -> new ArrayList<>());

         for (MapData.Door mapdata$door : list) {
            if (mapdata$door.otherId == otherId && mapdata$door.otherFloor == otherFloor && mapdata$door.cell[0] == cell[0] && mapdata$door.cell[1] == cell[1]) {
               return;
            }
         }

         list.add(new MapData.Door(pos == null ? "" : pos, s, otherId, otherFloor, cell));
      }
   }

   public static List<MapData.Door> doors(MapData.Block b, int slot) {
      if (b == null) {
         return List.of();
      }

      List<MapData.Door> list = DOORS.get(pack(b.id, slot));
      int i = b.displayNumber(slot);
      List<MapData.Door> list1 = i == slot ? null : DOORS.get(pack(b.id, i));
      if (list1 == null) {
         return list == null ? List.of() : list;
      }

      if (list == null) {
         return list1;
      }

      List<MapData.Door> list2 = new ArrayList<>(list);

      for (MapData.Door mapdata$door : list1) {
         boolean flag = false;

         for (MapData.Door mapdata$door1 : list) {
            if (mapdata$door1.otherId == mapdata$door.otherId && mapdata$door1.cell[0] == mapdata$door.cell[0] && mapdata$door1.cell[1] == mapdata$door.cell[1]
               )
             {
               flag = true;
               break;
            }
         }

         if (!flag) {
            list2.add(mapdata$door);
         }
      }

      return list2;
   }

   public static boolean doorOn(MapData.Block b, int slot, String side) {
      for (MapData.Door mapdata$door : doors(b, slot)) {
         if (side.equals(mapdata$door.side)) {
            return true;
         }
      }

      return false;
   }

   private static long pack(int id, int floor) {
      return (long)id << 32 | floor & 4294967295L;
   }

   public static float alongT(MapData.Block b, String pos) {
      if (b == null) {
         return 0.5F;
      }

      double[] adouble = pos == null || !pos.contains("flight") && !pos.startsWith("middle") ? Geom.door(b, pos) : Geom.flight(b, pos);
      return adouble == null ? 0.5F : (float)Geom.along(b, adouble);
   }

   public static String linkPos(MapData.Block here, int floor, MapData.Block other) {
      if (here != null && other != null) {
         String s = "";
         int i = here.displayNumber(floor);

         for (MapData.Link mapdata$link : LINKS) {
            if (mapdata$link.fromId == here.id && mapdata$link.toId == other.id) {
               if (mapdata$link.fromFloor == floor || mapdata$link.fromFloor == i) {
                  return mapdata$link.fromPos;
               }

               if (s.isEmpty()) {
                  s = mapdata$link.fromPos;
               }
            }

            if (mapdata$link.toId == here.id && mapdata$link.fromId == other.id) {
               if (mapdata$link.toFloor == floor || mapdata$link.toFloor == i) {
                  return mapdata$link.toPos;
               }

               if (s.isEmpty()) {
                  s = mapdata$link.toPos;
               }
            }
         }

         return s;
      } else {
         return "";
      }
   }

   public static boolean hallEnd(MapData.Block b, String side) {
      return Geom.hallEnd(b, side);
   }

   public static MapData.Block byName(String name) {
      if (name == null) {
         return null;
      }

      String s = norm(name);
      if (s.isEmpty()) {
         return null;
      }

      for (MapData.Block mapdata$block : BLOCKS) {
         if (norm(mapdata$block.name).equals(s)) {
            return mapdata$block;
         }
      }

      String s2 = lookalike(s);
      if (!s2.equals(s)) {
         for (MapData.Block mapdata$block1 : BLOCKS) {
            if (norm(mapdata$block1.name).equals(s2)) {
               return mapdata$block1;
            }
         }
      }

      String s3 = tag(s);
      String s4 = tag(s2);
      if (!s3.isEmpty()) {
         for (MapData.Block mapdata$block2 : BLOCKS) {
            String s1 = tag(norm(mapdata$block2.name));
            if (s1.equals(s3) || s1.equals(s4)) {
               return mapdata$block2;
            }
         }
      }

      return null;
   }

   public static String norm(String s) {
      return (s == null ? "" : s).trim().toLowerCase().replace('ё', 'е');
   }

   private static String tag(String s) {
      StringBuilder stringbuilder = new StringBuilder();
      char c0 = 0;

      for (int i = 0; i < s.length(); i++) {
         char c1 = s.charAt(i);
         if (Character.isLetterOrDigit(c1)) {
            if (c1 == '0' && !Character.isDigit(c0)) {
               c0 = 0;
            } else {
               stringbuilder.append(c1);
               c0 = c1;
            }
         }
      }

      return stringbuilder.toString();
   }

   private static String lookalike(String s) {
      if (s.isEmpty()) {
         return s;
      }

      char c0 = s.charAt(0);

      char c1 = switch (c0) {
         case 'a' -> 'а';
         case 'b' -> 'в';
         case 'c' -> 'с';
         default -> c0;
         case 'e' -> 'е';
         case 'h' -> 'н';
         case 'k' -> 'к';
         case 'm' -> 'м';
         case 'o' -> 'о';
         case 'p' -> 'р';
         case 't' -> 'т';
         case 'x' -> 'х';
         case 'y' -> 'у';
      };
      return c1 == c0 ? s : c1 + s.substring(1);
   }

   public static String placeLabel(String type) {
      if (type != null && !type.isBlank()) {
         String s = Style.PLACE_RU.get(type);
         return s != null ? s : humanize(type);
      } else {
         return "место";
      }
   }

   public static String placeIcon(String type) {
      String s = type == null ? null : Style.PLACE_ICON.get(type);
      return s != null ? s : shortTag(type);
   }

   public static List<String> placeTypes() {
      Set<String> set = new LinkedHashSet<>();

      for (MapData.Block mapdata$block : BLOCKS) {
         for (MapData.Place mapdata$place : mapdata$block.places) {
            if (mapdata$place.type != null && !mapdata$place.type.isBlank()) {
               set.add(mapdata$place.type);
            }
         }
      }

      return new ArrayList<>(set);
   }

   private static void learnPlace(String type) {
      if (type != null && !type.isBlank()) {
         Style.PLACE_RU.putIfAbsent(type, humanize(type));
         Style.PLACE_ICON.putIfAbsent(type, shortTag(type));
      }
   }

   private static String humanize(String type) {
      String s = type.trim().replace('_', ' ').replace('-', ' ').trim();
      return s.isEmpty() ? "место" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
   }

   private static String shortTag(String type) {
      if (type == null) {
         return "?";
      }

      StringBuilder stringbuilder = new StringBuilder();

      for (int i = 0; i < type.length() && stringbuilder.length() < 2; i++) {
         char c0 = type.charAt(i);
         if (Character.isLetterOrDigit(c0)) {
            stringbuilder.append(Character.toUpperCase(c0));
         }
      }

      return stringbuilder.length() == 0 ? "?" : stringbuilder.toString();
   }

   public static void tick() {
      long i = System.currentTimeMillis();
      if (fetching && fetchAt != 0L && i - fetchAt > 60000L) {
         epoch++;
         fetching = false;
         if (!ready) {
            error = "таймаут карты, повтор…";
         }
      }

      if (!ready) {
         ensure(null);
      }
   }

   public static void ensure(Consumer<Boolean> done) {
      if (done != null) {
         WAIT.add(done);
      }

      if (BLOCKS.isEmpty()) {
         loadCache();
         if (BLOCKS.isEmpty()) {
            AtlasStore.apply();
         }

         if (!BLOCKS.isEmpty()) {
            ready = true;
            error = "";
         }
      }

      if (ready) {
         flush(true);
      }

      startFetch(false);
   }

   /** Сбросить загруженную карту и взять выбранную в {@link GridConfig#mapId}. Ответы по старой карте отбрасываются по epoch. */
   public static synchronized void switchMap() {
      epoch++;
      fetching = false;
      ready = false;
      lastSig = "";
      lastOkAt = 0L;
      nextTryAt = 0L;
      commit(List.of(), List.of());
      AtlasStore.load();
      ensure(null);
   }

   /** Перечитать карту с сайта, не сбрасывая показанную. */
   public static void refresh() {
      startFetch(true);
   }

   private static synchronized void startFetch(boolean force) {
      if (!fetching) {
         long i = System.currentTimeMillis();
         if (!force) {
            if (i < nextTryAt) {
               return;
            }

            if (ready && lastOkAt != 0L && i - lastOkAt < 60000L) {
               return;
            }
         }

         fetching = true;
         fetchAt = i;
         int j = ++epoch;
         if (!ready) {
            error = "загрузка";
         }

         String mapId = GridConfig.mapId;
         POOL.execute(() -> download(j, mapId));
      }
   }

   private static void download(int gen, String mapId) {
      try {
         String s = paged("/rest/v1/blocks?select=id,data,position_x,position_y,layer&map_id=eq." + mapId + "&order=id.asc");
         String s1 = paged("/rest/v1/transitions?select=id,from_block_id,to_block_id,from_floor,from_position,to_floor,to_position&map_id=eq." + mapId + "&order=id.asc");
         applyNetwork(gen, s, s1, null);
      } catch (Throwable throwable) {
         applyNetwork(gen, null, null, throwable);
      }
   }

   private static String paged(String path) throws Exception {
      JsonArray jsonarray = new JsonArray();
      int i = 0;
      int j = 0;

      while (i < 20000 && j++ < 400) {
         int k = i + 64 - 1;
         HttpResponse<String> httpresponse = HTTP.send(pageReq(path, i, k), BodyHandlers.ofString());
         if (httpresponse.statusCode() == 416) {
            break;
         }

         if (httpresponse.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + httpresponse.statusCode());
         }

         JsonElement jsonelement = JsonParser.parseString(httpresponse.body());
         if (!jsonelement.isJsonArray()) {
            throw new IllegalStateException("ответ не список");
         }

         JsonArray jsonarray1 = jsonelement.getAsJsonArray();

         for (JsonElement jsonelement1 : jsonarray1) {
            jsonarray.add(jsonelement1);
         }

         if (jsonarray1.size() == 0) {
            break;
         }

         i += jsonarray1.size();
         Integer integer = rangeTotal(httpresponse.headers().firstValue("Content-Range").orElse(""));
         if (integer != null ? i >= integer : jsonarray1.size() < 64) {
            break;
         }
      }

      return jsonarray.toString();
   }

   private static Integer rangeTotal(String range) {
      int i = range == null ? -1 : range.lastIndexOf(47);
      if (i >= 0 && i + 1 < range.length()) {
         String s = range.substring(i + 1).trim();
         if (!"*".equals(s)) {
            try {
               return Integer.parseInt(s);
            } catch (NumberFormatException numberformatexception) {
            }
         }
      }

      return null;
   }

   private static void applyNetwork(int gen, String blocksJson, String transJson, Throwable err) {
      Runnable runnable = () -> {
         if (gen == epoch) {
            boolean flag = false;

            try {
               if (err != null) {
                  fallbackLoad();
                  if (BLOCKS.isEmpty()) {
                     error = "нет сети к карте: " + brief(err);
                  }

                  markFail();
               } else {
                  String s = signature(blocksJson, transJson);
                  if (ready && !BLOCKS.isEmpty() && s.equals(lastSig)) {
                     markOk();
                  } else {
                     List<MapData.Block> list = readBlocks(blocksJson);
                     if (list.isEmpty()) {
                        if (BLOCKS.isEmpty()) {
                           fallbackLoad();
                        }

                        if (BLOCKS.isEmpty()) {
                           error = "пустой ответ карты";
                        }

                        markFail();
                     } else {
                        commit(list, readLinks(transJson, list));
                        AtlasStore.apply();
                        saveCache(blocksJson, transJson);
                        lastSig = s;
                        error = "";
                        flag = true;
                        markOk();
                     }
                  }
               }
            } catch (Throwable throwable) {
               if (BLOCKS.isEmpty()) {
                  fallbackLoad();
               }

               if (BLOCKS.isEmpty()) {
                  error = "ошибка данных: " + brief(throwable);
               }

               markFail();
            } finally {
               fetching = false;
               ready = !BLOCKS.isEmpty();
               if (ready && transientError(error)) {
                  error = "";
               }

               flush(ready);
               if (ready && flag) {
                  NavApp.recompute();
               }
            }
         }
      };
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null) {
         minecraft.execute(runnable);
      } else {
         runnable.run();
      }
   }

   private static boolean transientError(String e) {
      return e == null
         || e.isEmpty()
         || e.startsWith("загрузка")
         || e.startsWith("грузим")
         || e.startsWith("таймаут")
         || e.startsWith("повтор")
         || e.startsWith("нет сети")
         || e.startsWith("пустой ответ");
   }

   private static void markOk() {
      lastOkAt = System.currentTimeMillis();
      nextTryAt = 0L;
      failStreak = 0;
   }

   private static void markFail() {
      failStreak = Math.min(failStreak + 1, 5);
      nextTryAt = System.currentTimeMillis() + Math.min(30000L, 2000L * (1L << failStreak - 1));
   }

   private static void fallbackLoad() {
      if (BLOCKS.isEmpty()) {
         loadCache();
      }

      if (BLOCKS.isEmpty()) {
         AtlasStore.apply();
      }
   }

   private static String signature(String blocksJson, String transJson) {
      String s = blocksJson == null ? "" : blocksJson;
      String s1 = transJson == null ? "" : transJson;
      return s.length() + ":" + s.hashCode() + "/" + s1.length() + ":" + s1.hashCode();
   }

   private static String brief(Throwable e) {
      Throwable throwable = e;

      while (throwable.getCause() != null && throwable.getCause() != throwable) {
         throwable = throwable.getCause();
      }

      String s = throwable.getMessage();
      return s != null && !s.isBlank() ? s : throwable.getClass().getSimpleName();
   }

   private static Path cacheFile() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-map-" + GridConfig.mapId + ".json");
   }

   private static void loadCache() {
      Path path = cacheFile();
      if (Files.isRegularFile(path)) {
         try {
            JsonObject jsonobject = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            List<MapData.Block> list = jsonobject.has("blocks") ? readBlocks(jsonobject.get("blocks").toString()) : List.of();
            if (!list.isEmpty()) {
               commit(list, jsonobject.has("transitions") ? readLinks(jsonobject.get("transitions").toString(), list) : List.of());
            }
         } catch (Exception exception) {
            System.err.println("[samosbor-nav] кэш карты не прочитался: " + exception);
         }
      }
   }

   private static void saveCache(String blocksJson, String transJson) {
      if (blocksJson != null && transJson != null) {
         try {
            JsonObject jsonobject = new JsonObject();
            jsonobject.add("blocks", JsonParser.parseString(blocksJson));
            jsonobject.add("transitions", JsonParser.parseString(transJson));
            Files.writeString(cacheFile(), jsonobject.toString(), StandardCharsets.UTF_8);
         } catch (Exception exception) {
            System.err.println("[samosbor-nav] кэш карты не записался: " + exception);
         }
      }
   }

   private static void flush(boolean ok) {
      List<Consumer<Boolean>> list = new ArrayList<>(WAIT);
      WAIT.clear();

      for (Consumer<Boolean> consumer : list) {
         try {
            consumer.accept(ok);
         } catch (Exception exception) {
         }
      }
   }

   private static HttpRequest pageReq(String path, int from, int to) {
      return HttpRequest.newBuilder(URI.create(Account.api + path))
         .timeout(Duration.ofSeconds(15L))
         .header("apikey", "sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY")
         .header("Authorization", "Bearer sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY")
         .header("Range", from + "-" + to)
         .header("Prefer", "count=exact")
         .header("Accept", "application/json")
         .header("User-Agent", "samosbor-nav")
         .GET()
         .build();
   }

   static void commit(List<MapData.Block> blocks, List<MapData.Link> links) {
      BLOCKS.clear();
      BLOCKS.addAll(blocks);
      LINKS.clear();
      LINKS.addAll(links);

      for (MapData.Block mapdata$block : BLOCKS) {
         for (MapData.Place mapdata$place : mapdata$block.places) {
            learnPlace(mapdata$place.type);
         }
      }

      reindex();
   }

   private static List<MapData.Block> readBlocks(String json) {
      List<MapData.Block> list = new ArrayList<>();
      JsonElement jsonelement = JsonParser.parseString(json == null ? "[]" : json);
      if (!jsonelement.isJsonArray()) {
         return list;
      }

      Set<Integer> set = new HashSet<>();

      for (JsonElement jsonelement1 : jsonelement.getAsJsonArray()) {
         JsonObject jsonobject = obj(jsonelement1);
         if (jsonobject != null) {
            JsonObject jsonobject1 = jsonobject.has("data") && jsonobject.get("data").isJsonObject() ? jsonobject.getAsJsonObject("data") : jsonobject;
            Integer integer = num(jsonobject, "id");
            if (integer == null) {
               integer = num(jsonobject1, "id");
            }

            if (integer != null && set.add(integer)) {
               MapData.Block mapdata$block = new MapData.Block();
               mapdata$block.id = integer;
               mapdata$block.positionX = intOr(jsonobject, "position_x", intOr(jsonobject1, "position_x", 0));
               mapdata$block.positionY = intOr(jsonobject, "position_y", intOr(jsonobject1, "position_y", 0));
               mapdata$block.layer = intOr(jsonobject, "layer", intOr(jsonobject1, "layer", 0));
               mapdata$block.name = str(jsonobject1, "name", str(jsonobject, "name", "?"));
               mapdata$block.type = blockType(str(jsonobject1, "type", str(jsonobject, "type", "residential")));
               mapdata$block.direction = direction(str(jsonobject1, "direction", str(jsonobject, "direction", "up")));
               mapdata$block.minFloor = intOr(jsonobject1, "min_floor", 0);
               mapdata$block.maxFloor = intOr(jsonobject1, "max_floor", 0);
               if (mapdata$block.maxFloor < mapdata$block.minFloor) {
                  mapdata$block.maxFloor = mapdata$block.minFloor;
               }

               if (mapdata$block.maxFloor - mapdata$block.minFloor > 400) {
                  mapdata$block.maxFloor = mapdata$block.minFloor + 400;
               }

               mapdata$block.middleOnly = bool(jsonobject1, "is_middle_flight");
               mapdata$block.hasRoof = bool(jsonobject1, "has_roof");
               mapdata$block.hasBalcony = bool(jsonobject1, "has_balcony");
               mapdata$block.isPipe = bool(jsonobject1, "is_pipe");
               mapdata$block.floodFloor = num(jsonobject1, "flood_floor");
               readTallFloors(mapdata$block, jsonobject1);
               addFlight(mapdata$block, jsonobject1, "left_flight");
               addFlight(mapdata$block, jsonobject1, "right_flight");
               if (mapdata$block.middleOnly || mapdata$block.flights.isEmpty()) {
                  addFlight(mapdata$block, jsonobject1, "middle_flight");
               }

               if (mapdata$block.middleOnly) {
                  mapdata$block.flights.removeIf(f -> !"middle_flight".equals(f.pos));
               }

               readPlaces(mapdata$block, jsonobject1);
               readFloorsData(mapdata$block, jsonobject1);
               list.add(mapdata$block);
            }
         }
      }

      return list;
   }

   /** Двойные и тройные этажи; при конфликте списков выигрывает тройной, как на сайте. */
   private static void readTallFloors(MapData.Block b, JsonObject data) {
      readTallFloors(b, data, "double_floors", 2);
      readTallFloors(b, data, "triple_floors", 3);
   }

   private static void readTallFloors(MapData.Block b, JsonObject data, String key, int height) {
      if (data.has(key) && data.get(key).isJsonArray()) {
         for (JsonElement jsonelement : data.getAsJsonArray(key)) {
            Integer integer = num(jsonelement);
            if (integer != null && integer >= b.minFloor && integer <= b.maxFloor) {
               b.tallFloors.put(integer, height);
            }
         }
      }
   }

   private static void readPlaces(MapData.Block b, JsonObject data) {
      if (data.has("places") && data.get("places").isJsonArray()) {
         Set<String> set = new HashSet<>();

         for (JsonElement jsonelement : data.getAsJsonArray("places")) {
            if (jsonelement != null && !jsonelement.isJsonNull()) {
               int i = 0;
               String s = "";
               if (jsonelement.isJsonPrimitive()) {
                  s = jsonelement.getAsString();
               } else {
                  JsonObject jsonobject = obj(jsonelement);
                  if (jsonobject != null) {
                     s = str(jsonobject, "type", str(jsonobject, "kind", str(jsonobject, "place", "")));
                     i = intOr(jsonobject, "floor", intOr(jsonobject, "level", 0));
                  }
               }

               s = s == null ? "" : s.trim();
               if (!s.isEmpty() && set.add(i + "|" + s)) {
                  b.places.add(new MapData.Place(i, s));
               }
            }
         }
      }
   }

   private static void readFloorsData(MapData.Block b, JsonObject data) {
      if (data.has("floors_data") && data.get("floors_data").isJsonObject()) {
         for (Entry<String, JsonElement> entry : data.getAsJsonObject("floors_data").entrySet()) {
            int i;
            try {
               i = Integer.parseInt(entry.getKey().trim());
            } catch (RuntimeException runtimeexception) {
               continue;
            }

            JsonObject jsonobject = obj(entry.getValue());
            if (jsonobject != null) {
               Map<String, String> map = statusMap(jsonobject, "flight_statuses", true);
               if (map != null) {
                  b.flightStatus.put(i, map);
               }

               Map<String, String> map1 = statusMap(jsonobject, "passages_data", false);
               if (map1 != null) {
                  b.passages.put(i, map1);
               }

               String s = str(jsonobject, "fence_type", null);
               if (s != null && !s.isEmpty()) {
                  b.fences.put(i, s);
               }
            }
         }
      }
   }

   private static Map<String, String> statusMap(JsonObject o, String key, boolean flightKeys) {
      if (has(o, key) && o.get(key).isJsonObject()) {
         Map<String, String> map = new HashMap<>();

         for (Entry<String, JsonElement> entry : o.getAsJsonObject(key).entrySet()) {
            JsonElement jsonelement = entry.getValue();
            String s = null;
            if (jsonelement != null && !jsonelement.isJsonNull()) {
               if (jsonelement.isJsonPrimitive()) {
                  s = jsonelement.getAsString();
               } else if (jsonelement.isJsonObject()) {
                  s = str(jsonelement.getAsJsonObject(), "status", str(jsonelement.getAsJsonObject(), "type", null));
               }
            }

            if (s != null) {
               map.put(flightKeys ? flightKey(entry.getKey()) : entry.getKey(), s);
            }
         }

         return map.isEmpty() ? null : map;
      } else {
         return null;
      }
   }

   private static String flightKey(String key) {
      String s = norm(key).replace('-', '_');

      return switch (s) {
         case "left", "right", "middle" -> s + "_flight";
         default -> s;
      };
   }

   private static void addFlight(MapData.Block b, JsonObject data, String key) {
      JsonElement jsonelement = data.get(key);
      String s = null;
      if (jsonelement != null && !jsonelement.isJsonNull()) {
         if (jsonelement.isJsonObject()) {
            s = str(jsonelement.getAsJsonObject(), "type", null);
         } else if (jsonelement.isJsonPrimitive()) {
            s = jsonelement.getAsString();
         }
      }

      if (s != null && !s.isBlank() && !"none".equals(norm(s))) {
         b.flights.add(new MapData.Flight(key, s.trim()));
      }
   }

   private static List<MapData.Link> readLinks(String json, List<MapData.Block> blocks) {
      List<MapData.Link> list = new ArrayList<>();
      JsonElement jsonelement = JsonParser.parseString(json == null ? "[]" : json);
      if (!jsonelement.isJsonArray()) {
         return list;
      }

      Set<Integer> set = new HashSet<>();

      for (MapData.Block mapdata$block : blocks) {
         set.add(mapdata$block.id);
      }

      Set<String> set1 = new HashSet<>();

      for (JsonElement jsonelement1 : jsonelement.getAsJsonArray()) {
         JsonObject jsonobject = obj(jsonelement1);
         if (jsonobject != null) {
            Integer integer = num(jsonobject, "from_block_id");
            Integer integer1 = num(jsonobject, "to_block_id");
            if (integer != null && integer1 != null && set.contains(integer) && set.contains(integer1)) {
               MapData.Link mapdata$link = new MapData.Link();
               mapdata$link.fromId = integer;
               mapdata$link.toId = integer1;
               mapdata$link.fromFloor = intOr(jsonobject, "from_floor", 0);
               mapdata$link.toFloor = intOr(jsonobject, "to_floor", 0);
               mapdata$link.fromPos = posOf(str(jsonobject, "from_position", ""));
               mapdata$link.toPos = posOf(str(jsonobject, "to_position", ""));
               if (set1.add(
                  mapdata$link.fromId
                     + ":"
                     + mapdata$link.fromFloor
                     + "@"
                     + mapdata$link.fromPos
                     + ">"
                     + mapdata$link.toId
                     + ":"
                     + mapdata$link.toFloor
                     + "@"
                     + mapdata$link.toPos
               )) {
                  list.add(mapdata$link);
               }
            }
         }
      }

      return list;
   }

   private static String posOf(String raw) {
      String s = norm(raw).replace('-', '_').replace(' ', '_');
      if (s.isEmpty()) {
         return "";
      }

      String s1 = null;
      String s2 = null;

      for (String s3 : s.split("_")) {
         String s4 = switch (s3) {
            case "up", "top", "north", "n", "верх" -> "up";
            case "down", "bottom", "south", "s", "низ" -> "down";
            case "left", "west", "w", "лево" -> "left";
            case "right", "east", "e", "право" -> "right";
            case "middle", "mid", "center", "centre", "центр" -> "middle";
            default -> null;
         };
         if (s4 != null) {
            if (s1 == null) {
               s1 = s4;
            } else if (s2 == null && ("left".equals(s4) || "right".equals(s4)) && !s4.equals(s1)) {
               s2 = s4;
            }
         }
      }

      if (s1 == null) {
         return s;
      } else {
         return s2 == null ? s1 : s1 + "_" + s2;
      }
   }

   private static String blockType(String raw) {
      String s = raw == null ? "" : raw.trim();
      return s.isEmpty() ? "residential" : s;
   }

   private static String direction(String raw) {
      String s = norm(raw);

      return switch (s) {
         case "left", "right", "up", "down" -> s;
         case "west" -> "left";
         case "east" -> "right";
         case "north" -> "up";
         case "south" -> "down";
         default -> "up";
      };
   }

   private static JsonObject obj(JsonElement el) {
      return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
   }

   private static boolean has(JsonObject o, String key) {
      return o != null && o.has(key) && !o.get(key).isJsonNull();
   }

   private static String str(JsonObject o, String key, String def) {
      if (has(o, key)) {
         JsonElement jsonelement = o.get(key);
         if (jsonelement.isJsonPrimitive()) {
            String s = jsonelement.getAsString();
            if (s != null && !s.isBlank()) {
               return s.trim();
            }
         }
      }

      return def;
   }

   private static Integer num(JsonObject o, String key) {
      return has(o, key) ? num(o.get(key)) : null;
   }

   private static Integer num(JsonElement e) {
      if (e != null && !e.isJsonNull() && e.isJsonPrimitive()) {
         try {
            return e.getAsInt();
         } catch (RuntimeException runtimeexception1) {
            try {
               return (int)Math.round(Double.parseDouble(e.getAsString().trim()));
            } catch (RuntimeException runtimeexception) {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private static int intOr(JsonObject o, String key, int def) {
      Integer integer = num(o, key);
      return integer == null ? def : integer;
   }

   private static boolean bool(JsonObject o, String key) {
      if (!has(o, key)) {
         return false;
      }

      JsonElement jsonelement = o.get(key);
      if (!jsonelement.isJsonPrimitive()) {
         return false;
      }

      JsonPrimitive jsonprimitive = jsonelement.getAsJsonPrimitive();
      if (jsonprimitive.isBoolean()) {
         return jsonprimitive.getAsBoolean();
      }

      if (jsonprimitive.isNumber()) {
         return jsonprimitive.getAsDouble() != 0.0;
      }

      String s = norm(jsonprimitive.getAsString());
      return "true".equals(s) || "1".equals(s) || "yes".equals(s) || "да".equals(s);
   }

   @Environment(EnvType.CLIENT)
   public static final class Block {
      public int id;
      public String name = "?";
      public String type = "residential";
      public String direction = "up";
      public int positionX;
      public int positionY;
      public int layer;
      public int minFloor;
      public int maxFloor;
      public boolean middleOnly;
      public boolean atlas;
      public boolean hasRoof;
      public boolean hasBalcony;
      public boolean isPipe;
      public Integer floodFloor;
      /** Отображаемый этаж → высота в слотах (2 или 3), по возрастанию этажа. */
      public final TreeMap<Integer, Integer> tallFloors = new TreeMap<>();
      public final List<MapData.Flight> flights = new ArrayList<>();
      public final List<MapData.Place> places = new ArrayList<>();
      public final Map<Integer, Map<String, String>> flightStatus = new HashMap<>();
      public final Map<Integer, Map<String, String>> passages = new HashMap<>();
      /** Слот → что стоит посреди коридора: значение {@code fence_type} сайта. */
      public final Map<Integer, String> fences = new HashMap<>();

      /** Что стоит посреди коридора: missing, hole, solid, stairs_left, stairs_right или null, если на сайте не отмечали. */
      public String fence(int slot) {
         return this.fences.get(slot);
      }

      /** Лестница посреди коридора с этого слота на следующий: торец, у которого её верх, или null. */
      public String hallStairs(int slot) {
         String s = this.fences.get(slot);
         return "stairs_left".equals(s) ? "left" : "stairs_right".equals(s) ? "right" : null;
      }

      /**
       * Половины этажа не соединены: посреди коридора глухая перегородка, лестница или яма от лестницы с этажа ниже.
       * Если пролётов по краям нет, о половинах судить нельзя.
       */
      public boolean split(int slot) {
         return ("solid".equals(this.fence(slot)) || this.hallStairs(slot) != null || this.hallStairs(slot - 1) != null)
            && this.flights.stream().anyMatch(f -> half(f.pos) != null);
      }

      /** В какой половине разрезанного этажа эта дверь или пролёт: left, right или null. */
      public String half(int slot, String pos) {
         if (HALL_FOOT.equals(pos)) {
            String top = this.hallStairs(slot);
            return top == null ? null : "left".equals(top) ? "right" : "left";
         }

         return HALL_TOP.equals(pos) ? this.hallStairs(slot - 1) : half(pos);
      }

      private static String half(String pos) {
         return pos == null ? null : pos.contains("left") ? "left" : pos.contains("right") ? "right" : null;
      }

      public int extraSlots() {
         return this.extraSlotsBelow(Integer.MAX_VALUE);
      }

      /** Сколько лишних слотов добавляют высокие этажи ниже указанного отображаемого. */
      private int extraSlotsBelow(int display) {
         int i = 0;

         for (int height : this.tallFloors.headMap(display).values()) {
            i += height - 1;
         }

         return i;
      }

      public int minSlot() {
         return this.minFloor;
      }

      public int maxSlot() {
         return this.maxFloor + this.extraSlots();
      }

      public boolean vertical() {
         return "left".equals(this.direction) || "right".equals(this.direction);
      }

      public boolean visibleOn(int worldLayer) {
         int i = worldLayer - this.layer;
         return i >= this.minSlot() && i <= this.maxSlot();
      }

      public int firstSlotOfDisplay(int display) {
         return display + this.extraSlotsBelow(display);
      }

      public String displayFloor(int slot) {
         int extra = 0;

         for (Map.Entry<Integer, Integer> tall : this.tallFloors.entrySet()) {
            int sub = slot - (tall.getKey() + extra) + 1;
            if (sub < 1) {
               break;
            }

            if (sub <= tall.getValue()) {
               return tall.getKey() + "/" + sub;
            }

            extra += tall.getValue() - 1;
         }

         return String.valueOf(slot - extra);
      }

      public int placeSlot(int floor) {
         int i = this.minSlot();
         int j = this.maxSlot();
         int k = this.firstSlotOfDisplay(floor);
         if (k >= i && k <= j) {
            return k;
         } else {
            return floor >= i && floor <= j ? floor : Math.min(j, Math.max(i, floor));
         }
      }

      /** Пролёт с этим названием — обычная лестница, не лифт и не шахта. */
      public boolean stairs(String pos) {
         for (MapData.Flight mapdata$flight : this.flights) {
            if (mapdata$flight.pos.equals(pos)) {
               return !mapdata$flight.elevator() && !mapdata$flight.shaft();
            }
         }

         return false;
      }

      public boolean flightBlocked(int floor, String pos) {
         return this.sealed(floor, pos) || floor != this.displayNumber(floor) && this.sealed(this.displayNumber(floor), pos);
      }

      private boolean sealed(int floor, String pos) {
         Map<String, String> map = this.flightStatus.get(floor);
         if (map == null) {
            return false;
         }

         String s = MapData.norm(map.get(pos));
         return "blocked".equals(s) || "closed".equals(s) || "sealed".equals(s) || "locked".equals(s);
      }

      public int displayNumber(int slot) {
         String s = this.displayFloor(slot);
         int i = s.indexOf(47);

         try {
            return Integer.parseInt(i < 0 ? s : s.substring(0, i));
         } catch (NumberFormatException numberformatexception) {
            return slot;
         }
      }

      public boolean flooded(int slot) {
         return this.floodFloor == null ? false : this.displayNumber(slot) <= this.floodFloor;
      }

      public int slotOfPlace(MapData.Place p) {
         for (int i = this.minSlot(); i <= this.maxSlot(); i++) {
            if (this.placeOnSlot(p, i)) {
               return i;
            }
         }

         return Math.min(this.maxSlot(), Math.max(this.minSlot(), p == null ? 0 : p.floor));
      }

      public boolean placeOnSlot(MapData.Place p, int slot) {
         if (p == null) {
            return false;
         } else if (p.floor != this.displayNumber(slot) && p.floor != slot) {
            int i = this.firstSlotOfDisplay(p.floor);
            return slot >= i && slot < i + this.tallFloors.getOrDefault(p.floor, 1);
         } else {
            return true;
         }
      }

      public boolean hazardous() {
         if (this.type == null) {
            return false;
         }

         for (String s : Style.AVOID) {
            if (s.equals(this.type)) {
               return true;
            }
         }

         return false;
      }

      public boolean hasSafePlace() {
         for (MapData.Place mapdata$place : this.places) {
            if (Style.safe(mapdata$place.type)) {
               return true;
            }
         }

         return false;
      }

      public boolean safeOnSlot(int slot) {
         for (MapData.Place mapdata$place : this.places) {
            if (Style.safe(mapdata$place.type) && this.placeOnSlot(mapdata$place, slot)) {
               return true;
            }
         }

         return false;
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Door {
      public final String pos;
      public final String side;
      public final int otherId;
      public final int otherFloor;
      public final double[] cell;

      public Door(String pos, String side, int otherId, int otherFloor, double[] cell) {
         this.pos = pos;
         this.side = side;
         this.otherId = otherId;
         this.otherFloor = otherFloor;
         this.cell = cell;
      }

      public boolean hallEnd(MapData.Block b) {
         return Geom.hallEnd(b, this.side);
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Flight {
      public final String pos;
      public final String type;

      public Flight(String pos, String type) {
         this.pos = pos;
         this.type = type;
      }

      public boolean shaft() {
         return "ladder_elevator".equals(MapData.norm(this.type));
      }

      public boolean elevator() {
         String s = MapData.norm(this.type);
         return !this.shaft() && ("elevator".equals(s) || s.endsWith("_elevator") || s.startsWith("elevator_"));
      }

      public String via() {
         return this.elevator() ? "лифт" : (this.shaft() ? "шахта" : "лестница");
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Link {
      public int fromId;
      public int toId;
      public int fromFloor;
      public int toFloor;
      public String fromPos = "";
      public String toPos = "";
   }

   @Environment(EnvType.CLIENT)
   public static final class Place {
      public final int floor;
      public final String type;

      public Place(int floor, String type) {
         this.floor = floor;
         this.type = type;
      }

      public String label() {
         return MapData.placeLabel(this.type);
      }
   }
}
