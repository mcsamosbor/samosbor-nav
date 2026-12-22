package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

@Environment(EnvType.CLIENT)
public final class Pathfinder {
   /** Дольше этого обход слизи не ищем: берём лучшее из найденного, чтобы игра не подвисала. */
   private static final long SLIME_MS = 150L;
   private static boolean ignoreDetours;
   private static boolean ignoreSlime;
   private static boolean ignoreWalls;
   private static final String HALL_VIA = "лестница посреди коридора";
   private static final List<String> DOORS = List.of("up_left", "up_right", "right", "down_right", "down_left", "left");

   private Pathfinder() {
   }

   public static List<Pathfinder.Packed> find(
      int fromId, int fromFloor, String destKind, int destId, String destType, Integer destFloor, int[] avoid, int elevMode
   ) {
      List<Pathfinder.Packed> found = search(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
      if (!found.isEmpty() || ignoreWalls || MapData.BLOCKS.stream().noneMatch(b -> !b.fences.isEmpty())) {
         return found;
      }

      // Карта отмечена не вся: лучше путь через перегородку с предупреждением, чем никакого.
      ignoreWalls = true;

      try {
         found = search(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
      } finally {
         ignoreWalls = false;
      }

      found.forEach(p -> p.wall = true);
      return found;
   }

   private static List<Pathfinder.Packed> search(
      int fromId, int fromFloor, String destKind, int destId, String destType, Integer destFloor, int[] avoid, int elevMode
   ) {
      Map<String, List<Pathfinder.Edge>> map = build(avoid, elevMode, fromId, fromFloor, destId);
      String s = fromId + ":" + fromFloor;
      if (!map.containsKey(s)) {
         MapData.Block mapdata$block = MapData.byId(fromId);
         if (mapdata$block == null) {
            return List.of();
         }

         int i = mapdata$block.placeSlot(fromFloor);
         s = fromId + ":" + i;
         if (!map.containsKey(s)) {
            String s1 = null;
            int j = Integer.MAX_VALUE;

            for (int k = mapdata$block.minSlot(); k <= mapdata$block.maxSlot(); k++) {
               String s2 = fromId + ":" + k;
               if (map.containsKey(s2)) {
                  int l = Math.abs(k - fromFloor);
                  if (l < j) {
                     j = l;
                     s1 = s2;
                  }
               }
            }

            if (s1 == null) {
               return List.of();
            }

            s = s1;
         }
      }

      String s3 = landingUnderPlayer(fromId, fromFloor);
      if (s3 != null) {
         String s4 = node(fromId, keyFloor(s), s3);
         if (map.containsKey(s4)) {
            s = s4;
         }
      }

      boolean dodge = GridConfig.slimeAvoid && !ignoreSlime;
      Set<Integer> weighed = new HashSet<>();
      long deadline = System.currentTimeMillis() + SLIME_MS;

      List<Pathfinder.Packed> list;
      do {
         list = collect(solve(map, s), destKind, destId, destType, destFloor, avoid);
      } while (dodge && weighSlime(map, list, weighed, fromId, fromFloor) && System.currentTimeMillis() < deadline);

      if (GridConfig.slimeAvoid) {
         for (Pathfinder.Packed pathfinder$packed : list) {
            pathfinder$packed.markSlime(fromId, fromFloor);
         }
      }

      return list;
   }

   private static List<Pathfinder.Packed> collect(
      Pathfinder.Solve pathfinder$solve, String destKind, int destId, String destType, Integer destFloor, int[] avoid
   ) {
      List<Pathfinder.Packed> list = new ArrayList<>();
      if (!"block".equals(destKind) && !"pin".equals(destKind)) {
         Set<String> set = new HashSet<>();

         for (MapData.Block mapdata$block2 : MapData.BLOCKS) {
            if ("place".equals(destKind)) {
               if (!mapdata$block2.hazardous()) {
                  for (int l1 : ShopBook.slots(mapdata$block2, destType)) {
                     if (destId < 0 || mapdata$block2.id == destId) {
                        if ((destFloor == null || l1 == destFloor) && !mapdata$block2.flooded(l1) && set.add(mapdata$block2.id + ":" + l1)) {
                           Pathfinder.Packed pathfinder$packed1 = pack(
                              pathfinder$solve, mapdata$block2.id + ":" + l1, mapdata$block2, mapdata$block2.displayFloor(l1), avoid
                           );
                           if (pathfinder$packed1 != null) {
                              list.add(pathfinder$packed1);
                           }
                        }
                     }
                  }
               }
            } else if ("blockType".equals(destKind) && destType != null && destType.equals(mapdata$block2.type)) {
               Pathfinder.Packed pathfinder$packed5 = null;

               for (int i1 = mapdata$block2.minSlot(); i1 <= mapdata$block2.maxSlot(); i1++) {
                  if (!mapdata$block2.flooded(i1)) {
                     Pathfinder.Packed pathfinder$packed = pack(
                        pathfinder$solve, mapdata$block2.id + ":" + i1, mapdata$block2, mapdata$block2.displayFloor(i1), avoid
                     );
                     if (pathfinder$packed != null && (pathfinder$packed5 == null || pathfinder$packed.cost < pathfinder$packed5.cost)) {
                        pathfinder$packed5 = pathfinder$packed;
                     }
                  }
               }

               if (pathfinder$packed5 != null) {
                  list.add(pathfinder$packed5);
               }
            }
         }

         list.sort(Comparator.<Pathfinder.Packed>comparingInt(px -> px.cost).thenComparingInt(px -> px.hops));
         return list.size() > 12 ? new ArrayList<>(list.subList(0, 12)) : list;
      } else {
         MapData.Block mapdata$block1 = MapData.byId(destId);
         if (mapdata$block1 == null) {
            return list;
         }

         if (destFloor == null) {
            Pathfinder.Packed pathfinder$packed2 = null;

            for (int k1 = mapdata$block1.minSlot(); k1 <= mapdata$block1.maxSlot(); k1++) {
               if (!mapdata$block1.flooded(k1)) {
                  Pathfinder.Packed pathfinder$packed4 = pack(
                     pathfinder$solve, mapdata$block1.id + ":" + k1, mapdata$block1, mapdata$block1.displayFloor(k1), avoid
                  );
                  if (pathfinder$packed4 != null && (pathfinder$packed2 == null || pathfinder$packed4.cost < pathfinder$packed2.cost)) {
                     pathfinder$packed2 = pathfinder$packed4;
                  }
               }
            }

            if (pathfinder$packed2 != null) {
               list.add(pathfinder$packed2);
            }
         } else {
            int j1 = snapGoal(pathfinder$solve, mapdata$block1, destFloor);
            if (!mapdata$block1.flooded(j1)) {
               Pathfinder.Packed pathfinder$packed3 = pack(
                  pathfinder$solve, mapdata$block1.id + ":" + j1, mapdata$block1, mapdata$block1.displayFloor(j1), avoid
               );
               if (pathfinder$packed3 != null) {
                  list.add(pathfinder$packed3);
               }
            }
         }

         return list;
      }
   }

   private static int snapGoal(Pathfinder.Solve s, MapData.Block b, int floor) {
      if (s.dist.containsKey(b.id + ":" + floor)) {
         return floor;
      }

      int i = b.placeSlot(floor);
      return i != floor && s.dist.containsKey(b.id + ":" + i) ? i : floor;
   }

   private static Map<String, List<Pathfinder.Edge>> build(int[] avoid, int elevMode, int startId, int startFloor, int destId) {
      Map<Integer, MapData.Block> map = new HashMap<>();

      for (MapData.Block mapdata$block : MapData.BLOCKS) {
         map.put(mapdata$block.id, mapdata$block);
      }

      Map<String, List<Pathfinder.Edge>> map1 = new HashMap<>();
      float f1 = standT(map.get(startId), startId, startFloor, startId, startFloor);

      for (MapData.Block mapdata$block1 : MapData.BLOCKS) {
         int i = mapdata$block1.minSlot();
         int j = mapdata$block1.maxSlot();
         boolean flag = !mapdata$block1.flights.isEmpty();

         for (int k = i; k <= j; k++) {
            if (!mapdata$block1.flooded(k)) {
               String s = node(mapdata$block1.id, k);
               map1.computeIfAbsent(s, x -> new ArrayList<>());
               float f = mapdata$block1.id == startId && k == startFloor ? f1 : 0.5F;
               if (flag) {
                  for (MapData.Flight mapdata$flight : mapdata$block1.flights) {
                     String s1 = node(mapdata$block1.id, k, mapdata$flight.pos);
                     map1.computeIfAbsent(s1, x -> new ArrayList<>());
                     if (!mapdata$block1.flightBlocked(k, mapdata$flight.pos)) {
                        hub(map1, mapdata$block1, k, s1, mapdata$flight.pos, walk(f, MapData.alongT(mapdata$block1, mapdata$flight.pos)), startId, startFloor);
                     }
                  }
               }

               if (k < j && !mapdata$block1.flooded(k + 1)) {
                  if (!flag) {
                     String s4 = "лестница";
                     int l1 = flightCost(s4, elevMode);
                     link(map1, s, node(mapdata$block1.id, k + 1), l1, "flight", s4, "", "");
                  } else {
                     for (MapData.Flight mapdata$flight1 : mapdata$block1.flights) {
                        String s6 = mapdata$flight1.via();
                        int l = flightCost(s6, elevMode);
                        link(
                           map1,
                           node(mapdata$block1.id, k, mapdata$flight1.pos),
                           node(mapdata$block1.id, k + 1, mapdata$flight1.pos),
                           l,
                           "flight",
                           s6,
                           mapdata$flight1.pos,
                           mapdata$flight1.pos
                        );
                     }
                  }
               }
            }
         }
      }

      Map<String, List<String>> map2 = new HashMap<>();

      for (MapData.Link mapdata$link : MapData.LINKS) {
         addDoor(map1, map2, map.get(mapdata$link.fromId), mapdata$link.fromId, mapdata$link.fromFloor, mapdata$link.fromPos, startId, startFloor, f1);
         addDoor(map1, map2, map.get(mapdata$link.toId), mapdata$link.toId, mapdata$link.toFloor, mapdata$link.toPos, startId, startFloor, f1);
      }

      for (MapData.Block b : MapData.BLOCKS) {
         for (int slot : b.fences.keySet()) {
            // Лестница посреди коридора работает как ещё один пролёт, только её низ и верх в разных половинах.
            if (b.hallStairs(slot) != null && map1.containsKey(node(b.id, slot)) && map1.containsKey(node(b.id, slot + 1))) {
               addDoor(map1, map2, b, b.id, slot, MapData.HALL_FOOT, startId, startFloor, f1);
               addDoor(map1, map2, b, b.id, slot + 1, MapData.HALL_TOP, startId, startFloor, f1);
               link(
                  map1,
                  doorNode(b.id, slot, MapData.HALL_FOOT),
                  doorNode(b.id, slot + 1, MapData.HALL_TOP),
                  flightCost(HALL_VIA, elevMode),
                  "flight",
                  HALL_VIA,
                  MapData.HALL,
                  MapData.HALL
               );
            }
         }
      }

      for (List<String> list : map2.values()) {
         for (int i1 = 0; i1 < list.size(); i1++) {
            for (int j1 = i1 + 1; j1 < list.size(); j1++) {
               int k1 = keyId(list.get(i1));
               MapData.Block mapdata$block4 = map.get(k1);
               if (apart(mapdata$block4, keyFloor(list.get(i1)), doorPos(list.get(i1)), doorPos(list.get(j1)))) {
                  continue;
               }

               float f2 = MapData.alongT(mapdata$block4, doorPos(list.get(i1)));
               float f3 = MapData.alongT(mapdata$block4, doorPos(list.get(j1)));
               link(map1, list.get(i1), list.get(j1), walk(f2, f3), "access", "", "", "");
            }
         }
      }

      Set<String> set = new HashSet<>();

      for (MapData.Link mapdata$link1 : MapData.LINKS) {
         MapData.Block mapdata$block2 = map.get(mapdata$link1.fromId);
         MapData.Block mapdata$block3 = map.get(mapdata$link1.toId);
         if (mapdata$block2 != null && mapdata$block3 != null) {
            String s2 = doorNode(mapdata$link1.fromId, mapdata$link1.fromFloor, mapdata$link1.fromPos);
            String s3 = doorNode(mapdata$link1.toId, mapdata$link1.toFloor, mapdata$link1.toPos);
            if (map1.containsKey(s2) && map1.containsKey(s3)) {
               String s5 = s2.compareTo(s3) < 0 ? s2 + "|" + s3 : s3 + "|" + s2;
               if (set.add(s5)) {
                  map1.get(s2)
                     .add(new Pathfinder.Edge(s3, enter(mapdata$block2, mapdata$block3, avoid), "transition", "", mapdata$link1.fromPos, mapdata$link1.toPos));
                  map1.get(s3)
                     .add(new Pathfinder.Edge(s2, enter(mapdata$block3, mapdata$block2, avoid), "transition", "", mapdata$link1.toPos, mapdata$link1.fromPos));
               }
            }
         }
      }

      stripNever(map1, avoid, startId, destId);
      if (!ignoreDetours) {
         stripDetours(map1, startId, startFloor);
         stripEdges(map1);
      }

      return map1;
   }

   /** Путь без обхода слизи: запасной вариант, когда обход слишком длинный. */
   public static List<Pathfinder.Packed> findThroughSlime(
      int fromId, int fromFloor, String destKind, int destId, String destType, Integer destFloor, int[] avoid, int elevMode
   ) {
      ignoreSlime = true;

      try {
         return find(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
      } finally {
         ignoreSlime = false;
      }
   }

   /**
    * Добавляет к рёбрам цену слизи в корпусах, через которые прошли найденные пути. Остальные корпуса не трогает: читать
    * их клетки дорого, а без надбавки они и так дешевле. Вернёт true, если цены изменились и путь надо искать заново.
    */
   private static boolean weighSlime(Map<String, List<Pathfinder.Edge>> adj, List<Pathfinder.Packed> found, Set<Integer> seen, int startId, int startFloor) {
      boolean changed = false;

      for (Pathfinder.Packed packed : found) {
         for (String k : packed.nodes) {
            MapData.Block block = MapData.byId(keyId(k));
            if (block != null && seen.add(block.id)) {
               for (int slot = block.minSlot(); slot <= block.maxSlot(); slot++) {
                  changed |= weighSlime(adj, node(block.id, slot), startId, startFloor);

                  for (MapData.Flight flight : block.flights) {
                     changed |= weighSlime(adj, node(block.id, slot, flight.pos), startId, startFloor);
                  }

                  for (String pos : DOORS) {
                     changed |= weighSlime(adj, doorNode(block.id, slot, pos), startId, startFloor);
                  }
               }
            }
         }
      }

      return changed;
   }

   private static boolean weighSlime(Map<String, List<Pathfinder.Edge>> adj, String k, int startId, int startFloor) {
      List<Pathfinder.Edge> list = adj.get(k);
      boolean changed = false;

      for (int i = 0; list != null && i < list.size(); i++) {
         Pathfinder.Edge edge = list.get(i);
         int cost = Slime.cost(slimeSteps(k, edge.to, startId, startFloor));
         if (cost > 0) {
            list.set(i, new Pathfinder.Edge(edge.to, edge.w + cost, edge.kind, edge.via, edge.fromPos, edge.toPos));
            changed = true;
         }
      }

      return changed;
   }

   /** Сколько раз придётся наступить в слизь между соседними узлами пути. */
   private static int slimeSteps(String a, String b, int startId, int startFloor) {
      int id = keyId(a);
      MapData.Block block = MapData.byId(id);
      if (block == null || keyId(b) != id) {
         return 0;
      }

      int floor = keyFloor(a);
      String pos = spotOf(a);
      if (floor != keyFloor(b)) {
         return block.stairs(pos) ? Slime.climb(block, Math.min(floor, keyFloor(b)), pos) : 0;
      }

      String pos1 = spotOf(b);
      return id == startId && floor == startFloor && (pos.isEmpty() || pos1.isEmpty())
         ? Slime.fromPlayer(block, floor, pos.isEmpty() ? pos1 : pos)
         : Slime.steps(block, floor, pos, pos1);
   }

   /** Название двери или пролёта из узла, пустое — середина этажа. */
   private static String spotOf(String k) {
      return k.substring(Math.min(k.length(), roomOf(k).length() + 1)).replace(":", "");
   }

   public static List<Pathfinder.Packed> probe(
      int fromId, int fromFloor, String destKind, int destId, String destType, Integer destFloor, int[] avoid, int elevMode
   ) {
      ignoreDetours = true;

      try {
         return find(fromId, fromFloor, destKind, destId, destType, destFloor, avoid, elevMode);
      } finally {
         ignoreDetours = false;
      }
   }

   private static void addDoor(
      Map<String, List<Pathfinder.Edge>> adj,
      Map<String, List<String>> doors,
      MapData.Block b,
      int id,
      int floor,
      String pos,
      int startId,
      int startFloor,
      float startT
   ) {
      if (b != null) {
         String s = node(id, floor);
         if (adj.containsKey(s)) {
            String s1 = doorNode(id, floor, pos);
            if (!adj.containsKey(s1)) {
               float f = id == startId && floor == startFloor ? startT : 0.5F;
               float f1 = MapData.alongT(b, pos);
               hub(adj, b, floor, s1, pos, walk(f, f1), startId, startFloor);
               if (!b.flights.isEmpty()) {
                  for (MapData.Flight mapdata$flight : b.flights) {
                     if (!b.flightBlocked(floor, mapdata$flight.pos) && !apart(b, floor, pos, mapdata$flight.pos)) {
                        link(
                           adj,
                           s1,
                           node(id, floor, mapdata$flight.pos),
                           walk(f1, MapData.alongT(b, mapdata$flight.pos)),
                           "access",
                           "",
                           mapdata$flight.pos,
                           mapdata$flight.pos
                        );
                     }
                  }
               }

               doors.computeIfAbsent(s, x -> new ArrayList<>()).add(s1);
            }
         }
      }
   }

   /** Середина этажа связывает всё, но на разрезанном этаже через неё не пройти: там она только начало или конец пути. */
   private static void hub(Map<String, List<Pathfinder.Edge>> adj, MapData.Block b, int floor, String spot, String pos, int w, int startId, int startFloor) {
      String s = node(b.id, floor);
      if (ignoreWalls || !b.split(floor)) {
         link(adj, s, spot, w, "access", "", pos, pos);
         return;
      }

      adj.computeIfAbsent(spot, x -> new ArrayList<>()).add(new Pathfinder.Edge(s, w, "access", "", pos, pos));
      if (b.id == startId && floor == startFloor) {
         String mine = playerHalf(b, floor);
         String half = b.half(floor, pos);
         if (mine == null || half == null || mine.equals(half)) {
            adj.computeIfAbsent(s, x -> new ArrayList<>()).add(new Pathfinder.Edge(spot, w, "access", "", pos, pos));
         }
      }
   }

   /** Двери и пролёты по разные стороны перегородки. */
   private static boolean apart(MapData.Block b, int floor, String pos, String pos1) {
      if (ignoreWalls || b == null || !b.split(floor)) {
         return false;
      }

      String half = b.half(floor, pos);
      String half1 = b.half(floor, pos1);
      return half != null && half1 != null && !half.equals(half1);
   }

   /** В какой половине разрезанного этажа стоит игрок, или null, если он не на нём. */
   static String playerHalf(MapData.Block b, int slot) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null || minecraft.player == null || !b.split(slot)) {
         return null;
      }

      double x = minecraft.player.getX();
      double y = minecraft.player.getY();
      double z = minecraft.player.getZ();
      WorldGuess.Hit hit = WorldGuess.guess(x, y, z);
      if (hit == null || hit.block.id != b.id || hit.localFloor != slot) {
         return null;
      }

      double u = Geom.alongHall(b, x, z);
      double floor = GridConfig.y0 + (double)(b.layer + slot - GridConfig.layer0) * GridConfig.floorH;
      if (b.hallStairs(slot) != null && y > floor + 0.8 && u > 24.0 && u < 42.0) {
         // Стоит на самой лестнице: её верх уже за серединой, но сойти вниз можно только в свою половину.
         return b.half(slot, MapData.HALL_FOOT);
      }

      return u < 33.5 ? "left" : "right";
   }

   /** Следующий шаг начинается за перегородкой: по этому этажу к нему не выйти. */
   static boolean behindWall(RouteState.Step step, WorldGuess.Hit hit) {
      if (step == null || step.fromId != hit.block.id || step.fromFloor != hit.localFloor || !hit.block.split(hit.localFloor)) {
         return false;
      }

      String pos = MapData.HALL.equals(step.fromPos) ? (step.toFloor > step.fromFloor ? MapData.HALL_FOOT : MapData.HALL_TOP) : step.fromPos;
      String half = hit.block.half(hit.localFloor, pos);
      String mine = playerHalf(hit.block, hit.localFloor);
      return half != null && mine != null && !half.equals(mine);
   }

   private static String doorNode(int id, int floor, String pos) {
      return id + ":" + floor + "::" + (pos == null ? "" : pos);
   }

   private static String doorPos(String k) {
      int i = k.indexOf("::");
      return i < 0 ? "" : k.substring(i + 2);
   }

   private static float standT(MapData.Block b, int id, int floor, int startId, int startFloor) {
      return b != null && id == startId && floor == startFloor ? playerT(b) : 0.5F;
   }

   private static String landingUnderPlayer(int fromId, int fromFloor) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.player != null) {
         MapData.Block mapdata$block = MapData.byId(fromId);
         if (mapdata$block != null && !mapdata$block.flights.isEmpty()) {
            double d0 = minecraft.player.getX();
            double d1 = minecraft.player.getZ();
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(d0, minecraft.player.getY(), d1);
            if (worldguess$hit != null && worldguess$hit.block.id == fromId && worldguess$hit.localFloor == fromFloor) {
               double[] adouble = Geom.fromWorldXZ(d0, d1);
               boolean hall = Geom.acrossHall(mapdata$block, d0, d1) > 12.5;
               String s = null;
               double d2 = Double.MAX_VALUE;

               for (MapData.Flight mapdata$flight : mapdata$block.flights) {
                  double[] adouble1 = Geom.flight(mapdata$block, mapdata$flight.pos);
                  double d3 = Math.abs(adouble[0] - adouble1[0]);
                  double d4 = Math.abs(adouble[1] - adouble1[1]);
                  // Коридор рядом с заваленной лестницей — ещё не лестница: иначе из этого тупика пути нет.
                  if (d3 <= 0.25 && d4 <= 0.25 && !(hall && mapdata$block.flightBlocked(fromFloor, mapdata$flight.pos))) {
                     double d5 = d3 + d4;
                     if (d5 < d2) {
                        d2 = d5;
                        s = mapdata$flight.pos;
                     }
                  }
               }

               return s;
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static float playerT(MapData.Block b) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.player != null && b != null) {
         double d0 = minecraft.player.getX();
         double d1 = minecraft.player.getZ();
         if (!WorldGuess.contains(b, d0, d1)) {
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(d0, minecraft.player.getY(), d1);
            if (worldguess$hit == null || worldguess$hit.block.id != b.id) {
               return 0.5F;
            }
         }

         double d3 = (d0 - WorldGuess.xMinD(b)) / Math.max(1.0E-6, WorldGuess.xSpanD(b));
         double d2 = (d1 - WorldGuess.zMinD(b)) / Math.max(1.0E-6, WorldGuess.zSpanD(b));
         float f = (float)(b.vertical() ? d2 : d3);
         return Math.max(0.0F, Math.min(1.0F, f));
      } else {
         return 0.5F;
      }
   }

   private static int walk(float a, float b) {
      return Math.max(0, Math.round(Math.abs(a - b) * 4.0F));
   }

   private static void stripNever(Map<String, List<Pathfinder.Edge>> adj, int[] avoid, int startId, int destId) {
      adj.entrySet().removeIf(e -> {
         int i = keyId(e.getKey());
         if (i != startId && i != destId) {
            MapData.Block mapdata$block = MapData.byId(i);
            return neverBlock(mapdata$block, avoid);
         } else {
            return false;
         }
      });

      for (List<Pathfinder.Edge> list : adj.values()) {
         list.removeIf(e -> {
            int i = keyId(e.to);
            return i != startId && i != destId ? neverBlock(MapData.byId(i), avoid) : false;
         });
      }
   }

   private static boolean neverBlock(MapData.Block b, int[] avoid) {
      return modeOf(b, avoid) == 2;
   }

   private static int modeOf(MapData.Block b, int[] avoid) {
      if (b != null && avoid != null) {
         for (int i = 0; i < Style.AVOID.length && i < avoid.length; i++) {
            if (Style.AVOID[i].equals(b.type)) {
               return Math.max(0, Math.min(2, avoid[i]));
            }
         }

         return 0;
      } else {
         return 0;
      }
   }

   private static void stripDetours(Map<String, List<Pathfinder.Edge>> adj, int startId, int startFloor) {
      if (Detour.active()) {
         adj.entrySet().removeIf(ex -> !onStart(ex.getKey(), startId, startFloor) && Detour.banned(keyId(ex.getKey()), keyFloor(ex.getKey())));

         for (List<Pathfinder.Edge> list : adj.values()) {
            list.removeIf(ex -> !onStart(ex.to, startId, startFloor) && Detour.banned(keyId(ex.to), keyFloor(ex.to)));
         }

         if (Detour.banned(startId, startFloor)) {
            for (Entry<String, List<Pathfinder.Edge>> entry : adj.entrySet()) {
               if (!onStart(entry.getKey(), startId, startFloor)) {
                  entry.getValue().removeIf(x -> onStart(x.to, startId, startFloor));
               }
            }
         }
      }
   }

   private static void stripEdges(Map<String, List<Pathfinder.Edge>> adj) {
      if (Detour.hasEdges()) {
         adj.entrySet().removeIf(ex -> Detour.bannedNode((String)ex.getKey()));

         for (Entry<String, List<Pathfinder.Edge>> entry : adj.entrySet()) {
            entry.getValue().removeIf(x -> Detour.bannedNode(x.to()) || Detour.bannedEdge(entry.getKey(), x.to(), x.kind(), x.fromPos(), x.toPos()));
         }
      }
   }

   private static void link(Map<String, List<Pathfinder.Edge>> adj, String a, String b, int w, String kind, String via, String fromPos, String toPos) {
      adj.computeIfAbsent(a, x -> new ArrayList<>()).add(new Pathfinder.Edge(b, w, kind, via, fromPos, toPos));
      adj.computeIfAbsent(b, x -> new ArrayList<>()).add(new Pathfinder.Edge(a, w, kind, via, toPos, fromPos));
   }

   private static String node(int id, int floor) {
      return id + ":" + floor;
   }

   private static String node(int id, int floor, String pos) {
      return id + ":" + floor + ":" + pos;
   }

   private static String roomOf(String k) {
      int i = k.indexOf(58);
      int j = k.indexOf(58, i + 1);
      return j < 0 ? k : k.substring(0, j);
   }

   private static Pathfinder.Edge edgeBetween(Pathfinder.Solve s, List<String> raw, String fromRoom, String toRoom) {
      for (int i = 1; i < raw.size(); i++) {
         if (roomOf(raw.get(i - 1)).equals(fromRoom) && roomOf(raw.get(i)).equals(toRoom)) {
            Pathfinder.Edge pathfinder$edge = s.meta.get(raw.get(i));
            if (pathfinder$edge != null && !"access".equals(pathfinder$edge.kind)) {
               return pathfinder$edge;
            }
         }
      }

      return s.meta.get(toRoom);
   }

   private static boolean onStart(String k, int startId, int startFloor) {
      return keyId(k) == startId && keyFloor(k) == startFloor;
   }

   private static int keyId(String k) {
      return Integer.parseInt(k.substring(0, k.indexOf(58)));
   }

   private static int keyFloor(String k) {
      int i = k.indexOf(58);
      int j = k.indexOf(58, i + 1);
      return Integer.parseInt(j < 0 ? k.substring(i + 1) : k.substring(i + 1, j));
   }

   private static int flightCost(String kind, int mode) {
      boolean flag = "лифт".equals(kind);
      int i = "шахта".equals(kind) ? 2 : 1;
      if (mode == 0) {
         return i;
      } else if (mode == 1) {
         return flag ? 8 : i;
      } else {
         return flag ? 140 : i;
      }
   }

   private static int enter(MapData.Block from, MapData.Block to, int[] avoid) {
      if (to != null && (from == null || from.id != to.id)) {
         int i = modeOf(to, avoid);
         if (i == 2) {
            return 1000000;
         } else {
            // С надбавками за слизь опасный корпус должен остаться дороже любой слизи.
            return i == 1 ? Style.avoidCost(to.type) * (GridConfig.slimeAvoid ? 10 : 1) : 1;
         }
      } else {
         return 1;
      }
   }

   private static Pathfinder.Solve solve(Map<String, List<Pathfinder.Edge>> adj, String start) {
      Pathfinder.Solve pathfinder$solve = new Pathfinder.Solve();
      pathfinder$solve.dist.put(start, 0);
      PriorityQueue<Pathfinder.Node> priorityqueue = new PriorityQueue<>(Comparator.comparingInt(nx -> nx.d));
      Set<String> set = new HashSet<>();
      priorityqueue.add(new Pathfinder.Node(0, start));

      while (!priorityqueue.isEmpty()) {
         Pathfinder.Node pathfinder$node = priorityqueue.poll();
         if (set.add(pathfinder$node.k)) {
            for (Pathfinder.Edge pathfinder$edge : adj.getOrDefault(pathfinder$node.k, List.of())) {
               int i = pathfinder$node.d + pathfinder$edge.w;
               Integer integer = pathfinder$solve.dist.get(pathfinder$edge.to);
               if (integer == null || i < integer) {
                  pathfinder$solve.dist.put(pathfinder$edge.to, i);
                  pathfinder$solve.prev.put(pathfinder$edge.to, pathfinder$node.k);
                  pathfinder$solve.meta.put(pathfinder$edge.to, pathfinder$edge);
                  priorityqueue.add(new Pathfinder.Node(i, pathfinder$edge.to));
               }
            }
         }
      }

      return pathfinder$solve;
   }

   private static Pathfinder.Packed pack(Pathfinder.Solve s, String goal, MapData.Block dest, String destFloor, int[] avoid) {
      if (!s.dist.containsKey(goal)) {
         return null;
      }

      List<String> list = new ArrayList<>();
      List<Pathfinder.Edge> list1 = new ArrayList<>();

      for (String sx = goal; sx != null; sx = s.prev.get(sx)) {
         list.add(0, sx);
      }

      List<String> list2 = new ArrayList<>();

      for (String s1 : list) {
         String s2 = roomOf(s1);
         if (list2.isEmpty() || !list2.get(list2.size() - 1).equals(s2)) {
            list2.add(s2);
         }
      }

      for (int i1 = 0; i1 < list2.size(); i1++) {
         list1.add(i1 + 1 < list2.size() ? edgeBetween(s, list, list2.get(i1), list2.get(i1 + 1)) : null);
      }

      Pathfinder.Packed pathfinder$packed = new Pathfinder.Packed();
      pathfinder$packed.nodes = list;
      pathfinder$packed.cost = s.dist.get(goal);
      pathfinder$packed.hops = Math.max(0, list2.size() - 1);
      pathfinder$packed.destId = dest.id;
      pathfinder$packed.destName = dest.name;
      pathfinder$packed.destFloor = destFloor;
      Set<String> set = new HashSet<>();
      List<int[]> list3 = new ArrayList<>();

      for (String s3 : list2) {
         int i = s3.lastIndexOf(58);
         int j = Integer.parseInt(s3.substring(0, i));
         int k = Integer.parseInt(s3.substring(i + 1));
         list3.add(new int[]{j, k});
         MapData.Block mapdata$block = MapData.byId(j);
         if (mapdata$block != null && modeOf(mapdata$block, avoid) == 1) {
            set.add(Style.TYPE_RU.getOrDefault(mapdata$block.type, mapdata$block.type) + " " + mapdata$block.name);
         }
      }

      pathfinder$packed.violated = String.join("; ", set);
      int j1 = 0;

      while (j1 < list3.size()) {
         int k1 = list3.get(j1)[0];
         int i2 = list3.get(j1)[1];
         MapData.Block mapdata$block1 = MapData.byId(k1);
         String s8 = mapdata$block1 != null ? mapdata$block1.name : "#" + k1;
         int k2 = mapdata$block1 != null ? mapdata$block1.layer + i2 : i2;
         Pathfinder.Edge pathfinder$edge = j1 < list1.size() ? list1.get(j1) : null;
         int l = j1;
         String s4 = pathfinder$edge != null && pathfinder$edge.via != null && !pathfinder$edge.via.isEmpty() ? pathfinder$edge.via : "лестница";
         String s5 = pathfinder$edge != null && pathfinder$edge.fromPos != null ? pathfinder$edge.fromPos : "";

         while (l + 1 < list3.size()) {
            Pathfinder.Edge pathfinder$edge1 = l < list1.size() ? list1.get(l) : null;
            if (pathfinder$edge1 == null || !"flight".equals(pathfinder$edge1.kind) || list3.get(l + 1)[0] != k1) {
               break;
            }

            String s6 = pathfinder$edge1.via != null && !pathfinder$edge1.via.isEmpty() ? pathfinder$edge1.via : "лестница";
            if (!s6.equals(s4)) {
               break;
            }

            String s7 = pathfinder$edge1.fromPos != null ? pathfinder$edge1.fromPos : "";
            if (!s5.isEmpty() && !s7.isEmpty() && !s5.equals(s7)) {
               break;
            }

            if (s5.isEmpty()) {
               s5 = s7;
            }

            l++;
         }

         if (l > j1) {
            int i3 = list3.get(l)[1];
            boolean flag = i3 > i2;
            int k3 = l - j1;
            pathfinder$packed.steps
               .add(
                  new Pathfinder.Step(
                     (flag ? "вверх на " : "вниз на ") + k3 + " эт.",
                     s8
                        + " · эт. "
                        + (mapdata$block1 != null ? mapdata$block1.displayFloor(i2) : i2)
                        + " → "
                        + (mapdata$block1 != null ? mapdata$block1.displayFloor(i3) : i3)
                        + " · "
                        + s4,
                     k1,
                     i2,
                     k1,
                     i3,
                     mapdata$block1 != null ? mapdata$block1.layer + i3 : i3,
                     "flight",
                     s4,
                     s5,
                     ""
                  )
               );
            pathfinder$packed.flights += k3;
            j1 = l;
         } else {
            pathfinder$edge = j1 < list1.size() ? list1.get(j1) : null;
            if (pathfinder$edge != null && "transition".equals(pathfinder$edge.kind) && j1 + 1 < list3.size()) {
               int l2 = list3.get(j1 + 1)[0];
               int j3 = list3.get(j1 + 1)[1];
               MapData.Block mapdata$block4 = MapData.byId(l2);
               pathfinder$packed.steps
                  .add(
                     new Pathfinder.Step(
                        "в " + (mapdata$block4 != null ? mapdata$block4.name : "#" + l2),
                        "эт. "
                           + (mapdata$block1 != null ? mapdata$block1.displayFloor(i2) : i2)
                           + " → эт. "
                           + (mapdata$block4 != null ? mapdata$block4.displayFloor(j3) : j3),
                        k1,
                        i2,
                        l2,
                        j3,
                        k2,
                        "transition",
                        "",
                        pathfinder$edge.fromPos,
                        pathfinder$edge.toPos
                     )
                  );
               pathfinder$packed.links++;
               j1++;
            } else {
               if (j1 == 0) {
                  pathfinder$packed.steps
                     .add(
                        0,
                        new Pathfinder.Step(
                           "отсюда", s8 + " · эт. " + (mapdata$block1 != null ? mapdata$block1.displayFloor(i2) : i2), k1, i2, k1, i2, k2, "start"
                        )
                     );
               }

               if (j1 == list3.size() - 1) {
                  pathfinder$packed.steps
                     .add(
                        new Pathfinder.Step(
                           "цель", s8 + " · эт. " + (mapdata$block1 != null ? mapdata$block1.displayFloor(i2) : i2), k1, i2, k1, i2, k2, "arrive"
                        )
                     );
               }

               j1++;
            }
         }
      }

      if (pathfinder$packed.steps.isEmpty() || !"отсюда".equals(pathfinder$packed.steps.get(0).title)) {
         int l1 = list3.get(0)[0];
         int j2 = list3.get(0)[1];
         MapData.Block mapdata$block2 = MapData.byId(l1);
         pathfinder$packed.steps
            .add(
               0,
               new Pathfinder.Step(
                  "отсюда",
                  (mapdata$block2 != null ? mapdata$block2.name : "#" + l1) + " · эт. " + (mapdata$block2 != null ? mapdata$block2.displayFloor(j2) : j2),
                  l1,
                  j2,
                  l1,
                  j2,
                  mapdata$block2 != null ? mapdata$block2.layer + j2 : j2,
                  "start"
               )
            );
      }

      Pathfinder.Step pathfinder$step = pathfinder$packed.steps.get(pathfinder$packed.steps.size() - 1);
      if (!"цель".equals(pathfinder$step.title) && !"отсюда".equals(pathfinder$step.title)) {
         int[] aint = list3.get(list3.size() - 1);
         MapData.Block mapdata$block3 = MapData.byId(aint[0]);
         pathfinder$packed.steps
            .add(
               new Pathfinder.Step(
                  "цель",
                  (mapdata$block3 != null ? mapdata$block3.name : "#" + aint[0])
                     + " · эт. "
                     + (mapdata$block3 != null ? mapdata$block3.displayFloor(aint[1]) : aint[1]),
                  aint[0],
                  aint[1],
                  aint[0],
                  aint[1],
                  mapdata$block3 != null ? mapdata$block3.layer + aint[1] : aint[1],
                  "arrive"
               )
            );
      }

      return pathfinder$packed;
   }

   @Environment(EnvType.CLIENT)
   private record Edge(String to, int w, String kind, String via, String fromPos, String toPos) {
   }

   @Environment(EnvType.CLIENT)
   private record Node(int d, String k) {
   }

   @Environment(EnvType.CLIENT)
   public static final class Packed {
      public final List<Pathfinder.Step> steps = new ArrayList<>();
      public int hops;
      public int links;
      public int flights;
      public int cost;
      public String destName = "";
      public String destFloor = "";
      public int destId;
      public String violated = "";
      /** По отметкам на карте туда не пройти: путь построен так, будто перегородок в коридорах нет. */
      public boolean wall;
      public String tag = "";
      /** Узлы графа, по которым идёт путь. */
      List<String> nodes = List.of();
      /** Этажи «корпус:слот», на которых слизь не обойти. */
      final Set<String> slime = new LinkedHashSet<>();

      void markSlime(int startId, int startFloor) {
         for (int i = 0; i + 1 < this.nodes.size(); i++) {
            if (slimeSteps(this.nodes.get(i), this.nodes.get(i + 1), startId, startFloor) > 0) {
               this.slime.add(roomOf(this.nodes.get(i)));
            }
         }
      }

      /** На отрезке после этого узла появилась слизь, о которой при построении пути не знали. */
      boolean newSlime(int i) {
         return i >= 0
            && i + 1 < this.nodes.size()
            && !this.slime.contains(roomOf(this.nodes.get(i)))
            && slimeSteps(this.nodes.get(i), this.nodes.get(i + 1), -1, 0) > 0;
      }

      int lastNodeOn(int id, int floor) {
         return this.nodes.stream().map(Pathfinder::roomOf).toList().lastIndexOf(node(id, floor));
      }

      /** Путь от выхода с этого этажа до цели. */
      List<String> after(int id, int floor) {
         return this.nodes.subList(Math.max(0, this.lastNodeOn(id, floor)), this.nodes.size());
      }

      /** Этажи «корпус:слот», через которые идёт путь. */
      List<String> rooms() {
         return this.nodes.stream().map(Pathfinder::roomOf).distinct().toList();
      }

      /** Где путь идёт по слизи: «А-47 эт. -4, Ч-69 эт. 2 и ещё 3». */
      public String slimeText() {
         List<String> list = this.slime.stream().limit(2L).map(k -> {
            MapData.Block block = MapData.byId(keyId(k));
            return block == null ? k : I18n.get("samosbor-nav.slime.floor", block.name, block.displayFloor(keyFloor(k)));
         }).toList();
         String s = String.join(", ", list);
         return this.slime.size() > 2 ? I18n.get("samosbor-nav.slime.more", s, this.slime.size() - 2) : s;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Solve {
      final Map<String, Integer> dist = new HashMap<>();
      final Map<String, String> prev = new HashMap<>();
      final Map<String, Pathfinder.Edge> meta = new HashMap<>();
   }

   @Environment(EnvType.CLIENT)
   public static final class Step {
      public final String title;
      public final String sub;
      public final int blockId;
      public final int layer;
      public final int fromId;
      public final int fromFloor;
      public final int toId;
      public final int toFloor;
      public final String kind;
      public final String via;
      public final String fromPos;
      public final String toPos;

      public Step(String title, String sub, int fromId, int fromFloor, int toId, int toFloor, int worldLayer, String kind) {
         this(title, sub, fromId, fromFloor, toId, toFloor, worldLayer, kind, "", "", "");
      }

      public Step(
         String title, String sub, int fromId, int fromFloor, int toId, int toFloor, int worldLayer, String kind, String via, String fromPos, String toPos
      ) {
         this.title = title;
         this.sub = sub;
         this.blockId = fromId;
         this.layer = worldLayer;
         this.fromId = fromId;
         this.fromFloor = fromFloor;
         this.toId = toId;
         this.toFloor = toFloor;
         this.kind = kind;
         this.via = via == null ? "" : via;
         this.fromPos = fromPos == null ? "" : fromPos;
         this.toPos = toPos == null ? "" : toPos;
      }
   }
}
