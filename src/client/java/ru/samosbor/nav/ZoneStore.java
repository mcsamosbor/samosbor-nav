package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class ZoneStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Map<String, ZoneStore.Shift> BY_NAME = new LinkedHashMap<>();
   private static final String HUMAN = "рамки корпусов";

   private ZoneStore() {
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-zones.json");
   }

   public static ZoneStore.Shift get(MapData.Block b) {
      return b == null ? null : get(b.name);
   }

   public static ZoneStore.Shift get(String name) {
      if (name == null) {
         return null;
      }

      ZoneStore.Shift zonestore$shift = BY_NAME.get(name);
      if (zonestore$shift != null) {
         return zonestore$shift;
      }

      String s = MapData.norm(name);

      for (Entry<String, ZoneStore.Shift> entry : BY_NAME.entrySet()) {
         if (MapData.norm(entry.getKey()).equals(s)) {
            return entry.getValue();
         }
      }

      return null;
   }

   public static boolean has(MapData.Block b) {
      return get(b) != null;
   }

   public static void putBox(String name, double xMin, double zMin, double xSpan, double zSpan) {
      if (name != null && !name.isBlank()) {
         ZoneStore.Shift zonestore$shift = get(name);
         if (zonestore$shift == null) {
            BY_NAME.put(name, new ZoneStore.Shift(xMin, zMin, xSpan, zSpan));
         } else {
            zonestore$shift.xMin = xMin;
            zonestore$shift.zMin = zMin;
            zonestore$shift.xSpan = xSpan;
            zonestore$shift.zSpan = zSpan;
         }
      }
   }

   public static boolean remove(String name) {
      if (name == null) {
         return false;
      }

      if (BY_NAME.remove(name) != null) {
         return true;
      }

      String s = MapData.norm(name);
      return BY_NAME.entrySet().removeIf(e -> MapData.norm(e.getKey()).equals(s));
   }

   public static void clear() {
      BY_NAME.clear();
   }

   public static int size() {
      return BY_NAME.size();
   }

   public static void load() {
      BY_NAME.clear();
      JsonObject jsonobject = NavIo.readObject(file(), "рамки корпусов");
      if (jsonobject != null && jsonobject.has("zones")) {
         int i = 0;

         try {
            for (JsonElement jsonelement : jsonobject.getAsJsonArray("zones")) {
               if (!jsonelement.isJsonObject()) {
                  i++;
               } else {
                  JsonObject jsonobject1 = jsonelement.getAsJsonObject();
                  String s = NavIo.str(jsonobject1, "name", "");
                  if (!s.isBlank() && jsonobject1.has("xMin") && jsonobject1.has("zMin")) {
                     putBox(
                        s,
                        NavIo.real(jsonobject1, "xMin", 0.0),
                        NavIo.real(jsonobject1, "zMin", 0.0),
                        NavIo.real(jsonobject1, "xSpan", 0.0),
                        NavIo.real(jsonobject1, "zSpan", 0.0)
                     );
                  } else {
                     i++;
                  }
               }
            }
         } catch (Exception exception) {
            NavIo.warn("рамки корпусов: список рамок не разобрался", exception);
            NavIo.tell("рамки корпусов: список рамок не читается, что успел — оставил");
         }

         if (i > 0) {
            NavIo.note("рамки корпусов: пропущено битых рамок — " + i);
         }
      }
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      JsonArray jsonarray = new JsonArray();

      for (Entry<String, ZoneStore.Shift> entry : BY_NAME.entrySet()) {
         ZoneStore.Shift zonestore$shift = entry.getValue();
         JsonObject jsonobject1 = new JsonObject();
         jsonobject1.addProperty("name", entry.getKey());
         jsonobject1.addProperty("xMin", round2(zonestore$shift.xMin));
         jsonobject1.addProperty("zMin", round2(zonestore$shift.zMin));
         if (zonestore$shift.xSpan > 0.0) {
            jsonobject1.addProperty("xSpan", round2(zonestore$shift.xSpan));
         }

         if (zonestore$shift.zSpan > 0.0) {
            jsonobject1.addProperty("zSpan", round2(zonestore$shift.zSpan));
         }

         jsonarray.add(jsonobject1);
      }

      jsonobject.add("zones", jsonarray);
      NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "рамки корпусов");
   }

   private static double round2(double v) {
      return Math.round(v * 100.0) / 100.0;
   }

   @Environment(EnvType.CLIENT)
   public static final class Shift {
      public double xMin;
      public double zMin;
      public double xSpan;
      public double zSpan;

      public Shift(double xMin, double zMin, double xSpan, double zSpan) {
         this.xMin = xMin;
         this.zMin = zMin;
         this.xSpan = xSpan;
         this.zSpan = zSpan;
      }
   }
}
