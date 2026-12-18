package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class WorldGuess {
   private static int lastId = Integer.MIN_VALUE;
   private static double cacheX = Double.NaN;
   private static double cacheY = Double.NaN;
   private static double cacheZ = Double.NaN;
   private static boolean cacheReady;
   private static int cacheVer = -1;
   private static int cacheGrid = -1;
   private static WorldGuess.Hit cacheHit;

   public static int floorH() {
      return GridConfig.floorH;
   }

   public static int y0() {
      return GridConfig.y0;
   }

   public static int layer0() {
      return GridConfig.layer0;
   }

   public static double cellX() {
      return GridConfig.cell;
   }

   public static double cellZ() {
      return GridConfig.cellZ;
   }

   public static int cell() {
      return Math.max(1, (int)Math.round(GridConfig.cell));
   }

   public static double x0() {
      return GridConfig.x0;
   }

   public static double z0() {
      return GridConfig.z0;
   }

   public static int slack() {
      return GridConfig.slack;
   }

   public static int stick() {
      return GridConfig.stick;
   }

   private WorldGuess() {
   }

   public static int worldLayer(double y) {
      return layer0() + Math.floorDiv((int)Math.floor(y) - y0(), floorH());
   }

   public static int localFloor(MapData.Block b, double y) {
      return worldLayer(y) - b.layer;
   }

   public static double xSpanD(MapData.Block b) {
      return b.vertical() ? cellX() : cellX() * 2.0;
   }

   public static double zSpanD(MapData.Block b) {
      return b.vertical() ? cellZ() * 2.0 : cellZ();
   }

   public static int xSpan(MapData.Block b) {
      return Math.max(1, (int)Math.round(xSpanD(b)));
   }

   public static int zSpan(MapData.Block b) {
      return Math.max(1, (int)Math.round(zSpanD(b)));
   }

   public static double zMinD(MapData.Block b) {
      return z0() - (b.positionY + 1) * cellZ();
   }

   public static double xMinD(MapData.Block b) {
      return x0() + b.positionX * cellX();
   }

   public static double zMaxD(MapData.Block b) {
      return zMinD(b) + zSpanD(b);
   }

   public static double xMaxD(MapData.Block b) {
      return xMinD(b) + xSpanD(b);
   }

   public static int zMin(MapData.Block b) {
      return (int)Math.floor(zMinD(b));
   }

   public static int zMax(MapData.Block b) {
      return zMin(b) + zSpan(b) - 1;
   }

   public static int xMin(MapData.Block b) {
      return (int)Math.floor(xMinD(b));
   }

   public static int xMax(MapData.Block b) {
      return xMin(b) + xSpan(b) - 1;
   }

   public static int slotOf(MapData.Block b, double y) {
      int i = worldLayer(y) - b.layer;
      return Math.min(b.maxSlot(), Math.max(b.minSlot(), i));
   }

   public static String floorLabel(MapData.Block b, double y) {
      return b.displayFloor(slotOf(b, y));
   }

   public static boolean contains(MapData.Block b, double x, double z) {
      return x >= xMinD(b) && x < xMaxD(b) && z >= zMinD(b) && z < zMaxD(b);
   }

   public static double distOut(MapData.Block b, double x, double z) {
      double d0 = 0.0;
      double d1 = 0.0;
      if (x < xMinD(b)) {
         d0 = xMinD(b) - x;
      } else if (x >= xMaxD(b)) {
         d0 = x - xMaxD(b);
      }

      if (z < zMinD(b)) {
         d1 = zMinD(b) - z;
      } else if (z >= zMaxD(b)) {
         d1 = z - zMaxD(b);
      }

      return Math.hypot(d0, d1);
   }

   private static int gridKey() {
      return (int)(
         Double.hashCode(GridConfig.x0) * 31L
            + Double.hashCode(GridConfig.z0) * 17L
            + Double.hashCode(GridConfig.cell) * 13L
            + Double.hashCode(GridConfig.cellZ) * 7L
            + GridConfig.y0 * 101L
            + GridConfig.layer0 * 103L
            + GridConfig.floorH * 107L
            + GridConfig.slack * 109L
            + GridConfig.stick * 113L
      );
   }

   public static WorldGuess.Hit guess(double x, double y, double z) {
      if (WorldDetect.outside()) {
         return null;
      }

      int i = MapData.version();
      int j = gridKey();
      if (x == cacheX && y == cacheY && z == cacheZ && cacheReady == MapData.ready && cacheVer == i && cacheGrid == j) {
         return cacheHit;
      }

      if (cacheVer != i) {
         lastId = Integer.MIN_VALUE;
      }

      cacheX = x;
      cacheY = y;
      cacheZ = z;
      cacheReady = MapData.ready;
      cacheVer = i;
      cacheGrid = j;
      cacheHit = guessFresh(x, y, z);
      return cacheHit;
   }

   private static WorldGuess.Hit guessFresh(double x, double y, double z) {
      if (MapData.ready && !MapData.BLOCKS.isEmpty()) {
         int i = worldLayer(y);
         MapData.Block mapdata$block = null;
         double d0 = Double.MAX_VALUE;

         for (MapData.Block mapdata$block1 : MapData.BLOCKS) {
            double d1 = distOut(mapdata$block1, x, z);
            if (!(d1 > slack())) {
               double d2 = (xMinD(mapdata$block1) + xMaxD(mapdata$block1)) / 2.0;
               double d3 = (zMinD(mapdata$block1) + zMaxD(mapdata$block1)) / 2.0;
               double d4 = (mapdata$block1.visibleOn(i) ? 0 : 1000000) + d1 * 1000.0 + Math.hypot(x - d2, z - d3);
               if (mapdata$block1.id == lastId) {
                  d4 -= stick();
               }

               if (d4 < d0) {
                  d0 = d4;
                  mapdata$block = mapdata$block1;
               }
            }
         }

         if (mapdata$block == null) {
            lastId = Integer.MIN_VALUE;
            return null;
         } else {
            lastId = mapdata$block.id;
            return new WorldGuess.Hit(mapdata$block, slotOf(mapdata$block, y), i);
         }
      } else {
         return null;
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Hit {
      public final MapData.Block block;
      public final int localFloor;
      public final int worldLayer;

      public Hit(MapData.Block block, int localFloor, int worldLayer) {
         this.block = block;
         this.localFloor = localFloor;
         this.worldLayer = worldLayer;
      }
   }
}
