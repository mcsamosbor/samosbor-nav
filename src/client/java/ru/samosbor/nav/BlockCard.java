package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class BlockCard {
   private static final int ROW = 12;
   private static final int ICON = 9;
   private static final int HEAD = 40;
   private static final int PEEK = 4;
   private static final int BTN_H = 16;
   private static final int BOT = 8;
   private static final int FLOOR_H = 20;
   private static final int ACTIONS_H = 54;
   private static final int FULL_GAP = 6;

   private static int in() {
      return Ui.inner();
   }

   private BlockCard() {
   }

   public static BlockCard.Place place(Font font, MapData.Block b, int slot, boolean full, int x0, int top, int bottom, int screenW) {
      int i = full ? 252 : 200;
      int j = Math.max(8, Math.min(x0, screenW - i - 8));
      int k = Math.max(72, bottom - top);
      int l = fitShown(b, slot, full, k);
      int i1 = Math.max(0, rows(b, slot).size() - l);
      int j1 = height(full, l, i1);
      if (j1 > k) {
         j1 = k;
      }

      int k1 = bottom - j1;
      if (k1 < top) {
         k1 = top;
      }

      if (k1 + j1 > bottom) {
         k1 = Math.max(top, bottom - j1);
      }

      return new BlockCard.Place(j, k1, i, j1, l, i1);
   }

   public static boolean hit(BlockCard.Place p, int mx, int my) {
      return mx >= p.x && mx < p.x + p.w && my >= p.y && my < p.y + p.h;
   }

   public static int[] box(BlockCard.Place p) {
      return new int[]{p.x, p.y, p.w, p.h};
   }

   private static int chrome(boolean full) {
      int i = in() + 40 + in();
      if (full) {
         i += 80;
      }

      return i;
   }

   private static int height(boolean full, int shown, int hidden) {
      return chrome(full) + shown * 12 + (hidden > 0 ? 12 : 0);
   }

   private static int fitShown(MapData.Block b, int slot, boolean full, int maxH) {
      int i = rows(b, slot).size();
      int j = maxH - chrome(full);
      int k = Math.max(0, j / 12);
      int l = Math.min(i, k);
      if (!full) {
         l = Math.min(l, 8);
      }

      int i1 = i - l;
      if (i1 > 0 && l > 0 && height(full, l, i1) > maxH) {
         l = Math.max(0, l - 1);
      }

      return l;
   }

   public static void draw(GuiGraphicsExtractor g, Font font, MapData.Block b, int slot, BlockCard.Place p, boolean full, int mx, int my, BlockCard.Sink sink) {
      int i = p.x;
      int j = p.y;
      int k = p.w;
      int l = p.h;
      int i1 = p.shown;
      int j1 = p.hidden;
      List<BlockCard.Row> list = rows(b, slot);
      int k1 = in();
      int l1 = k - k1 * 2;
      Ui.glass(g, i, j, k, l, Ui.alpha(Style.cell(b), 0.9F), false);
      if (sink != null) {
         sink.zone("card", i, j, k, l, 0);
      }

      int i2 = i + k1;
      int j2 = j + k1;
      g.fill(i2, j2 + 2, i2 + 3, j2 + 12, Style.cell(b));
      String s = "эт. " + b.displayFloor(slot);
      int k2 = font.width(s);
      boolean flag = i2 + 8 + font.width(b.name) + 6 <= i2 + l1 - k2;
      int l2 = Math.max(12, l1 - 8 - (flag ? k2 + 6 : 0));
      Ui.full(g, font, b.name, i2 + 8, j2 + 2, l2, 9, -1647420);
      if (flag) {
         g.text(font, s, i2 + l1 - k2, j2 + 2, -2057678, false);
      }

      String s1 = Style.TYPE_RU.getOrDefault(b.type, b.type);
      String s2 = b.minFloor + ".." + b.maxFloor;
      int i3 = font.width(s2);
      g.text(font, Ui.fit(font, s1, Math.max(20, l1 - i3 - 6)), i2, j2 + 14, -7699600, false);
      g.text(font, s2, i2 + l1 - i3, j2 + 14, -10857144, false);
      Ui.hLine(g, i2, j2 + 40 - 6, l1, Ui.alpha(-11909832, 0.9F));
      int j3 = j2 + 40;
      if (full) {
         j3 = drawFloor(g, font, b, slot, i, j3, k, sink);
         j3 = drawActions(g, font, b, slot, i, j3, k, sink);
         j3 += 6;
      }

      int k3 = j + l - k1 - (j1 > 0 ? 12 : 0);

      for (int l3 = 0; l3 < i1 && l3 < list.size() && (j3 + 12 <= k3 || j1 != 0) && j3 + 10 <= j + l - 6; l3++) {
         chip(g, font, i2, j3, l1, list.get(l3));
         j3 += 12;
      }

      if (j1 > 0 && j3 + 8 <= j + l - 6) {
         g.text(font, Ui.fit(font, more(j1), l1), i2, j3 + 1, -10857144, false);
      }
   }

   private static int drawFloor(GuiGraphicsExtractor g, Font font, MapData.Block b, int slot, int x, int y, int w, BlockCard.Sink sink) {
      int i = in();
      int j = x + i;
      int k = 18;
      boolean flag = slot > b.minSlot();
      boolean flag1 = slot < b.maxSlot();
      plate(g, font, sink, "card.floor-", "◀", j, y, k, 16, flag);
      String s = "эт. " + b.displayFloor(slot);
      int l = j + k + 4;
      int i1 = w - i * 2 - k * 2 - 8;
      Ui.well(g, l, y, i1, 16, true);
      g.text(font, s, l + Math.max(0, (i1 - font.width(s)) / 2), Ui.labelY(y, 16), -2057678, false);
      plate(g, font, sink, "card.floor+", "▶", x + w - i - k, y, k, 16, flag1);
      return y + 20;
   }

   private static int drawActions(GuiGraphicsExtractor g, Font font, MapData.Block b, int slot, int x, int y, int w, BlockCard.Sink sink) {
      int i = in();
      int j = 4;
      int k = (w - i * 2 - j) / 2;
      int l = x + i;
      plate(g, font, sink, "card.from", "отсюда", l, y, k, 16, true);
      plate(g, font, sink, "card.dest", "сюда", l + k + j, y, k, 16, true);
      int i1 = y + 16 + 3;
      boolean flag = Detour.kept(b.id, slot);
      boolean flag1 = Detour.keptBlock(b.id);
      plate(g, font, sink, "card.skipf", flag ? Words.keep() : Words.skipFloor(Detour.banned(b.id, slot)), l, i1, k, 16, true);
      plate(g, font, sink, "card.skipb", flag1 ? Words.keep() : Words.skipBlock(Detour.bannedBlock(b.id)), l + k + j, i1, k, 16, true);
      int j1 = i1 + 16 + 3;
      plate(g, font, sink, "card.pin", "метка", l, j1, k, 16, true);
      return y + 54;
   }

   private static void plate(GuiGraphicsExtractor g, Font font, BlockCard.Sink sink, String id, String label, int x, int y, int w, int h, boolean on) {
      boolean flag = sink != null && sink.zone(id, x, y, w, h, 0);
      Ui.plate(g, x, y, w, h, flag, false, on ? -2057678 : -10857144);
      int i = !on ? -10857144 : Ui.plateInk(false, flag, -2057678);
      String s = Ui.fit(font, label, w - 8);
      g.text(font, s, x + (w - font.width(s)) / 2, Ui.labelY(y, h), i, false);
   }

   private static String more(int n) {
      return "и ещё " + n;
   }

   private static List<BlockCard.Row> rows(MapData.Block b, int slot) {
      List<BlockCard.Row> list = new ArrayList<>();
      int i = b.displayNumber(slot);

      for (MapData.Flight mapdata$flight : b.flights) {
         boolean flag = !b.flightBlocked(slot, mapdata$flight.pos);
         String s = mapdata$flight.via();
         list.add(new BlockCard.Row(SiteBlock.iconOf(mapdata$flight.type), flag ? s : s + " · на этом этаже нет", flag));
      }

      if (b.hallStairs(slot) != null) {
         list.add(new BlockCard.Row("stairs", "посреди коридора лестница вверх", true));
      } else if (b.hallStairs(slot - 1) != null) {
         list.add(new BlockCard.Row("stairs", "посреди коридора лестница вниз", true));
      } else if ("solid".equals(b.fence(slot))) {
         list.add(new BlockCard.Row("board", "посреди коридора не пройти", true));
      } else if ("hole".equals(b.fence(slot))) {
         list.add(new BlockCard.Row("board", "посреди коридора решётка с проходом", true));
      }

      Set<String> set = new HashSet<>();

      for (MapData.Link mapdata$link : MapData.LINKS) {
         String s5 = doorText(b, slot, i, mapdata$link, true);
         if (s5 == null) {
            s5 = doorText(b, slot, i, mapdata$link, false);
         }

         if (s5 != null && set.add(s5)) {
            list.add(new BlockCard.Row("circle_up", s5, true));
         }
      }

      if (set.isEmpty()) {
         list.add(new BlockCard.Row("board", "тупик: перехода нет", true));
      }

      Map<String, int[]> map = new LinkedHashMap<>();
      Map<String, MapData.Place> map1 = new LinkedHashMap<>();

      for (MapData.Place mapdata$place : b.places) {
         String s1 = mapdata$place.type + ":" + mapdata$place.floor;
         int[] aint = map.computeIfAbsent(s1, k -> new int[]{0});
         aint[0]++;
         map1.putIfAbsent(s1, mapdata$place);
      }

      for (Entry<String, MapData.Place> entry : map1.entrySet()) {
         MapData.Place mapdata$place1 = entry.getValue();
         int j = map.get(entry.getKey())[0];
         boolean flag1 = b.placeOnSlot(mapdata$place1, slot);
         boolean flag2 = "place".equals(NavApp.destKind)
            && mapdata$place1.type.equals(NavApp.destType)
            && (NavApp.destId < 0 || NavApp.destId == b.id)
            && (NavApp.destFloor == null || b.placeSlot(mapdata$place1.floor) == NavApp.destFloor);
         String s2 = Style.PLACE_RU.getOrDefault(mapdata$place1.type, mapdata$place1.type);
         String s3 = j > 1 ? s2 + " ×" + j + " эт. " + mapdata$place1.floor : s2 + " эт. " + mapdata$place1.floor;
         if (b.hazardous()) {
            s3 = s3 + " · не работает";
         }

         String s4 = SiteIcons.place(mapdata$place1.type);
         list.add(new BlockCard.Row(s4 != null ? s4 : "board", s3, !b.hazardous() && (flag1 || flag2)));
      }

      for (PinStore.Pin pinstore$pin : PinStore.onBlock(b.id)) {
         boolean flag3 = pinstore$pin.floor == slot || pinstore$pin.floor == i;
         list.add(new BlockCard.Row("board", PinStore.title(pinstore$pin) + " эт. " + pinstore$pin.floor, flag3));
      }

      if (b.hasRoof) {
         list.add(new BlockCard.Row("roof", "крыша", b.displayNumber(slot) == b.maxFloor));
      }

      if (b.floodFloor != null) {
         list.add(new BlockCard.Row("flood", "затопление до эт. " + b.floodFloor, b.flooded(slot)));
      }

      list.sort((a, c) -> Boolean.compare(c.hot(), a.hot()));
      return list;
   }

   private static String doorText(MapData.Block b, int slot, int display, MapData.Link l, boolean from) {
      int i = from ? l.fromId : l.toId;
      int j = from ? l.fromFloor : l.toFloor;
      if (i == b.id && (j == slot || j == display)) {
         MapData.Block mapdata$block = MapData.byId(from ? l.toId : l.fromId);
         if (mapdata$block == null) {
            return null;
         }

         int k = from ? l.toFloor : l.fromFloor;
         return "в " + mapdata$block.name + " эт. " + mapdata$block.displayFloor(k);
      } else {
         return null;
      }
   }

   private static void chip(GuiGraphicsExtractor g, Font font, int x, int y, int inner, BlockCard.Row row) {
      boolean flag = row.hot();
      SiteIcons.draw(g, row.icon(), x + 1, y + 2, 9, flag ? -1 : -3355444);
      g.text(font, Ui.fit(font, row.text(), inner - 16), x + 14, y + 2, flag ? -1647420 : -10857144, false);
   }

   @Environment(EnvType.CLIENT)
   public record Place(int x, int y, int w, int h, int shown, int hidden) {
   }

   @Environment(EnvType.CLIENT)
   private record Row(String icon, String text, boolean hot) {
   }

   @FunctionalInterface
   @Environment(EnvType.CLIENT)
   public interface Sink {
      boolean zone(String var1, int var2, int var3, int var4, int var5, int var6);
   }
}
