package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Geom {
   private Geom() {
   }

   public static double x0(MapData.Block b) {
      return b.positionX;
   }

   public static double y0(MapData.Block b) {
      return -b.positionY;
   }

   public static double w(MapData.Block b) {
      return b.vertical() ? 1.0 : 2.0;
   }

   public static double h(MapData.Block b) {
      return b.vertical() ? 2.0 : 1.0;
   }

   public static double[] center(MapData.Block b) {
      return new double[]{x0(b) + w(b) / 2.0, y0(b) + h(b) / 2.0};
   }

   public static double[] middle(MapData.Block b) {
      double[] adouble = center(b);
      switch (b.direction == null ? "up" : b.direction) {
         case "right":
            adouble[0] += w(b) / 4.0;
            break;
         case "left":
            adouble[0] -= w(b) / 4.0;
            break;
         case "down":
            adouble[1] += h(b) / 4.0;
            break;
         default:
            adouble[1] -= h(b) / 4.0;
      }

      return adouble;
   }

   public static double spine(MapData.Block b) {
      return b.vertical() ? x0(b) + 0.5 : y0(b) + 0.5;
   }

   public static double[] onSpine(MapData.Block b, double[] p) {
      return b.vertical() ? new double[]{spine(b), clamp(p[1], y0(b), y0(b) + h(b))} : new double[]{clamp(p[0], x0(b), x0(b) + w(b)), spine(b)};
   }

   public static double along(MapData.Block b, double[] p) {
      if (p == null) {
         return 0.5;
      }

      double d0 = b.vertical() ? (p[1] - y0(b)) / h(b) : (p[0] - x0(b)) / w(b);
      return clamp(d0, 0.0, 1.0);
   }

   public static int[] doorHalf(MapData.Block b, String pos) {
      int[] aint = switch (pos == null ? "" : pos) {
         case "up_left" -> new int[]{1, 0};
         case "up_right" -> new int[]{3, 0};
         case "down_right" -> new int[]{3, 2};
         case "down_left" -> new int[]{1, 2};
         case "left" -> new int[]{0, 1};
         case "right" -> new int[]{4, 1};
         default -> null;
      };
      if (aint == null) {
         return null;
      }

      return switch (b != null && b.direction != null ? b.direction : "up") {
         case "right" -> new int[]{2 - aint[1], aint[0]};
         case "down" -> new int[]{4 - aint[0], 2 - aint[1]};
         case "left" -> new int[]{aint[1], 4 - aint[0]};
         default -> aint;
      };
   }

   public static double[] door(MapData.Block b, String pos) {
      int[] aint = doorHalf(b, pos);
      return aint == null ? null : new double[]{x0(b) + aint[0] / 2.0, y0(b) + aint[1] / 2.0};
   }

   public static boolean hallEnd(MapData.Block b, String side) {
      if (b != null && side != null) {
         return b.vertical() ? "up".equals(side) || "down".equals(side) : "left".equals(side) || "right".equals(side);
      } else {
         return false;
      }
   }

   public static double[] face(MapData.Block a, MapData.Block b) {
      if (a != null && b != null) {
         double d0 = x0(a);
         double d1 = d0 + w(a);
         double d2 = y0(a);
         double d3 = d2 + h(a);
         double d4 = x0(b);
         double d5 = d4 + w(b);
         double d6 = y0(b);
         double d7 = d6 + h(b);
         double d8 = Math.max(d0, d4);
         double d9 = Math.min(d1, d5);
         double d10 = Math.max(d2, d6);
         double d11 = Math.min(d3, d7);
         if (d11 > d10 && d4 >= d1) {
            return new double[]{d1, (d10 + d11) / 2.0};
         }

         if (d11 > d10 && d5 <= d0) {
            return new double[]{d0, (d10 + d11) / 2.0};
         }

         if (d9 > d8 && d6 >= d3) {
            return new double[]{(d8 + d9) / 2.0, d3};
         }

         if (d9 > d8 && d7 <= d2) {
            return new double[]{(d8 + d9) / 2.0, d2};
         }

         double[] adouble = center(a);
         double[] adouble1 = center(b);
         double d12 = adouble1[0] - adouble[0];
         double d13 = adouble1[1] - adouble[1];
         return Math.abs(d12) * h(a) >= Math.abs(d13) * w(a)
            ? new double[]{d12 >= 0.0 ? d1 : d0, clamp(adouble1[1], d2, d3)}
            : new double[]{clamp(adouble1[0], d0, d1), d13 >= 0.0 ? d3 : d2};
      } else {
         return center(a);
      }
   }

   public static boolean onBorder(MapData.Block b, double[] p) {
      if (b != null && p != null) {
         double d0 = 1.0E-6;
         boolean flag = p[0] >= x0(b) - d0 && p[0] <= x0(b) + w(b) + d0 && p[1] >= y0(b) - d0 && p[1] <= y0(b) + h(b) + d0;
         return flag && !sideOf(b, p).isEmpty();
      } else {
         return false;
      }
   }

   public static double[] shared(MapData.Block a, String posA, MapData.Block b, String posB) {
      double[] adouble = door(a, posA);
      double[] adouble1 = door(b, posB);
      if (adouble != null && adouble1 != null && adouble[0] == adouble1[0] && adouble[1] == adouble1[1]) {
         return adouble;
      } else {
         boolean flag = adouble != null && onBorder(b, adouble);
         boolean flag1 = adouble1 != null && onBorder(a, adouble1);
         if (flag && !flag1) {
            return adouble;
         } else if (flag1 && !flag) {
            return adouble1;
         } else {
            return flag ? adouble : face(a, b);
         }
      }
   }

   public static String sideOf(MapData.Block b, double[] p) {
      double d0 = 1.0E-6;
      if (Math.abs(p[1] - y0(b)) < d0) {
         return "up";
      } else if (Math.abs(p[1] - (y0(b) + h(b))) < d0) {
         return "down";
      } else if (Math.abs(p[0] - x0(b)) < d0) {
         return "left";
      } else {
         return Math.abs(p[0] - (x0(b) + w(b))) < d0 ? "right" : "";
      }
   }

   public static double[] flight(MapData.Block b, String pos) {
      if (b == null) {
         return new double[]{0.0, 0.0};
      } else if (MapData.HALL.equals(pos)) {
         return center(b);
      } else if (pos != null && !pos.isEmpty() && !pos.startsWith("middle") && !b.middleOnly) {
         int[] aint = flightCell(b.direction, pos.startsWith("left"));
         return new double[]{x0(b) + aint[0] * 0.5 + 0.25, y0(b) + aint[1] * 0.5 + 0.25};
      } else {
         return middle(b);
      }
   }

   /**
    * Площадка перед ступенями: куда вести игрока. {@link #flight} — место значка на карте, в мире там стена между
    * лестницей и соседней квартирой.
    */
   public static double[] landing(MapData.Block b, String pos) {
      if (pos == null || b.middleOnly || !pos.startsWith("left") && !pos.startsWith("right")) {
         return flight(b, pos);
      }

      double[] p = FloorRead.turn(b.direction == null ? "up" : b.direction, pos.startsWith("left") ? 4.5 : 61.5, 10.5);
      return new double[]{x0(b) + p[0] / 33.0, y0(b) + p[1] / 33.0};
   }

   /** Край лестницы посреди коридора: перед первой ступенью или за последней, уже этажом выше. */
   static double[] hallEdge(MapData.Block b, String side, boolean top) {
      double u = "left".equals(side) ? (top ? 30.5 : 40.5) : top ? 35.5 : 25.5;
      double[] p = FloorRead.turn(b.direction == null ? "up" : b.direction, u, 16.5);
      return new double[]{x0(b) + p[0] / 33.0, y0(b) + p[1] / 33.0};
   }

   /** Где вдоль коридора эта точка мира: 0 — левый торец, 66 — правый, как в {@link FloorRead}. */
   static double alongHall(MapData.Block b, double x, double z) {
      return inBlock(b, x, z)[0];
   }

   /** Где поперёк корпуса: лестницы до 12, коридор от 14 до 18, как в {@link FloorRead}. */
   static double acrossHall(MapData.Block b, double x, double z) {
      return inBlock(b, x, z)[1];
   }

   private static double[] inBlock(MapData.Block b, double x, double z) {
      return FloorRead.back(b.direction == null ? "up" : b.direction, x - WorldGuess.xMinD(b), z - WorldGuess.zMinD(b));
   }

   public static int[] flightCell(String dir, boolean left) {
      return switch (dir == null ? "up" : dir) {
         case "right" -> left ? new int[]{1, 0} : new int[]{1, 3};
         case "down" -> left ? new int[]{3, 1} : new int[]{0, 1};
         case "left" -> left ? new int[]{0, 3} : new int[]{0, 0};
         default -> left ? new int[]{0, 0} : new int[]{3, 0};
      };
   }

   public static double[] toWorld(double[] cell) {
      return new double[]{GridConfig.x0 + cell[0] * GridConfig.cell, GridConfig.z0 + (cell[1] - 1.0) * GridConfig.cellZ};
   }

   public static double[] fromWorldXZ(double x, double z) {
      return new double[]{(x - GridConfig.x0) / GridConfig.cell, (z - GridConfig.z0) / GridConfig.cellZ + 1.0};
   }

   public static double clamp(double v, double lo, double hi) {
      return hi < lo ? lo : Math.max(lo, Math.min(hi, v));
   }

   @Environment(EnvType.CLIENT)
   public static final class Grid implements MapDraw.Cells {
      public final double zoom;
      public final double offX;
      public final double offY;

      public Grid(double zoom, double offX, double offY) {
         this.zoom = zoom;
         this.offX = offX;
         this.offY = offY;
      }

      public static Geom.Grid fit(MapData.Block b, int[] r) {
         double d0 = (r[2] - r[0] + 1) / Geom.w(b);
         double d1 = (r[3] - r[1] + 1) / Geom.h(b);
         double d2 = Math.max(1.0, Math.min(d0, d1));
         return new Geom.Grid(d2, r[0] - Geom.x0(b) * d2, r[1] - Geom.y0(b) * d2);
      }

      @Override
      public int[] of(MapData.Block b) {
         return rect(b, this.zoom, this.offX, this.offY);
      }

      @Override
      public int[] px(double cx, double cy) {
         return new int[]{(int)Math.round(cx * this.zoom + this.offX), (int)Math.round(cy * this.zoom + this.offY)};
      }

      public int[] px(double[] p) {
         return this.px(p[0], p[1]);
      }

      public static int[] rect(MapData.Block b, double zoom, double offX, double offY) {
         int i = (int)Math.round(Geom.x0(b) * zoom + offX);
         int j = (int)Math.round(Geom.y0(b) * zoom + offY);
         int k = (int)Math.max(4.0, Geom.w(b) * zoom);
         int l = (int)Math.max(4.0, Geom.h(b) * zoom);
         if (k > 2) {
            k--;
         }

         if (l > 2) {
            l--;
         }

         return new int[]{i, j, i + k, j + l};
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class WorldGrid implements MapDraw.Cells {
      public static final int SCALE = 64;

      @Override
      public int[] of(MapData.Block b) {
         int[] aint = this.px(Geom.x0(b), Geom.y0(b));
         int[] aint1 = this.px(Geom.x0(b) + Geom.w(b), Geom.y0(b) + Geom.h(b));
         return new int[]{aint[0], aint[1], aint1[0], aint1[1]};
      }

      @Override
      public int[] px(double cx, double cy) {
         double[] adouble = Geom.toWorld(new double[]{cx, cy});
         return new int[]{(int)Math.round(adouble[0] * 64.0), (int)Math.round(adouble[1] * 64.0)};
      }

      public static double[] unscale(int[] p) {
         return new double[]{p[0] / 64.0, p[1] / 64.0};
      }
   }
}
