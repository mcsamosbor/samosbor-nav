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
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

@Environment(EnvType.CLIENT)
public final class Detour {
   public static final int MAX_KEEP = 24;
   public static final int MAX_SESSION = 32;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<Detour.Item> SESSION = new ArrayList<>();
   private static final List<Detour.Item> KEEP = new ArrayList<>();

   private Detour() {
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-bans.json");
   }

   public static boolean active() {
      return !SESSION.isEmpty() || !KEEP.isEmpty();
   }

   public static int size() {
      return SESSION.size() + KEEP.size();
   }

   public static boolean banned(int id, int floor) {
      return coversPlace(SESSION, id, floor) || coversPlace(KEEP, id, floor);
   }

   public static boolean hasEdges() {
      return hasEdge(SESSION) || hasEdge(KEEP);
   }

   public static boolean bannedNode(String k) {
      if (k != null && !k.contains("::")) {
         int i = k.indexOf(58);
         int j = k.indexOf(58, i + 1);
         if (j < 0) {
            return false;
         }

         int kx = Integer.parseInt(k.substring(0, i));
         int l = Integer.parseInt(k.substring(i + 1, j));
         return bannedFlight(kx, l, k.substring(j + 1));
      } else {
         return false;
      }
   }

   public static boolean bannedEdge(String from, String to, String kind, String fromPos, String toPos) {
      return "flight".equals(kind)
         ? bannedFlight(keyId(from), keyFloor(from), fromPos) || bannedFlight(keyId(to), keyFloor(to), toPos)
         : "transition".equals(kind) && bannedLink(keyId(from), keyFloor(from), keyId(to), keyFloor(to), fromPos);
   }

   public static boolean bannedFlight(int id, int floor, String pos) {
      return hitsFlight(SESSION, id, floor, pos) || hitsFlight(KEEP, id, floor, pos);
   }

   public static boolean bannedLink(int fromId, int fromFloor, int toId, int toFloor, String pos) {
      return hitsLink(SESSION, fromId, fromFloor, toId, toFloor, pos) || hitsLink(KEEP, fromId, fromFloor, toId, toFloor, pos);
   }

   public static boolean bannedBlock(int id) {
      return whole(SESSION, id) || whole(KEEP, id);
   }

   public static boolean hasFloorBan(int id) {
      return floorOf(SESSION, id) || floorOf(KEEP, id);
   }

   public static boolean kept(int id, int floor) {
      return coversPlace(KEEP, id, floor);
   }

   public static boolean keptBlock(int id) {
      return whole(KEEP, id);
   }

   public static void clear() {
      SESSION.clear();
   }

   private static void sessionAdd(Detour.Item it) {
      if (SESSION.size() >= 32) {
         SESSION.remove(0);
      }

      SESSION.add(it);
   }

   public static List<Detour.Item> items() {
      List<Detour.Item> list = new ArrayList<>(SESSION.size() + KEEP.size());
      list.addAll(SESSION);
      list.addAll(KEEP);
      return list;
   }

   public static String undoLast() {
      return SESSION.isEmpty() ? "обходить нечего: маршрута нет" : drop(SESSION.get(SESSION.size() - 1));
   }

   public static String skipFloor() {
      int[] aint = target(false);
      return aint == null ? "не вижу, в каком ты корпусе" : banFloor(aint[0], aint[1]);
   }

   public static String skipBlock() {
      int[] aint = target(true);
      return aint == null ? "не вижу, в каком ты корпусе" : banBlock(aint[0]);
   }

   public static String skipStep() {
      return skipAction(false);
   }

   public static String keepStep() {
      return skipAction(true);
   }

   public static String skipAction(boolean keep) {
      RouteState.Step routestate$step = RouteState.action();
      return routestate$step == null
         ? "нет текущего шага"
         : skipEdge(
            routestate$step.kind,
            routestate$step.fromId,
            routestate$step.fromFloor,
            routestate$step.toId,
            routestate$step.toFloor,
            routestate$step.fromPos,
            keep
         );
   }

   public static String skipPacked(Pathfinder.Step s, boolean keep) {
      return s == null ? "нет текущего шага" : skipEdge(s.kind, s.fromId, s.fromFloor, s.toId, s.toFloor, s.fromPos, keep);
   }

   public static String skipEdge(String kind, int fromId, int fromFloor, int toId, int toFloor, String pos, boolean keep) {
      if ("flight".equals(kind)) {
         return banFlight(fromId, fromFloor, pos, keep);
      } else {
         return "transition".equals(kind) ? banLink(fromId, fromFloor, toId, toFloor, pos, keep) : "этот шаг — не проход, обходить нечего";
      }
   }

