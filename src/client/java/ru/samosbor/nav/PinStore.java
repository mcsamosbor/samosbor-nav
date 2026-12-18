package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class PinStore {
   public static final int MAX = 16;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<PinStore.Pin> ALL = new ArrayList<>();
   private static final String HUMAN = "метки навигатора";
   private static int seq;

   private PinStore() {
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-pins.json");
   }

   public static List<PinStore.Pin> all() {
      return ALL;
   }

   public static PinStore.Pin get(int i) {
      return i >= 0 && i < ALL.size() ? ALL.get(i) : null;
   }

   public static List<PinStore.Pin> onBlock(int blockId) {
      List<PinStore.Pin> list = new ArrayList<>();

      for (PinStore.Pin pinstore$pin : ALL) {
         if (pinstore$pin.blockId == blockId) {
            list.add(pinstore$pin);
         }
      }

      return list;
   }

   public static PinStore.Pin byId(String id) {
      if (id == null) {
         return null;
      }

      for (PinStore.Pin pinstore$pin : ALL) {
         if (id.equals(pinstore$pin.id)) {
            return pinstore$pin;
         }
      }

      return null;
   }

   public static String title(PinStore.Pin p) {
      if (p == null) {
         return "";
      }

      String s = customName(p);
      return s.isEmpty() ? where(p) : s;
   }

   public static String mark(PinStore.Pin p) {
      if (p == null) {
         return "·";
      } else {
         String s = customName(p);
         if (!s.isEmpty()) {
            return s.length() <= 6 ? s : letters(s);
         } else {
            return letters(where(p));
         }
      }
   }

   public static String customName(PinStore.Pin p) {
      if (p != null && p.name != null) {
         String s = p.name.trim();
         return !s.isEmpty() && !autoNamed(p, s) ? s : "";
      } else {
         return "";
      }
   }

   private static boolean autoNamed(PinStore.Pin p, String name) {
      MapData.Block mapdata$block = MapData.byId(p.blockId);
      if (mapdata$block == null) {
         return false;
      }

      String s = String.valueOf(mapdata$block.displayFloor(p.floor));
      String s1 = MapData.norm(name);
      return s1.equals(MapData.norm(mapdata$block.name + " эт." + s))
         || s1.equals(MapData.norm(mapdata$block.name + " · эт. " + s))
         || s1.equals(MapData.norm(where(p)));
   }

   public static String where(PinStore.Pin p) {
      if (p == null) {
         return "?";
      }

      MapData.Block mapdata$block = MapData.byId(p.blockId);
      return mapdata$block == null ? "?" : mapdata$block.name + " · эт. " + mapdata$block.displayFloor(p.floor);
   }

   public static boolean matches(PinStore.Pin p, String q) {
      String s = MapData.norm(q);
      return s.isEmpty() ? true : MapData.norm(p.name).contains(s) || MapData.norm(p.letters).contains(s) || MapData.norm(where(p)).contains(s);
   }

   public static String letters(String s) {
      StringBuilder stringbuilder = new StringBuilder();
      if (s != null) {
         for (int i = 0; i < s.length() && stringbuilder.length() < 2; i++) {
            char c0 = s.charAt(i);
            if (Character.isLetterOrDigit(c0)) {
               stringbuilder.append(Character.toUpperCase(c0));
            }
         }
      }

      if (stringbuilder.isEmpty()) {
         return "·";
      } else {
         return stringbuilder.length() == 1 ? stringbuilder.append("·").toString() : stringbuilder.toString();
      }
   }

   public static PinStore.Pin add(String name, int blockId, int floor) {
      if (ALL.size() >= 16) {
         return null;
      }

      PinStore.Pin pinstore$pin = new PinStore.Pin();
      pinstore$pin.id = newId();
      pinstore$pin.blockId = blockId;
      pinstore$pin.floor = floor;
      pinstore$pin.name = name == null ? "" : name.trim();
      if (autoNamed(pinstore$pin, pinstore$pin.name)) {
         pinstore$pin.name = "";
      }

      pinstore$pin.letters = letters(pinstore$pin.name.isEmpty() ? where(pinstore$pin) : pinstore$pin.name);
      ALL.add(pinstore$pin);
      save();
      return pinstore$pin;
   }

   public static PinStore.Pin rename(String id, String name, int blockId, int floor) {
      PinStore.Pin pinstore$pin = byId(id);
      if (pinstore$pin == null) {
         return null;
      }

      pinstore$pin.blockId = blockId;
      pinstore$pin.floor = floor;
      pinstore$pin.name = name == null ? "" : name.trim();
      if (autoNamed(pinstore$pin, pinstore$pin.name)) {
         pinstore$pin.name = "";
      }

      pinstore$pin.letters = letters(pinstore$pin.name.isEmpty() ? where(pinstore$pin) : pinstore$pin.name);
      save();
      return pinstore$pin;
   }

   private static String newId() {
      String s;
      do {
         s = Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString(seq++, 36);
      } while (byId(s) != null);

      return s;
   }

   public static boolean remove(int i) {
      if (i >= 0 && i < ALL.size()) {
         ALL.remove(i);
         save();
         return true;
      } else {
         return false;
      }
   }

   public static void load() {
      JsonObject jsonobject = NavIo.readObject(file(), "метки навигатора");
      if (jsonobject != null && jsonobject.has("pins")) {
         List<PinStore.Pin> list = new ArrayList<>();
         int i = 0;

         try {
            for (JsonElement jsonelement : jsonobject.getAsJsonArray("pins")) {
               if (!jsonelement.isJsonObject()) {
                  i++;
               } else {
                  JsonObject jsonobject1 = jsonelement.getAsJsonObject();
                  PinStore.Pin pinstore$pin = new PinStore.Pin();
                  pinstore$pin.letters = letters(NavIo.str(jsonobject1, "letters", ""));
                  pinstore$pin.id = NavIo.str(jsonobject1, "id", "");
                  pinstore$pin.name = NavIo.str(jsonobject1, "name", pinstore$pin.letters);
                  pinstore$pin.blockId = NavIo.integer(jsonobject1, "blockId", -1);
                  pinstore$pin.floor = NavIo.integer(jsonobject1, "floor", 0);
                  list.add(pinstore$pin);
               }
            }
         } catch (Exception exception) {
            NavIo.warn("метки навигатора: список меток не разобрался", exception);
            NavIo.tell("метки навигатора: список меток не читается, что успел — оставил");
         }

         ALL.clear();
         ALL.addAll(list.size() > 16 ? list.subList(0, 16) : list);
         fixIds();
         if (list.size() > 16) {
            NavIo.tell("метки навигатора: в файле больше 16 меток, лишние не загружены");
         }

         if (i > 0) {
            NavIo.note("метки навигатора: пропущено битых меток — " + i);
         }
      } else {
         ALL.clear();
      }
   }

   private static void fixIds() {
      for (PinStore.Pin pinstore$pin : ALL) {
         if (pinstore$pin.id == null || pinstore$pin.id.isBlank() || duplicated(pinstore$pin)) {
            pinstore$pin.id = newId();
         }
      }
   }

   private static boolean duplicated(PinStore.Pin pin) {
      for (PinStore.Pin pinstore$pin : ALL) {
         if (pinstore$pin == pin) {
            return false;
         }

         if (pin.id.equals(pinstore$pin.id)) {
            return true;
         }
      }

      return false;
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      JsonArray jsonarray = new JsonArray();

      for (PinStore.Pin pinstore$pin : ALL) {
         JsonObject jsonobject1 = new JsonObject();
         jsonobject1.addProperty("id", pinstore$pin.id);
         jsonobject1.addProperty("letters", pinstore$pin.letters);
         jsonobject1.addProperty("name", pinstore$pin.name);
         jsonobject1.addProperty("blockId", pinstore$pin.blockId);
         jsonobject1.addProperty("floor", pinstore$pin.floor);
         jsonarray.add(jsonobject1);
      }

      jsonobject.add("pins", jsonarray);
      NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "метки навигатора");
   }

   @Environment(EnvType.CLIENT)
   public static final class Pin {
      public String id = "";
      public String letters = "·";
      public String name = "";
      public int blockId = -1;
      public int floor;
   }
}
