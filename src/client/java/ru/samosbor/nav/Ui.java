package ru.samosbor.nav;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public final class Ui {
   public static final int VOID = -15856373;
   public static final int STEEL = -15330030;
   public static final int SLATE = -14409188;
   public static final int RAISE = -13488346;
   public static final int LINE = -11909832;
   public static final int TEXT = -1647420;
   public static final int MUTE = -7699600;
   public static final int FAINT = -10857144;
   public static final int AMBER = -2057678;
   public static final int AMBER_DIM = -8760296;
   public static final int CYAN = -11352080;
   public static final int CYAN_DIM = -14590087;
   public static final int GREEN = -9790904;
   public static final int RUST = -5092814;
   public static final int PAPER = -594212;
   public static final int SHADOW = -15922168;
   public static final int WELL = -16316144;
   public static final int WELL_HI = -16514302;
   public static final int WELL_LO = -14014689;
   public static final int PIT = -16119545;
   public static final int INK = -15461876;
   public static final int GLASS = 16;
   public static final int AIR = 6;
   public static final int BEAT = 1200;
   public static final int BEAT_SLOW = 2400;
   public static final int BEAT_FAST = 600;
   public static final int SWEEP_SPEED = 44;
   public static final int GADGET_L = 4;
   public static final int GADGET_T = 4;
   public static final int GADGET_R = 4;
   public static final int GADGET_B = 4;

   public static int inner() {
      return 22;
   }

   private Ui() {
   }

   public static int alpha(int argb, float k) {
      int i = clamp255((int)((argb >>> 24) * k));
      return i << 24 | argb & 16777215;
   }

   public static int withAlpha(int rgb, int a) {
      return clamp255(a) << 24 | rgb & 16777215;
   }

   public static int shade(int argb, float k) {
      int i = argb >>> 24;
      int j = ramp(argb >> 16 & 0xFF, k);
      int kx = ramp(argb >> 8 & 0xFF, k);
      int l = ramp(argb & 0xFF, k);
      return i << 24 | j << 16 | kx << 8 | l;
   }

   public static int mix(int a, int b, float k) {
      k = Math.max(0.0F, Math.min(1.0F, k));
      int i = lerp(a >>> 24, b >>> 24, k);
      int j = lerp(a >> 16 & 0xFF, b >> 16 & 0xFF, k);
      int kx = lerp(a >> 8 & 0xFF, b >> 8 & 0xFF, k);
      int l = lerp(a & 0xFF, b & 0xFF, k);
      return i << 24 | j << 16 | kx << 8 | l;
   }

   private static int lerp(int a, int b, float k) {
      return clamp255((int)(a + (b - a) * k));
   }

   private static int ramp(int c, float k) {
      return clamp255(k >= 0.0F ? (int)(c + (255 - c) * k) : (int)(c * (1.0F + k)));
   }

   private static int clamp255(int v) {
      return v < 0 ? 0 : Math.min(v, 255);
   }

   public static long clock() {
      return Util.getMillis();
   }

   public static float pulse(int periodMs) {
      if (periodMs <= 0) {
         return 1.0F;
      }

      double d0 = (double)Math.floorMod(clock(), periodMs) / periodMs;
      return (float)((1.0 - Math.cos(d0 * Math.PI * 2.0)) / 2.0);
   }

   public static float sweep(int periodMs) {
      return periodMs <= 0 ? 0.0F : (float)Math.floorMod(clock(), periodMs) / periodMs;
   }

   public static int sweepPeriod(int px) {
      int i = Math.max(1, px) * 1000 / 44;
      return Math.max(900, Math.min(20000, i));
   }

   public static float ease(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return (float)(1.0 - Math.pow(1.0F - t, 3.0));
   }

   public static float easeInOut(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return (float)((1.0 - Math.cos(t * Math.PI)) / 2.0);
   }

   public static void hLine(GuiGraphicsExtractor g, int x, int y, int w, int color) {
      if (w > 0) {
         g.fill(x, y, x + w, y + 1, color);
      }
   }

   public static void vLine(GuiGraphicsExtractor g, int x, int y, int h, int color) {
      if (h > 0) {
         g.fill(x, y, x + 1, y + h, color);
      }
   }

   public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
      if (w > 0 && h > 0) {
         hLine(g, x, y, w, color);
         hLine(g, x, y + h - 1, w, color);
         vLine(g, x, y, h, color);
         vLine(g, x + w - 1, y, h, color);
      }
   }

   public static void scrim(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
      if (w > 0 && h > 0) {
         g.fillGradient(x, y, x + w, y + h, top, bottom);
      }
   }

   public static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
      glass(g, x, y, w, h, accent, false);
   }

   public static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent, boolean lamp) {
      if (w > 0 && h > 0) {
         if (Math.min(w, h) < 40) {
            instrument(g, x, y, w, h);
         } else {
            Skin.panel(g, x, y, w, h);
            int i = 16;
            if (w > i * 2 + 8 && h > i * 2 + 8) {
               Skin.inset(g, x + i, y + i, w - i * 2, h - i * 2);
            }
         }

         if (lamp && w >= 36 && h >= 18) {
            Skin.led(g, x + w - 14, y + 4, 8, accent == 0 ? -2057678 : accent, true);
         }
      }
   }

   public static void instrument(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      if (w > 0 && h > 0) {
         g.fill(x, y, x + w, y + h, -15330030);
         box(g, x, y, w, h, -11909832);
         hLine(g, x + 1, y + 1, Math.max(0, w - 2), -13488346);
         if (w >= 10 && h >= 10) {
            Skin.inset(g, x + 2, y + 2, w - 4, h - 4);
         }
      }
   }

   public static int[] gadgetWell(int x, int y, int w, int h) {
      return new int[]{x + 4, y + 4, w - 4 - 4, h - 4 - 4};
   }

   public static void gadget(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
      if (w >= 16 && h >= 16) {
         g.fill(x, y, x + w, y + h, -14014694);
         box(g, x, y, w, h, -11909832);
         Skin.hazard(g, x + 1, y + 1, w - 2, 2);
         int[] aint = gadgetWell(x, y, w, h);
         Skin.inset(g, aint[0], aint[1], aint[2], aint[3]);
         corners(g, aint[0], aint[1], aint[2], aint[3], 2, alpha(accent, 0.7F));
         screw(g, x + 3, y + h - 6);
         screw(g, x + w - 6, y + h - 6);
      }
   }

   public static void clip(GuiGraphicsExtractor g, int x, int y, int w, int h, Runnable body) {
      if (w > 0 && h > 0) {
         g.enableScissor(x, y, x + w, y + h);

         try {
            body.run();
         } finally {
            g.disableScissor();
         }
      }
   }

   public static int midY(int y, int h, int fontH) {
      return y + Math.max(0, (h - fontH) / 2);
   }

   public static int labelY(int y, int h) {
      return midY(y, h, 8) + 1;
   }

   public static void rivetRow(GuiGraphicsExtractor g, int x, int y, int w, int step) {
      if (w >= 8 && step >= 8) {
         for (int i = x; i + 3 < x + w; i += step) {
            screw(g, i, y);
         }
      }
   }

   public static void screws(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      screw(g, x + 3, y + 3);
      screw(g, x + w - 6, y + 3);
      screw(g, x + 3, y + h - 6);
      screw(g, x + w - 6, y + h - 6);
   }

   private static void screw(GuiGraphicsExtractor g, int x, int y) {
      Skin.bolt(g, x, y);
   }

   public static void lamp(GuiGraphicsExtractor g, int x, int y, int color, boolean on) {
      lamp(g, x, y, color, on, on ? 1200 : 0, 6);
   }

   public static void lamp(GuiGraphicsExtractor g, int x, int y, int color, boolean on, int periodMs) {
      lamp(g, x, y, color, on, periodMs, 6);
   }

   public static void lamp(GuiGraphicsExtractor g, int x, int y, int color, boolean on, int periodMs, int size) {
      int i = Math.max(6, size);
      Skin.led(g, x, y, i, color, on);
      if (on && periodMs > 0 && i >= 6) {
         float f = 0.22F + 0.78F * pulse(periodMs);
         glow(g, x + 1, y + 1, i - 2, i - 2, color, 2, 0.62F * f);
      }
   }

   public static void gauge(GuiGraphicsExtractor g, int x, int y, int w, int h, float k, int color) {
      if (w >= 12 && h >= 6) {
         k = Math.max(0.0F, Math.min(1.0F, k));
         g.fill(x, y, x + w, y + h, -16119545);
         box(g, x, y, w, h, -14014689);
         hLine(g, x + 1, y + 1, w - 2, -13488346);
         int i = w - 4;
         if (i > 0) {
            g.fill(x + 2, y + 2, x + 2 + i, y + h - 2, alpha(color, 0.14F));
         }

         for (int j = 0; j <= 4; j++) {
            int kx = x + 2 + j * i / 4;
            vLine(g, kx, y + 1, j != 0 && j != 4 ? 2 : h - 2, -10857144);
         }

         int l = Math.max(0, (int)(i * k));
         if (l > 0) {
            g.fill(x + 2, y + 2, x + 2 + l, y + h - 2, alpha(color, 0.9F));
            hLine(g, x + 2, y + 2, l, alpha(-594212, 0.22F));
         }

         int i1 = x + 2 + l;
         vLine(g, i1, y, h, mix(color, -594212, 0.45F));
      }
   }

   public static void well(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active) {
      if (w > 0 && h > 0) {
         if (w >= 16 && h >= 14) {
            Skin.inset(g, x, y, w, h);
         } else {
            g.fill(x, y, x + w, y + h, active ? shade(-16316144, 0.03F) : -16316144);
            hLine(g, x, y, w, -16514302);
            hLine(g, x, y + h - 1, w, -14014689);
         }

         if (active) {
            box(g, x, y, w, h, alpha(-2057678, 0.55F));
            hLine(g, x + 1, y + 1, Math.max(0, w - 2), alpha(-1647420, 0.18F));
         }
      }
   }

   public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover, boolean on, int accent) {
      plate(g, x, y, w, h, hover ? 1.0F : 0.0F, on, accent);
   }

   public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, float hoverK, boolean on, int accent) {
      if (w > 0 && h > 0) {
         if (accent == 0) {
            accent = -2057678;
         }

         Skin.button(g, x, y, w, h, on);
         if (on) {
            box(g, x, y, w, h, accent);
            hLine(g, x + 1, y + h - 2, Math.max(0, w - 2), alpha(accent, 0.35F));
         } else if (hoverK > 0.01F) {
            box(g, x, y, w, h, alpha(accent, 0.55F * hoverK));
            hLine(g, x + 1, y + 1, Math.max(0, w - 2), alpha(-1647420, 0.16F * hoverK));
            if (hoverK > 0.5F && w >= 12 && h >= 8) {
               glow(g, x, y, w, h, accent, 1, 0.35F * (hoverK - 0.5F) * 2.0F);
            }
         }
      }
   }

   public static int plateInk(boolean on, boolean hover, int accent) {
      if (accent == 0) {
         accent = -2057678;
      }

      if (on) {
         return mix(accent, -594212, 0.45F);
      } else {
         return hover ? mix(-2057678, -594212, 0.3F) : -1647420;
      }
   }

   public static void corners(GuiGraphicsExtractor g, int x, int y, int w, int h, int len, int color) {
      if (w >= len * 2 && h >= len * 2) {
         hLine(g, x, y, len, color);
         vLine(g, x, y, len, color);
         hLine(g, x + w - len, y, len, color);
         vLine(g, x + w - 1, y, len, color);
         hLine(g, x, y + h - 1, len, color);
         vLine(g, x, y + h - len, len, color);
         hLine(g, x + w - len, y + h - 1, len, color);
         vLine(g, x + w - 1, y + h - len, len, color);
      }
   }

   public static int caps(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color, int gap) {
      return capsFit(g, font, s, x, y, color, gap, Integer.MAX_VALUE);
   }

   public static int capsFit(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color, int gap, int maxW) {
      if (s != null && !s.isEmpty() && maxW > 0) {
         String sx = s.toUpperCase(Locale.ROOT);
         int i = font.width("…") + gap;
         int j = x;

         for (int k = 0; k < sx.length(); k++) {
            String s1 = String.valueOf(sx.charAt(k));
            int l = font.width(s1) + gap;
            boolean flag = k == sx.length() - 1;
            int i1 = flag ? l - gap : l + i - gap;
            if (j - x + i1 > maxW) {
               if (j - x + font.width("…") <= maxW) {
                  g.text(font, "…", j, y, color, false);
                  j += font.width("…") + gap;
               }
               break;
            }

            g.text(font, s1, j, y, color, false);
            j += l;
         }

         return Math.max(0, j - x - gap);
      } else {
         return 0;
      }
   }

   public static int capsWidth(Font font, String s, int gap) {
      if (s != null && !s.isEmpty()) {
         int i = 0;
         String sx = s.toUpperCase(Locale.ROOT);

         for (int j = 0; j < sx.length(); j++) {
            i += font.width(String.valueOf(sx.charAt(j))) + gap;
         }

         return Math.max(0, i - gap);
      } else {
         return 0;
      }
   }

   public static void ink(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color) {
      if (s != null && !s.isEmpty()) {
         g.text(font, s, x - 1, y, -15922168, false);
         g.text(font, s, x + 1, y, -15922168, false);
         g.text(font, s, x, y - 1, -15922168, false);
         g.text(font, s, x, y + 1, -15922168, false);
         g.text(font, s, x, y, color, false);
      }
   }

   public static void full(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxW, int maxH, int color) {
      if (s != null && !s.isEmpty() && maxW >= 2 && maxH >= 2) {
         int i = Math.max(1, font.width(s));
         float f = Math.min(1.0F, Math.min((float)maxW / i, maxH / 9.0F));
         if (f <= 0.0F) {
            return;
         }

         Matrix3x2fStack matrix3x2fstack = g.pose();
         matrix3x2fstack.pushMatrix();
         matrix3x2fstack.translate(x, y);
         matrix3x2fstack.scale(f, f);
         g.text(font, s, 0, 0, color, false);
         matrix3x2fstack.popMatrix();
      }
   }

   public static String fit(Font font, String s, int maxW) {
      if (s != null && !s.isEmpty() && maxW > 0) {
         if (font.width(s) <= maxW) {
            return s;
         }

         int i = font.width("…");
         if (i > maxW) {
            return "";
         }

         int j = s.length() - 1;

         while (j > 0 && font.width(s.substring(0, j)) + i > maxW) {
            j--;
         }

         return j <= 0 ? "…" : s.substring(0, j) + "…";
      } else {
         return "";
      }
   }

   public static int text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxW, int color) {
      String sx = fit(font, s, maxW);
      if (sx.isEmpty()) {
         return 0;
      }

      g.text(font, sx, x, y, color, false);
      return font.width(sx);
   }

   public static int textMid(GuiGraphicsExtractor g, Font font, String s, int x, int y, int w, int color) {
      String sx = fit(font, s, w);
      if (sx.isEmpty()) {
         return 0;
      }

      g.text(font, sx, x + Math.max(0, (w - font.width(sx)) / 2), y, color, false);
      return font.width(sx);
   }

   public static int label(GuiGraphicsExtractor g, Font font, String s, int x, int y, int w, int h, int color) {
      return textMid(g, font, s, x, labelY(y, h), w, color);
   }

   public static void glow(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, int spread, float strength) {
      for (int i = spread; i >= 1; i--) {
         float f = strength * (1.0F - (float)i / (spread + 1));
         box(g, x - i, y - i, w + i * 2, h + i * 2, alpha(color, f * 0.5F));
      }
   }

   public static void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
      if (r > 0) {
         int i = r;
         int j = 0;
         int k = 1 - r;

         while (i >= j) {
            dot(g, cx + i, cy + j, color);
            dot(g, cx + j, cy + i, color);
            dot(g, cx - j, cy + i, color);
            dot(g, cx - i, cy + j, color);
            dot(g, cx - i, cy - j, color);
            dot(g, cx - j, cy - i, color);
            dot(g, cx + j, cy - i, color);
            dot(g, cx + i, cy - j, color);
            j++;
            if (k < 0) {
               k += 2 * j + 1;
            } else {
               i--;
               k += 2 * (j - i) + 1;
            }
         }
      }
   }

   private static void dot(GuiGraphicsExtractor g, int x, int y, int color) {
      g.fill(x, y, x + 1, y + 1, color);
   }

   public static void flowH(GuiGraphicsExtractor g, int x, int y, int w, int color, int periodMs, int dash, int gap) {
      if (w > 0 && dash > 0 && gap >= 0) {
         int i = dash + gap;
         int j = (int)(sweep(periodMs) * i);

         for (int k = -i + j; k < w; k += i) {
            int l = Math.max(x, x + k);
            int i1 = Math.min(x + w, x + k + dash);
            if (i1 > l) {
               g.fill(l, y, i1, y + 1, color);
            }
         }
      }
   }

   public static void flowH(GuiGraphicsExtractor g, int x, int y, int w, int color, int dash, int gap) {
      flowH(g, x, y, w, color, sweepPeriod((dash + gap) * 12), dash, gap);
   }

   public static void vignette(GuiGraphicsExtractor g, int x, int y, int w, int h, int depth, int maxAlpha) {
      for (int i = 0; i < depth; i++) {
         int j = (int)(maxAlpha * (1.0 - (double)i / depth));
         int k = j << 24;
         hLine(g, x + i, y + i, w - i * 2, k);
         hLine(g, x + i, y + h - i - 1, w - i * 2, k);
         vLine(g, x + i, y + i, h - i * 2, k);
         vLine(g, x + w - i - 1, y + i, h - i * 2, k);
      }
   }

   public static boolean hit(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }
}