   public static String banFlight(int id, int floor, String pos, boolean keep) {
      if (pos == null) {
         pos = "";
      }

      if (keep && KEEP.size() >= 24) {
         return "обходов уже 24, больше не влезет";
      } else if (hitsFlight(KEEP, id, floor, pos)) {
         return nameOf(id) + " · насовсем";
      } else if (dropEdge("flight", id, floor, 0, null, pos, keep)) {
         repath();
         return nameOf(id) + " · проход снят";
      } else {
         MapData.Block mapdata$block = MapData.byId(id);
         String s = flightName(mapdata$block, pos);
         String s1 = nameOf(id) + " эт." + floorOf(id, floor) + " · " + s;
         addEdge(new Detour.Item(id, floor, s1, keep, "flight", pos, 0, null), keep);
         repath();
         AliceNav.say("Обход " + s);
         return s1;
      }
   }

   public static String banLink(int fromId, int fromFloor, int toId, int toFloor, String pos, boolean keep) {
      if (pos == null) {
         pos = "";
      }

      if (keep && KEEP.size() >= 24) {
         return "обходов уже 24, больше не влезет";
      } else if (hitsLink(KEEP, fromId, fromFloor, toId, toFloor, pos)) {
         return nameOf(fromId) + " · насовсем";
      } else if (dropEdge("link", fromId, fromFloor, toId, toFloor, pos, keep)) {
         repath();
         return nameOf(fromId) + " → " + nameOf(toId) + " снят";
      } else {
         String s = nameOf(fromId) + " → " + nameOf(toId) + " · этот проход";
         addEdge(new Detour.Item(fromId, fromFloor, s, keep, "link", pos, toId, toFloor), keep);
         repath();
         AliceNav.say("Обход прохода в " + nameOf(toId));
         return s;
      }
   }

   public static String keepFloorHere() {
      int[] aint = target(false);
      return aint == null ? "не вижу, в каком ты корпусе" : keepFloor(aint[0], aint[1]);
   }

   public static String keepBlockHere() {
      int[] aint = target(true);
      return aint == null ? "не вижу, в каком ты корпусе" : keepBlock(aint[0]);
   }

   public static String banFloor(int id, int floor) {
      if (coversPlace(KEEP, id, floor)) {
         return nameOf(id) + " · насовсем";
      } else {
         String s = floorOf(id, floor);
         String s1 = nameOf(id);
         if (removeWhole(SESSION, id)) {
            repath();
            return s1 + " снят";
         } else if (removeFloor(SESSION, id, floor)) {
            repath();
            return s1 + " эт." + s + " снят";
         } else {
            sessionAdd(new Detour.Item(id, floor, s1 + " эт. " + s, false));
            repath();
            AliceNav.say("Обход " + s1 + ", этаж " + s);
            return s1 + " эт." + s;
         }
      }
   }

   public static String banBlock(int id) {
      if (whole(KEEP, id)) {
         return nameOf(id) + " · насовсем";
      } else {
         String s = nameOf(id);
         if (!removeWhole(SESSION, id) && !removeFloors(SESSION, id)) {
            sessionAdd(new Detour.Item(id, null, s + " весь корпус", false));
            repath();
            AliceNav.say("Обход " + s);
            return s + " весь корпус";
         } else {
            repath();
            return s + " снят";
         }
      }
   }

   public static String keepFloor(int id, int floor) {
      if (KEEP.size() >= 24) {
         return "обходов уже 24, больше не влезет";
      }

      if (coversPlace(KEEP, id, floor)) {
         return nameOf(id) + " уже насовсем";
      }

      removeFloor(SESSION, id, floor);
      String s = floorOf(id, floor);
      String s1 = nameOf(id);
      KEEP.add(new Detour.Item(id, floor, s1 + " эт. " + s, true));
      save();
      repath();
      return s1 + " эт." + s + " · насовсем";
   }

   public static String keepBlock(int id) {
      if (KEEP.size() >= 24) {
         return "обходов уже 24, больше не влезет";
      }

      if (whole(KEEP, id)) {
         return nameOf(id) + " уже насовсем";
      }

      removeWhole(KEEP, id);
      removeFloors(KEEP, id);
      removeWhole(SESSION, id);
      removeFloors(SESSION, id);
      String s = nameOf(id);
      KEEP.add(new Detour.Item(id, null, s + " весь корпус", true));
      save();
      repath();
      return s + " · насовсем";
   }

   public static String drop(Detour.Item it) {
      boolean flag = it.keep() ? KEEP.remove(it) : SESSION.remove(it);
      if (!flag) {
         if (it.keep()) {
            removeExact(KEEP, it.id(), it.floor());
         } else {
            removeExact(SESSION, it.id(), it.floor());
         }
      }

      if (it.keep()) {
         save();
      }

      repath();
      return nameOf(it.id()) + " снят";
   }

