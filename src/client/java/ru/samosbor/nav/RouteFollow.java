package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class RouteFollow {
   public static boolean enabled = true;
   private static int offTicks;
   private static int coolTicks;
   private static int lastIdx = -1;
   private static int seenStamp = -1;

   private RouteFollow() {
   }

   public static boolean waitingReroute() {
      return offTicks > 0;
   }

   public static void tick(Minecraft mc) {
      if (coolTicks > 0) {
         coolTicks--;
      }

      if (enabled && mc.player != null && mc.player.tickCount % 5 == 0) {
         if (RouteState.stamp() != seenStamp) {
            seenStamp = RouteState.stamp();
            lastIdx = -1;
            offTicks = 0;
         }

         if (NavApp.destKind.isEmpty()) {
            offTicks = 0;
         } else {
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            if (worldguess$hit != null) {
               if (RouteState.hasRoute()) {
                  int i = matchStep(worldguess$hit);
                  if (i < 0) {
                     i = stayOnClimb(worldguess$hit);
                  }

                  if (i >= 0 && NavApp.current != null && !NavApp.current.wall && Pathfinder.behindWall(RouteState.action(), worldguess$hit)) {
                     // Корпус и этаж верные, но до нужной двери отсюда не дойти: между ними перегородка.
                     i = -1;
                  }

                  if (i >= 0) {
                     offTicks = 0;
                     int j = lastIdx;
                     if (RouteState.jump(i) && i != lastIdx) {
                        RouteState.Step routestate$step = RouteState.current();
                        if (routestate$step != null && !"flight".equals(routestate$step.kind)) {
                           String s = BlockMarks.leftover(routestate$step, worldguess$hit);
                           if (s != null) {
                              hint(mc, s);
                           }
                        }
                     }

                     lastIdx = RouteState.index();
                     if (j >= 0 && lastIdx > j) {
                        RouteState.Step routestate$step1 = RouteState.current();
                        if (routestate$step1 != null && "arrive".equals(routestate$step1.kind)) {
                           Sfx.arrive();
                        } else {
                           Sfx.step();
                        }
                     }
                  } else if (coolTicks <= 0) {
                     offTicks++;
                     if (offTicks >= 2) {
                        offTicks = 0;
                        reroute(mc, worldguess$hit);
                     }
                  }
               } else if (coolTicks <= 0) {
                  reroute(mc, worldguess$hit);
               }
            }
         }
      }
   }

   private static int matchStep(WorldGuess.Hit hit) {
      int i = RouteState.index();
      int j = -1;
      int k = -1;

      for (int l = 0; l < RouteState.size(); l++) {
         int i1 = candidate(RouteState.step(l), l, hit);
         if (i1 >= 0) {
            if (i1 >= i) {
               if (j < 0 || i1 < j) {
                  j = i1;
               }
            } else if (i1 > k) {
               k = i1;
            }
         }
      }

      return j >= 0 ? j : k;
   }

   private static int candidate(RouteState.Step s, int i, WorldGuess.Hit hit) {
      if (s == null) {
         return -1;
      }

      int ix = hit.block.id;
      int j = hit.localFloor;
      if (ix != s.toId || j != s.toFloor || "flight".equals(s.kind) && ix == s.fromId && j == s.fromFloor) {
         if (ix == s.fromId && j == s.fromFloor) {
            return i;
         } else {
            return "flight".equals(s.kind) && ix == s.fromId && between(j, s.fromFloor, s.toFloor) ? i : -1;
         }
      } else {
         return i + 1 < RouteState.size() ? i + 1 : i;
      }
   }

   private static int stayOnClimb(WorldGuess.Hit hit) {
      RouteState.Step routestate$step = RouteState.action();
      if (routestate$step != null && "flight".equals(routestate$step.kind) && hit.block.id == routestate$step.fromId) {
         int i = RouteState.index();
         int j = -1;
         int k = -1;

         for (int l = 0; l < RouteState.size(); l++) {
            RouteState.Step routestate$step1 = RouteState.step(l);
            if (routestate$step1 != null
               && "flight".equals(routestate$step1.kind)
               && routestate$step1.fromId == routestate$step.fromId
               && routestate$step1.toFloor == routestate$step.toFloor) {
               if (l >= i) {
                  if (j < 0) {
                     j = l;
                  }
               } else {
                  k = l;
               }
            }
         }

         return j >= 0 ? j : (k >= 0 ? k : i);
      } else {
         return -1;
      }
   }

   private static boolean between(int f, int a, int b) {
      return f >= Math.min(a, b) && f <= Math.max(a, b);
   }

   private static void reroute(Minecraft mc, WorldGuess.Hit hit) {
      boolean flag = RouteState.hasRoute();
      coolTicks = 16;
      lastIdx = -1;
      NavApp.keepPlaceDest();
      NavApp.setFrom(hit.block, hit.localFloor, true);
      if (NavApp.current == null) {
         if (flag) {
            Sfx.deny();
         }

         hint(mc, "ты сошёл с маршрута, а нового пути отсюда нет");
      } else {
         if (flag) {
            Sfx.reroute();
         }

         MapData.Block mapdata$block = hit.block;
         hint(mc, "за мной · " + mapdata$block.name + " эт." + mapdata$block.displayFloor(hit.localFloor));
      }
   }

   private static void hint(Minecraft mc, String text) {
      LocalPlayer localplayer = mc.player;
      if (localplayer != null) {
         localplayer.sendOverlayMessage(Component.literal("§6навигатор §8· §7" + text));
      }
   }
}
