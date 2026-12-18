package ru.samosbor.nav;

import com.mojang.datafixers.util.Either;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.waypoints.TrackedWaypoint;

@Environment(EnvType.CLIENT)
public final class NearbyPlayers {
   private NearbyPlayers() {
   }

   public static void drawMap(GuiGraphicsExtractor g, Font font, double zoom, double mapX, double mapY, int layer, int mx, int my) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null && minecraft.player != null) {
         String s = null;
         int i = 0;
         int j = 0;
         int k = 0;
         Map<UUID, Integer> map = barColors(minecraft);
         int l = WorldGuess.worldLayer(minecraft.player.getY());

         for (Player player : minecraft.level.players()) {
            if (!skip(minecraft.player, player)) {
               double[] adouble = screen(player.getX(), player.getZ(), zoom, mapX, mapY);
               int i1 = (int)Math.round(adouble[0]);
               int j1 = (int)Math.round(adouble[1]);
               if (i1 >= -20 && j1 >= -20 && i1 <= 4000 && j1 <= 4000) {
                  int k1 = WorldGuess.worldLayer(player.getY());
                  int l1 = tint(player, map, k1 == layer);
                  mark(g, i1, j1, l1, 2, k1 - l);
                  if (font != null && Math.abs(mx - i1) <= 5 && Math.abs(my - j1) <= 5) {
                     s = player.getName().getString();
                     i = i1;
                     j = j1;
                     k = l1;
                  }
               }
            }
         }

         if (s != null) {
            tag(g, font, i, j, s, k);
         }
      }
   }

   public static void drawHud(GuiGraphicsExtractor g, boolean world, double zoom, double offX, double offY, int layer, LocalPlayer self) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null && self != null) {
         Map<UUID, Integer> map = barColors(minecraft);
         int i = WorldGuess.worldLayer(self.getY());

         for (Player player : minecraft.level.players()) {
            if (!skip(self, player)) {
               int j;
               int k;
               if (world) {
                  j = (int)Math.round(player.getX() * zoom + offX);
                  k = (int)Math.round(player.getZ() * zoom + offY);
               } else {
                  WorldGuess.Hit worldguess$hit = WorldGuess.guess(player.getX(), player.getY(), player.getZ());
                  if (worldguess$hit != null) {
                     int[] aint = cell(worldguess$hit.block, zoom, offX, offY);
                     double d0 = (player.getX() - WorldGuess.xMinD(worldguess$hit.block)) / Math.max(1.0, WorldGuess.xSpanD(worldguess$hit.block));
                     double d1 = (player.getZ() - WorldGuess.zMinD(worldguess$hit.block)) / Math.max(1.0, WorldGuess.zSpanD(worldguess$hit.block));
                     d0 = Math.min(1.0, Math.max(0.0, d0));
                     d1 = Math.min(1.0, Math.max(0.0, d1));
                     j = aint[0] + (int)Math.round((aint[2] - aint[0] - 1) * d0);
                     k = aint[1] + (int)Math.round((aint[3] - aint[1] - 1) * d1);
                  } else {
                     double[] adouble = screen(player.getX(), player.getZ(), zoom, offX, offY);
                     j = (int)Math.round(adouble[0]);
                     k = (int)Math.round(adouble[1]);
                  }
               }

               int l = WorldGuess.worldLayer(player.getY());
               mark(g, j, k, tint(player, map, l == layer), 1, l - i);
            }
         }
      }
   }

   private static boolean skip(LocalPlayer self, Player p) {
      return p == null || p == self || p.isRemoved() || self.getUUID().equals(p.getUUID());
   }

   static double[] screen(double wx, double wz, double zoom, double ox, double oy) {
      double d0 = (wx - GridConfig.x0) / Math.max(1.0E-6, GridConfig.cell);
      double d1 = (wz - GridConfig.z0) / Math.max(1.0E-6, GridConfig.cellZ) + 1.0;
      return new double[]{d0 * zoom + ox, d1 * zoom + oy};
   }

   private static int[] cell(MapData.Block b, double zoom, double offX, double offY) {
      boolean flag = b.vertical();
      int i = (int)Math.max(4.0, (flag ? 1 : 2) * zoom);
      int j = (int)Math.max(4.0, (flag ? 2 : 1) * zoom);
      int k = (int)Math.round(b.positionX * zoom + offX);
      int l = (int)Math.round(-b.positionY * zoom + offY);
      int i1 = i >= 16 && j >= 16 ? 1 : 0;
      return new int[]{k + i1, l + i1, k + i - i1, l + j - i1};
   }

   private static Map<UUID, Integer> barColors(Minecraft mc) {
      Map<UUID, Integer> map = new HashMap<>();
      ClientPacketListener clientpacketlistener = mc.getConnection();
      if (clientpacketlistener != null && mc.player != null) {
         clientpacketlistener.getWaypointManager().forEachWaypoint(mc.player, wp -> {
            int i = paint(wp);
            wp.id().ifLeft(id -> map.put(id, i));
            wp.id().ifRight(s -> {
               try {
                  map.put(UUID.fromString(s), i);
               } catch (IllegalArgumentException illegalargumentexception) {
               }
            });
         });
         return map;
      } else {
         return map;
      }
   }

   private static int paint(TrackedWaypoint wp) {
      return opaque(wp.icon().color.orElseGet(() -> fromId(wp.id())));
   }

   private static int fromId(Either<UUID, String> id) {
      return id.map(NearbyPlayers::fromHash, NearbyPlayers::fromHash);
   }

   private static int fromHash(UUID id) {
      return ARGB.setBrightness(ARGB.color(255, id.hashCode()), 0.9F);
   }

   private static int fromHash(String id) {
      return ARGB.setBrightness(ARGB.color(255, id.hashCode()), 0.9F);
   }

   private static int opaque(int argb) {
      return 0xFF000000 | argb & 16777215;
   }

   private static int tint(Player p, Map<UUID, Integer> bar, boolean onFloor) {
      Integer integer = bar.get(p.getUUID());
      int i = integer != null ? integer : opaque(fromHash(p.getUUID()));
      return onFloor ? i : Ui.alpha(i, 0.42F);
   }

   private static void mark(GuiGraphicsExtractor g, int x, int y, int color, int r, int dFloor) {
      dot(g, x, y, color, r);
      if (dFloor != 0) {
         chevron(g, x, y, color, r, dFloor > 0);
      }
   }

   private static void dot(GuiGraphicsExtractor g, int x, int y, int color, int r) {
      g.fill(x - r - 1, y - r - 1, x + r + 2, y + r + 2, -938866426);
      g.fill(x - r, y - r, x + r + 1, y + r + 1, color);
   }

   private static void chevron(GuiGraphicsExtractor g, int x, int y, int color, int r, boolean up) {
      int i = color;
      int j = -938866426;
      if (up) {
         int k = y - r - 5;
         g.fill(x - 2, k + 2, x + 3, k + 4, j);
         g.fill(x - 1, k + 1, x + 2, k + 2, j);
         g.fill(x, k, x + 1, k + 1, j);
         g.fill(x, k + 1, x + 1, k + 2, i);
         g.fill(x - 1, k + 2, x + 2, k + 3, i);
      } else {
         int l = y + r + 2;
         g.fill(x - 2, l, x + 3, l + 2, j);
         g.fill(x - 1, l + 2, x + 2, l + 3, j);
         g.fill(x, l + 3, x + 1, l + 4, j);
         g.fill(x - 1, l + 1, x + 2, l + 2, i);
         g.fill(x, l + 2, x + 1, l + 3, i);
      }
   }

   private static void tag(GuiGraphicsExtractor g, Font font, int x, int y, String name, int color) {
      String s = Ui.fit(font, name, 72);
      int i = font.width(s);
      int j = x + 6;
      int k = y - 8;
      g.fill(j - 2, k - 2, j + i + 2, k + 10, -938208756);
      g.text(font, s, j, k, color, false);
   }
}
