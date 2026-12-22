package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class GridConfig {
   public static final double DEF_X0 = -16.25;
   public static final double DEF_Z0 = -16.0;
   public static final int DEF_Y0 = 33;
   public static final int DEF_LAYER0 = -5;
   public static final int DEF_FLOOR_H = 8;
   public static final double DEF_CELL = 33.0;
   public static final double DEF_CELL_Z = 33.0;
   public static final int DEF_SLACK = 12;
   public static final int DEF_STICK = 0;
   public static final int DEF_MAP_CORNER = 2;
   public static final int DEF_HUD_ZOOM = 24;
   public static final int MAP_BASE = 128;
   public static final int DEF_MAP_WIN = 120;
   public static final int[] MAP_WINS = new int[]{80, 100, 120, 140, 160, 180};
   public static final String DEF_VOICE = "alice";
   public static final int HUD_ZOOM_MIN = 10;
   public static final int HUD_ZOOM_MAX = 56;
   public static final float DEF_TTS_VOL = 0.85F;
   public static final float DEF_SFX_VOL = 0.8F;
   public static final int DEF_ELEV = 1;
   private static final int WIN_MIN = 80;
   private static final int WIN_MAX = 180;
   private static final int WIN_SIZE_MIN = 72;
   private static final int WIN_SIZE_MAX = 256;
   private static final double CELL_MIN = 1.0;
   private static final String HUMAN = "настройки навигатора";
   public static double x0 = -16.25;
   public static double z0 = -16.0;
   public static int y0 = 33;
   public static int layer0 = -5;
   public static int floorH = 8;
   public static double cell = 33.0;
   public static double cellZ = 33.0;
   public static int slack = 12;
   public static int stick = 0;
   public static boolean mapOn = true;
   public static int mapCorner = 2;
   public static int mapWin = 120;
   public static int hudZoom = 24;
   public static boolean mapFollow = false;
   public static boolean startFollow = true;
   public static boolean ttsOn = true;
   public static float ttsVol = 0.85F;
   public static String ttsVoice = "alice";
   public static String fishKey = "";
   public static boolean sfxOn = true;
   public static float sfxVol = 0.8F;
   public static boolean crtOn = true;
   public static int[] zoneAvoid = defAvoid();
   public static int elevMode = 1;
   /** Обходить чёрную и фиолетовую слизь, см. {@link Slime}. */
   public static boolean slimeAvoid = false;
   /** Карты сервера: те же id, что в src/types/map.ts на сайте. */
   public static final List<String> MAP_IDS = List.of("main", "pve");
   public static String mapId = "main";
   /** Проверка этажей и автоснимки, см. {@link WorldScan}. */
   public static boolean scanAuto = true;
   /** Сохранять снимок каждого этажа на диск. Нужно только для отладки распознавания: /sbscan auto. */
   public static boolean scanSave;
   /** Миры, карту которых игрок указал сам: хеш сида → id карты, см. {@link WorldDetect}. */
   public static final Map<String, String> worlds = new HashMap<>();
   public static final String[] CORNERS = new String[]{"верх слева", "верх справа", "низ справа", "низ слева"};
   private static final String[] CORNER_KEYS = new String[]{"tl", "tr", "br", "bl"};
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static long seenMtime = -1L;
   private static final String[] GRID_KEYS = new String[]{"x0", "z0", "y0", "layer0", "floorH", "cell", "cellZ", "slack", "stick"};
   /** Сетки всех карт, как они лежат в файле; сетка текущей карты живёт в полях x0, z0 и т. д. */
   private static final Map<String, JsonObject> GRIDS = new HashMap<>();

   private GridConfig() {
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-grid.json");
   }

   private static int[] defAvoid() {
      return new int[]{1, 0, 0, 0};
   }

   public static String summary() {
      return "X0="
         + pretty(x0)
         + " Z0="
         + pretty(z0)
         + " Y0="
         + y0
         + " LAYER0="
         + layer0
         + " FLOOR="
         + floorH
         + " CELL="
         + pretty(cell)
         + "×"
         + pretty(cellZ)
         + " SLACK="
         + slack
         + " STICK="
         + stick;
   }

   public static void load() {
      Path path = file();
      JsonObject jsonobject = NavIo.readObject(path, "настройки навигатора");
      if (jsonobject == null) {
         save();
      } else {
         String s = NavIo.str(jsonobject, "mapId", "main");
         String s1 = MAP_IDS.contains(s) ? s : "main";
         boolean flag = seenMtime != -1L && !s1.equals(mapId);
         mapId = s1;
         readGrids(jsonobject);
         readWorlds(jsonobject);
         scanAuto = NavIo.flag(jsonobject, "scanAuto", true);
         scanSave = NavIo.flag(jsonobject, "scanSave", false);
         mapOn = NavIo.flag(jsonobject, "mapOn", true);
         mapCorner = Math.floorMod(NavIo.integer(jsonobject, "mapCorner", 2), 4);
         mapWin = readMapWin(jsonobject);
         hudZoom = clampZoom(NavIo.integer(jsonobject, "hudZoom", 24));
         mapFollow = NavIo.flag(jsonobject, "mapFollow", false);
         startFollow = NavIo.flag(jsonobject, "startFollow", true);
         NavHud.visible = NavIo.flag(jsonobject, "hudOn", true);
         RouteFollow.enabled = NavIo.flag(jsonobject, "guideOn", true);
         ttsOn = NavIo.flag(jsonobject, "ttsOn", true);
         ttsVol = clamp01(NavIo.real(jsonobject, "ttsVol", 0.85F));
         ttsVoice = Voice.of(NavIo.str(jsonobject, "ttsVoice", "alice")).id;
         fishKey = NavIo.str(jsonobject, "fishKey", NavIo.str(jsonobject, "ttsKey", ""));
         sfxOn = NavIo.flag(jsonobject, "sfxOn", true);
         sfxVol = clamp01(NavIo.real(jsonobject, "sfxVol", 0.8F));
         crtOn = NavIo.flag(jsonobject, "crtOn", true);
         elevMode = Math.max(0, Math.min(2, NavIo.integer(jsonobject, "elev", 1)));
         slimeAvoid = NavIo.flag(jsonobject, "slimeAvoid", false);
         readAvoid(jsonobject);
         seenMtime = mtime(path);
         if (flag) {
            MapData.switchMap();
         }
      }
   }

   private static void readAvoid(JsonObject o) {
      zoneAvoid = defAvoid();
      if (o.has("avoid") && o.get("avoid").isJsonArray()) {
         JsonArray jsonarray = o.getAsJsonArray("avoid");

         for (int i = 0; i < Math.min(jsonarray.size(), zoneAvoid.length); i++) {
            try {
               zoneAvoid[i] = Math.max(0, Math.min(2, jsonarray.get(i).getAsInt()));
            } catch (Exception exception) {
               NavIo.warnOnce("avoid", "настройки навигатора: в списке «avoid» не число, беру значение по умолчанию", exception);
            }
         }
      }
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      writeGrids(jsonobject);
      jsonobject.addProperty("mapOn", mapOn);
      jsonobject.addProperty("mapCorner", mapCorner);
      jsonobject.addProperty("mapWin", mapWin);
      jsonobject.addProperty("mapSize", winSize());
      jsonobject.addProperty("hudZoom", hudZoom);
      jsonobject.addProperty("mapFollow", mapFollow);
      jsonobject.addProperty("startFollow", startFollow);
      jsonobject.addProperty("hudOn", NavHud.visible);
      jsonobject.addProperty("guideOn", RouteFollow.enabled);
      jsonobject.addProperty("ttsOn", ttsOn);
      jsonobject.addProperty("ttsVol", ttsVol);
      jsonobject.addProperty("ttsVoice", ttsVoice != null && !ttsVoice.isBlank() ? ttsVoice : "alice");
      jsonobject.addProperty("fishKey", fishKey == null ? "" : fishKey);
      jsonobject.addProperty("sfxOn", sfxOn);
      jsonobject.addProperty("sfxVol", sfxVol);
      jsonobject.addProperty("crtOn", crtOn);
      jsonobject.addProperty("elev", elevMode);
      jsonobject.addProperty("slimeAvoid", slimeAvoid);
      jsonobject.addProperty("mapId", mapId);
      jsonobject.addProperty("scanAuto", scanAuto);
      jsonobject.addProperty("scanSave", scanSave);
      JsonObject jsonobject1 = new JsonObject();
      worlds.forEach(jsonobject1::addProperty);
      jsonobject.add("worlds", jsonobject1);
      JsonArray jsonarray = new JsonArray();

      for (int i : zoneAvoid) {
         jsonarray.add(i);
      }

      jsonobject.add("avoid", jsonarray);
      if (NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "настройки навигатора")) {
         seenMtime = mtime(file());
      }
   }

   public static void reset() {
      readGrid(new JsonObject());
      save();
   }

   /** Сетка основной карты лежит в корне файла (как в старых версиях мода), остальных — в «grids». */
   private static void readGrids(JsonObject o) {
      GRIDS.clear();
      GRIDS.put("main", pickGrid(o));
      if (o.has("grids") && o.get("grids").isJsonObject()) {
         for (Map.Entry<String, JsonElement> entry : o.getAsJsonObject("grids").entrySet()) {
            if (entry.getValue().isJsonObject()) {
               GRIDS.put(entry.getKey(), pickGrid(entry.getValue().getAsJsonObject()));
            }
         }
      }

      readGrid(GRIDS.getOrDefault(mapId, new JsonObject()));
   }

   private static void readWorlds(JsonObject o) {
      worlds.clear();
      if (o.has("worlds") && o.get("worlds").isJsonObject()) {
         JsonObject jsonobject = o.getAsJsonObject("worlds");

         for (String seed : jsonobject.keySet()) {
            String id = NavIo.str(jsonobject, seed, "");
            if (MAP_IDS.contains(id)) {
               worlds.put(seed, id);
            }
         }
      }
   }

   private static void writeGrids(JsonObject o) {
      keepGrid();
      JsonObject grids = new JsonObject();

      for (Map.Entry<String, JsonObject> entry : GRIDS.entrySet()) {
         if ("main".equals(entry.getKey())) {
            entry.getValue().entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
         } else {
            grids.add(entry.getKey(), entry.getValue());
         }
      }

      o.add("grids", grids);
   }

   private static JsonObject pickGrid(JsonObject o) {
      JsonObject grid = new JsonObject();

      for (String key : GRID_KEYS) {
         if (o.has(key)) {
            grid.add(key, o.get(key));
         }
      }

      return grid;
   }

   /**
    * Чего нет в файле, берётся по умолчанию для текущей карты. Начало координат PvE-карты картографы выбрали
    * на клетку западнее, на клетку севернее и на слой ниже, чем на основной; размеры клеток и этажей те же.
    */
   private static void readGrid(JsonObject o) {
      boolean pve = "pve".equals(mapId);
      x0 = NavIo.real(o, "x0", pve ? DEF_X0 + DEF_CELL : DEF_X0);
      z0 = NavIo.real(o, "z0", pve ? DEF_Z0 + DEF_CELL_Z : DEF_Z0);
      y0 = NavIo.integer(o, "y0", DEF_Y0);
      layer0 = NavIo.integer(o, "layer0", pve ? DEF_LAYER0 + 1 : DEF_LAYER0);
      floorH = Math.max(1, NavIo.integer(o, "floorH", DEF_FLOOR_H));
      cell = Math.max(1.0, NavIo.real(o, "cell", DEF_CELL));
      cellZ = Math.max(1.0, NavIo.real(o, "cellZ", cell));
      slack = Math.max(0, NavIo.integer(o, "slack", DEF_SLACK));
      stick = Math.max(0, NavIo.integer(o, "stick", DEF_STICK));
   }

   /** Запомнить сетку текущей карты, прежде чем записать файл или сменить карту. */
   private static void keepGrid() {
      JsonObject grid = new JsonObject();
      grid.addProperty("x0", x0);
      grid.addProperty("z0", z0);
      grid.addProperty("y0", y0);
      grid.addProperty("layer0", layer0);
      grid.addProperty("floorH", floorH);
      grid.addProperty("cell", cell);
      grid.addProperty("cellZ", cellZ);
      grid.addProperty("slack", slack);
      grid.addProperty("stick", stick);
      GRIDS.put(mapId, grid);
   }

   public static boolean poll() {
      Path path = file();
      if (!Files.exists(path)) {
         return false;
      }

      long i = mtime(path);
      if (i == seenMtime) {
         return false;
      }

      seenMtime = i;
      load();
      return true;
   }

   private static long mtime(Path path) {
      try {
         return Files.getLastModifiedTime(path).toMillis();
      } catch (Exception exception) {
         NavIo.warnOnce("grid-mtime", "настройки навигатора: не читается дата файла", exception);
         return -1L;
      }
   }

   public static String applyLine(String line) {
      line = line.replace('−', '-').replace(',', ' ').trim();
      if (line.isEmpty()) {
         return summary();
      }

      String[] astring = line.split("\\s+");
      int i = 0;
      int j = 0;

      while (j < astring.length) {
         String s = astring[j];
         int k = s.indexOf(61);
         String s1;
         String s2;
         if (k > 0) {
            s1 = s.substring(0, k);
            s2 = s.substring(k + 1);
            j++;
         } else {
            if (j + 1 >= astring.length) {
               return "не понял «" + s + "» · пример: /sbgrid X0=-28 Z0=-15";
            }

            s1 = s;
            s2 = astring[j + 1];
            j += 2;
         }

         switch (set(s1, s2)) {
            case OK:
               i++;
               break;
            case NO_KEY:
               return "нет такой настройки: " + s1 + " · можно X0 Z0 Y0 LAYER0 FLOOR CELL CELLZ SLACK STICK";
            case NO_NUMBER:
               return "«" + s2 + "» — не число · пример: " + s1 + "=-28";
         }
      }

      if (i > 0) {
         save();
      }

      return summary();
   }

   private static GridConfig.Set set(String key, String raw) {
      String s = normKey(key);
      if (s == null) {
         return GridConfig.Set.NO_KEY;
      }

      double d0;
      try {
         d0 = Double.parseDouble(raw.trim());
      } catch (NumberFormatException numberformatexception) {
         return GridConfig.Set.NO_NUMBER;
      }

      if (!Double.isFinite(d0)) {
         return GridConfig.Set.NO_NUMBER;
      }

      int i = (int)Math.round(d0);
      switch (s) {
         case "x0":
            x0 = d0;
            break;
         case "z0":
            z0 = d0;
            break;
         case "y0":
            y0 = i;
            break;
         case "layer0":
            layer0 = i;
            break;
         case "floorH":
            floorH = Math.max(1, i);
            break;
         case "cell":
            cell = Math.max(1.0, d0);
            break;
         case "cellZ":
            cellZ = Math.max(1.0, d0);
            break;
         case "slack":
            slack = Math.max(0, i);
            break;
         case "stick":
            stick = Math.max(0, i);
            break;
         default:
            return GridConfig.Set.NO_KEY;
      }

      return GridConfig.Set.OK;
   }

   private static String normKey(String key) {
      return switch (key.toLowerCase(Locale.ROOT).replace("_", "")) {
         case "x0", "x" -> "x0";
         case "z0", "z" -> "z0";
         case "y0", "y" -> "y0";
         case "layer0", "w0", "worldlayer" -> "layer0";
         case "floor", "floorh", "h" -> "floorH";
         case "cell", "cellsize", "cellx" -> "cell";
         case "cellz" -> "cellZ";
         case "slack" -> "slack";
         case "stick" -> "stick";
         default -> null;
      };
   }

   public static int winSize() {
      return Math.max(72, Math.min(256, Math.round(128 * mapWin / 100.0F)));
   }

   public static String winLabel() {
      return "размер " + mapWin + "%";
   }

   public static String mapBtn() {
      return mapOn ? "мини-карта: " + mapLabel() : "мини-карта выкл";
   }

   public static String cycleMapWin() {
      int i = 0;
      int j = Integer.MAX_VALUE;

      for (int k = 0; k < MAP_WINS.length; k++) {
         int l = Math.abs(MAP_WINS[k] - mapWin);
         if (l < j) {
            j = l;
            i = k;
         }
      }

      mapWin = MAP_WINS[(i + 1) % MAP_WINS.length];
      save();
      return winLabel();
   }

   private static int readMapWin(JsonObject o) {
      if (o.has("mapWin")) {
         return clampWin(NavIo.integer(o, "mapWin", 120));
      } else if (o.has("mapSize")) {
         int i = NavIo.integer(o, "mapSize", 128);
         return i == 128 ? 120 : clampWin(Math.round(i * 100.0F / 128.0F));
      } else {
         return 120;
      }
   }

   private static int clampWin(int v) {
      return Math.max(80, Math.min(180, v));
   }

   private static int clampZoom(int v) {
      return Math.max(10, Math.min(56, v));
   }

   private static float clamp01(double v) {
      return (float)Math.max(0.0, Math.min(1.0, v));
   }

   public static String nudgeHudZoom(int dir) {
      int i = clampZoom(hudZoom + dir * 2);
      if (i != hudZoom) {
         hudZoom = i;
         save();
      }

      return "мини-карта ×" + hudZoom;
   }

   public static String mapLabel() {
      return mapOn ? CORNERS[Math.floorMod(mapCorner, 4)] : "выкл";
   }

   public static String cycleMap() {
      if (!mapOn) {
         mapOn = true;
      } else {
         mapCorner = (mapCorner + 1) % 4;
      }

      save();
      return mapLabel();
   }

   public static String setMap(String raw) {
      String s = raw.trim().toLowerCase(Locale.ROOT);
      if (s.equals("off") || s.equals("0") || s.equals("выкл")) {
         mapOn = false;
         save();
         return mapLabel();
      }

      if (!s.equals("on") && !s.equals("вкл")) {
         for (int i = 0; i < CORNERS.length; i++) {
            if (CORNERS[i].equals(s) || CORNER_KEYS[i].equals(s) || String.valueOf(i).equals(s)) {
               mapOn = true;
               mapCorner = i;
               save();
               return mapLabel();
            }
         }

         if (!s.startsWith("size") && !s.startsWith("размер")) {
            return "мини-карта: верх слева · верх справа · низ справа · низ слева · выкл, либо size 120";
         }

         String s1 = s.replace("size", "").replace("размер", "").replace("=", "").trim();

         try {
            int j = Integer.parseInt(s1);
            mapWin = clampWin(Math.round(j * 100.0F / 128.0F));
            mapOn = true;
            save();
            return winLabel();
         } catch (NumberFormatException numberformatexception) {
            return "размер мини-карты: 80…180%";
         }
      } else {
         mapOn = true;
         save();
         return mapLabel();
      }
   }

   public static String mapName() {
      return "pve".equals(mapId) ? "PvE" : "основная";
   }

   public static String setWorld(String id) {
      if (!mapId.equals(id)) {
         NavApp.clearRoute();
         keepGrid();
         mapId = id;
         readGrid(GRIDS.getOrDefault(id, new JsonObject()));
         save();
         MapData.switchMap();
      }

      return "карта: " + mapName();
   }

   public static String toggleSfx() {
      sfxOn = !sfxOn;
      save();
      return sfxOn ? "звуки включены" : "звуки выключены";
   }

   public static String toggleCrt() {
      crtOn = !crtOn;
      save();
      return crtOn ? "шум экрана вкл" : "шум экрана выкл";
   }

   public static String cycleSfxVol() {
      float f = sfxVol + 0.25F;
      if (f > 1.01F) {
         f = 0.25F;
      }

      sfxVol = Math.round(f * 100.0F) / 100.0F;
      sfxOn = true;
      save();
      return "громкость " + Math.round(sfxVol * 100.0F) + "%";
   }

   public static String toggleTts() {
      ttsOn = !ttsOn;
      save();
      return ttsOn ? "голос включён · " + Voice.get().label() : "голос выключен";
   }

   public static String toggleHud() {
      NavHud.visible = !NavHud.visible;
      save();
      return NavHud.visible ? "плашка вкл" : "плашка выкл";
   }

   private static String pretty(double v) {
      return Math.abs(v - Math.round(v)) < 1.0E-6 ? String.valueOf((int)Math.round(v)) : String.format(Locale.ROOT, "%.2f", v);
   }

   @Environment(EnvType.CLIENT)
   private enum Set {
      OK,
      NO_KEY,
      NO_NUMBER;
   }
}
