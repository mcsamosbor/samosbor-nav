package ru.samosbor.nav;

import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class ZoneEditor {
   public static final int W = 1;
   public static final int E = 2;
   public static final int N = 4;
   public static final int S = 8;
   private static final double EDGE = 1.8;
   private static final double MIN_CELL = 8.0;
   private static final double MAX_CELL = 96.0;
   private static final double STEP = 0.25;
   private static final double STEP_FINE = 0.05;
   private static int saveIn;
   public static boolean on;
   public static String hover;
   public static int hoverEdge;
   public static String dragging;
   public static boolean dragGrid;
   public static boolean dragResize;
   public static int dragEdge;
   private static double startX0;
   private static double startZ0;
   private static double startHitX;
   private static double startHitZ;
   private static boolean dirty;

   private ZoneEditor() {
   }

   public static String toggle() {
      if (on) {
         on = false;
         finish(true);
         hover = null;
         hoverEdge = 0;
         persist();
         return "зоны выкл, сетка сохранена";
      } else {
         on = true;
         hover = null;
         hoverEdge = 0;
         return "сетка корпусов: край — сдвиг, Shift+край — размер, /sbzones выкл";
      }
   }

   public static boolean onAttack(Minecraft mc, LocalPlayer p, int clicks) {
      if (on && p != null && mc.gui.screen() == null) {
         if (clicks != 0) {
            begin(p);
         } else if (dragging != null) {
            move(p);
         }

         return true;
      } else {
         return false;
      }
   }

   public static void tick(Minecraft mc) {
      LocalPlayer localplayer = mc.player;
      if (localplayer == null) {
         finish(false);
      } else if (!on) {
         finish(true);
         hover = null;
         hoverEdge = 0;
      } else {
         pick(localplayer);
         if (dragging != null && !mc.options.keyAttack.isDown()) {
            finish(true);
         }

         if (dirty && --saveIn <= 0) {
            persist();
         }

         emit(mc, localplayer);
      }
   }

   public static String resetLooked() {
      GridConfig.cell = 33.0;
      GridConfig.cellZ = 33.0;
      GridConfig.save();
      return "размер клеток сброшен: " + sizeHint();
   }

   public static String resetAll() {
      GridConfig.reset();
      return "сетка сброшена: " + GridConfig.summary();
   }

   public static String setPos(String rest) {
      rest = rest.replace('−', '-').replace(',', ' ').trim();
      String[] astring = rest.split("\\s+");
      if (astring.length < 2) {
         return "пример: /sbzones pos -28 -15";
      }

      try {
         GridConfig.x0 = Double.parseDouble(astring[0]);
         GridConfig.z0 = Double.parseDouble(astring[1]);
         GridConfig.save();
         dirty = true;
         persist();
         return "сдвиг X0=" + pretty(GridConfig.x0) + "  Z0=" + pretty(GridConfig.z0);
      } catch (NumberFormatException numberformatexception) {
         return "нужны два числа: X0 и Z0";
      }
   }

   public static String applyNums(Double x0, Double z0, Double cx, Double cz) {
      if (x0 != null) {
         GridConfig.x0 = x0;
      }

      if (z0 != null) {
         GridConfig.z0 = z0;
      }

      if (cx != null) {
         GridConfig.cell = clampCell(cx);
      }

      if (cz != null) {
         GridConfig.cellZ = clampCell(cz);
      }

      GridConfig.save();
      dirty = false;
      return "привязка карты сохранена";
   }

   public static String setSize(String rest) {
      rest = rest.replace('−', '-').replace('x', ' ').replace('х', ' ').replace('×', ' ').trim();
      String[] astring = rest.split("\\s+");
      if (astring.length >= 1 && !astring[0].isEmpty()) {
         try {
            double d0 = clampCell(Double.parseDouble(astring[0]));
            double d1 = astring.length >= 2 ? clampCell(Double.parseDouble(astring[1])) : d0;
            GridConfig.cell = d0;
            GridConfig.cellZ = d1;
            GridConfig.save();
            return "клетки " + sizeHint() + "  все блоки вместе";
         } catch (NumberFormatException numberformatexception) {
            return "нужны числа: /sbzones size 32 28";
         }
      } else {
         return "пример: /sbzones size 32   или /sbzones size 32 28";
      }
   }

   public static String sizeHint() {
      return pretty(GridConfig.cell) + "×" + pretty(GridConfig.cellZ);
   }

   public static String sizeHint(MapData.Block b) {
      return b == null ? sizeHint() : (int)Math.round(WorldGuess.xSpanD(b)) + "×" + (int)Math.round(WorldGuess.zSpanD(b));
   }

   private static void begin(LocalPlayer p) {
      if (hover != null) {
         Vec3 vec3 = planeHit(p);
         dragging = hover;
         dragEdge = hoverEdge;
         dragResize = p.isShiftKeyDown() && dragEdge != 0;
         dragGrid = !dragResize;
         startX0 = GridConfig.x0;
         startZ0 = GridConfig.z0;
         startHitX = vec3.x;
         startHitZ = vec3.z;
      }
   }

   private static void move(LocalPlayer p) {
      if (dragging != null) {
         Vec3 vec3 = planeHit(p);
         if (dragResize) {
            MapData.Block mapdata$block = MapData.byName(dragging);
            if (mapdata$block != null) {
               int i = mapdata$block.vertical() ? 1 : 2;
               int j = mapdata$block.vertical() ? 2 : 1;
               if ((dragEdge & 3) != 0) {
                  double d0 = (dragEdge & 2) != 0 ? mapdata$block.positionX + i : mapdata$block.positionX;
                  if (Math.abs(d0) >= 0.5) {
                     GridConfig.cell = clampCell((vec3.x - GridConfig.x0) / d0);
                  }
               } else if ((dragEdge & 12) != 0) {
                  double d3 = (dragEdge & 8) != 0 ? mapdata$block.positionY + 1 - j : mapdata$block.positionY + 1;
                  if (Math.abs(d3) >= 0.5) {
                     GridConfig.cellZ = clampCell((GridConfig.z0 - vec3.z) / d3);
                  }
               }

               dirty = true;
            }
         } else {
            double d1 = vec3.x - startHitX;
            double d2 = vec3.z - startHitZ;
            boolean flag = dragEdge == 0 || (dragEdge & 3) != 0;
            boolean flag1 = dragEdge == 0 || (dragEdge & 12) != 0;
            if (flag) {
               GridConfig.x0 = snap(startX0 + d1, 0.25);
            }

            if (flag1) {
               GridConfig.z0 = snap(startZ0 + d2, 0.25);
            }

            dirty = true;
         }
      }
   }

   private static void persist() {
      if (dirty) {
         GridConfig.save();
         dirty = false;
         saveIn = 40;
      }
   }

   private static void finish(boolean save) {
      if (save) {
         persist();
      }

      dragging = null;
      dragGrid = false;
      dragResize = false;
      dragEdge = 0;
   }

   private static void pick(LocalPlayer p) {
      if (dragging != null) {
         hover = dragging;
         hoverEdge = dragEdge;
      } else {
         Vec3 vec3 = p.getEyePosition(1.0F);
         Vec3 vec31 = p.getViewVector(1.0F);
         Vec3 vec32 = vec3.add(vec31.scale(96.0));
         int i = WorldGuess.worldLayer(p.getY());
         String s = null;
         double d0 = 96.0;
         Vec3 vec33 = null;

         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            if (mapdata$block.visibleOn(i)) {
               AABB aabb = box(mapdata$block, p.getY());
               if (!(aabb.distanceToSqr(p.position()) > 9216.0)) {
                  Optional<Vec3> optional = aabb.clip(vec3, vec32);
                  if (!optional.isEmpty()) {
                     double d1 = optional.get().distanceTo(vec3);
                     if (d1 < d0) {
                        d0 = d1;
                        s = mapdata$block.name;
                        vec33 = optional.get();
                     }
                  }
               }
            }
         }

         hover = s;
         hoverEdge = 0;
         if (s != null && vec33 != null) {
            MapData.Block mapdata$block1 = MapData.byName(s);
            if (mapdata$block1 != null) {
               hoverEdge = edgeAt(mapdata$block1, vec33);
            }
         }
      }
   }

   private static int edgeAt(MapData.Block b, Vec3 hit) {
      double d0 = WorldGuess.xMinD(b);
      double d1 = WorldGuess.zMinD(b);
      double d2 = WorldGuess.xMaxD(b);
      double d3 = WorldGuess.zMaxD(b);
      double d4 = hit.x - d0;
      double d5 = d2 - hit.x;
      double d6 = hit.z - d1;
      double d7 = d3 - hit.z;
      double d8 = 1.81;
      int i = 0;
      if (d4 <= 1.8 && d4 < d8) {
         d8 = d4;
         i = 1;
      }

      if (d5 <= 1.8 && d5 < d8) {
         d8 = d5;
         i = 2;
      }

      if (d6 <= 1.8 && d6 < d8) {
         d8 = d6;
         i = 4;
      }

      if (d7 <= 1.8 && d7 < d8) {
         i = 8;
      }

      return i;
   }

   private static void emit(Minecraft mc, LocalPlayer p) {
      if (MapData.ready && !MapData.BLOCKS.isEmpty()) {
         int i = WorldGuess.worldLayer(p.getY());
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(p.getX(), p.getY(), p.getZ());

         try (TemporaryCollection temporarycollection = mc.collectPerTickGizmos()) {
            for (MapData.Block mapdata$block : MapData.BLOCKS) {
               if (mapdata$block.visibleOn(i)) {
                  AABB aabb = box(mapdata$block, p.getY());
                  if (!(aabb.distanceToSqr(p.position()) > 12100.0)) {
                     boolean flag = worldguess$hit != null && mapdata$block.id == worldguess$hit.block.id;
                     boolean flag1 = mapdata$block.name.equals(hover);
                     int j = Style.TYPE_COL.getOrDefault(mapdata$block.type, -10066330) & 16777215;
                     int k = (!flag1 && !flag ? 48 : 102) << 24 | j;
                     int l = flag ? -1 : (flag1 ? -1511692 : -872415232 | j);
                     GizmoProperties gizmoproperties = Gizmos.cuboid(aabb, GizmoStyle.strokeAndFill(l, flag ? 6.0F : (flag1 ? 4.0F : 2.2F), k));
                     if (flag1 || flag) {
                        gizmoproperties.setAlwaysOnTop();
                     }

                     if (flag1 || flag) {
                        emitWalls(mapdata$block, p.getY(), flag);
                     }

                     if (flag1 && hoverEdge != 0) {
                        emitSide(mapdata$block, p.getY(), hoverEdge);
                     }

                     double d0 = (WorldGuess.xMinD(mapdata$block) + WorldGuess.xMaxD(mapdata$block)) / 2.0;
                     double d1 = (WorldGuess.zMinD(mapdata$block) + WorldGuess.zMaxD(mapdata$block)) / 2.0;
                     double d2 = p.getY() + (flag ? 1.8 : 1.2);
                     String s = flag ? mapdata$block.name + "  эт." + WorldGuess.floorLabel(mapdata$block, p.getY()) : mapdata$block.name;
                     GizmoProperties gizmoproperties1 = Gizmos.billboardText(
                        s, new Vec3(d0, d2, d1), net.minecraft.gizmos.TextGizmo.Style.whiteAndCentered().withScale(flag ? 1.35F : (flag1 ? 1.1F : 0.8F))
                     );
                     if (flag) {
                        gizmoproperties1.setAlwaysOnTop();
                     }
                  }
               }
            }

            Gizmos.point(p.position().add(0.0, 0.1, 0.0), -1, 0.35F).setAlwaysOnTop();
         } catch (Exception exception) {
         }
      }
   }

   private static void emitWalls(MapData.Block b, double y, boolean sel) {
      double d0 = WorldGuess.xMinD(b);
      double d1 = WorldGuess.zMinD(b);
      double d2 = WorldGuess.xMaxD(b);
      double d3 = WorldGuess.zMaxD(b);
      double d4 = y + 0.02;
      double d5 = y + WorldGuess.floorH();
      int i = sel ? -1996488705 : 1726541556;
      Gizmos.line(new Vec3(d0, d4, d1), new Vec3(d0, d5, d1), i, sel ? 4.0F : 2.5F);
      Gizmos.line(new Vec3(d2, d4, d1), new Vec3(d2, d5, d1), i, sel ? 4.0F : 2.5F);
      Gizmos.line(new Vec3(d0, d4, d3), new Vec3(d0, d5, d3), i, sel ? 4.0F : 2.5F);
      Gizmos.line(new Vec3(d2, d4, d3), new Vec3(d2, d5, d3), i, sel ? 4.0F : 2.5F);
      Gizmos.line(new Vec3(d0, d5, d1), new Vec3(d2, d5, d1), i, 2.0F);
      Gizmos.line(new Vec3(d2, d5, d1), new Vec3(d2, d5, d3), i, 2.0F);
      Gizmos.line(new Vec3(d2, d5, d3), new Vec3(d0, d5, d3), i, 2.0F);
      Gizmos.line(new Vec3(d0, d5, d3), new Vec3(d0, d5, d1), i, 2.0F);
   }

   private static void emitSide(MapData.Block b, double y, int edge) {
      double d0 = WorldGuess.xMinD(b);
      double d1 = WorldGuess.zMinD(b);
      double d2 = WorldGuess.xMaxD(b);
      double d3 = WorldGuess.zMaxD(b);
      double d4 = y + 0.24;
      Vec3 vec3;
      Vec3 vec31;
      if (edge == 1) {
         vec3 = new Vec3(d0, d4, d1);
         vec31 = new Vec3(d0, d4, d3);
      } else if (edge == 2) {
         vec3 = new Vec3(d2, d4, d1);
         vec31 = new Vec3(d2, d4, d3);
      } else if (edge == 4) {
         vec3 = new Vec3(d0, d4, d1);
         vec31 = new Vec3(d2, d4, d1);
      } else {
         if (edge != 8) {
            return;
         }

         vec3 = new Vec3(d0, d4, d3);
         vec31 = new Vec3(d2, d4, d3);
      }

      Gizmos.line(vec3, vec31, dragResize ? -11702 : -1, 6.0F).setAlwaysOnTop();
   }

   public static AABB box(MapData.Block b, double y) {
      double d0 = WorldGuess.xMinD(b);
      double d1 = WorldGuess.zMinD(b);
      double d2 = y + 0.02;
      return new AABB(d0 + 0.02, d2, d1 + 0.02, d0 + WorldGuess.xSpanD(b) - 0.02, d2 + 0.22, d1 + WorldGuess.zSpanD(b) - 0.02);
   }

   private static Vec3 planeHit(LocalPlayer p) {
      Vec3 vec3 = p.getEyePosition(1.0F);
      Vec3 vec31 = p.getViewVector(1.0F);
      double d0 = p.getY() + 0.05;
      double d1;
      if (Math.abs(vec31.y) < 0.08) {
         double d2 = Math.hypot(vec31.x, vec31.z);
         d1 = d2 < 1.0E-4 ? 8.0 : 8.0 / d2;
      } else {
         d1 = (d0 - vec3.y) / vec31.y;
      }

      if (d1 < 0.5) {
         d1 = 0.5;
      }

      d1 = Math.min(48.0, d1);
      return new Vec3(vec3.x + vec31.x * d1, d0, vec3.z + vec31.z * d1);
   }

   private static double snap(double v, double step) {
      return Math.round(v / step) * step;
   }

   private static double clampCell(double v) {
      return Math.max(8.0, Math.min(96.0, snap(v, 0.25)));
   }

   private static String pretty(double v) {
      return Math.abs(v - Math.round(v)) < 1.0E-6 ? String.valueOf((int)Math.round(v)) : String.format("%.1f", v);
   }
}
