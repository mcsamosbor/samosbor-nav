package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

@Environment(EnvType.CLIENT)
public final class NavHud {
   private static final double NEAR = 7.0;
   public static boolean visible = true;

   private NavHud() {
   }

   public static void render(GuiGraphicsExtractor g, DeltaTracker ticks) {
      if (visible && !WorldDetect.outside()) {
         Minecraft minecraft = Minecraft.getInstance();
         LocalPlayer localplayer = minecraft.player;
         if (localplayer != null && !minecraft.gui.hud.isHidden() && minecraft.gui.screen() == null) {
            Font font = minecraft.font;
            int i = minecraft.getWindow().getGuiScaledWidth();
            int j = minecraft.getWindow().getGuiScaledHeight();
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
            RouteState.Step routestate$step = RouteState.action();
            boolean flag = routestate$step != null && "arrive".equals(routestate$step.kind);
            boolean flag1 = routestate$step != null && "flight".equals(routestate$step.kind);
            double[] adouble = flag ? null : MapDraw.worldAim(routestate$step, localplayer.getX(), localplayer.getZ());
            double d0 = -1.0;
            Double d1 = null;
            if (adouble != null && !flag1) {
               double d2 = adouble[0] - localplayer.getX();
               double d3 = adouble[1] - localplayer.getZ();
               d0 = Math.hypot(d2, d3);
               if (d0 > 0.4) {
                  d1 = Math.IEEEremainder(Math.toDegrees(Math.atan2(-d2, d3)) - localplayer.getYRot(), 360.0);
               }
            }

            double d5 = d0;
            if (routestate$step != null && "transition".equals(routestate$step.kind) && !flag1) {
               double[] adouble1 = MapDraw.worldDoor(routestate$step);
               if (adouble1 != null) {
                  d5 = Math.hypot(adouble1[0] - localplayer.getX(), adouble1[1] - localplayer.getZ());
               }
            }

            String s2 = mainLine(routestate$step, worldguess$hit);
            String s = cue(routestate$step, d5, d1);
            String s1 = warn();
            int k = 11;
            int l = 22;
            int i1 = 6;
            int j1 = 6;
            int k1 = Math.min(160, Math.max(88, i / 5));
            if (s != null) {
               s = clip(font, s, k1);
            }

            if (s1 != null) {
               s1 = clip(font, s1, k1);
            }

            int l1 = 0;
            if (s2 != null) {
               l1 = Math.max(l1, Math.min(font.width(s2), k1));
            }

            if (s != null) {
               l1 = Math.max(l1, font.width(s));
            }

            if (s1 != null) {
               l1 = Math.max(l1, font.width(s1));
            }

            if (l1 == 0 && s2 == null) {
               HudMap.render(g, font, localplayer, i, j);
            } else {
               int i2 = (s2 != null ? 1 : 0) + (s != null ? 1 : 0) + (s1 != null ? 1 : 0);
               boolean flag2 = flag1;
               float f = 0.0F;
               if (flag2 && routestate$step != null) {
                  int j2 = Math.max(1, Math.abs(routestate$step.toFloor - routestate$step.fromFloor));
                  int k2 = worldguess$hit != null && worldguess$hit.block.id == routestate$step.fromId ? worldguess$hit.localFloor : routestate$step.fromFloor;
                  f = 1.0F - (float)Math.abs(routestate$step.toFloor - k2) / j2;
               }

               int k7 = flag2 ? 6 : 0;
               int l7 = 4;
               int l2 = i2 * k;
               int i3 = Math.max(l, l2);
               int j3 = i1 + (s2 != null ? l + j1 : 0) + Math.max(l1, 36) + i1;
               int k3 = i1 + i3 + (k7 > 0 ? l7 + k7 : 0) + i1;
               int l3 = 8 + j3;
               int i4 = 8 + k3;
               int j4 = (i - l3) / 2;
               int k4 = j - 76 - i4;
               boolean flag3 = flag || d1 != null && Math.abs(d1) < 25.0;
               int l4 = s1 != null ? -5092814 : (flag3 ? -9790904 : -2057678);
               Ui.gadget(g, j4, k4, l3, i4, l4);
               int[] aint = Ui.gadgetWell(j4, k4, l3, i4);
               int i5 = aint[0];
               int j5 = aint[1];
               int k5 = aint[2];
               int l5 = aint[3];
               if (GridConfig.crtOn) {
                  Skin.scan(g, i5, j5, k5, l5);
               }

               int i6 = j5 + i1 + Math.max(0, (i3 - l) / 2);
               int j6 = j5 + i1 + Math.max(0, (i3 - l2) / 2);
               int k6 = i5 + i1;
               if (s2 != null) {
                  int l6 = i5 + i1;
                  int i7 = l6 + l / 2;
                  int j7 = i6 + l / 2;
                  Double d4 = d1;
                  RouteState.Step routestate$step1 = routestate$step;
                  drawAim(g, i7, j7, routestate$step1, d4, l4);
                  k6 = l6 + l + j1;
               }

               if (s2 != null) {
                  Ui.full(g, font, s2, k6, j6 + 1, k1, 9, -1);
                  j6 += k;
               }

               if (s != null) {
                  g.text(font, s, k6, j6 + 1, l4, false);
                  j6 += k;
               }

               if (s1 != null) {
                  g.text(font, s1, k6, j6 + 1, -5092814, false);
               }

               if (k7 > 0) {
                  Ui.gauge(g, i5 + i1, j5 + l5 - i1 - k7, k5 - i1 * 2, k7, f, l4);
               }

               HudMap.render(g, font, localplayer, i, j);
            }
         }
      }
   }

