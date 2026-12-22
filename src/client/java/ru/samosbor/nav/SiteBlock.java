package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class SiteBlock {
   private static final int FENCE = 0xFFC8BFA8;
   private static final int ON = -1;
   private static final int WALL = -9541020;
   private static final float BLOCKED = 0.35F;
   private static Geom.Grid view;
   private static int[] clip;
   private static final List<Runnable> LABELS = new ArrayList<>();

   private SiteBlock() {
   }

   public static void setView(double zoom, double mapX, double mapY) {
      view = zoom > 0.0 ? new Geom.Grid(zoom, mapX, mapY) : null;
      LABELS.clear();
   }

   public static void setClip(int x0, int y0, int x1, int y1) {
      clip = new int[]{x0, y0, x1, y1};
   }

   public static void clearView() {
      view = null;
      clip = null;
      LABELS.clear();
   }

   public static void flushLabels() {
      if (!LABELS.isEmpty()) {
         List<Runnable> list = new ArrayList<>(LABELS);
         LABELS.clear();

         for (Runnable runnable : list) {
            runnable.run();
         }
      }
   }

   private static boolean inClip(int x, int y, int w, int h) {
      return clip == null || x >= clip[0] && y >= clip[1] && x + w <= clip[2] && y + h <= clip[3];
   }

   public static Geom.Grid grid(MapData.Block b, int[] r) {
      return view != null ? view : Geom.Grid.fit(b, r);
   }

   public static int hallBand(double zoom, boolean hud) {
      if (hud) {
         return zoom < 28.0 ? 3 : 5;
      } else {
         return zoom < 26.0 ? 3 : (zoom < 46.0 ? 5 : 7);
      }
   }

   public static void draw(GuiGraphicsExtractor g, Font font, MapData.Block b, int[] r, int layer, boolean you, boolean dest, boolean next, boolean hud, String markType) {
      draw(g, font, b, r, layer, you, dest, next, hud, markType, null);
   }

   public static void draw(
      GuiGraphicsExtractor g,
      Font font,
      MapData.Block b,
      int[] r,
      int layer,
      boolean you,
      boolean dest,
      boolean next,
      boolean hud,
      String markType,
      Integer slotOverride
   ) {
      int i = r[2] - r[0];
      int j = r[3] - r[1];
      if (i >= 4 && j >= 4) {
         int k = slotOverride != null
            ? Math.min(b.maxSlot(), Math.max(b.minSlot(), slotOverride))
            : Math.min(b.maxSlot(), Math.max(b.minSlot(), layer - b.layer));
         boolean flag = b.id == NavApp.fromId;
         body(g, b, r, i, j);
         if (b.isPipe) {
            title(g, font, b.name, "", r[0] + 3, r[1] + 3, i - 6, j - 6, hud);
         } else {
            fit(g, font, b, r, k, hud);
         }

         if (flag && !you) {
            g.fill(r[0], r[1], r[2], r[3], 870357554);
            border(g, r, -8760296, 1);
         }

         if (dest) {
            border(g, r, -1522361, 1);
         } else if (!you && !flag && next) {
            corners(g, r, -3900856);
         }
      }
   }

   private static void body(GuiGraphicsExtractor g, MapData.Block b, int[] r, int w, int h) {
      int i = Style.cell(b);
      boolean flag = plain(b);
      int j = Ui.mix(-16316144, i, flag ? 0.22F : 0.46F);
      g.fill(r[0], r[1], r[2], r[3], j);
      Ui.box(g, r[0], r[1], w, h, Ui.alpha(i, flag ? 0.55F : 0.82F));
      int k = Math.max(flag ? 1 : 2, Math.min(3, Math.min(w, h) / 12));
      if (b.vertical()) {
         g.fill(r[0], r[1], r[0] + k, r[3], Ui.alpha(i, flag ? 0.5F : 0.88F));
      } else {
         g.fill(r[0], r[1], r[2], r[1] + k, Ui.alpha(i, flag ? 0.5F : 0.88F));
      }
   }

   private static boolean plain(MapData.Block b) {
      return b.type == null || "residential".equals(b.type) || b.isPipe;
   }

   private static void fit(GuiGraphicsExtractor g, Font font, MapData.Block b, int[] r, int slot, boolean hud) {
      int i = r[2] - r[0];
      int j = r[3] - r[1];
      int k = strip(i, j, b.vertical(), hud);
      if (k <= 0 && hud && Math.min(i, j) >= 8) {
         k = 5;
      }

      int[] aint;
      if (k <= 0) {
         aint = new int[]{r[0] + 3, r[1] + 3, r[2] - 3, r[3] - 3};
      } else if (b.vertical()) {
         aint = new int[]{r[0] + 3, r[1] + k + 3, r[2] - 3, r[3] - k - 3};
      } else {
         aint = new int[]{r[0] + k + 3, r[1] + 3, r[2] - k - 3, r[3] - 3};
      }

      tunnels(g, b, r, slot, hud);
      middle(g, b, r, slot, k, hud);
      boolean flag = flightOf(b, "middle_flight") != null;
      if (flag) {
         int l = (r[0] + r[2]) / 2;
         int i1 = (r[1] + r[3]) / 2;
         int j1 = hud ? 12 : 18;
         switch (b.direction == null ? "up" : b.direction) {
            case "right":
               if (l - 1 - aint[0] >= j1) {
                  aint[2] = l - 1;
               }
               break;
            case "left":
               if (aint[2] - (l + 1) >= j1) {
                  aint[0] = l + 1;
               }
               break;
            case "down":
               if (i1 - 1 - aint[1] >= j1) {
                  aint[3] = i1 - 1;
               }
               break;
            default:
               if (aint[3] - (i1 + 1) >= j1) {
                  aint[1] = i1 + 1;
               }
         }
      }

      if (k >= 3) {
         if (flag) {
            flightIcon(g, b, r, slot, "middle_flight", k, hud);
         } else {
            flightIcon(g, b, r, slot, "left_flight", k, hud);
            flightIcon(g, b, r, slot, "right_flight", k, hud);
         }
      }

      title(g, font, b.name, b.displayFloor(slot), aint[0], aint[1], aint[2] - aint[0], aint[3] - aint[1], hud, 0);
   }

   private static int strip(int w, int h, boolean vert, boolean hud) {
      int i = hud ? 8 : 22;
      if (Math.min(w, h) < i) {
         return 0;
      }

      int j = hud ? (vert ? 5 : 6) : (vert ? 14 : 18);
      int k = vert ? (h - j) / 2 : (w - j) / 2;
      int l = hud ? 5 : 8;
      if (k < l) {
         return 0;
      }

      int i1 = Math.round(Math.min(w, h) * (hud ? 0.44F : 0.34F));
      int j1 = hud ? 14 : 16;
      return Math.min(j1, Math.max(l, Math.min(i1, k)));
   }

   private static void title(GuiGraphicsExtractor g, Font font, String name, String floor, int x, int y, int w, int h, boolean hud) {
      title(g, font, name, floor, x, y, w, h, hud, 0);
   }

   private static void title(GuiGraphicsExtractor g, Font font, String name, String floor, int x, int y, int w, int h, boolean hud, int hole) {
      if (w >= 2 && h >= 2) {
         int i = Math.min(w, h) < 20 ? 1 : Math.max(2, Math.min(5, Math.min(w, h) / 8));
         int j = x + i;
         int k = y + i;
         int l = Math.max(1, w - i * 2);
         int i1 = Math.max(1, h - i * 2);
         boolean flag = floor != null && !floor.isEmpty();
         Runnable runnable = () -> {
            if (flag && hole > 0 && i1 >= hole + 16) {
               int k1 = (i1 - hole) / 2;
               label(g, font, name, j, k, l, k1, -1);
               label(g, font, floor, j, k + i1 - k1, l, k1, -1647420);
            } else if (flag && i1 >= 10) {
               int j1 = i1 >= 18 ? Math.min(i1 - 8, Math.max(8, i1 * 5 / 9)) : Math.max(6, i1 * 5 / 9);
               label(g, font, name, j, k, l, j1, -1);
               label(g, font, floor, j, k + j1, l, i1 - j1, -1647420);
            } else {
               label(g, font, name, j, k, l, i1, -1);
            }
         };
         Runnable runnable1 = hud ? runnable : () -> {
            g.enableScissor(j, k, j + l, k + i1);

            try {
               runnable.run();
            } finally {
               g.disableScissor();
            }
         };
         if (view != null) {
            LABELS.add(runnable1);
         } else {
            runnable1.run();
         }
      }
   }

   private static void label(GuiGraphicsExtractor g, Font font, String s, int x, int y, int w, int h, int color) {
      if (s != null && !s.isEmpty() && w >= 2 && h >= 2) {
         int i = Math.max(1, font.width(s));
         float f = Math.min(1.0F, Math.min((float)w / i, h / 9.0F));
         float f1 = i * f;
         float f2 = 9.0F * f;
         int j = (int)Math.floor(x + (w - f1) * 0.5F) - 1;
         int k = (int)Math.floor(y + (h - f2) * 0.5F) - 1;
         if (inClip(j, k, (int)Math.ceil(f1) + 2, (int)Math.ceil(f2) + 2)) {
            HudMap.drawHalo(g, font, s, x, y, w, h, color, 0.04F);
         }
      }
   }

   private static void flightIcon(GuiGraphicsExtractor g, MapData.Block b, int[] r, int slot, String pos, int maxS, boolean hud) {
      MapData.Flight mapdata$flight = flightOf(b, pos);
      if (mapdata$flight != null) {
         boolean flag = !b.flightBlocked(slot, mapdata$flight.pos);
         int i = flag ? -1 : Ui.alpha(-1, 0.35F);
         boolean flag1 = b.vertical();
         int j = Math.min((r[2] - r[0]) / (flag1 ? 2 : 4), (r[3] - r[1]) / (flag1 ? 4 : 2));
         if (b.middleOnly || "middle_flight".equals(pos)) {
            j = Math.min(r[2] - r[0], r[3] - r[1]) / 2;
         }

         int k = hud ? 2 : 3;
         int l = Math.min(maxS, j - k * 2);
         if (l < 6) {
            k = 1;
            l = Math.min(maxS, j - 2);
         }

         if (l >= 4) {
            int[] aint = grid(b, r).px(Geom.flight(b, pos));
            boolean flag2 = mapdata$flight.shaft();
            int i1 = Math.min(l, (j - k * 2 - 2) / 2);
            if (flag2 && i1 >= (hud ? 5 : 7)) {
               boolean flag3 = !flag1;
               int j1 = flag3 ? aint[0] - i1 - 1 : aint[0] - i1 / 2;
               int k1 = flag3 ? aint[1] - i1 / 2 : aint[1] - i1 - 1;
               int l1 = flag3 ? aint[0] + 1 : j1;
               int i2 = flag3 ? k1 : aint[1] + 1;
               drawIcon(g, "elevator", inset(j1, r[0], r[2], i1, k), inset(k1, r[1], r[3], i1, k), i1, i, hud, flag);
               drawIcon(g, "ladder", inset(l1, r[0], r[2], i1, k), inset(i2, r[1], r[3], i1, k), i1, i, hud, flag);
            } else {
               drawIcon(g, iconOf(mapdata$flight.type), inset(aint[0] - l / 2, r[0], r[2], l, k), inset(aint[1] - l / 2, r[1], r[3], l, k), l, i, hud, flag);
            }
         }
      }
   }

   private static int inset(int v, int lo, int hi, int s, int pad) {
      return Math.max(lo + pad, Math.min(hi - pad - s, v));
   }

   private static void tunnels(GuiGraphicsExtractor g, MapData.Block b, int[] r, int slot, boolean hud) {
      int i = r[2] - r[0];
      int j = r[3] - r[1];
      if (Math.min(i, j) >= (hud ? 10 : 18)) {
         Geom.Grid geom$grid = grid(b, r);
         int k = hallBand(geom$grid.zoom, hud);
         int l = k / 2;
         int i1 = hallCol(b);
         int j1 = hud ? 2 : 3;
         int k1 = 2;
         int l1 = 1;
         List<MapData.Door> list = MapData.doors(b, slot);
         int[] aint = geom$grid.px(Geom.onSpine(b, Geom.center(b)));
         if (b.vertical()) {
            boolean flag = MapData.doorOn(b, slot, "up");
            boolean flag1 = MapData.doorOn(b, slot, "down");
            int i2 = aint[0] - l;
            int j2 = i2 + k;
            int k2 = flag ? r[1] - l1 : r[1] + k1;
            int l2 = flag1 ? r[3] + l1 : r[3] - k1;
            if (l2 > k2) {
               g.fill(i2, k2, j2, l2, i1);
            }

            for (MapData.Door mapdata$door : list) {
               if ("left".equals(mapdata$door.side) || "right".equals(mapdata$door.side)) {
                  int i3 = clamp(geom$grid.px(mapdata$door.cell)[1] - l, r[1], r[3] - k);
                  if ("left".equals(mapdata$door.side)) {
                     g.fill(r[0] - l1, i3, j2, i3 + k, i1);
                  } else {
                     g.fill(i2, i3, r[2] + l1, i3 + k, i1);
                  }
               }
            }

            if (!flag) {
               g.fill(i2, k2, j2, k2 + j1, -9541020);
            }

            if (!flag1) {
               g.fill(i2, l2 - j1, j2, l2, -9541020);
            }
         } else {
            boolean flag2 = MapData.doorOn(b, slot, "left");
            boolean flag3 = MapData.doorOn(b, slot, "right");
            int j3 = aint[1] - l;
            int k3 = j3 + k;
            int l3 = flag2 ? r[0] - l1 : r[0] + k1;
            int i4 = flag3 ? r[2] + l1 : r[2] - k1;
            if (i4 > l3) {
               g.fill(l3, j3, i4, k3, i1);
            }

            for (MapData.Door mapdata$door1 : list) {
               if ("up".equals(mapdata$door1.side) || "down".equals(mapdata$door1.side)) {
                  int j4 = clamp(geom$grid.px(mapdata$door1.cell)[0] - l, r[0], r[2] - k);
                  if ("up".equals(mapdata$door1.side)) {
                     g.fill(j4, r[1] - l1, j4 + k, k3, i1);
                  } else {
                     g.fill(j4, j3, j4 + k, r[3] + l1, i1);
                  }
               }
            }

            if (!flag2) {
               g.fill(l3, j3, l3 + j1, k3, -9541020);
            }

            if (!flag3) {
               g.fill(i4 - j1, j3, i4, k3, -9541020);
            }
         }
      }
   }

   /** Что стоит посреди коридора: перегородка, решётка с проходом или лестница. */
   private static void middle(GuiGraphicsExtractor g, MapData.Block b, int[] r, int slot, int icon, boolean hud) {
      boolean hole = "hole".equals(b.fence(slot));
      String stairs = b.hallStairs(slot) != null ? b.hallStairs(slot) : b.hallStairs(slot - 1);
      if (Math.min(r[2] - r[0], r[3] - r[1]) < (hud ? 10 : 18) || !hole && stairs == null && !"solid".equals(b.fence(slot))) {
         return;
      }

      Geom.Grid grid = grid(b, r);
      int band = hallBand(grid.zoom, hud);
      int[] c = grid.px(Geom.onSpine(b, Geom.center(b)));
      int t = hud ? 1 : 2;
      int from = (b.vertical() ? c[0] : c[1]) - band / 2 - 2;
      int to = from + band + 4;
      int gap = hole && stairs == null ? Math.max(3, band / 2) : 0;
      int middle = (from + to - gap) / 2;

      for (int[] part : gap == 0 ? new int[][]{{from, to}} : new int[][]{{from, middle}, {middle + gap, to}}) {
         if (b.vertical()) {
            g.fill(part[0], c[1] - t / 2, part[1], c[1] - t / 2 + t, FENCE);
         } else {
            g.fill(c[0] - t / 2, part[0], c[0] - t / 2 + t, part[1], FENCE);
         }
      }

      if (stairs != null && icon >= 4) {
         // Напротив значков обычных лестниц всегда свободно.
         double[] p = Geom.center(b);
         double[] q = Geom.middle(b);
         int[] at = grid.px(2.0 * p[0] - q[0], 2.0 * p[1] - q[1]);
         int s = Math.min(icon, hud ? 7 : 12);
         g.fill(at[0] - s / 2 - 1, at[1] - s / 2 - 1, at[0] - s / 2 + s + 1, at[1] - s / 2 + s + 1, Ui.mix(-16316144, Style.cell(b), 0.3F));
         drawIcon(g, "stairs", at[0] - s / 2, at[1] - s / 2, s, -1, hud, true);
      }
   }

   private static int hallCol(MapData.Block b) {
      int i = Style.cell(b);
      int j = Ui.mix(-16316144, i, plain(b) ? 0.22F : 0.34F);
      return Ui.mix(j, -1, 0.16F);
   }

   private static int clamp(int v, int lo, int hi) {
      return hi < lo ? lo : Math.max(lo, Math.min(hi, v));
   }

   private static void drawIcon(GuiGraphicsExtractor g, String name, int x, int y, int s, int col, boolean hud, boolean outline) {
      boolean flag = outline && (hud ? s >= 5 : s >= 18);
      SiteIcons.draw(g, name, x, y, s, col, flag);
   }

   static String iconOf(String type) {
      if ("elevator".equals(type)) {
         return "elevator";
      } else {
         return !"ladder".equals(type) && !"ladder_elevator".equals(type) ? "stairs" : "ladder";
      }
   }

   private static MapData.Flight flightOf(MapData.Block b, String pos) {
      for (MapData.Flight mapdata$flight : b.flights) {
         if (pos.equals(mapdata$flight.pos)) {
            return mapdata$flight;
         }
      }

      return null;
   }

   private static void border(GuiGraphicsExtractor g, int[] r, int c, int t) {
      g.fill(r[0], r[1], r[2], r[1] + t, c);
      g.fill(r[0], r[3] - t, r[2], r[3], c);
      g.fill(r[0], r[1], r[0] + t, r[3], c);
      g.fill(r[2] - t, r[1], r[2], r[3], c);
   }

   private static void corners(GuiGraphicsExtractor g, int[] r, int c) {
      int i = Math.max(3, Math.min(6, Math.min(r[2] - r[0], r[3] - r[1]) / 4));
      g.fill(r[0], r[1], r[0] + i, r[1] + 1, c);
      g.fill(r[0], r[1], r[0] + 1, r[1] + i, c);
      g.fill(r[2] - i, r[1], r[2], r[1] + 1, c);
      g.fill(r[2] - 1, r[1], r[2], r[1] + i, c);
      g.fill(r[0], r[3] - 1, r[0] + i, r[3], c);
      g.fill(r[0], r[3] - i, r[0] + 1, r[3], c);
      g.fill(r[2] - i, r[3] - 1, r[2], r[3], c);
      g.fill(r[2] - 1, r[3] - i, r[2], r[3], c);
   }
}
