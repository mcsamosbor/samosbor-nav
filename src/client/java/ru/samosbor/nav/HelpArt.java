package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class HelpArt {
   public static final int HEIGHT = 54;
   public static final int WIDE = 84;
   private static final int FLOOR = 3;
   private static MapData.Block a;
   private static MapData.Block b;
   private static MapData.Block c;

   private HelpArt() {
   }

   public static boolean wide(String fig) {
      return "route".equals(fig) || "line".equals(fig) || "pin".equals(fig);
   }

   public static void draw(GuiGraphicsExtractor g, Font font, String fig, int x, int y, int w, int h) {
      if (fig != null && !fig.isEmpty()) {
         blocks();

         try {
            switch (fig) {
               case "from":
                  field(g, font, x, y, w, h, "откуда", "Т-78", "здесь");
                  break;
               case "to":
                  field(g, font, x, y, w, h, "куда", "Г-60", "эт.3");
                  break;
               case "route":
                  route(g, font, x, y, w, h, false);
                  break;
               case "hud":
                  hud(g, font, x, y, w, h);
                  break;
               case "guide":
                  toggle(g, font, x, y, w, h, "за мной", "от точки");
                  break;
               case "kinds":
                  kinds(g, font, x, y, w, h);
                  break;
               case "flights":
                  flights(g, font, x, y, w, h);
                  break;
               case "line":
                  route(g, font, x, y, w, h, true);
                  break;
               case "you":
                  you(g, font, x, y, w, h);
                  break;
               case "follow":
                  follow(g, font, x, y, w, h);
                  break;
               case "steps":
                  steps(g, font, x, y, w, h);
                  break;
               case "alts":
                  alts(g, font, x, y, w, h);
                  break;
               case "bans":
                  bans(g, font, x, y, w, h);
                  break;
               case "pin":
                  pin(g, font, x, y, w, h);
                  break;
               case "places":
                  places(g, font, x, y, w, h);
                  break;
               case "card":
                  card(g, font, x, y, w, h);
                  break;
               case "voice":
                  voice(g, font, x, y, w, h);
                  break;
               case "key":
                  key(g, font, x, y, w, h);
                  break;
               case "voicekey":
                  keyPlate(g, font, x, y, w, h, SamosborNavClient.key(SamosborNavClient.voice), "повторить");
                  break;
               case "avoid":
                  toggle(g, font, x, y, w, h, "можно", "обходить");
                  break;
               case "slime":
                  toggle(g, font, x, y, w, h, "можно", "обходить");
                  break;
               case "grid":
                  gridFig(g, font, x, y, w, h);
                  break;
               case "bug":
                  bug(g, font, x, y, w, h);
            }
         } catch (RuntimeException runtimeexception) {
            NavIo.warnOnce("help-art-" + fig, "картинка справки " + fig, runtimeexception);
         }
      }
   }

   private static void blocks() {
      if (a == null) {
         a = block(-901, "Т-78", "residential", "up", 0, 0);
         b = block(-902, "Г-60", "frozen", "left", 2, 0);
         c = block(-903, "Ф-30", "infected", "up", 0, -1);
         a.flights.add(new MapData.Flight("up_left", "stairs"));
         a.flights.add(new MapData.Flight("up_right", "ladder_elevator"));
         b.flights.add(new MapData.Flight("down_left", "stairs"));
      }

      MapData.sampleDoor(a, 3, "right", b);
      MapData.sampleDoor(b, 3, "up_right", a);
      MapData.sampleDoor(a, 3, "down_left", c);
      MapData.sampleDoor(c, 3, "up_left", a);
   }

   private static MapData.Block block(int id, String name, String type, String dir, int px, int py) {
      MapData.Block mapdata$block = new MapData.Block();
      mapdata$block.id = id;
      mapdata$block.name = name;
      mapdata$block.type = type;
      mapdata$block.direction = dir;
      mapdata$block.positionX = px;
      mapdata$block.positionY = py;
      mapdata$block.minFloor = 3;
      mapdata$block.maxFloor = 3;
      mapdata$block.layer = -3;
      return mapdata$block;
   }

   private static Geom.Grid grid(int x, int y, int w, int h, double cx0, double cy0, double cw, double ch) {
      double d0 = Math.min(40.0, Math.floor(Math.min(w / cw, h / ch)));
      double d1 = x + Math.floor((w - cw * d0) / 2.0) - cx0 * d0;
      double d2 = y + Math.floor((h - ch * d0) / 2.0) - cy0 * d0;
      return new Geom.Grid(d0, d1, d2);
   }

   private static void cell(GuiGraphicsExtractor g, Font font, MapData.Block blk, Geom.Grid gr, boolean dest, boolean next) {
      SiteBlock.draw(g, font, blk, gr.of(blk), 0, false, dest, next, false, null);
   }

   private static void plate(GuiGraphicsExtractor g, Font font, int x, int y, int w, String label, boolean on) {
      Ui.plate(g, x, y, w, 16, false, on, -2057678);
      String s = shorten(font, label, w - 6);
      g.text(font, s, x + (w - font.width(s)) / 2, Ui.labelY(y, 16), Ui.plateInk(on, false, -2057678), false);
   }

   private static String shorten(Font font, String s, int maxW) {
      if (font.width(s) <= maxW) {
         return s;
      }

      int i = s.lastIndexOf(32);

      while (i > 0) {
         String sx = s.substring(0, i);
         if (font.width(sx) <= maxW) {
            return sx;
         }

         i = sx.lastIndexOf(32);
      }

      return s;
   }

   private static void shield(GuiGraphicsExtractor g, Font font, int x, int y, String mark) {
      int i = font.width(mark) + 4;
      g.fill(x - 1, y - 1, x + i + 1, y + 10, -939524096);
      g.fill(x, y, x + i, y + 9, -938208756);
      Ui.box(g, x, y, i, 9, -2057678);
      g.text(font, mark, x + 2, y + 1, -2057678, false);
   }

   private static void rows(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String[][] rows, int rh, HelpArt.RowIcon icon) {
      int i = y + Math.max(0, (h - rows.length * rh) / 2);

      for (int j = 0; j < rows.length; j++) {
         int k = i + j * rh;
         int l = icon.draw(g, rows[j][0], x, k, rh);
         g.text(font, shorten(font, rows[j][1], w - l - 4), x + l + 4, k + (rh - 8) / 2, -1647420, false);
      }
   }

   private static void field(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String cap, String val, String btn) {
      int i = y + (h - 16) / 2;
      int j = font.width(btn) + 8;
      int k = w - j - 4;
      Ui.well(g, x, i, k, 16, true);
      g.text(font, shorten(font, val, k - 8), x + 4, Ui.labelY(i, 16), -1647420, false);
      if (btn.startsWith("эт")) {
         Skin.counter(g, font, btn, x + k + 4, i, j, 16, 0.0F);
      } else {
         plate(g, font, x + k + 4, i, j, btn, false);
      }
   }

   private static void route(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, boolean legend) {
      Geom.Grid geom$grid = grid(x, y, w, h, 0.0, 0.0, 3.0, 2.0);
      cell(g, font, c, geom$grid, false, false);
      cell(g, font, a, geom$grid, false, !legend);
      cell(g, font, b, geom$grid, true, false);
      int[] aint = geom$grid.px(Geom.onSpine(c, Geom.center(c)));
      int[] aint1 = geom$grid.px(Geom.door(c, "up_left"));
      int[] aint2 = geom$grid.px(Geom.onSpine(a, Geom.door(a, "down_left")));
      int[] aint3 = geom$grid.px(Geom.door(a, "right"));
      int[] aint4 = geom$grid.px(Geom.onSpine(b, Geom.door(b, "up_right")));
      int[] aint5 = geom$grid.px(Geom.flight(b, "down_left"));
      int[] aint6 = geom$grid.px(Geom.onSpine(b, Geom.flight(b, "down_left")));
      MapDraw.sampleSeg(g, aint[0], aint[1], aint1[0], aint[1], legend);
      MapDraw.sampleSeg(g, aint1[0], aint[1], aint1[0], aint1[1], legend);
      MapDraw.sampleSeg(g, aint1[0], aint1[1], aint2[0], aint2[1], false);
      MapDraw.sampleSeg(g, aint2[0], aint2[1], aint3[0], aint2[1], false);
      MapDraw.sampleSeg(g, aint3[0], aint2[1], aint4[0], aint4[1], false);
      if (legend) {
         MapDraw.sampleDash(g, aint4[0], aint4[1], aint6[0], aint6[1]);
         MapDraw.sampleDash(g, aint6[0], aint6[1], aint5[0], aint5[1]);
      } else {
         MapDraw.sampleSeg(g, aint4[0], aint4[1], aint6[0], aint6[1], false);
         MapDraw.sampleSeg(g, aint6[0], aint6[1], aint5[0], aint5[1], false);
      }

      SiteBlock.flushLabels();
      if (legend) {
         int[] aint7 = geom$grid.of(b);
         int i = Math.min(aint7[2] - 28, aint6[0] + 4);
         int j = (aint6[1] + aint5[1]) / 2 - 5;
         MapDraw.sampleChip(g, font, i, j, "+2→5", false);
      }

      MapDraw.sampleNode(g, aint[0], aint[1]);
      Skin.you(g, aint[0], aint[1], Math.toRadians(90.0), -2057678, false);
   }

   private static void hud(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = w;
      int j = 30;
      int k = x;
      int l = y + (h - j) / 2;
      g.fill(k - 1, l - 1, k + i + 1, l + j + 1, -939524096);
      g.fill(k, l, k + i, l + j, -16119545);
      Ui.box(g, k, l, i, j, Ui.alpha(-2057678, 0.6F));
      Skin.hudDial(g, k + 14, l + j / 2, 35.0, -2057678);
      int i1 = k + 28;
      g.text(font, shorten(font, "в Г-60", i - 30), i1, l + 5, -1647420, false);
      g.text(font, shorten(font, "правее", i - 30), i1, l + 16, -7699600, false);
   }

   private static void toggle(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String on, String off) {
      int i = Math.min(w, Math.max(font.width(on), font.width(off)) + 12);
      int j = x + (w - i) / 2;
      int k = y + (h - 36) / 2;
      plate(g, font, j, k, i, on, true);
      plate(g, font, j, k + 20, i, off, false);
   }

   private static void kinds(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[][] astring = new String[][]{{"residential", "жилой"}, {"frozen", "лёд"}, {"infected", "зараза"}, {"destroyed", "руины"}, {"mushroom", "грибы"}};
      rows(g, font, x, y, w, h, astring, 10, (gg, key, rx, ry, rh) -> {
         MapData.Block mapdata$block = block(-910, key, key, "up", 0, 0);
         int i = Style.cell(mapdata$block);
         boolean flag = "residential".equals(key);
         int j = ry + 1;
         gg.fill(rx, j, rx + 14, j + 8, Ui.mix(-16316144, i, flag ? 0.22F : 0.46F));
         Ui.box(gg, rx, j, 14, 8, Ui.alpha(i, flag ? 0.55F : 0.82F));
         gg.fill(rx, j, rx + 14, j + 2, Ui.alpha(i, flag ? 0.5F : 0.88F));
         return 14;
      });
   }

   private static void flights(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[][] astring = new String[][]{{"stairs", "лестница"}, {"elevator", "лифт"}, {"shaft", "шахта"}};
      rows(g, font, x, y, w, h, astring, 15, (gg, key, rx, ry, rh) -> {
         if ("shaft".equals(key)) {
            SiteIcons.draw(gg, "elevator", rx, ry + 1, 12, -1, false);
            SiteIcons.draw(gg, "ladder", rx + 13, ry + 1, 12, -1, false);
            return 25;
         } else {
            SiteIcons.draw(gg, key, rx, ry + 1, 12, -1, false);
            return 12;
         }
      });
   }

   private static void you(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[][] astring = new String[][]{{"you", "ты"}, {"pin", "метка"}, {"place", "место"}};
      rows(g, font, x, y, w, h, astring, 15, (gg, key, rx, ry, rh) -> {
         switch (key) {
            case "you":
               Skin.you(gg, rx + 8, ry + 7, Math.toRadians(45.0), -2057678, true);
               return 18;
            case "pin":
               shield(gg, font, rx, ry + 2, "дом");
               return font.width("дом") + 5;
            default:
               SiteIcons.draw(gg, "postal", rx, ry + 1, 12, -1, false);
               return 12;
         }
      });
   }

   private static void follow(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = Math.min(w, font.width("карта следом") + 12);
      int j = y + (h - 40) / 2;
      plate(g, font, x + (w - i) / 2, j, i, "карта следом", true);
      int k = 44;
      int l = x + (w - k) / 2;
      int i1 = j + 20;
      g.fill(l, i1, l + k, i1 + 20, -16119545);
      Ui.box(g, l, i1, k, 20, Ui.alpha(-2057678, 0.5F));
      Skin.you(g, l + k / 2, i1 + 10, 0.0, -2057678, false);
      g.text(font, "→", l + k + 4, i1 + 6, -7699600, false);
   }

   private static void steps(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[] astring = new String[]{"в Т-78", "вверх 2 эт.", "в Г-60"};
      int i = 13;
      int j = y + (h - astring.length * i) / 2;

      for (int k = 0; k < astring.length; k++) {
         int l = j + k * i;
         boolean flag = k == 1;
         if (flag) {
            g.fill(x, l - 1, x + w, l + i - 2, 587202559);
            g.fill(x, l - 1, x + 2, l + i - 2, -2057678);
         }

         g.text(font, k + 1 + ". " + shorten(font, astring[k], w - 20), x + 5, l + 2, flag ? -2057678 : -7699600, false);
      }
   }

   private static void alts(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[] astring = new String[]{"3 эт.", "лифт"};
      int i = 3;
      int j = (w - i) / 2;
      int k = y + (h - 16) / 2;

      for (int l = 0; l < astring.length; l++) {
         plate(g, font, x + l * (j + i), k, j, astring[l], l == 0);
      }
   }

   private static void bans(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[][] astring = new String[][]{
         {SamosborNavClient.key(SamosborNavClient.skipFloor), "этаж"},
         {SamosborNavClient.key(SamosborNavClient.skipBlock), "корпус"},
         {SamosborNavClient.key(SamosborNavClient.skipStep), "проход"}
      };
      rows(g, font, x, y, w, h, astring, 16, (gg, key, rx, ry, rh) -> {
         int i = Math.max(16, font.width(key) + 8);
         Ui.plate(gg, rx, ry, i, 14, false, false, -2057678);
         gg.text(font, key, rx + (i - font.width(key)) / 2, Ui.labelY(ry, 14), -1647420, false);
         return i;
      });
   }

   private static void pin(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      Geom.Grid geom$grid = grid(x, y + 10, w, h - 12, 0.0, 0.0, 2.0, 1.0);
      cell(g, font, a, geom$grid, false, false);
      SiteBlock.flushLabels();
      int[] aint = geom$grid.of(a);
      int i = font.width("дом") + 4;
      shield(g, font, aint[2] - i + 1, aint[1] - 7, "дом");
   }

   private static void places(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      String[][] astring = new String[][]{{"postal", "почта"}, {"hospital", "больница"}, {"liquidator", "ликвидаторы"}};
      rows(g, font, x, y, w, h, astring, 15, (gg, key, rx, ry, rh) -> {
         SiteIcons.draw(gg, key, rx, ry + 1, 12, -1, false);
         return 12;
      });
   }

   private static void card(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = 46;
      int j = y + (h - i) / 2;
      Ui.instrument(g, x, j, w, i);
      int k = 5;
      g.text(font, "Т-78", x + k, j + k, -2057678, false);
      String s = "эт. 3";
      g.text(font, s, x + w - k - font.width(s), j + k, -7699600, false);
      int l = 2;
      int i1 = (w - k * 2 - l) / 2;
      int j1 = j + i - k - 16;
      plate(g, font, x + k, j1, i1, "сюда", false);
      plate(g, font, x + k + i1 + l, j1, i1, "метка", false);
   }

   private static void voice(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = 28;
      int j = y + (h - i) / 2;
      g.fill(x - 1, j - 1, x + w + 1, j + i + 1, -939524096);
      g.fill(x, j, x + w, j + i, -16119545);
      Ui.box(g, x, j, w, i, Ui.alpha(-2057678, 0.6F));
      int[] aint = new int[]{5, 11, 17, 9, 13};

      for (int k = 0; k < aint.length; k++) {
         int l = aint[k];
         int i1 = x + 5 + k * 4;
         g.fill(i1, j + i / 2 - l / 2, i1 + 3, j + i / 2 - l / 2 + l, -2057678);
      }

      int j1 = x + 26;
      g.text(font, shorten(font, "«вверх на", w - 28), j1, j + 5, -1647420, false);
      g.text(font, shorten(font, "2 этажа»", w - 28), j1, j + 15, -1647420, false);
   }

   private static void key(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = y + (h - 49) / 2;
      g.text(font, shorten(font, "ключ fish.audio", w), x, i, -7699600, false);
      int j = i + 11;
      Ui.well(g, x, j, w, 16, true);
      g.text(font, Ui.fit(font, "fa_1c9••••••", w - 8), x + 4, Ui.labelY(j, 16), -7699600, false);
      int k = Math.min(w, font.width("проверка") + 8);
      plate(g, font, x + w - k, j + 19, k, "проверка", false);
   }

   private static void keyPlate(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String key, String label) {
      int i = Math.max(18, font.width(key) + 8);
      int j = i + 6 + font.width(label);
      int k = x + Math.max(0, (w - j) / 2);
      int l = y + (h - 16) / 2;
      Ui.plate(g, k, l, i, 16, false, false, -2057678);
      g.text(font, key, k + (i - font.width(key)) / 2, Ui.labelY(l, 16), -1647420, false);
      g.text(font, shorten(font, label, w - i - 6), k + i + 6, Ui.labelY(l, 16), -1647420, false);
   }

   private static void gridFig(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = 12;
      int j = i * 6;
      int k = i * 4;
      int l = x + (w - j) / 2;
      int i1 = y + (h - k) / 2;
      int j1 = Ui.alpha(-2057678, 0.35F);

      for (int k1 = 0; k1 <= j; k1 += i) {
         Ui.vLine(g, l + k1, i1, k + 1, j1);
      }

      for (int i2 = 0; i2 <= k; i2 += i) {
         Ui.hLine(g, l, i1 + i2, j + 1, j1);
      }

      int j2 = l + i + 4;
      int l1 = i1 + i - 3;
      g.fill(j2, l1, j2 + i * 2, l1 + i, Ui.mix(-16316144, -8355712, 0.46F));
      Ui.box(g, j2, l1, i * 2, i, -8355712);
   }

   private static void bug(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = y + (h - 20) / 2;
      g.text(font, Ui.fit(font, "мод и карта:", w), x, i, -7699600, false);
      g.text(font, Ui.fit(font, "картографы", w), x, i + 10, -2057678, false);
   }

   @Environment(EnvType.CLIENT)
   private interface RowIcon {
      int draw(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5);
   }
}
