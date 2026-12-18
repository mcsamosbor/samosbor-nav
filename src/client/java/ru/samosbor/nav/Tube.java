package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class Tube {
   private static final int BOOT_DARK = -16448256;
   private static final int BOOT_HAZE = 526085;
   private static final int BOOT_HAZE_A = 200;
   private static final float BOOT_LINE = 0.22F;
   private static final float BOOT_OPEN = 0.55F;

   private Tube() {
   }

   public static void live(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      live(g, x, y, w, h, 1.0F);
   }

   public static void live(GuiGraphicsExtractor g, int x, int y, int w, int h, float gain) {
      if (w > 4 && h > 4) {
         gain = Math.max(0.4F, Math.min(2.2F, gain));
         float f = 0.9F + 0.1F * Ui.pulse(2400);
         g.fill(x, y, x + w, y + h, Ui.alpha(-3891104, 0.07F * f * gain));
         int i = Math.max(10, (int)(18.0F * f));
         int j = i << 24;
         int k = 8;
         int l = Math.floorMod(y + (int)(Ui.sweep(Ui.sweepPeriod(k * 40)) * k), k);

         for (int i1 = l; i1 < h; i1 += k) {
            g.fill(x, y + i1, x + w, y + i1 + 1, j);
         }

         roll(g, x, y, w, h, 5, 585555140);
         int j2 = (int)(Math.min(8, Math.max(3, w * h / 28000)) * gain);
         long j1 = Ui.clock() / 90L;

         for (int k1 = 0; k1 < j2; k1++) {
            int l1 = x + hash(j1, k1, 3) % w;
            int i2 = y + hash(j1, k1, 7) % h;
            g.fill(l1, i2, l1 + 1, i2 + 1, 853990596);
         }

         barrel(g, x, y, w, h);
      }
   }

   public static void specks(GuiGraphicsExtractor g, int x, int y, int w, int h, int n, int color) {
      if (w > 4 && h > 4 && n > 0) {
         long i = Ui.clock() / 150L;

         for (int j = 0; j < n; j++) {
            int k = x + hash(i, j, 3) % w;
            int l = y + hash(i, j, 7) % h;
            g.fill(k, l, k + 1, l + 1, color);
         }
      }
   }

   public static void edgeTicks(GuiGraphicsExtractor g, int x, int y, int w, int h, int step, int color) {
      if (w >= 12 && h >= 12 && step >= 6) {
         for (int i = step; i < w - 1; i += step) {
            g.fill(x + i, y, x + i + 1, y + 2, color);
            g.fill(x + i, y + h - 2, x + i + 1, y + h, color);
         }

         for (int j = step; j < h - 1; j += step) {
            g.fill(x, y + j, x + 2, y + j + 1, color);
            g.fill(x + w - 2, y + j, x + w, y + j + 1, color);
         }
      }
   }

   public static void glitch(GuiGraphicsExtractor g, int x, int y, int w, int h, float k) {
      if (w > 4 && h > 4 && !(k <= 0.02F)) {
         k = Math.max(0.0F, Math.min(1.0F, k));
         int i = 4 + (int)(k * 8.0F);
         long j = Ui.clock() / 45L;

         for (int kx = 0; kx < i; kx++) {
            int l = y + hash(j, kx, 11) % Math.max(1, h - 3);
            int i1 = 1 + hash(j, kx, 13) % 4;
            int j1 = (int)(90.0F * k);
            g.fill(x, l, x + w, Math.min(y + h, l + i1), j1 << 24 | 15129796);
         }

         int k1 = (int)(40.0F * k);

         for (int l1 = 0; l1 < k1; l1++) {
            int i2 = x + hash(j, l1, 17) % w;
            int j2 = y + hash(j, l1, 19) % h;
            g.fill(i2, j2, i2 + 1, j2 + 1, 1728053247);
         }
      }
   }

   public static void boot(GuiGraphicsExtractor g, int x, int y, int w, int h, float t) {
      if (w > 0 && h > 0 && !(t >= 1.0F)) {
         t = Math.max(0.0F, Math.min(1.0F, t));
         if (t < 0.22F) {
            g.fill(x, y, x + w, y + h, -16448256);
            float f = Ui.ease(t / 0.22F);
            int i = Math.max(2, (int)(w * f));
            int j = y + h / 2;
            int k = x + (w - i) / 2;
            g.fill(k, j - 1, k + i, j + 2, Ui.alpha(-1647420, 0.45F + 0.4F * f));
            g.fill(k, j, k + i, j + 1, -1);
            if (f > 0.82F) {
               float f1 = (f - 0.82F) / 0.18F;
               g.fill(k, j - 2, k + 2, j + 3, Ui.alpha(-1, f1));
               g.fill(k + i - 2, j - 2, k + i, j + 3, Ui.alpha(-1, f1));
            }
         } else if (t < 0.55F) {
            float f2 = Ui.easeInOut((t - 0.22F) / 0.33F);
            int l = Math.max(4, (int)(h * f2));
            int j1 = y + (h - l) / 2;
            g.fill(x, y, x + w, j1, -16448256);
            g.fill(x, j1 + l, x + w, y + h, -16448256);
            g.fill(x, j1, x + w, j1 + l, hazeColor(1.0F));
            g.fill(x, j1, x + w, j1 + 1, Ui.alpha(-1647420, 0.7F));
            g.fill(x, j1 + l - 1, x + w, j1 + l, Ui.alpha(-2057678, 0.45F));
            if (l > 8) {
               g.fill(x, j1 + 1, x + w, j1 + 2, Ui.alpha(-1, 0.12F * (1.0F - f2)));
            }
         } else {
            float f3 = 1.0F - Ui.ease((t - 0.55F) / 0.45F);
            if (200.0F * f3 > 3.0F) {
               g.fill(x, y, x + w, y + h, hazeColor(f3));
            }

            int i1 = y + (int)((1.0F - f3) * h);
            if (f3 > 0.08F && i1 >= y && i1 < y + h - 1) {
               g.fill(x, i1, x + w, i1 + 2, Ui.alpha(-2057678, 0.5F * f3));
               if (i1 + 3 < y + h) {
                  g.fill(x, i1 + 2, x + w, i1 + 3, Ui.alpha(-1647420, 0.18F * f3));
               }
            }
         }
      }
   }

   public static void bezel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      if (w >= 28 && h >= 28) {
         int i = 10;
         g.fill(x, y, x + w, y + i, -15067116);
         g.fill(x, y + h - i, x + w, y + h, -15461874);
         g.fill(x, y, x + i, y + h, -15264497);
         g.fill(x + w - i, y, x + w, y + h, -15264497);
         Ui.hLine(g, x, y, w, -9804972);
         Ui.hLine(g, x, y + 1, w, -12962002);
         Ui.hLine(g, x, y + i - 1, w, -16119545);
         Ui.hLine(g, x, y + h - i, w, -11909832);
         Ui.hLine(g, x, y + h - 1, w, -16448509);
         Ui.vLine(g, x, y, h, -10857144);
         Ui.vLine(g, x + i - 1, y, h, -16119545);
         Ui.vLine(g, x + w - i, y, h, -12962002);
         Ui.vLine(g, x + w - 1, y, h, -16448509);
         g.fill(x + 2, y + i + 3, x + i - 2, y + h - i - 3, -15856630);
         g.fill(x + w - i + 2, y + i + 3, x + w - 2, y + h - i - 3, -15856630);
         Ui.rivetRow(g, x + i + 4, y + 3, w - i * 2 - 8, 64);
         Ui.rivetRow(g, x + i + 4, y + h - 7, w - i * 2 - 8, 64);
         Ui.screws(g, x + 2, y + 2, w - 4, h - 4);
         Ui.lamp(g, x + 2, y + 2, -5092814, true, 0, 6);
         Ui.lamp(g, x + w - 8, y + 2, -2057678, true, 2400, 6);
         Ui.lamp(g, x + 2, y + h - 8, -9790904, MapData.ready, 0, 6);
         Ui.lamp(g, x + w - 8, y + h - 8, -11352080, !NavApp.destKind.isEmpty(), 1200, 6);
         int j = x + i;
         int k = y + i;
         int l = w - i * 2;
         int i1 = h - i * 2;
         g.fill(j, k, j + l, k + 2, -16448509);
         g.fill(j, k + i1 - 2, j + l, k + i1, -16448509);
         g.fill(j, k, j + 2, k + i1, -16448509);
         g.fill(j + l - 2, k, j + l, k + i1, -16448509);
         int j1 = j + 2;
         int k1 = k + 2;
         int l1 = l - 4;
         int i2 = i1 - 4;
         if (l1 > 8 && i2 > 8) {
            Ui.box(g, j1, k1, l1, i2, -16777216);
            Ui.hLine(g, j1 + 1, k1 + 1, l1 - 2, -14014689);
            cut(g, j1, k1, l1, i2, 6, -16251131);
         }
      }
   }

   private static void cut(GuiGraphicsExtractor g, int x, int y, int w, int h, int s, int color) {
      for (int i = 0; i < s; i++) {
         g.fill(x, y + i, x + s - i, y + i + 1, color);
         g.fill(x + w - (s - i), y + i, x + w, y + i + 1, color);
         g.fill(x, y + h - i - 1, x + s - i, y + h - i, color);
         g.fill(x + w - (s - i), y + h - i - 1, x + w, y + h - i, color);
      }
   }

   private static void roll(GuiGraphicsExtractor g, int x, int y, int w, int h, int band, int color) {
      int i = h + 50;
      int j = (int)(Ui.sweep(Ui.sweepPeriod(i)) * i) - 25;
      int k = y + Math.max(0, j);
      int l = y + Math.min(h, j + band);
      if (l > k) {
         g.fill(x, k, x + w, l, color);
      }
   }

   private static void barrel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      int i = Math.min(8, Math.min(w, h) / 10);
      Ui.vignette(g, x, y, w, h, i, 88);
   }

   private static int hash(long t, int i, int salt) {
      int ix = (int)(t * 1103515245L + i * 12345L + salt * 99991L);
      return ix & 2147483647;
   }

   public static int hazeColor(float k) {
      return (int)(200.0F * Math.max(0.0F, Math.min(1.0F, k))) << 24 | 526085;
   }

   private static void unclip(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      int i = x + Math.max(0, w - 2);
      int j = y + Math.max(0, h / 2);

      for (int k = 0; k < 3; k++) {
         try {
            if (g.containsPointInScissor(i, j)) {
               return;
            }

            g.disableScissor();
         } catch (RuntimeException runtimeexception) {
            return;
         }
      }
   }
}
