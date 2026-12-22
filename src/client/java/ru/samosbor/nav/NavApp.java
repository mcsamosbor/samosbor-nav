package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class NavApp {
   public static int fromId = -1;
   public static int fromFloor;
   public static String destKind = "";
   public static int destId = -1;
   public static String destType = "";
   public static Integer destFloor;
   public static final int GO = 0;
   public static final int LAST = 1;
   public static final int NEVER = 2;
   public static final int[] avoid = new int[]{1, 0, 0, 0};
   public static final int ELEV_OK = 0;
   public static final int ELEV_STAIRS = 1;
   public static final int ELEV_AVOID = 2;
   public static int elevMode = 1;
   public static List<Pathfinder.Packed> alts = new ArrayList<>();
   public static int altIndex;
   public static Pathfinder.Packed current;
   public static String status = "маршрут не построен: выбери откуда и куда";
   private static boolean destPinned;
   private static long doneAt;

   private NavApp() {
   }

   public static void setFrom(MapData.Block b, int floor) {
      setFrom(b, floor, false);
   }

   public static void setFrom(MapData.Block b, int floor, boolean force) {
      boolean flag = fromId == b.id && fromFloor == floor;
      fromId = b.id;
      fromFloor = floor;
      if (!flag || force) {
         recompute();
      }
   }

   public static void setDestBlock(MapData.Block b, Integer floor) {
      destKind = "block";
      destId = b.id;
      destType = "";
      destFloor = floor;
      recompute();
   }

   public static void setDestPlace(String type) {
      destKind = "place";
      destType = type;
      destId = -1;
      destFloor = null;
      destPinned = false;
      recompute();
   }

   public static void setDestPin(PinStore.Pin p) {
      MapData.Block mapdata$block = MapData.byId(p.blockId);
      if (mapdata$block == null) {
         status = "метка стоит в корпусе, которого нет на карте";
      } else {
         destKind = "pin";
         destType = p.id;
         destId = p.blockId;
         destFloor = p.floor;
         destPinned = false;
         recompute();
      }
   }

   public static void syncFromConfig() {
      int i = Math.min(avoid.length, GridConfig.zoneAvoid.length);

      for (int j = 0; j < i; j++) {
         avoid[j] = Math.max(0, Math.min(2, GridConfig.zoneAvoid[j]));
      }

      elevMode = Math.max(0, Math.min(2, GridConfig.elevMode));
   }

   public static void persistPrefs() {
      int i = Math.min(avoid.length, GridConfig.zoneAvoid.length);
      System.arraycopy(avoid, 0, GridConfig.zoneAvoid, 0, i);
      GridConfig.elevMode = elevMode;
      GridConfig.save();
   }

   public static void setDestType(String type) {
      destKind = "blockType";
      destType = type;
      destId = -1;
      destFloor = null;
      recompute();
   }

   public static void clearRoute() {
      wipeRoute();
      status = "маршрут сброшен";
   }

   public static void finishRoute() {
      AliceNav.quietEnd();
      wipeRoute();
      status = "у цели";
   }

   public static void tickArrival() {
      RouteState.Step routestate$step = RouteState.action();
      if (routestate$step == null || !"arrive".equals(routestate$step.kind) || destKind.isEmpty()) {
         doneAt = 0L;
      } else if (doneAt == 0L) {
         doneAt = System.currentTimeMillis() + 3800L;
      } else {
         long i = System.currentTimeMillis();
         if (i >= doneAt && !AliceTts.busy() || i >= doneAt + 5000L) {
            finishRoute();
         }
      }
   }

   private static void wipeRoute() {
      destKind = "";
      destId = -1;
      destType = "";
      destFloor = null;
      alts.clear();
      altIndex = 0;
      current = null;
      destPinned = false;
      doneAt = 0L;
      RouteState.clear();
      Detour.clear();
   }

   public static void applyAlt(int i) {
      if (i >= 0 && i < alts.size()) {
         altIndex = i;
         destPinned = true;
         applyPacked(alts.get(i));
      }
   }

   public static void keepPlaceDest() {
      if ("place".equals(destKind) && current != null && current.destId > 0) {
         destPinned = true;
         destId = current.destId;
         if (!current.steps.isEmpty()) {
            destFloor = current.steps.get(current.steps.size() - 1).toFloor;
         }
      }
   }

   public static void recompute() {
      doneAt = 0L;
      alts.clear();
      altIndex = 0;
      current = null;
      if (fromId < 0) {
         status = "не вижу, где ты: выбери «откуда» вручную";
      } else if (destKind.isEmpty()) {
         status = "выбери, куда идти";
      } else if (!MapData.ready) {
         status = MapData.error.isEmpty() ? "карта корпусов ещё не загрузилась" : MapData.error;
      } else {
         alts = Pathfinder.find(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
         if (alts.isEmpty()) {
            RouteState.clear();
            status = floodBlockReason();
         } else {
            alts.get(0).tag = elevLabel();
            addVariants();
            applyPacked(alts.get(0));
         }
      }
   }

   private static void applyPacked(Pathfinder.Packed p) {
      current = p;
      if ("place".equals(destKind) && destPinned && p.destId > 0) {
         destId = p.destId;
         if (!p.steps.isEmpty()) {
            destFloor = p.steps.get(p.steps.size() - 1).toFloor;
         }
      }

      List<Pathfinder.Step> list = new ArrayList<>(p.steps);
      if ("place".equals(destKind) && !list.isEmpty()) {
         String s = ShopBook.placeName(destType);
         Pathfinder.Step pathfinder$step = list.get(list.size() - 1);
         list.set(
            list.size() - 1,
            new Pathfinder.Step(
               s + " · " + p.destName + " эт." + p.destFloor,
               "",
               pathfinder$step.fromId,
               pathfinder$step.fromFloor,
               pathfinder$step.toId,
               pathfinder$step.toFloor,
               pathfinder$step.layer,
               "arrive"
            )
         );
         Pathfinder.Packed pathfinder$packed = new Pathfinder.Packed();
         pathfinder$packed.steps.addAll(list);
         pathfinder$packed.hops = p.hops;
         pathfinder$packed.links = p.links;
         pathfinder$packed.flights = p.flights;
         pathfinder$packed.cost = p.cost;
         pathfinder$packed.destName = p.destName;
         pathfinder$packed.destFloor = p.destFloor;
         pathfinder$packed.destId = p.destId;
         pathfinder$packed.violated = p.violated;
         pathfinder$packed.wall = p.wall;
         pathfinder$packed.tag = p.tag;
         pathfinder$packed.nodes = p.nodes;
         pathfinder$packed.slime.addAll(p.slime);
         current = pathfinder$packed;
      }

      RouteState.set(list.stream().map(RouteState.Step::from).toList());
      describe(p);
   }

   private static void describe(Pathfinder.Packed p) {
      status = p.links + " переходов · " + p.flights + " этажей · " + p.hops + " шагов";
      if (!p.tag.isEmpty()) {
         status = status + " · " + p.tag;
      }

      if (ShopBook.is(destType) && !p.steps.isEmpty()) {
         // Цена важнее длины пути: её и показываем первой.
         status = ShopBook.note(destType, p.destId, p.steps.get(p.steps.size() - 1).toFloor) + " · " + status;
      }

      if (!p.violated.isEmpty()) {
         status = status + " · через " + p.violated;
      }

      if (p.wall) {
         status = status + " · на карте путь перегорожен, другого нет";
      }

      if (!p.slime.isEmpty()) {
         status = status + " · " + I18n.get("samosbor-nav.slime.route", p.slimeText());
      }
   }

   /** Впереди показалась слизь: если есть путь лучше, переходим на него, иначе только предупреждаем. */
   static void dodgeSlime(WorldGuess.Hit hit) {
      Pathfinder.Packed old = current;
      keepPlaceDest();
      List<Pathfinder.Packed> list = Pathfinder.find(hit.block.id, hit.localFloor, destKind, destId, destType, destFloor, avoid, elevMode);
      // Запасной путь игрок выбрал сам, его не меняем.
      if (altIndex == 0 && !list.isEmpty() && !list.get(0).after(hit.block.id, hit.localFloor).equals(old.after(hit.block.id, hit.localFloor))) {
         setFrom(hit.block, hit.localFloor, true);
         Sfx.reroute();
         Minecraft.getInstance().player.sendOverlayMessage(Component.literal("§6навигатор §8· §7" + I18n.get("samosbor-nav.slime.reroute")));
      } else {
         old.markSlime(-1, 0);
         describe(old);
      }
   }

   private static String floodBlockReason() {
      if ("place".equals(destKind) && destId >= 0) {
         MapData.Block mapdata$block = MapData.byId(destId);
         if (mapdata$block != null && mapdata$block.hazardous()) {
            return mapdata$block.name + " · " + Style.TYPE_RU.getOrDefault(mapdata$block.type, mapdata$block.type) + " корпус, там это не работает";
         }

         if (mapdata$block != null && destFloor != null && mapdata$block.flooded(destFloor)) {
            return "эт." + mapdata$block.displayFloor(destFloor) + " затоплен";
         }
      }

      if ("place".equals(destKind) && destId < 0 && destType != null) {
         int j = 0;
         int i = 0;

         for (MapData.Block mapdata$block1 : MapData.BLOCKS) {
            int n = ShopBook.slots(mapdata$block1, destType).size();
            j += n;
            if (mapdata$block1.hazardous()) {
               i += n;
            }
         }

         if (j > 0 && i == j) {
            String s = ShopBook.placeName(destType);
            return s + " — на карте только в опасных корпусах, там не работает";
         }
      }

      if ("block".equals(destKind) || "pin".equals(destKind)) {
         MapData.Block mapdata$block2 = MapData.byId(destId);
         if (mapdata$block2 != null && Detour.bannedBlock(mapdata$block2.id)) {
            return mapdata$block2.name + " · " + Words.goalBanned();
         }

         if (mapdata$block2 != null && destFloor != null && Detour.banned(mapdata$block2.id, destFloor)) {
            return mapdata$block2.name + " эт." + mapdata$block2.displayFloor(destFloor) + " · " + Words.goalBanned();
         }

         if (mapdata$block2 != null && destFloor != null && mapdata$block2.flooded(destFloor)) {
            return "эт." + mapdata$block2.displayFloor(destFloor) + " затоплен · с " + mapdata$block2.floodFloor;
         }

         if (mapdata$block2 != null && mapdata$block2.floodFloor != null) {
            boolean flag = false;

            for (int k = mapdata$block2.minSlot(); k <= mapdata$block2.maxSlot(); k++) {
               if (!mapdata$block2.flooded(k)) {
                  flag = true;
                  break;
               }
            }

            if (!flag) {
               return mapdata$block2.name + " затоплен";
            }
         }
      }

      return whyNoPath();
   }

   private static String whyNoPath() {
      boolean flag = false;
      int[] aint = (int[])avoid.clone();

      for (int i = 0; i < aint.length; i++) {
         if (aint[i] == 2) {
            aint[i] = 1;
            flag = true;
         }
      }

      if (flag) {
         List<Pathfinder.Packed> list = Pathfinder.find(fromId, fromFloor, destKind, destId, destType, destFloor, aint, elevMode);
         if (!list.isEmpty()) {
            String s1 = list.get(0).violated;
            return "пути нет: любой путь идёт через " + (s1.isEmpty() ? "запретные корпуса" : s1) + " — стоит «нельзя»";
         }
      }

      if (Detour.active()) {
         List<Pathfinder.Packed> list1 = Pathfinder.probe(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
         if (!list1.isEmpty()) {
            List<Detour.Item> list2 = Detour.items();
            return list2.isEmpty() ? "пути нет — мешает обход, открой окно «обход»" : "пути нет — мешает обход: " + list2.get(0).label();
         }
      }

      String s = "";
      MapData.Block mapdata$block = MapData.byId(fromId);
      MapData.Block mapdata$block1 = !"block".equals(destKind) && !"pin".equals(destKind) && destId < 0 ? null : MapData.byId(destId);
      int j = MapData.unrecordedDoors(mapdata$block);
      int k = mapdata$block1 == null || mapdata$block != null && mapdata$block1.id == mapdata$block.id ? 0 : MapData.unrecordedDoors(mapdata$block1);
      if (j > 0 || k > 0) {
         StringBuilder stringbuilder = new StringBuilder(" · без записи, куда ведут:");
         if (j > 0) {
            stringbuilder.append(' ').append(mapdata$block.name).append(" — ").append(Words.doors(j));
         }

         if (k > 0) {
            stringbuilder.append(j > 0 ? ", " : " ").append(mapdata$block1.name).append(" — ").append(Words.doors(k));
         }

         s = stringbuilder.toString();
      }

      return "пути нет: в карте нет цепочки переходов" + s;
   }

   private static void addVariants() {
      if (!"blockType".equals(destKind) && (!"place".equals(destKind) || destId >= 0)) {
         for (int i : new int[]{0, 1, 2}) {
            if (i != elevMode) {
               String s = switch (i) {
                  case 0 -> "лифт: можно";
                  case 2 -> "лифт: нельзя";
                  default -> "лифт: обходить";
               };
               merge(Pathfinder.find(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, i), s);
            }
         }

         int[] aint = new int[]{1, 1, 1, 1};
         boolean flag = false;

         for (int j : avoid) {
            if (j == 0) {
               flag = true;
            }
         }

         if (flag) {
            merge(Pathfinder.find(fromId, fromFloor, destKind, destId, destType, destFloor, aint, elevMode), "всё опасное: обходить");
         }

         if (GridConfig.slimeAvoid) {
            for (Pathfinder.Packed pathfinder$packed : Pathfinder.findThroughSlime(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode)) {
               if (alts.stream().noneMatch(p -> p.nodes.equals(pathfinder$packed.nodes))) {
                  pathfinder$packed.tag = Slime.label(false);
                  alts.add(Math.min(alts.size(), 1), pathfinder$packed);
               }
            }
         }

         if (alts.size() > 8) {
            alts.subList(8, alts.size()).clear();
         }
      }
   }

   private static void merge(List<Pathfinder.Packed> extra, String tag) {
      for (Pathfinder.Packed pathfinder$packed : extra) {
         boolean flag = false;

         for (Pathfinder.Packed pathfinder$packed1 : alts) {
            if (pathfinder$packed1.destId == pathfinder$packed.destId
               && pathfinder$packed1.hops == pathfinder$packed.hops
               && pathfinder$packed1.cost == pathfinder$packed.cost
               && pathfinder$packed1.flights == pathfinder$packed.flights) {
               flag = true;
               break;
            }
         }

         if (!flag) {
            pathfinder$packed.tag = tag;
            alts.add(pathfinder$packed);
         }
      }
   }

   public static String destLabel() {
      if ("place".equals(destKind)) {
         String s = ShopBook.placeName(destType);
         if (current != null) {
            return s + " · " + current.destName + " эт." + current.destFloor;
         }

         MapData.Block mapdata$block = MapData.byId(destId);
         return mapdata$block != null && destFloor != null ? s + " · " + mapdata$block.name + " эт." + mapdata$block.displayFloor(destFloor) : s;
      } else {
         if ("pin".equals(destKind)) {
            PinStore.Pin pinstore$pin = PinStore.byId(destType);
            if (pinstore$pin != null) {
               return PinStore.title(pinstore$pin);
            }
         }

         if ("blockType".equals(destKind)) {
            return "любой " + Style.TYPE_RU.getOrDefault(destType, destType);
         } else {
            MapData.Block mapdata$block1 = MapData.byId(destId);
            if (mapdata$block1 == null) {
               return "";
            } else {
               return destFloor == null ? mapdata$block1.name + " · любой эт." : mapdata$block1.name + " · эт. " + mapdata$block1.displayFloor(destFloor);
            }
         }
      }
   }

   public static void cycleAvoid(int i) {
      if (i >= 0 && i < avoid.length) {
         avoid[i] = (avoid[i] + 1) % 3;
         persistPrefs();
      }
   }

   public static void toggleSlime() {
      GridConfig.slimeAvoid = !GridConfig.slimeAvoid;
      Slime.forget();
      GridConfig.save();
   }

   public static void cycleElev() {
      elevMode = (elevMode + 1) % 3;
      persistPrefs();
   }

   public static String elevLabel() {
      return switch (elevMode) {
         case 0 -> "лифт: можно";
         case 2 -> "лифт: нельзя";
         default -> "лифт: обходить";
      };
   }
}
