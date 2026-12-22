package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public final class MapDraw {
   public static final int YOU = -1;
   public static final int DEST = -1522361;
   public static final int NEXT = -3900856;
   public static final int PATH = -2057678;
   public static final int PATH_NOW = -995184;
   public static final int PATH_OFF = -10859982;
   public static final int CLIMB = -1522361;
   public static final int ELEV = -8724320;
   private static final int DONE = -12235176;
   private static final int DONE_OFF = -13748931;
   private static final int HALO = -402257904;
   private static final Geom.WorldGrid WORLD = new Geom.WorldGrid();
   private static int[] NEXT_HUB;

   private MapDraw() {
   }

   public static int destId() {
      return NavApp.current != null ? NavApp.current.destId : NavApp.destId;
   }

   public static int nextId() {
      RouteState.Step routestate$step = RouteState.action();
      if (routestate$step == null) {
         return -1;
      } else if ("transition".equals(routestate$step.kind)) {
         return routestate$step.toId;
      } else if ("flight".equals(routestate$step.kind)) {
         return routestate$step.fromId;
      } else {
         return "arrive".equals(routestate$step.kind) ? routestate$step.fromId : routestate$step.toId;
      }
   }

   public static MapDraw.Cells grid(double zoom, double offX, double offY) {
      return new Geom.Grid(zoom, offX, offY);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells) {
      route(g, cells, null, NavApp.current, Integer.MIN_VALUE, false);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells, Pathfinder.Packed pack) {
      route(g, cells, null, pack, Integer.MIN_VALUE, false);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells, Font font, Pathfinder.Packed pack) {
      route(g, cells, font, pack, Integer.MIN_VALUE, false);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells, Font font, Pathfinder.Packed pack, int layer) {
      route(g, cells, font, pack, layer, false);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells, Font font, Pathfinder.Packed pack, int layer, boolean hud) {
      route(g, cells, font, pack, layer, hud, true, true);
   }

   public static void route(GuiGraphicsExtractor g, MapDraw.Cells cells, Font font, Pathfinder.Packed pack, int layer, boolean hud, boolean line, boolean marks) {
      route(g, cells, font, pack, layer, hud, line, marks, -1, Integer.MIN_VALUE);
   }

   public static void route(
      GuiGraphicsExtractor g,
      MapDraw.Cells cells,
      Font font,
      Pathfinder.Packed pack,
      int layer,
      boolean hud,
      boolean line,
      boolean marks,
      int inspectId,
      int inspectSlot
   ) {
      route(g, cells, font, pack, layer, hud, line, marks, inspectId, inspectSlot, Integer.MIN_VALUE, Integer.MIN_VALUE, -1, Integer.MIN_VALUE);
   }

   public static void route(
      GuiGraphicsExtractor g,
      MapDraw.Cells cells,
      Font font,
      Pathfinder.Packed pack,
      int layer,
      boolean hud,
      boolean line,
      boolean marks,
      int inspectId,
      int inspectSlot,
      int youX,
      int youY,
      int youId,
      int youFloor
   ) {
      if (line || marks) {
         List<MapDraw.Visit> list;
         try {
            list = build(pack, cells);
            attachYou(list, youX, youY, youId, youFloor, hud);
         } catch (RuntimeException runtimeexception) {
            list = List.of();
         }

         if (!list.isEmpty()) {
            if (line && layer != Integer.MIN_VALUE) {
               ghosts(g, list, cells, layer);
            }

            if (line) {
               for (MapDraw.Visit mapdraw$visit : list) {
                  stroke(g, mapdraw$visit, layer, hud, true, inspectId, inspectSlot, null);
               }

               for (MapDraw.Visit mapdraw$visit2 : list) {
                  stroke(g, mapdraw$visit2, layer, hud, false, inspectId, inspectSlot, false);
               }

               for (MapDraw.Visit mapdraw$visit3 : list) {
                  stroke(g, mapdraw$visit3, layer, hud, false, inspectId, inspectSlot, true);
               }

               for (MapDraw.Visit mapdraw$visit4 : list) {
                  arrows(g, mapdraw$visit4, layer, hud);
               }

               sparks(g, list, layer, hud, inspectId, inspectSlot);
               climbMark(g, list, layer, hud, inspectId, inspectSlot);
               MapDraw.Visit mapdraw$visit1 = list.get(0);
               MapDraw.Visit mapdraw$visit5 = list.get(list.size() - 1);
               boolean flag = youId >= 0 && mapdraw$visit1.b.id == youId;
               int[] aint = mapdraw$visit5.hub != null ? mapdraw$visit5.hub : center(mapdraw$visit5);
               if (hud) {
                  if (destShown(mapdraw$visit5, layer, inspectId, inspectSlot) && (mapdraw$visit5.b.id != youId || aint[0] != youX || aint[1] != youY)) {
                     node(g, aint, -1522361, 2);
                  }
               } else {
                  if (!flag
                     && !mapdraw$visit1.pts.isEmpty()
                     && (shown(mapdraw$visit1.b, mapdraw$visit1.floorIn, layer, inspectId, inspectSlot) || layer == Integer.MIN_VALUE)) {
                     node(g, mapdraw$visit1.pts.get(0), -1, 6);
                  }

                  if (destShown(mapdraw$visit5, layer, inspectId, inspectSlot)) {
                     node(g, aint, -1522361, 7);
                  }
               }
            }

            SiteBlock.flushLabels();
            if (marks) {
               tags(g, font, list, cells, layer, hud);
               if (hud) {
                  hudClimbs(g, font, list, layer);
               } else {
                  chips(g, font, list, layer, hud);
               }
            }
         }
      }

      SiteBlock.flushLabels();
   }

   private static boolean onLayer(MapData.Block b, int floor, int layer) {
      return layer == Integer.MIN_VALUE || b.layer + floor == layer;
   }

   private static int paintedSlot(MapData.Block b, int layer, int inspectId, int inspectSlot) {
      if (layer == Integer.MIN_VALUE) {
         return Integer.MIN_VALUE;
      } else {
         return inspectId >= 0 && inspectId == b.id && inspectSlot != Integer.MIN_VALUE ? inspectSlot : layer - b.layer;
      }
   }

   private static boolean shown(MapData.Block b, int floor, int layer, int inspectId, int inspectSlot) {
      if (!onLayer(b, floor, layer) && layer != Integer.MIN_VALUE) {
         return false;
      }

      int i = paintedSlot(b, layer, inspectId, inspectSlot);
      return i == Integer.MIN_VALUE || i == floor;
   }

   private static boolean destShown(MapDraw.Visit v, int layer, int inspectId, int inspectSlot) {
      return layer == Integer.MIN_VALUE || v.b.visibleOn(layer) || shown(v.b, v.floorOut, layer, inspectId, inspectSlot);
   }

   private static List<MapDraw.Visit> build(Pathfinder.Packed pack, MapDraw.Cells cells) {
      List<MapDraw.Visit> list = new ArrayList<>();
      List<Pathfinder.Step> list1 = new ArrayList<>();
      if (pack != null && !pack.steps.isEmpty()) {
         MapDraw.Visit mapdraw$visit = null;
         List<Integer> list2 = new ArrayList<>();

         for (int i = 0; i < pack.steps.size(); i++) {
            Pathfinder.Step pathfinder$step = pack.steps.get(i);
            if (mapdraw$visit == null) {
               mapdraw$visit = visit(cells, pathfinder$step.fromId, pathfinder$step.fromFloor);
            }

            if (mapdraw$visit == null) {
               return List.of();
            }

            if ("transition".equals(pathfinder$step.kind)) {
               list.add(mapdraw$visit);
               list2.add(i);
               list1.add(pathfinder$step);
               mapdraw$visit = visit(cells, pathfinder$step.toId, pathfinder$step.toFloor);
               if (mapdraw$visit == null) {
                  return List.of();
               }
            } else if ("flight".equals(pathfinder$step.kind)) {
               if (mapdraw$visit.flightStep >= 0) {
                  // Второй пролёт в том же корпусе: например, перегородку обходят этажом выше.
                  list.add(mapdraw$visit);
                  list2.add(mapdraw$visit.flightStep);
                  list1.add(pathfinder$step);
                  mapdraw$visit = visit(cells, pathfinder$step.fromId, pathfinder$step.fromFloor);
                  if (mapdraw$visit == null) {
                     return List.of();
                  }
               }

               mapdraw$visit.floorOut = pathfinder$step.toFloor;
               mapdraw$visit.via = pathfinder$step.via;
               mapdraw$visit.flightPos = pathfinder$step.fromPos;
               mapdraw$visit.flightStep = i;
            }
         }

         if (mapdraw$visit != null) {
            list.add(mapdraw$visit);
            list2.add(pack.steps.size() - 1);
         }

         if (list.isEmpty()) {
            return list;
         }

         for (int l = 0; l + 1 < list.size() && l < list1.size(); l++) {
            if ("flight".equals(list1.get(l).kind)) {
               MapDraw.Visit a = list.get(l);
               MapDraw.Visit b = list.get(l + 1);
               b.inC = Geom.onSpine(b.b, Geom.flight(a.b, pickFlightPos(a)));
               b.in = b.cells.px(b.inC[0], b.inC[1]);
            } else {
               doors(list.get(l), list.get(l + 1), list1.get(l).fromPos, list1.get(l).toPos);
            }
         }

         lanes(list);
         RouteState.Step routestate$step = RouteState.action();
         int i1 = RouteState.size() == pack.steps.size() ? RouteState.index() : 0;
         int j = 0;

         for (int k = 0; k + 1 < list.size() && k < list2.size(); k++) {
            if (list2.get(k) < i1) {
               j = k + 1;
            }
         }

         list.get(list.size() - 1).goal = true;

         for (int j1 = 0; j1 < list.size(); j1++) {
            MapDraw.Visit mapdraw$visit1 = list.get(j1);
            mapdraw$visit1.done = j1 < j;
            mapdraw$visit1.flightDone = mapdraw$visit1.done || mapdraw$visit1.flightStep >= 0 && mapdraw$visit1.flightStep < i1;
            if (routestate$step != null) {
               if ("flight".equals(routestate$step.kind)
                  && routestate$step.fromId == mapdraw$visit1.b.id
                  && routestate$step.fromFloor == mapdraw$visit1.floorIn
                  && routestate$step.toFloor == mapdraw$visit1.floorOut) {
                  mapdraw$visit1.cur = true;
               }

               if ("transition".equals(routestate$step.kind) && j1 < list1.size()) {
                  Pathfinder.Step pathfinder$step1 = list1.get(j1);
                  if (routestate$step.fromId == pathfinder$step1.fromId
                     && routestate$step.toId == pathfinder$step1.toId
                     && routestate$step.fromFloor == pathfinder$step1.fromFloor
                     && routestate$step.toFloor == pathfinder$step1.toFloor) {
                     mapdraw$visit1.cur = true;
                  }
               }
            }

            points(mapdraw$visit1);
         }

         for (int k1 = 0; k1 + 1 < list.size(); k1++) {
            bridge(list.get(k1), list.get(k1 + 1));
         }

         return list;
      } else {
         return list;
      }
   }

   private static MapDraw.Visit visit(MapDraw.Cells cells, int id, int floor) {
      MapData.Block mapdata$block = MapData.byId(id);
      if (mapdata$block == null) {
         return null;
      }

      MapDraw.Visit mapdraw$visit = new MapDraw.Visit();
      mapdraw$visit.b = mapdata$block;
      mapdraw$visit.cells = cells;
      mapdraw$visit.r = cells.of(mapdata$block);
      mapdraw$visit.floorIn = floor;
      mapdraw$visit.floorOut = floor;
      return mapdraw$visit;
   }

   private static void doors(MapDraw.Visit a, MapDraw.Visit b, String posA, String posB) {
      if (blank(posA) && blank(posB)) {
         String[] astring = linkPos(a.b.id, a.floorOut, b.b.id, b.floorIn);
         posA = astring[0];
         posB = astring[1];
      }

      double[] adouble2 = Geom.shared(a.b, posA, b.b, posB);
      double[] adouble = Geom.onBorder(a.b, adouble2) ? adouble2 : Geom.face(a.b, b.b);
      double[] adouble1 = Geom.onBorder(b.b, adouble2) ? adouble2 : Geom.face(b.b, a.b);
      a.outC = adouble;
      a.out = a.cells.px(adouble[0], adouble[1]);
      b.inC = adouble1;
      b.in = b.cells.px(adouble1[0], adouble1[1]);
   }

   private static boolean blank(String s) {
      return s == null || s.isEmpty();
   }

   private static void points(MapDraw.Visit v) {
      v.pts.clear();
      boolean flag = v.floorIn != v.floorOut;
      double[] adouble = flag ? Geom.flight(v.b, pickFlightPos(v)) : null;
      int[] aint = adouble == null ? null : v.cells.px(adouble[0], adouble[1]);
      if (v.in != null) {
         add(v.pts, v.in);
         add(v.pts, spineC(v, v.inC));
      }

      if (aint != null) {
         int[] aint1 = spineC(v, adouble);
         add(v.pts, aint1);
         add(v.pts, aint);
         v.split = Math.max(0, v.pts.size() - 1);
         add(v.pts, aint1);
      } else {
         v.split = v.pts.size();
      }

      if (v.out != null) {
         add(v.pts, spineC(v, v.outC));
         add(v.pts, v.out);
      } else if (aint == null && v.in != null) {
         add(v.pts, nudgeIn(v));
      }

      if (v.pts.isEmpty()) {
         add(v.pts, aint != null ? aint : center(v));
         v.split = 0;
      }

      v.hub = aint != null ? aint : v.pts.get(v.pts.size() - 1);
   }

   private static void bridge(MapDraw.Visit a, MapDraw.Visit b) {
      if (a.out != null && b.in != null) {
         int[] aint = a.out;
         int[] aint1 = b.in;
         if (aint[0] != aint1[0] || aint[1] != aint1[1]) {
            add(a.pts, aint);
            if (aint[0] != aint1[0] && aint[1] != aint1[1]) {
               add(a.pts, a.b.vertical() ? new int[]{aint[0], aint1[1]} : new int[]{aint1[0], aint[1]});
            }

            add(a.pts, aint1);
         }
      }
   }

   private static int[] nudgeIn(MapDraw.Visit v) {
      int[] aint = center(v);
      int[] aint1 = spineC(v, v.inC);
      int i = aint[0] - aint1[0];
      int j = aint[1] - aint1[1];
      int k = Math.abs(i) + Math.abs(j);
      if (k < 10) {
         return aint1;
      }

      float f = Math.min(1.0F, 12.0F / k);
      return new int[]{aint1[0] + Math.round(i * f), aint1[1] + Math.round(j * f)};
   }

   private static int[] center(MapDraw.Visit v) {
      double[] adouble = Geom.center(v.b);
      return v.cells.px(adouble[0], adouble[1]);
   }

   private static int[] spineC(MapDraw.Visit v, double[] p) {
      double[] adouble = Geom.onSpine(v.b, p);
      return v.cells.px(adouble[0], adouble[1]);
   }

   private static int[] spineP(MapDraw.Visit v, int[] p) {
      int[] aint = center(v);
      return v.b.vertical() ? new int[]{aint[0], clamp(p[1], v.r[1], v.r[3])} : new int[]{clamp(p[0], v.r[0], v.r[2]), aint[1]};
   }

   private static int clamp(int v, int lo, int hi) {
      return hi < lo ? (lo + hi) / 2 : Math.max(lo, Math.min(hi, v));
   }

   private static int cellPx(MapDraw.Visit v) {
      int[] aint = v.cells.px(0.0, 0.0);
      int[] aint1 = v.cells.px(1.0, 1.0);
      return Math.max(1, Math.max(Math.abs(aint1[0] - aint[0]), Math.abs(aint1[1] - aint[1])));
   }

   private static void approach(MapDraw.Visit v, int[] you, double[] targetC, int[] target) {
      boolean flag = v.b.vertical();
      int i = Math.max(2, cellPx(v) / 2);
      if (Math.abs(you[0] - target[0]) <= i && Math.abs(you[1] - target[1]) <= i) {
         int[] aint = flag ? new int[]{you[0], target[1]} : new int[]{target[0], you[1]};
         add(v.pts, aint);
      } else {
         add(v.pts, spineP(v, you));
         add(v.pts, targetC != null ? spineC(v, targetC) : spineP(v, target));
      }

      add(v.pts, target);
   }

   private static void add(List<int[]> pts, int[] p) {
      if (p != null) {
         if (!pts.isEmpty()) {
            int[] aint = pts.get(pts.size() - 1);
            if (aint[0] == p[0] && aint[1] == p[1]) {
               return;
            }
         }

         pts.add(p);
      }
   }

   private static String pickFlightPos(MapDraw.Visit v) {
      MapData.Block mapdata$block = v.b;
      if (MapData.HALL.equals(v.flightPos)) {
         return v.flightPos;
      }

      if (mapdata$block.flights.isEmpty()) {
         return "";
      }

      if (!blank(v.flightPos)) {
         for (MapData.Flight mapdata$flight : mapdata$block.flights) {
            if (v.flightPos.equals(mapdata$flight.pos)) {
               return mapdata$flight.pos;
            }
         }
      }

      String s = viaOf(v.via);
      MapData.Flight mapdata$flight2 = null;
      int i = Integer.MIN_VALUE;

      for (MapData.Flight mapdata$flight1 : mapdata$block.flights) {
         boolean flag = !mapdata$block.flightBlocked(v.floorIn, mapdata$flight1.pos) && !mapdata$block.flightBlocked(v.floorOut, mapdata$flight1.pos);
         int j = (mapdata$flight1.via().equals(s) ? 2 : 0) + (flag ? 4 : 0);
         if (j > i) {
            i = j;
            mapdata$flight2 = mapdata$flight1;
         }
      }

      return mapdata$flight2 == null ? "" : mapdata$flight2.pos;
   }

   public static String viaOf(String text) {
      if (text == null) {
         return "лестница";
      } else if (text.contains("лифт")) {
         return "лифт";
      } else {
         return text.contains("шахт") ? "шахта" : "лестница";
      }
   }

   private static void lanes(List<MapDraw.Visit> vs) {
      Map<String, List<MapDraw.Visit>> map = new LinkedHashMap<>();

      for (MapDraw.Visit mapdraw$visit : vs) {
         map.computeIfAbsent(key(mapdraw$visit.r), k -> new ArrayList<>()).add(mapdraw$visit);
      }

      for (List<MapDraw.Visit> list : map.values()) {
         if (list.size() >= 2) {
            for (int i = 0; i < list.size(); i++) {
               list.get(i).lane = i;
               list.get(i).laneCount = list.size();
               list.get(i).shared = true;
            }
         }
      }
   }

   private static String key(int[] r) {
      return r[0] + ":" + r[1] + ":" + r[2] + ":" + r[3];
   }

   private static boolean occupied(MapDraw.Visit v, MapDraw.Cells cells, int layer) {
      for (MapData.Block mapdata$block : MapData.BLOCKS) {
         if (mapdata$block.id != v.b.id && mapdata$block.visibleOn(layer) && key(cells.of(mapdata$block)).equals(key(v.r))) {
            return true;
         }
      }

      return false;
   }

   private static void attachYou(List<MapDraw.Visit> vs, int youX, int youY, int youId, int youFloor, boolean trimDone) {
      if (youX != Integer.MIN_VALUE && !vs.isEmpty()) {
         MapDraw.Visit mapdraw$visit = youId >= 0 ? pickYou(vs, youId, youFloor) : null;
         boolean flag = mapdraw$visit != null;
         if (mapdraw$visit == null) {
            mapdraw$visit = nearestVisit(vs, youX, youY);
         }

         if (mapdraw$visit != null) {
            int i = vs.indexOf(mapdraw$visit);
            if (i >= 0) {
               if (flag) {
                  fromYou(mapdraw$visit, youX, youY, youFloor);
                  if (!mapdraw$visit.goal && i + 1 < vs.size()) {
                     bridge(mapdraw$visit, vs.get(i + 1));
                  }
               } else {
                  prependYou(mapdraw$visit, youX, youY);
               }

               for (int j = 0; j < i; j++) {
                  MapDraw.Visit mapdraw$visit1 = vs.get(j);
                  mapdraw$visit1.done = true;
                  if (trimDone) {
                     mapdraw$visit1.pts.clear();
                  }
               }
            }
         }
      }
   }

   private static MapDraw.Visit pickYou(List<MapDraw.Visit> vs, int youId, int youFloor) {
      MapDraw.Visit mapdraw$visit = null;
      MapDraw.Visit mapdraw$visit1 = null;

      for (MapDraw.Visit mapdraw$visit2 : vs) {
         if (mapdraw$visit2.b.id == youId) {
            if (youFloor == Integer.MIN_VALUE || mapdraw$visit2.floorIn == youFloor || mapdraw$visit2.floorOut == youFloor) {
               if (mapdraw$visit2.cur && !mapdraw$visit2.done) {
                  return mapdraw$visit2;
               }

               mapdraw$visit = mapdraw$visit2;
               if (!mapdraw$visit2.done || mapdraw$visit2.cur) {
                  mapdraw$visit1 = mapdraw$visit2;
               }
            } else if (mapdraw$visit == null) {
               mapdraw$visit = mapdraw$visit2;
            }
         }
      }

      return mapdraw$visit1 != null ? mapdraw$visit1 : mapdraw$visit;
   }

   private static void fromYou(MapDraw.Visit v, int youX, int youY, int youFloor) {
      int[] aint = new int[]{clamp(youX, v.r[0], v.r[2]), clamp(youY, v.r[1], v.r[3])};
      boolean flag = v.floorIn != v.floorOut;
      double[] adouble = null;
      if (flag) {
         adouble = Geom.flight(v.b, pickFlightPos(v));
      } else {
         RouteState.Step routestate$step = RouteState.action();
         if (routestate$step != null && "flight".equals(routestate$step.kind) && routestate$step.fromId == v.b.id && !v.b.flights.isEmpty()) {
            v.flightPos = routestate$step.fromPos;
            adouble = Geom.flight(v.b, pickFlightPos(v));
            flag = true;
         }
      }

      boolean flag2 = v.flightDone || youFloor != Integer.MIN_VALUE && flag && youFloor == v.floorOut && youFloor != v.floorIn;
      int[] aint1 = adouble == null ? null : v.cells.px(adouble[0], adouble[1]);
      v.pts.clear();
      if (flag && !flag2 && aint1 != null) {
         int i = Math.max(2, cellPx(v) / 4);
         boolean flag1 = Math.abs(aint[0] - aint1[0]) <= i && Math.abs(aint[1] - aint1[1]) <= i;
         if (flag1) {
            add(v.pts, aint1);
         } else {
            add(v.pts, aint);
            approach(v, aint, adouble, aint1);
         }

         v.split = Math.max(0, v.pts.size() - 1);
         if (v.out != null) {
            add(v.pts, spineC(v, adouble));
            add(v.pts, spineC(v, v.outC));
            add(v.pts, v.out);
         } else if (!v.goal) {
            add(v.pts, spineC(v, adouble));
         }

         v.hub = aint1;
      } else if (v.out != null) {
         add(v.pts, aint);
         approach(v, aint, v.outC, v.out);
         v.split = 0;
         v.hub = aint1 != null ? aint1 : v.out;
      } else {
         add(v.pts, aint);
         v.split = 0;
         v.hub = aint;
      }
   }

   private static MapDraw.Visit nearestVisit(List<MapDraw.Visit> vs, int x, int y) {
      MapDraw.Visit mapdraw$visit = null;
      int i = Integer.MAX_VALUE;

      for (MapDraw.Visit mapdraw$visit1 : vs) {
         int j = clamp(x, mapdraw$visit1.r[0], mapdraw$visit1.r[2]);
         int k = clamp(y, mapdraw$visit1.r[1], mapdraw$visit1.r[3]);
         int l = Math.abs(j - x) + Math.abs(k - y);
         boolean flag = mapdraw$visit == null || !mapdraw$visit1.done && mapdraw$visit.done || mapdraw$visit1.done == mapdraw$visit.done && l < i;
         if (flag) {
            mapdraw$visit = mapdraw$visit1;
            i = l;
         }
      }

      return mapdraw$visit;
   }

   private static void prependYou(MapDraw.Visit v, int youX, int youY) {
      int[] aint = new int[]{youX, youY};
      if (v.pts.isEmpty()) {
         add(v.pts, aint);
      } else {
         List<int[]> list = new ArrayList<>(v.pts);
         int i = v.in != null && list.size() >= 2 ? 1 : 0;
         int j = v.pts.size();
         v.pts.clear();
         add(v.pts, aint);
         approach(v, aint, null, list.get(i));

         for (int k = i + 1; k < list.size(); k++) {
            add(v.pts, list.get(k));
         }

         v.split = Math.max(0, v.split + v.pts.size() - j);
      }
   }

   private static void stroke(GuiGraphicsExtractor g, MapDraw.Visit v, int layer, boolean hud, boolean halo, int inspectId, int inspectSlot, Boolean wantOn) {
      if (v.pts.size() >= 2) {
         for (int i = 0; i + 1 < v.pts.size(); i++) {
            boolean flag = layer == Integer.MIN_VALUE || shown(v.b, v.floorOf(i), layer, inspectId, inspectSlot);
            if ((!halo || flag) && (wantOn == null || wantOn == flag)) {
               int j = halo
                  ? -402257904
                  : (
                     flag
                        ? (v.done ? -12235176 : (v.cur ? Ui.mix(-2057678, -995184, 0.45F + 0.55F * Ui.pulse(1100)) : -2057678))
                        : (hud ? -10859982 : -8760296)
                  );
               int k = hud ? (halo ? 3 : (v.cur && flag ? 2 : 1)) : (halo ? 5 : 3);
               bar(g, v.pts.get(i), v.pts.get(i + 1), j, k, flag ? 0 : 3);
            }
         }
      }
   }

   private static void sparks(GuiGraphicsExtractor g, List<MapDraw.Visit> vs, int layer, boolean hud, int inspectId, int inspectSlot) {
      List<int[]> list = new ArrayList<>();
      int i = 0;

      for (MapDraw.Visit mapdraw$visit : vs) {
         if (!mapdraw$visit.done) {
            for (int j = 0; j + 1 < mapdraw$visit.pts.size(); j++) {
               if (layer == Integer.MIN_VALUE || shown(mapdraw$visit.b, mapdraw$visit.floorOf(j), layer, inspectId, inspectSlot)) {
                  int[] aint = mapdraw$visit.pts.get(j);
                  int[] aint1 = mapdraw$visit.pts.get(j + 1);
                  int k = Math.abs(aint1[0] - aint[0]) + Math.abs(aint1[1] - aint[1]);
                  if (k > 0) {
                     list.add(new int[]{aint[0], aint[1], aint1[0], aint1[1], k});
                     i += k;
                  }
               }
            }
         }
      }

      if (i >= 12) {
         int l = i + 40;
         float f1 = Ui.sweep(Ui.sweepPeriod(l)) * l - 20.0F;
         int i1 = hud ? 0 : 1;

         for (int j1 = 0; j1 < 3; j1++) {
            float f2 = f1 - j1 * 3.0F;
            int[] aint2 = along(list, f2);
            if (aint2 != null) {
               float f = 1.0F - j1 * 0.35F;
               g.fill(aint2[0] - i1, aint2[1] - i1, aint2[0] + i1 + 1, aint2[1] + i1 + 1, Ui.alpha(Ui.mix(-995184, -594212, 0.4F), f));
            }
         }
      }
   }

   private static void climbMark(GuiGraphicsExtractor g, List<MapDraw.Visit> vs, int layer, boolean hud, int inspectId, int inspectSlot) {
      for (MapDraw.Visit mapdraw$visit : vs) {
         if (mapdraw$visit.cur
            && !mapdraw$visit.done
            && !mapdraw$visit.flightDone
            && mapdraw$visit.floorIn != mapdraw$visit.floorOut
            && mapdraw$visit.hub != null
            && (layer == Integer.MIN_VALUE || shown(mapdraw$visit.b, mapdraw$visit.floorIn, layer, inspectId, inspectSlot))) {
            node(g, mapdraw$visit.hub, Ui.mix(-2057678, -995184, 0.45F + 0.55F * Ui.pulse(1100)), hud ? 2 : 3);
         }
      }
   }

   private static int[] along(List<int[]> segs, float pos) {
      if (pos < 0.0F) {
         return null;
      }

      float f = pos;

      for (int[] aint : segs) {
         if (f <= aint[4]) {
            float f1 = f / aint[4];
            return new int[]{Math.round(aint[0] + (aint[2] - aint[0]) * f1), Math.round(aint[1] + (aint[3] - aint[1]) * f1)};
         }

         f -= aint[4];
      }

      return null;
   }

   private static void arrows(GuiGraphicsExtractor g, MapDraw.Visit v, int layer, boolean hud) {
      if (!hud && !v.done && v.pts.size() >= 2) {
         int i = -1;
         int j = 0;

         for (int k = 0; k + 1 < v.pts.size(); k++) {
            if (onLayer(v.b, v.floorOf(k), layer)) {
               int[] aint = v.pts.get(k);
               int[] aint1 = v.pts.get(k + 1);
               int l = Math.abs(aint1[0] - aint[0]) + Math.abs(aint1[1] - aint[1]);
               if (l >= 16 && (i < 0 || k >= i)) {
                  j = l;
                  i = k;
               }
            }
         }

         if (i >= 0 && j >= 16) {
            int[] aint2 = v.pts.get(i);
            int[] aint3 = v.pts.get(i + 1);
            int k2 = Integer.signum(aint3[0] - aint2[0]);
            int l2 = Integer.signum(aint3[1] - aint2[1]);
            int i1 = (aint2[0] + aint3[0]) / 2 + k2 * 2;
            int j1 = (aint2[1] + aint3[1]) / 2 + l2 * 2;
            int k1 = v.cur ? -16118768 : -16116704;

            for (int l1 = 0; l1 < 4; l1++) {
               int i2 = i1 - k2 * l1;
               int j2 = j1 - l2 * l1;
               if (k2 != 0) {
                  g.fill(i2, j2 - l1, i2 + 1, j2 + l1 + 1, k1);
               } else {
                  g.fill(i2 - l1, j2, i2 + l1 + 1, j2 + 1, k1);
               }
            }
         }
      }
   }

   private static void tags(GuiGraphicsExtractor g, Font font, List<MapDraw.Visit> vs, MapDraw.Cells cells, int layer, boolean hud) {
      if (font != null && !hud && layer != Integer.MIN_VALUE) {
         String s = null;
         List<int[]> list = new ArrayList<>();

         for (MapDraw.Visit mapdraw$visit : vs) {
            if (!mapdraw$visit.b.visibleOn(layer)) {
               boolean flag = mapdraw$visit.shared || occupied(mapdraw$visit, cells, layer);
               boolean flag1 = mapdraw$visit.floorIn == mapdraw$visit.floorOut;

               for (int i = 0; i < 2; i++) {
                  if (i != 1 || !flag1) {
                     int j = i == 0 ? mapdraw$visit.floorIn : mapdraw$visit.floorOut;
                     int k = i == 0 ? 0 : mapdraw$visit.split;
                     int l = i == 0 && !flag1 ? mapdraw$visit.split : mapdraw$visit.pts.size() - 1;
                     if (onLayer(mapdraw$visit.b, j, layer)) {
                        s = null;
                     } else {
                        String s1 = (flag ? mapdraw$visit.b.name + "  " : "") + "эт." + mapdraw$visit.b.displayFloor(j);
                        if (flag || !s1.equals(s)) {
                           int[] aint = spot(mapdraw$visit, k, l, flag);
                           if (aint != null) {
                              int i1 = font.width(s1) + 6;
                              int[] aint1 = push(list, aint[0] - i1 / 2, aint[1] - 5, i1, 10);
                              tag(g, font, aint1[0] + i1 / 2, aint1[1] + 5, s1, flag);
                              s = flag ? null : s1;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static int[] spot(MapDraw.Visit v, int lo, int hi, boolean force) {
      if (force) {
         if (v.shared) {
            int i1 = Math.max(1, v.laneCount);
            int k1 = (v.r[1] + v.r[3]) / 2 + (v.lane * 2 - (i1 - 1)) * 7;
            return new int[]{(v.r[0] + v.r[2]) / 2, clamp(k1, v.r[1] + 6, v.r[3] - 6)};
         } else {
            int[] aint2 = chipDir(v);
            int j1 = v.floorIn != v.floorOut ? 18 : 0;
            return new int[]{clamp(v.hub[0] - aint2[0] * j1, v.r[0] + 6, v.r[2] - 6), clamp(v.hub[1] - aint2[1] * j1, v.r[1] + 6, v.r[3] - 6)};
         }
      } else {
         int i = -1;
         int j = 0;

         for (int k = Math.max(0, lo); k < hi && k + 1 < v.pts.size(); k++) {
            int[] aint = v.pts.get(k);
            int[] aint1 = v.pts.get(k + 1);
            int l = Math.abs(aint1[0] - aint[0]) + Math.abs(aint1[1] - aint[1]);
            if (l > j) {
               j = l;
               i = k;
            }
         }

         if (i >= 0 && j >= 26) {
            int[] aint3 = v.pts.get(i);
            int[] aint4 = v.pts.get(i + 1);
            return new int[]{(aint3[0] + aint4[0]) / 2, (aint3[1] + aint4[1]) / 2};
         } else {
            return null;
         }
      }
   }

   private static void tag(GuiGraphicsExtractor g, Font font, int cx, int cy, String text, boolean strong) {
      int i = font.width(text) + 6;
      int j = cx - i / 2;
      int k = cy - 5;
      g.fill(j - 1, k - 1, j + i + 1, k + 11, -402257904);
      g.fill(j, k, j + i, k + 10, strong ? -132899800 : -267512288);
      if (strong) {
         g.fill(j, k, j + 1, k + 10, -2057678);
      }

      g.text(font, text, j + 3, k + 1, strong ? -4205340 : -10859982, false);
   }

   private static void node(GuiGraphicsExtractor g, int[] p, int color, int s) {
      g.fill(p[0] - s - 1, p[1] - s - 1, p[0] + s + 2, p[1] + s + 2, -402257904);
      g.fill(p[0] - s, p[1] - s, p[0] + s + 1, p[1] + s + 1, color);
      int i = Math.max(1, s - 2);
      g.fill(p[0] - i, p[1] - i, p[0] + i + 1, p[1] + i + 1, -16118768);
   }

   private static void ghosts(GuiGraphicsExtractor g, List<MapDraw.Visit> vs, MapDraw.Cells cells, int layer) {
      Set<String> set = new HashSet<>();

      for (MapDraw.Visit mapdraw$visit : vs) {
         if (!mapdraw$visit.b.visibleOn(layer) && set.add(key(mapdraw$visit.r)) && !occupied(mapdraw$visit, cells, layer)) {
            int[] aint = mapdraw$visit.r;
            if (aint[2] - aint[0] >= 8 && aint[3] - aint[1] >= 8) {
               int i = 1442840575;
               dash(g, aint[0], aint[1], aint[2], aint[1], i);
               dash(g, aint[0], aint[3] - 1, aint[2], aint[3] - 1, i);
               dash(g, aint[0], aint[1], aint[0], aint[3], i);
               dash(g, aint[2] - 1, aint[1], aint[2] - 1, aint[3], i);
            }
         }
      }
   }

   private static void dash(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c) {
      if (y0 == y1) {
         for (int i = x0; i < x1; i += 5) {
            g.fill(i, y0, Math.min(i + 3, x1), y0 + 1, c);
         }
      } else {
         for (int j = y0; j < y1; j += 5) {
            g.fill(x0, j, x0 + 1, Math.min(j + 3, y1), c);
         }
      }
   }

   private static void hudClimbs(GuiGraphicsExtractor g, Font font, List<MapDraw.Visit> vs, int layer) {
      if (font != null) {
         for (MapDraw.Visit mapdraw$visit : vs) {
            int i = mapdraw$visit.floorOut - mapdraw$visit.floorIn;
            if (i != 0
               && !mapdraw$visit.flightDone
               && (
                  layer == Integer.MIN_VALUE
                     || onLayer(mapdraw$visit.b, mapdraw$visit.floorIn, layer)
                     || onLayer(mapdraw$visit.b, mapdraw$visit.floorOut, layer)
               )) {
               int j = Math.min(mapdraw$visit.r[2] - mapdraw$visit.r[0], mapdraw$visit.r[3] - mapdraw$visit.r[1]);
               if (j >= 10) {
                  String s = (i > 0 ? "↑" : "↓") + Math.abs(i);
                  float f = Math.min(0.7F, Math.max(0.4F, j / 48.0F));
                  int[] aint = chipSpot(mapdraw$visit, 8, 6, true);
                  Matrix3x2fStack matrix3x2fstack = g.pose();
                  matrix3x2fstack.pushMatrix();
                  matrix3x2fstack.translate(aint[0], aint[1]);
                  matrix3x2fstack.scale(f, f);
                  int k = font.width(s);
                  int l = -k / 2;
                  int i1 = -4;
                  g.fill(l - 1, i1 - 1, l + k + 1, i1 + 9, -938208756);
                  g.text(font, s, l, i1, mapdraw$visit.cur ? -2057678 : -8760296, false);
                  matrix3x2fstack.popMatrix();
               }
            }
         }
      }
   }

   private static void chips(GuiGraphicsExtractor g, Font font, List<MapDraw.Visit> vs, int layer, boolean hud) {
      List<int[]> list = new ArrayList<>();

      for (MapDraw.Visit mapdraw$visit : vs) {
         if (mapdraw$visit.floorIn != mapdraw$visit.floorOut
            && (!hud || !mapdraw$visit.flightDone)
            && (layer == Integer.MIN_VALUE || onLayer(mapdraw$visit.b, mapdraw$visit.floorIn, layer) || onLayer(mapdraw$visit.b, mapdraw$visit.floorOut, layer))
            )
          {
            chip(g, font, mapdraw$visit, hud, list);
         }
      }
   }

   private static void chip(GuiGraphicsExtractor g, Font font, MapDraw.Visit v, boolean hud, List<int[]> placed) {
      int i = v.floorOut - v.floorIn;
      if (i != 0) {
         boolean flag = v.via != null && v.via.contains("лифт");
         int j = v.flightDone ? -12235176 : (flag ? -8724320 : -1522361);
         boolean flag1 = v.cur && !v.flightDone;
         String s = (i > 0 ? "+" : "-") + Math.abs(i) + "→" + v.b.displayFloor(v.floorOut);
         int k = 2;
         int l = font != null ? font.width(s) : 20;
         int i1 = l + k * 2;
         int j1 = 10;
         int[] aint = chipSpot(v, i1, j1, hud);
         int[] aint1 = push(placed, aint[0] - i1 / 2, aint[1] - j1 / 2, i1, j1);
         int k1 = aint1[0];
         int l1 = aint1[1];
         int i2 = flag1 ? -15921904 : -16119545;
         int j2 = flag1 ? -2057678 : j;
         g.fill(k1 - 1, l1 - 1, k1 + i1 + 1, l1 + j1 + 1, -939524096);
         g.fill(k1, l1, k1 + i1, l1 + j1, i2);
         Ui.box(g, k1, l1, i1, j1, j2);
         if (font != null) {
            g.text(font, s, k1 + k, l1 + 1, j2, false);
         }
      }
   }

   private static int[] push(List<int[]> placed, int x, int y, int w, int h) {
      int[] aint = new int[]{0, 0, 0, -h - 3, 0, h + 3, w + 3, 0, -w - 3, 0, w + 3, -h - 3, -w - 3, -h - 3};
      int i = x;
      int j = y;

      for (int k = 0; k < aint.length; k += 2) {
         int l = x + aint[k];
         int i1 = y + aint[k + 1];
         boolean flag = false;

         for (int[] aint1 : placed) {
            if (l < aint1[0] + aint1[2] && l + w > aint1[0] && i1 < aint1[1] + aint1[3] && i1 + h > aint1[1]) {
               flag = true;
               break;
            }
         }

         if (!flag) {
            i = l;
            j = i1;
            break;
         }
      }

      placed.add(new int[]{i, j, w, h});
      return new int[]{i, j};
   }

   private static int[] chipSpot(MapDraw.Visit v, int w, int h, boolean hud) {
      int[] aint = chipDir(v);
      int i = hud ? 4 : 5;
      return new int[]{v.hub[0] - aint[0] * (i + w / 2), v.hub[1] - aint[1] * (i + h / 2)};
   }

   private static int[] chipDir(MapDraw.Visit v) {
      int[] aint = v.r;
      int i = (aint[0] + aint[2]) / 2 - v.hub[0];
      int j = (aint[1] + aint[3]) / 2 - v.hub[1];
      if (Math.abs(i) < 3 && Math.abs(j) < 3) {
         boolean flag = aint[3] - aint[1] >= aint[2] - aint[0];
         return new int[]{flag ? 0 : 1, flag ? 1 : 0};
      } else {
         return Math.abs(j) >= Math.abs(i) ? new int[]{0, Integer.signum(j)} : new int[]{Integer.signum(i), 0};
      }
   }

   private static void bar(GuiGraphicsExtractor g, int[] a, int[] b, int color, int t, int dash) {
      if (dash <= 0) {
         fillBar(g, a[0], a[1], b[0], b[1], color, t);
      } else {
         int i = dash * 2;
         if (a[1] == b[1]) {
            int j = Math.min(a[0], b[0]);
            int k = Math.max(a[0], b[0]);

            for (int l = j; l < k; l += i) {
               fillBar(g, l, a[1], Math.min(l + dash, k), a[1], color, t);
            }
         } else if (a[0] == b[0]) {
            int i1 = Math.min(a[1], b[1]);
            int j1 = Math.max(a[1], b[1]);

            for (int k1 = i1; k1 < j1; k1 += i) {
               fillBar(g, a[0], k1, a[0], Math.min(k1 + dash, j1), color, t);
            }
         } else {
            line(g, a[0], a[1], b[0], b[1], color);
         }
      }
   }

   public static void sampleSeg(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean done) {
      fillBar(g, x0, y0, x1, y1, -402257904, 5);
      fillBar(g, x0, y0, x1, y1, done ? -12235176 : -2057678, 3);
   }

   public static void sampleDash(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
      bar(g, new int[]{x0, y0}, new int[]{x1, y1}, -10859982, 3, 3);
   }

   public static void sampleNode(GuiGraphicsExtractor g, int x, int y) {
      node(g, new int[]{x, y}, -2057678, 3);
   }

   public static void sampleChip(GuiGraphicsExtractor g, Font font, int cx, int cy, String text, boolean elev) {
      int i = font.width(text) + 4;
      int j = 10;
      int k = cx - i / 2;
      int l = cy - j / 2;
      g.fill(k - 1, l - 1, k + i + 1, l + j + 1, -939524096);
      g.fill(k, l, k + i, l + j, -16119545);
      g.text(font, text, k + 2, l + 1, elev ? -8724320 : -1522361, false);
   }

   private static void fillBar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, int t) {
      int i = t / 2;
      int j = t - i;
      if (y0 == y1) {
         g.fill(Math.min(x0, x1) - i, y0 - i, Math.max(x0, x1) + j, y0 + j, color);
      } else if (x0 == x1) {
         g.fill(x0 - i, Math.min(y0, y1) - i, x0 + j, Math.max(y0, y1) + j, color);
      } else {
         line(g, x0, y0, x1, y1, color);
      }
   }

   public static double[] worldDoor(RouteState.Step act) {
      if (act != null && "transition".equals(act.kind) && MapData.ready) {
         MapData.Block mapdata$block = MapData.byId(act.fromId);
         MapData.Block mapdata$block1 = MapData.byId(act.toId);
         if (mapdata$block != null && mapdata$block1 != null) {
            try {
               String[] astring = posOf(act);
               double[] adouble = Geom.shared(mapdata$block, astring[0], mapdata$block1, astring[1]);
               return Geom.toWorld(Geom.onBorder(mapdata$block, adouble) ? adouble : Geom.face(mapdata$block, mapdata$block1));
            } catch (RuntimeException runtimeexception) {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static double[] worldAim(RouteState.Step act, double px, double pz) {
      if (act != null && MapData.ready) {
         MapData.Block mapdata$block = MapData.byId(act.fromId);
         if (mapdata$block == null) {
            return null;
         }

         try {
            if ("transition".equals(act.kind)) {
               MapData.Block mapdata$block1 = MapData.byId(act.toId);
               if (mapdata$block1 == null) {
                  return null;
               } else {
                  double[] adouble = hallAim(act, mapdata$block, mapdata$block1, px, pz);
                  if (adouble != null) {
                     return adouble;
                  } else {
                     return !Double.isNaN(px) && WorldGuess.contains(mapdata$block1, px, pz) ? Geom.toWorld(Geom.center(mapdata$block1)) : worldDoor(act);
                  }
               }
            } else {
               if (!"flight".equals(act.kind)) {
                  return Geom.toWorld(Geom.center(mapdata$block));
               }

               MapDraw.Visit mapdraw$visit = worldVisit(mapdata$block, act.fromFloor, act.toFloor);
               mapdraw$visit.via = viaOf(act.sub);
               mapdraw$visit.flightPos = act.fromPos != null ? act.fromPos : "";
               return Geom.toWorld(
                  MapData.HALL.equals(act.fromPos) ? hallStairsAim(act, mapdata$block, px, pz) : Geom.landing(mapdata$block, pickFlightPos(mapdraw$visit))
               );
            }
         } catch (RuntimeException runtimeexception) {
            return null;
         }
      } else {
         return null;
      }
   }

   /** К лестнице посреди коридора ведём сначала к ближнему краю, а с неё — к дальнему. */
   private static double[] hallStairsAim(RouteState.Step act, MapData.Block b, double px, double pz) {
      boolean up = act.toFloor > act.fromFloor;
      String side = b.hallStairs(Math.min(act.fromFloor, act.toFloor));
      double[] near = Geom.hallEdge(b, side, !up);
      double[] far = Geom.hallEdge(b, side, up);
      if (Double.isNaN(px) || Double.isNaN(pz)) {
         return near;
      }

      double[] p = Geom.toWorld(near);
      double[] q = Geom.toWorld(far);
      double me = Geom.alongHall(b, px, pz);
      double from = Geom.alongHall(b, p[0], p[1]);
      double to = Geom.alongHall(b, q[0], q[1]);
      return (me - from) * (to - from) > 0.0 ? far : near;
   }

   private static double[] hallAim(RouteState.Step act, MapData.Block from, MapData.Block to, double px, double pz) {
      NEXT_HUB = null;
      List<int[]> list = worldHall(act, from, to);
      int[] aint = NEXT_HUB;
      if (list.size() < 2) {
         return null;
      }

      if (Double.isNaN(px) || Double.isNaN(pz)) {
         return Geom.WorldGrid.unscale(list.get(Math.min(1, list.size() - 1)));
      }

      if (aint != null && WorldGuess.contains(to, px, pz)) {
         return Geom.WorldGrid.unscale(aint);
      }

      int i = (int)Math.round(px * 64.0);
      int j = (int)Math.round(pz * 64.0);
      return Geom.WorldGrid.unscale(lookahead(list, i, j, 512));
   }

   private static List<int[]> worldHall(RouteState.Step act, MapData.Block from, MapData.Block to) {
      List<int[]> list = new ArrayList<>();
      if (NavApp.current != null) {
         List<MapDraw.Visit> list1 = build(NavApp.current, WORLD);
         MapDraw.Visit mapdraw$visit = null;

         for (MapDraw.Visit mapdraw$visit1 : list1) {
            if (!mapdraw$visit1.done) {
               if (mapdraw$visit1.b.id == from.id && (mapdraw$visit1.floorIn == act.fromFloor || mapdraw$visit1.floorOut == act.fromFloor)) {
                  mapdraw$visit = mapdraw$visit1;
                  break;
               }

               if (mapdraw$visit == null) {
                  mapdraw$visit = mapdraw$visit1;
               }
            }
         }

         if (mapdraw$visit != null) {
            for (int[] aint1 : mapdraw$visit.pts) {
               add(list, aint1);
            }

            int i = list1.indexOf(mapdraw$visit);
            if (i >= 0 && i + 1 < list1.size()) {
               MapDraw.Visit mapdraw$visit4 = list1.get(i + 1);

               for (int[] aint : mapdraw$visit4.pts) {
                  add(list, aint);
               }

               if (mapdraw$visit4.b.id == to.id) {
                  NEXT_HUB = mapdraw$visit4.hub != null ? mapdraw$visit4.hub : (mapdraw$visit4.out != null ? mapdraw$visit4.out : center(mapdraw$visit4));
               }
            }
         }
      }

      if (list.size() < 2) {
         MapDraw.Visit mapdraw$visit2 = worldVisit(from, act.fromFloor, act.fromFloor);
         MapDraw.Visit mapdraw$visit3 = worldVisit(to, act.toFloor, act.toFloor);
         String[] astring = posOf(act);
         doors(mapdraw$visit2, mapdraw$visit3, astring[0], astring[1]);
         mapdraw$visit3.goal = true;
         points(mapdraw$visit2);
         points(mapdraw$visit3);
         bridge(mapdraw$visit2, mapdraw$visit3);

         for (int[] aint2 : mapdraw$visit2.pts) {
            add(list, aint2);
         }

         for (int[] aint3 : mapdraw$visit3.pts) {
            add(list, aint3);
         }

         NEXT_HUB = mapdraw$visit3.hub != null ? mapdraw$visit3.hub : center(mapdraw$visit3);
      }

      return list;
   }

   private static int[] lookahead(List<int[]> pts, int px, int pz, int look) {
      int i = 0;
      double d0 = 0.0;
      double d1 = Double.POSITIVE_INFINITY;

      for (int j = 0; j + 1 < pts.size(); j++) {
         int[] aint = pts.get(j);
         int[] aint1 = pts.get(j + 1);
         double d2 = aint1[0] - aint[0];
         double d4 = aint1[1] - aint[1];
         double d6 = d2 * d2 + d4 * d4;
         double d8 = d6 < 1.0 ? 0.0 : ((px - aint[0]) * d2 + (pz - aint[1]) * d4) / d6;
         d8 = Math.max(0.0, Math.min(1.0, d8));
         double d9 = aint[0] + d2 * d8;
         double d10 = aint[1] + d4 * d8;
         double d11 = Math.hypot(px - d9, pz - d10);
         if (d11 < d1) {
            d1 = d11;
            i = j;
            d0 = d8;
         }
      }

      double d12 = look;
      int[] aint3 = pts.get(i);
      int[] aint4 = pts.get(i + 1);
      double d3 = Math.hypot(aint4[0] - aint3[0], aint4[1] - aint3[1]);
      double d5 = d3 * (1.0 - d0);
      double d7 = 0.5 * GridConfig.cell * 64.0;
      if (d3 < d7 && i + 2 < pts.size()) {
         i++;
         d0 = 0.0;
         aint3 = pts.get(i);
         aint4 = pts.get(i + 1);
         d3 = Math.hypot(aint4[0] - aint3[0], aint4[1] - aint3[1]);
         d5 = d3;
         d12 = look * 2.5;
      }

      if (d5 >= d12 && d3 > 0.5) {
         double d13 = d0 + d12 / d3;
         return new int[]{(int)Math.round(aint3[0] + (aint4[0] - aint3[0]) * d13), (int)Math.round(aint3[1] + (aint4[1] - aint3[1]) * d13)};
      }

      d12 -= d5;

      for (int k = i + 1; k + 1 < pts.size(); k++) {
         int[] aint5 = pts.get(k);
         int[] aint2 = pts.get(k + 1);
         double d14 = Math.hypot(aint2[0] - aint5[0], aint2[1] - aint5[1]);
         if (d14 >= d12) {
            double d15 = d14 < 0.5 ? 1.0 : d12 / d14;
            return new int[]{(int)Math.round(aint5[0] + (aint2[0] - aint5[0]) * d15), (int)Math.round(aint5[1] + (aint2[1] - aint5[1]) * d15)};
         }

         d12 -= d14;
      }

      return pts.get(pts.size() - 1);
   }

   private static MapDraw.Visit worldVisit(MapData.Block b, int floorIn, int floorOut) {
      MapDraw.Visit mapdraw$visit = new MapDraw.Visit();
      mapdraw$visit.b = b;
      mapdraw$visit.cells = WORLD;
      mapdraw$visit.r = WORLD.of(b);
      mapdraw$visit.floorIn = floorIn;
      mapdraw$visit.floorOut = floorOut;
      return mapdraw$visit;
   }

   private static String[] posOf(RouteState.Step act) {
      return blank(act.fromPos) && blank(act.toPos)
         ? linkPos(act.fromId, act.fromFloor, act.toId, act.toFloor)
         : new String[]{act.fromPos == null ? "" : act.fromPos, act.toPos == null ? "" : act.toPos};
   }

   private static String[] linkPos(int fromId, int fromFloor, int toId, int toFloor) {
      for (MapData.Link mapdata$link : MapData.LINKS) {
         if (mapdata$link.fromId == fromId && mapdata$link.fromFloor == fromFloor && mapdata$link.toId == toId && mapdata$link.toFloor == toFloor) {
            return new String[]{mapdata$link.fromPos, mapdata$link.toPos};
         }

         if (mapdata$link.toId == fromId && mapdata$link.toFloor == fromFloor && mapdata$link.fromId == toId && mapdata$link.fromFloor == toFloor) {
            return new String[]{mapdata$link.toPos, mapdata$link.fromPos};
         }
      }

      return new String[]{"", ""};
   }

   static void line(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
      int i = Math.abs(x1 - x0);
      int j = Math.abs(y1 - y0);
      int k = x0 < x1 ? 1 : -1;
      int l = y0 < y1 ? 1 : -1;
      int i1 = i - j;

      while (true) {
         g.fill(x0, y0, x0 + 1, y0 + 1, color);
         if (x0 == x1 && y0 == y1) {
            return;
         }

         int j1 = 2 * i1;
         if (j1 > -j) {
            i1 -= j;
            x0 += k;
         }

         if (j1 < i) {
            i1 += i;
            y0 += l;
         }
      }
   }

   @Environment(EnvType.CLIENT)
   public interface Cells {
      int[] of(MapData.Block var1);

      int[] px(double var1, double var3);
   }

   @Environment(EnvType.CLIENT)
   private static final class Visit {
      MapData.Block b;
      MapDraw.Cells cells;
      int[] r;
      int floorIn;
      int floorOut;
      String via = "";
      String flightPos = "";
      double[] inC;
      double[] outC;
      int[] in;
      int[] out;
      boolean cur;
      boolean goal;
      boolean done;
      boolean flightDone;
      int flightStep = -1;
      boolean shared;
      int lane;
      int laneCount;
      int split;
      int[] hub;
      final List<int[]> pts = new ArrayList<>();

      int floorOf(int seg) {
         return seg < this.split ? this.floorIn : this.floorOut;
      }
   }
}