   public static String dropAt(int i) {
      List<Detour.Item> list = items();
      return i >= 0 && i < list.size() ? drop(list.get(i)) : "обходить нечего: маршрута нет";
   }

   public static void load() {
      KEEP.clear();
      JsonObject jsonobject = NavIo.readObject(file(), "обходы");
      if (jsonobject != null && jsonobject.has("bans")) {
         try {
            for (JsonElement jsonelement : jsonobject.getAsJsonArray("bans")) {
               JsonObject jsonobject1 = jsonelement.getAsJsonObject();
               int i = NavIo.integer(jsonobject1, "blockId", -1);
               Integer integer = jsonobject1.has("floor") && !jsonobject1.get("floor").isJsonNull() ? NavIo.integer(jsonobject1, "floor", 0) : null;
               String s = NavIo.str(jsonobject1, "label", nameOf(i));
               if (i >= 0) {
                  String s1 = NavIo.str(jsonobject1, "kind", integer == null ? "block" : "floor");
                  String s2 = NavIo.str(jsonobject1, "pos", "");
                  int j = NavIo.integer(jsonobject1, "toId", 0);
                  Integer integer1 = jsonobject1.has("toFloor") && !jsonobject1.get("toFloor").isJsonNull() ? NavIo.integer(jsonobject1, "toFloor", 0) : null;
                  KEEP.add(new Detour.Item(i, integer, s, true, s1, s2, j, integer1));
               }
            }
         } catch (Exception exception) {
            NavIo.warn("обходы: список не разобрался", exception);
            NavIo.tell("обходы: файл не читается, что успел — оставил");
         }
      }
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      JsonArray jsonarray = new JsonArray();

      for (Detour.Item detour$item : KEEP) {
         JsonObject jsonobject1 = new JsonObject();
         jsonobject1.addProperty("blockId", detour$item.id());
         if (detour$item.floor() != null) {
            jsonobject1.addProperty("floor", detour$item.floor());
         }

         jsonobject1.addProperty("label", detour$item.label());
         if (!"block".equals(detour$item.kind()) && !"floor".equals(detour$item.kind())) {
            jsonobject1.addProperty("kind", detour$item.kind());
            jsonobject1.addProperty("pos", detour$item.pos());
            if (detour$item.toId() > 0) {
               jsonobject1.addProperty("toId", detour$item.toId());
            }

            if (detour$item.toFloor() != null) {
               jsonobject1.addProperty("toFloor", detour$item.toFloor());
            }
         }

         jsonarray.add(jsonobject1);
      }

      jsonobject.add("bans", jsonarray);
      NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "обходы");
   }

   private static boolean coversPlace(List<Detour.Item> list, int id, int floor) {
      for (Detour.Item detour$item : list) {
         if (!isEdge(detour$item) && detour$item.id() == id && (detour$item.floor() == null || detour$item.floor() == floor)) {
            return true;
         }
      }

      return false;
   }

   private static boolean isEdge(Detour.Item it) {
      return "flight".equals(it.kind()) || "link".equals(it.kind());
   }

   private static boolean hasEdge(List<Detour.Item> list) {
      for (Detour.Item detour$item : list) {
         if (isEdge(detour$item)) {
            return true;
         }
      }

      return false;
   }

   private static boolean hitsFlight(List<Detour.Item> list, int id, int floor, String pos) {
      if (pos == null) {
         pos = "";
      }

      for (Detour.Item detour$item : list) {
         if ("flight".equals(detour$item.kind())
            && detour$item.id() == id
            && detour$item.floor() != null
            && detour$item.floor() == floor
            && pos.equals(detour$item.pos())) {
            return true;
         }
      }

      return false;
   }

   private static boolean hitsLink(List<Detour.Item> list, int fromId, int fromFloor, int toId, int toFloor, String pos) {
      if (pos == null) {
         pos = "";
      }

      for (Detour.Item detour$item : list) {
         if ("link".equals(detour$item.kind()) && detour$item.floor() != null) {
            boolean flag = detour$item.id() == fromId
               && detour$item.floor() == fromFloor
               && detour$item.toId() == toId
               && (detour$item.toFloor() == null || detour$item.toFloor() == toFloor)
               && (detour$item.pos().isEmpty() || pos.isEmpty() || pos.equals(detour$item.pos()));
            boolean flag1 = detour$item.id() == toId
               && detour$item.floor() == toFloor
               && detour$item.toId() == fromId
               && (detour$item.toFloor() == null || detour$item.toFloor() == fromFloor);
            if (flag || flag1) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean dropEdge(String kind, int id, int floor, int toId, Integer toFloor, String pos, boolean keep) {
      List<Detour.Item> list = keep ? KEEP : SESSION;
      String s = pos == null ? "" : pos;
      return list.removeIf(
         it -> kind.equals(it.kind())
            && it.id() == id
            && it.floor() != null
            && it.floor() == floor
            && it.toId() == toId
            && (toFloor == null ? it.toFloor() == null : toFloor.equals(it.toFloor()))
            && s.equals(it.pos())
      );
   }

   private static void addEdge(Detour.Item it, boolean keep) {
      if (keep) {
         if (KEEP.size() >= 24) {
            return;
         }

         KEEP.add(it);
         save();
      } else {
         sessionAdd(it);
      }
   }

   private static String flightName(MapData.Block b, String pos) {
      if (MapData.HALL.equals(pos)) {
         return "лестница посреди коридора";
      }

      if (b != null) {
         for (MapData.Flight mapdata$flight : b.flights) {
            if (mapdata$flight.pos.equals(pos)) {
               String s = pos.startsWith("left") ? " лев." : (pos.startsWith("right") ? " прав." : (pos.contains("middle") ? " средн." : ""));
               return mapdata$flight.via() + s;
            }
         }
      }

      return pos != null && pos.contains("elevator") ? "лифт" : "лестница";
   }

   private static int keyId(String k) {
      return Integer.parseInt(k.substring(0, k.indexOf(58)));
   }

   private static int keyFloor(String k) {
      int i = k.indexOf(58);
      int j = k.indexOf(58, i + 1);
      return Integer.parseInt(j < 0 ? k.substring(i + 1) : k.substring(i + 1, j));
   }

   private static boolean whole(List<Detour.Item> list, int id) {
      for (Detour.Item detour$item : list) {
         if (!isEdge(detour$item) && detour$item.id() == id && detour$item.floor() == null) {
            return true;
         }
      }

      return false;
   }

   private static boolean floorOf(List<Detour.Item> list, int id) {
      for (Detour.Item detour$item : list) {
         if (!isEdge(detour$item) && detour$item.id() == id && detour$item.floor() != null) {
            return true;
         }
      }

      return false;
   }

   private static boolean removeWhole(List<Detour.Item> list, int id) {
      return list.removeIf(it -> !isEdge(it) && it.id() == id && it.floor() == null);
   }

   private static boolean removeFloor(List<Detour.Item> list, int id, int floor) {
      return list.removeIf(it -> !isEdge(it) && it.id() == id && it.floor() != null && it.floor() == floor);
   }

   private static boolean removeFloors(List<Detour.Item> list, int id) {
      return list.removeIf(it -> !isEdge(it) && it.id() == id && it.floor() != null);
   }

   private static void removeExact(List<Detour.Item> list, int id, Integer floor) {
      list.removeIf(it -> !isEdge(it) && it.id() == id && (floor == null ? it.floor() == null : floor.equals(it.floor())));
   }

   private static String floorOf(int id, int floor) {
      MapData.Block mapdata$block = MapData.byId(id);
      return mapdata$block != null ? mapdata$block.displayFloor(floor) : String.valueOf(floor);
   }

   private static String nameOf(int id) {
      MapData.Block mapdata$block = MapData.byId(id);
      return mapdata$block != null ? mapdata$block.name : "#" + id;
   }

   private static int[] target(boolean wholeBlock) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer localplayer = minecraft.player;
      WorldGuess.Hit worldguess$hit = localplayer == null ? null : WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
      if (worldguess$hit != null) {
         return new int[]{worldguess$hit.block.id, worldguess$hit.localFloor};
      } else {
         RouteState.Step routestate$step = RouteState.action();
         if (routestate$step != null) {
            return new int[]{routestate$step.fromId, routestate$step.fromFloor};
         } else {
            return NavApp.fromId >= 0 ? new int[]{NavApp.fromId, NavApp.fromFloor} : null;
         }
      }
   }

   private static void repath() {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer localplayer = minecraft.player;
      if (localplayer != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
         if (worldguess$hit != null) {
            NavApp.setFrom(worldguess$hit.block, worldguess$hit.localFloor, true);
            return;
         }
      }

      NavApp.recompute();
   }

   @Environment(EnvType.CLIENT)
   public record Item(int id, Integer floor, String label, boolean keep, String kind, String pos, int toId, Integer toFloor) {
      public Item(int id, Integer floor, String label, boolean keep) {
         this(id, floor, label, keep, floor == null ? "block" : "floor", "", 0, null);
      }
   }
}
