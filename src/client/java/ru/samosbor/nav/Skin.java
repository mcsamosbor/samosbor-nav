package ru.samosbor.nav;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

@Environment(EnvType.CLIENT)
public final class Skin {
   public static final int HOUSING = -14014694;
   public static final int HOUSING_HI = -12962520;
   public static final int HOUSING_LO = -15067120;
   private static final int BTN = -10858448;
   private static final int BTN_ON = -12963042;
   private static final int BTN_HI = -7701426;
   private static final int BTN_LO = -14015468;
   private static final int BTN_EDGE = -15724790;
   private static final Map<String, Identifier> IDS = new HashMap<>();

   private Skin() {
   }

   private static Identifier id(String name) {
      return IDS.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("samosbor-nav", "ui/" + n));
   }

   private static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h, int color) {
      if (w > 0 && h > 0) {
         g.blitSprite(RenderPipelines.GUI_TEXTURED, id(name), x, y, w, h, color);
      }
   }

   public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      sprite(g, "panel", x, y, w, h, -1);
   }

   public static void chassis(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      if (w > 0 && h > 0) {
         g.fill(x, y, x + w, y + h, -14014694);
         g.fill(x, y, x + w, y + 1, -12962520);
         g.fill(x, y, x + 1, y + h, -12962520);
         g.fill(x, y + h - 1, x + w, y + h, -15067120);
         g.fill(x + w - 1, y, x + w, y + h, -15067120);
      }
   }

   public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on) {
      if (w > 0 && h > 0) {
         g.fill(x, y, x + w, y + h, -15724790);
         if (w >= 3 && h >= 3) {
            int i = on ? -12963042 : -10858448;
            int j = on ? -14015468 : -7701426;
            int k = on ? -7701426 : -14015468;
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, i);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, j);
            g.fill(x + 1, y + 1, x + 2, y + h - 1, j);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, k);
            g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, k);
         }
      }
   }

   public static void led(GuiGraphicsExtractor g, int x, int y, int size, int color, boolean on) {
      int i = Math.max(6, size);
      if (!on) {
         sprite(g, "lamp_off", x, y, i, i, -1);
         int j1 = i / 2;
         g.fill(x + j1 - 1, y + j1 - 1, x + j1 + 1, y + j1 + 1, Ui.alpha(color, 0.2F));
      } else {
         int j = color >> 16 & 0xFF;
         int k = color >> 8 & 0xFF;
         int l = color & 0xFF;
         sprite(g, k <= j + 10 && l <= j + 10 ? "lamp_amber" : "lamp_green", x, y, i, i, -1);
         int i1 = Math.max(1, i / 4);
         if (i - i1 * 2 > 0) {
            g.fill(x + i1, y + i1, x + i - i1, y + i - i1, Ui.alpha(Ui.mix(color, -594212, 0.22F), 0.78F));
            if (i >= 8) {
               g.fill(x + i1, y + i1, x + i - i1 - 1, y + i1 + 1, Ui.alpha(-594212, 0.45F));
            }
         }
      }
   }

   public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      if (w > 0 && h > 0) {
         g.fill(x, y, x + w, y + h, -16316144);
         g.fill(x, y, x + w, y + 1, -16514302);
         g.fill(x, y, x + 1, y + h, -16514302);
         if (w >= 2 && h >= 2) {
            g.fill(x, y + h - 1, x + w, y + h, -14014689);
            g.fill(x + w - 1, y, x + w, y + h, -14014689);
         }
      }
   }

   public static void hazard(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      sprite(g, "hazard", x, y, w, h, -1);
   }

   public static void nameplate(GuiGraphicsExtractor g, Font font, String text, int x, int y) {
      int i = Ui.capsWidth(font, text, 1);
      int j = x - 5;
      int k = y - 3;
      int l = i + 20;
      int i1 = 14;
      g.fill(j, k, j + l, k + i1, -15067120);
      g.fill(j + 1, k + 1, j + l - 1, k + i1 - 1, -14738414);
      g.fill(j + 1, k + i1 - 2, j + l - 1, k + i1 - 1, -12962520);
      bolt(g, j + 3, k + 5);
      bolt(g, j + l - 6, k + 5);
      Ui.caps(g, font, text, x + 5, y, -2057678, 1);
   }

   public static int nameplateExtra() {
      return 20;
   }

   public static void counter(GuiGraphicsExtractor g, Font font, String text, int x, int y, int w, int h, float hoverK) {
      counter(g, font, text, x, y, w, h, hoverK, true);
   }

   public static void counter(GuiGraphicsExtractor g, Font font, String text, int x, int y, int w, int h, float hoverK, boolean enabled) {
      if (w > 0 && h > 0) {
         g.fill(x, y, x + w, y + h, -15724790);
         if (w >= 4 && h >= 4) {
            inset(g, x + 1, y + 1, w - 2, h - 2);
            String s = Ui.fit(font, text, w - 6);
            int i = enabled ? Ui.mix(-2057678, -594212, 0.25F * hoverK) : -10857144;
            g.text(font, s, x + (w - font.width(s)) / 2, Ui.labelY(y, h), i, false);
         }

         if (enabled && hoverK > 0.01F) {
            Ui.box(g, x, y, w, h, Ui.alpha(-2057678, 0.6F * hoverK));
         }
      }
   }

   public static void chevrons(GuiGraphicsExtractor g, int x, int cy, boolean live) {
      for (int i = 0; i < 3; i++) {
         float f = 0.0F;
         if (live) {
            float f1 = Ui.sweep(1200) * 4.0F - i;
            f = !(f1 >= 0.0F) || !(f1 < 1.5F) ? 0.0F : (f1 < 0.3F ? f1 / 0.3F : 1.0F - (f1 - 0.3F) / 1.2F);
         }

         int k = live ? Ui.mix(-8760296, Ui.mix(-2057678, -594212, 0.25F), f) : -10857144;
         int j = x + i * 5;
         g.fill(j, cy - 2, j + 1, cy - 1, k);
         g.fill(j + 1, cy - 1, j + 2, cy, k);
         g.fill(j + 2, cy, j + 3, cy + 1, k);
         g.fill(j + 1, cy + 1, j + 2, cy + 2, k);
         g.fill(j, cy + 2, j + 1, cy + 3, k);
      }
   }

   public static void bolt(GuiGraphicsExtractor g, int x, int y) {
      g.fill(x, y, x + 3, y + 3, -14014689);
      g.fill(x + 1, y + 1, x + 2, y + 2, -7699856);
   }

   public static void scan(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      if (w > 0 && h > 0) {
         int i = h < 56 ? 5 : 4;
         int j = h < 56 ? 201326592 : 234881024;

         for (int k = 0; k < h; k += i) {
            g.fill(x, y + k, x + w, y + k + 1, j);
         }

         int k1 = h + 28;
         int l = (int)(sweep(Ui.sweepPeriod(k1)) * k1) - 14;
         int i1 = y + Math.max(0, l);
         int j1 = y + Math.min(h, l + 2);
         if (j1 > i1) {
            g.fill(x, i1, x + w, j1, 301989888);
         }
      }
   }

   public static void bracket(GuiGraphicsExtractor g, int x, int y, int w, int h, int len, int color) {
      g.fill(x, y, x + len, y + 1, color);
      g.fill(x, y, x + 1, y + len, color);
      g.fill(x + w - len, y, x + w, y + 1, color);
      g.fill(x + w - 1, y, x + w, y + len, color);
      g.fill(x, y + h - 1, x + len, y + h, color);
      g.fill(x, y + h - len, x + 1, y + h, color);
      g.fill(x + w - len, y + h - 1, x + w, y + h, color);
      g.fill(x + w - 1, y + h - len, x + w, y + h, color);
   }

   private static float sweep(int periodMs) {
      return Ui.sweep(periodMs);
   }

   public static void hudDial(GuiGraphicsExtractor g, int cx, int cy, Double relDeg, int color) {
      int i = 8;
      g.fill(cx - i, cy - i, cx + i + 1, cy + i + 1, -15461876);
      Ui.ring(g, cx, cy, i, -12962520);
      Ui.ring(g, cx, cy, i - 1, Ui.alpha(color, 0.4F));
      g.fill(cx - 1, cy - i + 1, cx + 2, cy - i + 3, color);
      g.fill(cx + i - 2, cy, cx + i, cy + 1, -10856888);
      g.fill(cx - i + 1, cy, cx - i + 3, cy + 1, -10856888);
      g.fill(cx, cy + i - 2, cx + 1, cy + i, -10856888);
      if (relDeg == null) {
         g.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
      } else {
         double d0 = Math.toRadians(relDeg);
         double d1 = Math.sin(d0);
         double d2 = -Math.cos(d0);
         int j = cx - (int)Math.round(d1 * 2.0);
         int k = cy - (int)Math.round(d2 * 2.0);
         int l = cx + (int)Math.round(d1 * (i - 3));
         int i1 = cy + (int)Math.round(d2 * (i - 3));
         stroke(g, j, k, l, i1, -15461876, 1);
         stroke(g, j, k, l, i1, color, 0);
         int j1 = (int)Math.round(-d2);
         int k1 = (int)Math.round(d1);
         g.fill(l - j1, i1 - k1, l - j1 + 1, i1 - k1 + 1, color);
         g.fill(l + j1, i1 + k1, l + j1 + 1, i1 + k1 + 1, color);
         g.fill(l, i1, l + 1, i1 + 1, -1);
      }
   }

   private static void stroke(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, int fat) {
      int i = Math.abs(x1 - x0);
      int j = Math.abs(y1 - y0);
      int k = x0 < x1 ? 1 : -1;
      int l = y0 < y1 ? 1 : -1;
      int i1 = i - j;
      int j1 = x0;
      int k1 = y0;

      while (true) {
         g.fill(j1 - fat, k1 - fat, j1 + 1 + fat, k1 + 1 + fat, color);
         if (j1 == x1 && k1 == y1) {
            return;
         }

         int l1 = i1 * 2;
         if (l1 > -j) {
            i1 -= j;
            j1 += k;
         }

         if (l1 < i) {
            i1 += i;
            k1 += l;
         }
      }
   }

   public static void mapPin(GuiGraphicsExtractor g, int cx, int cy, int color) {
      int i = -15461876;
      g.fill(cx - 1, cy + 3, cx + 2, cy + 6, i);
      g.fill(cx, cy + 2, cx + 1, cy + 5, color);
      g.fill(cx - 3, cy - 4, cx + 4, cy + 2, i);
      g.fill(cx - 2, cy - 5, cx + 3, cy - 4, i);
      g.fill(cx - 2, cy - 3, cx + 3, cy + 1, color);
      g.fill(cx - 1, cy - 4, cx + 2, cy - 3, color);
      g.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
      g.fill(cx - 1, cy - 2, cx + 2, cy + 1, i);
   }

   public static void you(GuiGraphicsExtractor g, int cx, int cy, double yaw, int color, boolean big) {
      int i = 1;
      g.fill(cx - i - 1, cy - i - 1, cx + i + 2, cy + i + 2, -15461876);
      g.fill(cx - i, cy - i, cx + i + 1, cy + i + 1, color);
      double d0 = -Math.sin(yaw);
      double d1 = Math.cos(yaw);
      int j = big ? 7 : 5;
      int k = cx + (int)Math.round(d0 * 2.0);
      int l = cy + (int)Math.round(d1 * 2.0);
      int i1 = cx + (int)Math.round(d0 * j);
      int j1 = cy + (int)Math.round(d1 * j);
      int k1 = Math.abs(i1 - k);
      int l1 = Math.abs(j1 - l);
      int i2 = k < i1 ? 1 : -1;
      int j2 = l < j1 ? 1 : -1;
      int k2 = k1 - l1;
      int l2 = k;
      int i3 = l;

      while (true) {
         g.fill(l2, i3, l2 + 1, i3 + 1, color);
         if (l2 == i1 && i3 == j1) {
            return;
         }

         int j3 = k2 * 2;
         if (j3 > -l1) {
            k2 -= l1;
            l2 += i2;
         }

         if (j3 < k1) {
            k2 += k1;
            i3 += j2;
         }
      }
   }
}
