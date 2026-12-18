package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

@Environment(EnvType.CLIENT)
public final class AtlasStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<AtlasStore.Entry> BLOCKS = new ArrayList<>();
   private static final List<AtlasStore.Link> LINKS = new ArrayList<>();
   private static final String HUMAN = "атлас навигатора";
   private static final int ID_BASE = -1001;

   private AtlasStore() {
   }

   public static List<AtlasStore.Entry> blocks() {
      return BLOCKS;
   }

   public static List<AtlasStore.Link> links() {
      return LINKS;
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("main".equals(GridConfig.mapId) ? "samosbor-nav-atlas.json" : "samosbor-nav-atlas-" + GridConfig.mapId + ".json");
   }

   public static void load() {
      JsonObject jsonobject = NavIo.readObject(file(), "атлас навигатора");
      if (jsonobject == null) {
         BLOCKS.clear();
         LINKS.clear();
      } else {
         List<AtlasStore.Entry> list = new ArrayList<>();
         List<AtlasStore.Link> list1 = new ArrayList<>();
         int i = 0;

         try {
            if (jsonobject.has("blocks") && jsonobject.get("blocks").isJsonArray()) {
               for (JsonElement jsonelement : jsonobject.getAsJsonArray("blocks")) {
                  if (!jsonelement.isJsonObject()) {
                     i++;
                  } else {
                     JsonObject jsonobject1 = jsonelement.getAsJsonObject();
                     String s = NavIo.str(jsonobject1, "name", "");
                     if (s.isBlank()) {
                        i++;
                     } else {
                        AtlasStore.Entry atlasstore$entry = new AtlasStore.Entry();
                        atlasstore$entry.name = s;
                        atlasstore$entry.type = NavIo.str(jsonobject1, "type", atlasstore$entry.type);
                        atlasstore$entry.direction = NavIo.str(jsonobject1, "direction", atlasstore$entry.direction);
                        atlasstore$entry.positionX = NavIo.integer(jsonobject1, "positionX", 0);
                        atlasstore$entry.positionY = NavIo.integer(jsonobject1, "positionY", 0);
                        atlasstore$entry.layer = NavIo.integer(jsonobject1, "layer", 0);
                        atlasstore$entry.minFloor = NavIo.integer(jsonobject1, "minFloor", 0);
                        atlasstore$entry.maxFloor = Math.max(atlasstore$entry.minFloor, NavIo.integer(jsonobject1, "maxFloor", atlasstore$entry.minFloor));
                        atlasstore$entry.id = NavIo.integer(jsonobject1, "id", 0);
                        list.add(atlasstore$entry);
                     }
                  }
               }
            }

            if (jsonobject.has("links") && jsonobject.get("links").isJsonArray()) {
               for (JsonElement jsonelement1 : jsonobject.getAsJsonArray("links")) {
                  if (!jsonelement1.isJsonObject()) {
                     i++;
                  } else {
                     JsonObject jsonobject2 = jsonelement1.getAsJsonObject();
                     String s1 = NavIo.str(jsonobject2, "from", "");
                     String s2 = NavIo.str(jsonobject2, "to", "");
                     if (!s1.isBlank() && !s2.isBlank()) {
                        AtlasStore.Link atlasstore$link = new AtlasStore.Link();
                        atlasstore$link.from = s1;
                        atlasstore$link.to = s2;
                        atlasstore$link.fromFloor = NavIo.integer(jsonobject2, "fromFloor", 0);
                        atlasstore$link.toFloor = NavIo.integer(jsonobject2, "toFloor", 0);
                        list1.add(atlasstore$link);
                     } else {
                        i++;
                     }
                  }
               }
            }
         } catch (Exception exception) {
            NavIo.warn("атлас навигатора: файл не разобрался", exception);
            NavIo.tell("атлас навигатора: файл не читается, что успел — оставил");
         }

         BLOCKS.clear();
         BLOCKS.addAll(list);
         LINKS.clear();
         LINKS.addAll(list1);
         fixIds();
         if (i > 0) {
            NavIo.note("атлас навигатора: пропущено битых записей — " + i);
            NavIo.tell("атлас навигатора: пропущено битых записей — " + i);
         }
      }
   }

   private static void fixIds() {
      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         if (atlasstore$entry.id >= 0 || takenTwice(atlasstore$entry)) {
            atlasstore$entry.id = nextId();
         }
      }
   }

   private static boolean takenTwice(AtlasStore.Entry entry) {
      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         if (atlasstore$entry == entry) {
            return false;
         }

         if (atlasstore$entry.id == entry.id) {
            return true;
         }
      }

      return false;
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      JsonArray jsonarray = new JsonArray();

      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         JsonObject jsonobject1 = new JsonObject();
         jsonobject1.addProperty("id", atlasstore$entry.id);
         jsonobject1.addProperty("name", atlasstore$entry.name);
         jsonobject1.addProperty("type", atlasstore$entry.type);
         jsonobject1.addProperty("direction", atlasstore$entry.direction);
         jsonobject1.addProperty("positionX", atlasstore$entry.positionX);
         jsonobject1.addProperty("positionY", atlasstore$entry.positionY);
         jsonobject1.addProperty("layer", atlasstore$entry.layer);
         jsonobject1.addProperty("minFloor", atlasstore$entry.minFloor);
         jsonobject1.addProperty("maxFloor", atlasstore$entry.maxFloor);
         jsonarray.add(jsonobject1);
      }

      JsonArray jsonarray1 = new JsonArray();

      for (AtlasStore.Link atlasstore$link : LINKS) {
         JsonObject jsonobject2 = new JsonObject();
         jsonobject2.addProperty("from", atlasstore$link.from);
         jsonobject2.addProperty("to", atlasstore$link.to);
         jsonobject2.addProperty("fromFloor", atlasstore$link.fromFloor);
         jsonobject2.addProperty("toFloor", atlasstore$link.toFloor);
         jsonarray1.add(jsonobject2);
      }

      jsonobject.add("blocks", jsonarray);
      jsonobject.add("links", jsonarray1);
      NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "атлас навигатора");
   }

   public static void apply() {
      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         put(atlasstore$entry);
      }

      for (AtlasStore.Link atlasstore$link : LINKS) {
         putLink(atlasstore$link);
      }

      MapData.reindex();
   }

   public static String upsertHere(String name, int floor, String direction, String type) {
      LocalPlayer localplayer = Minecraft.getInstance().player;
      if (localplayer == null) {
         return "нет игрока";
      }

      name = name.trim();
      if (name.isEmpty()) {
         return "напиши имя блока, например Л-83 -16";
      }

      int i = Math.max(1, (int)Math.round(GridConfig.cell));
      int j = Math.max(1, (int)Math.round(GridConfig.cellZ));
      int k = Math.floorDiv((int)Math.floor(localplayer.getX() - GridConfig.x0), i);
      int l = Math.floorDiv((int)Math.floor(GridConfig.z0 - localplayer.getZ() - 1.0), j);
      int i1 = WorldGuess.worldLayer(localplayer.getY()) - floor;
      AtlasStore.Entry atlasstore$entry = byName(name);
      if (atlasstore$entry == null) {
         atlasstore$entry = new AtlasStore.Entry();
         atlasstore$entry.id = nextId();
         atlasstore$entry.name = name;
         atlasstore$entry.minFloor = floor;
         atlasstore$entry.maxFloor = floor;
         BLOCKS.add(atlasstore$entry);
      } else {
         atlasstore$entry.minFloor = Math.min(atlasstore$entry.minFloor, floor);
         atlasstore$entry.maxFloor = Math.max(atlasstore$entry.maxFloor, floor);
      }

      atlasstore$entry.type = type;
      atlasstore$entry.direction = direction;
      atlasstore$entry.positionX = k;
      atlasstore$entry.positionY = l;
      atlasstore$entry.layer = i1;
      save();
      put(atlasstore$entry);
      MapData.reindex();
      MapData.ready = !MapData.BLOCKS.isEmpty();
      CalibStore.add(name, floor, localplayer.getX(), localplayer.getY(), localplayer.getZ());
      MapData.Block mapdata$block = MapData.byName(name);
      if (mapdata$block != null) {
         NavApp.setFrom(mapdata$block, mapdata$block.placeSlot(floor));
      }

      return "атлас: " + name + " эт." + floor + "  " + direction + "  " + type + "  клетка " + k + "," + l;
   }

   public static String remove(String name) {
      AtlasStore.Entry atlasstore$entry = byName(name);
      if (atlasstore$entry == null) {
         return "в атласе нет " + name;
      }

      BLOCKS.remove(atlasstore$entry);
      LINKS.removeIf(l -> l.from.equalsIgnoreCase(atlasstore$entry.name) || l.to.equalsIgnoreCase(atlasstore$entry.name));
      save();
      MapData.Block mapdata$block = MapData.byName(atlasstore$entry.name);
      if (mapdata$block != null && mapdata$block.id < 0) {
         MapData.BLOCKS.remove(mapdata$block);
         MapData.reindex();
      }

      return "убрал " + atlasstore$entry.name + " из атласа";
   }

   public static String link(String from, String to, int fromFloor, int toFloor) {
      if (MapData.byName(from) != null && MapData.byName(to) != null) {
         for (AtlasStore.Link atlasstore$link : LINKS) {
            if (atlasstore$link.from.equalsIgnoreCase(from)
               && atlasstore$link.to.equalsIgnoreCase(to)
               && atlasstore$link.fromFloor == fromFloor
               && atlasstore$link.toFloor == toFloor) {
               return "такой переход уже есть";
            }
         }

         AtlasStore.Link atlasstore$link1 = new AtlasStore.Link();
         atlasstore$link1.from = from;
         atlasstore$link1.to = to;
         atlasstore$link1.fromFloor = fromFloor;
         atlasstore$link1.toFloor = toFloor;
         LINKS.add(atlasstore$link1);
         save();
         putLink(atlasstore$link1);
         return "переход " + from + " эт." + fromFloor + " ↔ " + to + " эт." + toFloor;
      } else {
         return "сначала добавь оба блока в атлас или они должны быть на карте сайта";
      }
   }

   private static void put(AtlasStore.Entry e) {
      MapData.Block mapdata$block = MapData.byName(e.name);
      if (mapdata$block == null || mapdata$block.id <= 0) {
         if (mapdata$block == null) {
            mapdata$block = new MapData.Block();
            mapdata$block.id = e.id < 0 ? e.id : nextId();
            MapData.BLOCKS.add(mapdata$block);
         }

         mapdata$block.name = e.name;
         mapdata$block.type = e.type;
         mapdata$block.direction = e.direction;
         mapdata$block.positionX = e.positionX;
         mapdata$block.positionY = e.positionY;
         mapdata$block.layer = e.layer;
         mapdata$block.minFloor = e.minFloor;
         mapdata$block.maxFloor = Math.max(e.maxFloor, e.minFloor);
         mapdata$block.atlas = true;
      }
   }

   private static void putLink(AtlasStore.Link l) {
      MapData.Block mapdata$block = MapData.byName(l.from);
      MapData.Block mapdata$block1 = MapData.byName(l.to);
      if (mapdata$block != null && mapdata$block1 != null) {
         for (MapData.Link mapdata$link : MapData.LINKS) {
            if (mapdata$link.fromId == mapdata$block.id
               && mapdata$link.toId == mapdata$block1.id
               && mapdata$link.fromFloor == l.fromFloor
               && mapdata$link.toFloor == l.toFloor) {
               return;
            }
         }

         MapData.Link mapdata$link1 = new MapData.Link();
         mapdata$link1.fromId = mapdata$block.id;
         mapdata$link1.toId = mapdata$block1.id;
         mapdata$link1.fromFloor = l.fromFloor;
         mapdata$link1.toFloor = l.toFloor;
         mapdata$link1.fromPos = "middle";
         mapdata$link1.toPos = "middle";
         MapData.LINKS.add(mapdata$link1);
      }
   }

   private static AtlasStore.Entry byName(String name) {
      String s = MapData.norm(name);

      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         if (MapData.norm(atlasstore$entry.name).equals(s)) {
            return atlasstore$entry;
         }
      }

      return null;
   }

   private static int nextId() {
      int i = -1001;

      for (AtlasStore.Entry atlasstore$entry : BLOCKS) {
         if (atlasstore$entry.id < 0) {
            i = Math.min(i, atlasstore$entry.id - 1);
         }
      }

      for (MapData.Block mapdata$block : MapData.BLOCKS) {
         if (mapdata$block.id < 0) {
            i = Math.min(i, mapdata$block.id - 1);
         }
      }

      return i;
   }

   public static String typeOf(String raw) {
      return switch (lower(raw)) {
         case "frozen", "лёд", "лед", "замёрзший", "замерзший" -> "frozen";
         case "infected", "зараза", "заражённый", "зараженный" -> "infected";
         case "destroyed", "руины", "разрушенный" -> "destroyed";
         case "mushroom", "грибы", "грибной" -> "mushroom";
         case "residential", "жилой" -> "residential";
         default -> null;
      };
   }

   public static String dirOf(String raw) {
      return switch (lower(raw)) {
         case "left", "лево", "стоймя", "вертикаль" -> "left";
         case "right", "право" -> "right";
         case "up", "верх" -> "up";
         case "down", "низ", "плашмя", "горизонт" -> "down";
         default -> null;
      };
   }

   private static String lower(String raw) {
      return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
   }

   @Environment(EnvType.CLIENT)
   public static final class Entry {
      public int id;
      public String name = "?";
      public String type = "residential";
      public String direction = "left";
      public int positionX;
      public int positionY;
      public int layer;
      public int minFloor;
      public int maxFloor;
   }

   @Environment(EnvType.CLIENT)
   public static final class Link {
      public String from = "";
      public String to = "";
      public int fromFloor;
      public int toFloor;
   }
}
