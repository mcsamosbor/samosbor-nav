package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public final class HudMap {
   private static final int YOU = -1;

   private HudMap() {
   }

   public static void render(GuiGraphicsExtractor g, Font font, LocalPlayer p, int sw, int sh) {
      if (GridConfig.mapOn && MapData.ready && !MapData.BLOCKS.isEmpty()) {
         try {
            renderMap(g, font, p, sw, sh);
         } catch (RuntimeException runtimeexception) {
            NavIo.warnOnce("hudmap", "сбой мини-карты", runtimeexception);
         }
      }
   }

   private static void renderMap(GuiGraphicsExtractor g, Font font, LocalPlayer p, int sw, int sh) {
      int i = GridConfig.winSize();
      int j = 8;
      int k;
      int l;
      switch (Math.floorMod(GridConfig.mapCorner, 4)) {
         case 0:
            k = j;
            l = j;
            break;
         case 1:
            k = sw - j - i;
            l = j;
            break;
         case 2:
            k = sw - j - i;
            l = sh - 70 - i;
            break;
         default:
            k = j;
            l = sh - 70 - i;
      }

      WorldGuess.Hit worldguess$hit = WorldGuess.guess(p.getX(), p.getY(), p.getZ());
      int i1 = WorldGuess.worldLayer(p.getY());
      MapData.Block mapdata$block = worldguess$hit != null ? worldguess$hit.block : MapData.byId(NavApp.fromId);
      Ui.glass(g, k, l, i, i, Ui.alpha(-8760296, 0.85F));
      int j1 = 16;
      int k1 = l + j1 + 2;
      g.fill(k + j1 + 1, k1, k + j1 + 4, k1 + 9, mapdata$block != null ? -2057678 : -10857144);
      String s = mapdata$block != null ? mapdata$block.name + " · " + WorldGuess.floorLabel(mapdata$block, p.getY()) : "карта";
      int l1 = font.width("С") + 6;
      int i2 = Math.max(24, i - j1 * 2 - 8 - l1);
      g.enableScissor(k + j1 + 1, l + j1 + 1, k + i - j1 - 1, l + j1 + 13);

      try {
         drawHalo(g, font, s, k + j1 + 6, k1, i2, 9, mapdata$block != null ? -1 : -7699600, 0.04F);
         g.text(font, "С", k + i - j1 - l1 + 3, k1, -8760296, false);
      } finally {
         g.disableScissor();
      }

      Ui.hLine(g, k + j1, l + j1 + 12, i - j1 * 2, Ui.alpha(-11909832, 0.9F));
      int innerX = k + j1;
      int innerY = l + j1 + 15;
      int innerW = i - j1 * 2;
      int innerH = Math.max(8, i - j1 - (innerY - l));
      double midX = innerX + innerW / 2.0;
      double midY = innerY + innerH / 2.0;
      Ui.well(g, innerX - 1, innerY - 1, innerW + 2, innerH + 2, false);
      g.enableScissor(innerX, innerY, innerX + innerW, innerY + innerH);

      try {
         g.fill(innerX, innerY, innerX + innerW, innerY + innerH, -16316144);
         SiteBlock.setClip(innerX, innerY, innerX + innerW, innerY + innerH);
         boolean flag = ZoneEditor.on;
         double d2 = flag ? 2.2 : GridConfig.hudZoom;
         double d3;
         double d4;
         if (flag) {
            d3 = midX - p.getX() * d2;
            d4 = midY - p.getZ() * d2;
         } else {
            double d5 = mapdata$block != null ? mapdata$block.positionX + (mapdata$block.vertical() ? 0.5 : 1.0) : 0.0;
            double d6 = mapdata$block != null ? -mapdata$block.positionY + (mapdata$block.vertical() ? 1.0 : 0.5) : 0.0;
            d3 = midX - d5 * d2;
            d4 = midY - d6 * d2;
            SiteBlock.setView(d2, d3, d4);
         }

         int j4 = MapDraw.destId();
         int j3 = MapDraw.nextId();
         int k4 = worldguess$hit != null ? worldguess$hit.localFloor : NavApp.fromFloor;
         int k3 = mapdata$block != null ? mapdata$block.id : -1;
         int l3 = walkTo();
         HashSet<Integer> hashset = exitsFrom(k3, k4);
         int i4 = pulseGreen();
         int[] aint = null;
         MapData.Block mapdata$block1 = null;
         ArrayList<int[]> arraylist = new ArrayList<>();
         ArrayList<MapData.Block> arraylist1 = new ArrayList<>();

         for (MapData.Block mapdata$block2 : MapData.BLOCKS) {
            if (mapdata$block2.visibleOn(i1)) {
               int[] aint1 = flag ? rectWorld(mapdata$block2, d2, d3, d4) : rect(mapdata$block2, d2, d3, d4);
               if (aint1[2] >= innerX && aint1[0] <= innerX + innerW && aint1[3] >= innerY && aint1[1] <= innerY + innerH) {
                  boolean flag1 = k3 != -1 && mapdata$block2.id == k3;
                  boolean flag2 = j4 > 0 && mapdata$block2.id == j4;
                  boolean flag3 = j3 > 0 && mapdata$block2.id == j3 && !flag1;
                  BlockMarks.paintCell(g, font, mapdata$block2, aint1, i1, flag1, flag2, flag3, true);
                  if (!flag1) {
                     if (mapdata$block2.id == l3) {
                        aint = aint1;
                        mapdata$block1 = mapdata$block2;
                     } else if (hashset.contains(mapdata$block2.id)) {
                        arraylist.add(aint1);
                        arraylist1.add(mapdata$block2);
                     }
                  }
               }
            }
         }

         for (int l4 = 0; l4 < arraylist.size(); l4++) {
            outline(g, arraylist.get(l4), walkEdge(arraylist1.get(l4), 1851125898));
         }

         if (aint != null && mapdata$block1 != null) {
            outline(g, aint, walkEdge(mapdata$block1, i4));
         }

         if (!flag) {
            int i5 = Integer.MIN_VALUE;
            int j5 = Integer.MIN_VALUE;
            int k5 = mapdata$block != null ? mapdata$block.id : -1;
            if (mapdata$block != null) {
               int[] aint3 = youPx(mapdata$block, p, d2, d3, d4);
               i5 = aint3[0];
               j5 = aint3[1];
            }

            MapDraw.route(g, new Geom.Grid(d2, d3, d4), font, NavApp.current, i1, true, true, true, -1, Integer.MIN_VALUE, i5, j5, k5, k4);
         }

         SiteBlock.flushLabels();
         NearbyPlayers.drawHud(g, flag, d2, d3, d4, i1, p);
         if (mapdata$block != null) {
            if (flag) {
               you(g, (int)Math.round(midX), (int)Math.round(midY), p.getYRot());
            } else {
               int[] aint2 = youPx(mapdata$block, p, d2, d3, d4);
               you(g, aint2[0], aint2[1], p.getYRot());
            }
         }
      } finally {
         SiteBlock.clearView();
         g.disableScissor();
      }

      if (GridConfig.crtOn) {
         Skin.scan(g, innerX, innerY, innerW, innerH);
      }

      Ui.vignette(g, innerX, innerY, innerW, innerH, 10, 64);
      Ui.corners(g, innerX, innerY, innerW, innerH, 5, Ui.alpha(-8760296, 0.9F));
   }

   private static int[] youPx(MapData.Block here, LocalPlayer p, double zoom, double offX, double offY) {
      boolean flag = here.vertical();
      double d0 = (p.getX() - WorldGuess.xMinD(here)) / Math.max(1.0, WorldGuess.xSpanD(here));
      double d1 = (p.getZ() - WorldGuess.zMinD(here)) / Math.max(1.0, WorldGuess.zSpanD(here));
      d0 = Math.min(1.0, Math.max(0.0, d0));
      d1 = Math.min(1.0, Math.max(0.0, d1));
      double d2 = flag ? 1.0 : 2.0;
      double d3 = flag ? 2.0 : 1.0;
      return new int[]{(int)Math.round(offX + (here.positionX + d0 * d2) * zoom), (int)Math.round(offY + (-here.positionY + d1 * d3) * zoom)};
   }

   private static void you(GuiGraphicsExtractor g, int px, int py, float yaw) {
      Skin.you(g, px, py, Math.toRadians(yaw), -2057678, false);
   }

   private static int walkTo() {
      RouteState.Step routestate$step = RouteState.action();
      return routestate$step != null && "transition".equals(routestate$step.kind) ? routestate$step.toId : -1;
   }

   private static HashSet<Integer> exitsFrom(int fromId, int floor) {
      HashSet<Integer> hashset = new HashSet<>();
      if (fromId < 0) {
         return hashset;
      }

      MapData.Block mapdata$block = MapData.byId(fromId);
      int i = mapdata$block == null ? floor : mapdata$block.displayNumber(floor);

      for (MapData.Link mapdata$link : MapData.LINKS) {
         if (mapdata$link.fromId == fromId && (mapdata$link.fromFloor == floor || mapdata$link.fromFloor == i)) {
            hashset.add(mapdata$link.toId);
         }

         if (mapdata$link.toId == fromId && (mapdata$link.toFloor == floor || mapdata$link.toFloor == i)) {
            hashset.add(mapdata$link.fromId);
         }
      }

      return hashset;
   }

   private static int pulseGreen() {
      double d0 = System.currentTimeMillis() % 1200L / 1200.0;
      double d1 = 0.5 + 0.5 * Math.sin(d0 * Math.PI * 2.0);
      int i = (int)(88.0 + 52.0 * d1);
      return i << 24 | 5632138;
   }

   private static int walkEdge(MapData.Block b, int green) {
      return b.type != null && !"residential".equals(b.type) && !b.isPipe ? Ui.mix(green, Style.cell(b), 0.28F) : green;
   }

   private static void outline(GuiGraphicsExtractor g, int[] r, int c) {
      if (r[2] - r[0] >= 3 && r[3] - r[1] >= 3) {
         int i = r[0];
         int j = r[1];
         int k = r[2];
         int l = r[3];
         g.fill(i, j, k, j + 1, c);
         g.fill(i, l - 1, k, l, c);
         g.fill(i, j, i + 1, l, c);
         g.fill(k - 1, j, k, l, c);
      }
   }

   static void label(GuiGraphicsExtractor g, Font font, MapData.Block b, int[] r, int layer) {
      int i = r[2] - r[0];
      int j = r[3] - r[1];
      if (i >= 6 && j >= 6) {
         int k = Math.max(1, Math.min(4, Math.min(i, j) / 8));
         int l = Math.max(2, i - k * 2);
         int i1 = Math.min(b.maxSlot(), Math.max(b.minSlot(), layer - b.layer));
         boolean flag = j >= 18;
         int j1 = r[0] + k;
         int k1 = r[1] + k;
         drawScaled(g, font, b.name, j1, k1, l, flag ? Math.max(7, j / 2 - k) : j - k * 2, -15724528);
         if (flag) {
            drawScaled(g, font, b.displayFloor(i1), j1, r[1] + j / 2, l, Math.max(6, j / 2 - k), -14671840);
         }
      }
   }

   static void drawScaled(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxW, int maxH, int color) {
      if (s != null && !s.isEmpty() && maxW >= 2 && maxH >= 2) {
         int i = Math.max(1, font.width(s));
         int j = Math.max(1, 9);
         float f = Math.min(1.0F, Math.min((float)maxW / i, (float)maxH / j));
         if (!(f < 0.04F)) {
            Matrix3x2fStack matrix3x2fstack = g.pose();
            matrix3x2fstack.pushMatrix();
            matrix3x2fstack.translate(x, y);
            matrix3x2fstack.scale(f, f);
            g.text(font, s, 0, 0, color, false);
            matrix3x2fstack.popMatrix();
         }
      }
   }

   private static int[] rect(MapData.Block b, double zoom, double offX, double offY) {
      return Geom.Grid.rect(b, zoom, offX, offY);
   }

   private static int[] rectWorld(MapData.Block b, double zoom, double offX, double offY) {
      int i = (int)Math.round(WorldGuess.xMinD(b) * zoom + offX);
      int j = (int)Math.round(WorldGuess.zMinD(b) * zoom + offY);
      int k = (int)Math.max(4.0, WorldGuess.xSpanD(b) * zoom);
      int l = (int)Math.max(4.0, WorldGuess.zSpanD(b) * zoom);
      return gap(i, j, k, l);
   }

   private static int[] gap(int sx, int sy, int w, int h) {
      if (w > 2) {
         w--;
      }

      if (h > 2) {
         h--;
      }

      return new int[]{sx, sy, sx + w, sy + h};
   }

   static void drawHalo(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxW, int maxH, int color, float min) {
      if (s != null && !s.isEmpty() && maxW >= 2 && maxH >= 2) {
         int i = Math.max(1, font.width(s));
         int j = Math.max(1, 9);
         float f = Math.min(1.0F, Math.min((float)maxW / i, (float)maxH / j));
         if (!(f < min)) {
            float f1 = i * f;
            float f2 = j * f;
            Matrix3x2fStack matrix3x2fstack = g.pose();
            matrix3x2fstack.pushMatrix();
            matrix3x2fstack.translate(x + (maxW - f1) * 0.5F, y + (maxH - f2) * 0.5F);
            matrix3x2fstack.scale(f, f);
            int k = -535818224;
            g.text(font, s, -1, 0, k, false);
            g.text(font, s, 1, 0, k, false);
            g.text(font, s, 0, -1, k, false);
            g.text(font, s, 0, 1, k, false);
            g.text(font, s, 0, 0, color, false);
            matrix3x2fstack.popMatrix();
         }
      }
   }
}