   private static String warn() {
      if (ZoneEditor.on) {
         return "правишь сетку корпусов";
      } else {
         return RouteFollow.waitingReroute() ? "ты сошёл с маршрута" : (Slime.ahead() ? I18n.get("samosbor-nav.slime.ahead") : null);
      }
   }

   private static String clip(Font font, String s, int maxW) {
      if (s == null) {
         return null;
      }

      String sx = Ui.fit(font, s, maxW);
      return sx.isEmpty() ? null : sx;
   }

   private static void drawAim(GuiGraphicsExtractor g, int cx, int cy, RouteState.Step act, Double rel, int accent) {
      boolean flag = act != null && "flight".equals(act.kind);
      if (flag) {
         String s = MapDraw.viaOf(act.sub);
         String s1 = "лифт".equals(s) ? "elevator" : ("шахта".equals(s) ? "ladder" : "stairs");
         int i = 16;
         SiteIcons.draw(g, s1, cx - i / 2, cy - i / 2, i, accent, false);
      } else {
         Skin.hudDial(g, cx, cy, rel, accent);
      }
   }

   private static String mainLine(RouteState.Step s, WorldGuess.Hit hit) {
      if (s == null) {
         return null;
      }

      MapData.Block mapdata$block = MapData.byId(s.toId);

      return switch (s.kind) {
         case "flight" -> {
            int i = hit != null && hit.block.id == s.fromId ? hit.localFloor : s.fromFloor;
            int j = Math.abs(s.toFloor - i);
            yield j <= 0 ? "переход" : (s.toFloor > i ? "вверх на " : "вниз на ") + j + " эт.";
         }
         case "transition" -> "в " + (mapdata$block != null ? mapdata$block.name : "?");
         case "arrive" -> "у цели";
         default -> s.title;
      };
   }

   private static String cue(RouteState.Step s, double dist, Double rel) {
      if (s == null) {
         return null;
      }

      if (!"flight".equals(s.kind)) {
         if (rel != null && !(dist < 7.0)) {
            return turn(rel);
         } else {
            return "transition".equals(s.kind) ? "в проход" : null;
         }
      } else {
         String sx = MapDraw.viaOf(s.sub);
         if ("лифт".equals(sx)) {
            MapData.Block mapdata$block = MapData.byId(s.fromId);
            String s1 = mapdata$block != null ? mapdata$block.displayFloor(s.toFloor) : String.valueOf(s.toFloor);
            return "в лифт, жми этаж " + s1;
         } else {
            return "шахта".equals(sx) ? "в шахту, по скобам" : MapData.HALL.equals(s.fromPos) ? "посреди коридора" : "на лестницу";
         }
      }
   }

   private static String turn(double rel) {
      double d0 = Math.abs(rel);
      if (d0 < 25.0) {
         return "прямо";
      } else if (d0 > 150.0) {
         return "развернись";
      } else if (d0 < 65.0) {
         return rel > 0.0 ? "чуть правее" : "чуть левее";
      } else {
         return rel > 0.0 ? "направо" : "налево";
      }
   }
}
