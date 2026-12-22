package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class BlockMarks {
   private static final String[] TILE_PLACES = new String[]{
      "liquidator", "repairman", "cleaner", "plumber", "hospital", "theatre", "party", "generator", "board", "shop"
   };

   private BlockMarks() {
   }

   public static List<BlockMarks.Mark> of(MapData.Block b, int slot) {
      List<BlockMarks.Mark> list = new ArrayList<>();
      if (b != null && !b.isPipe) {
         boolean flag = false;
         boolean flag1 = false;
         boolean flag2 = false;
         boolean flag3 = false;
         boolean flag4 = false;
         boolean flag5 = false;

         for (MapData.Flight mapdata$flight : b.flights) {
            boolean flag6 = !b.flightBlocked(slot, mapdata$flight.pos);
            if ("elevator".equals(mapdata$flight.type)) {
               flag1 = true;
               flag4 |= flag6;
            } else if ("ladder_elevator".equals(mapdata$flight.type)) {
               flag1 = true;
               flag2 = true;
               flag4 |= flag6;
               flag5 |= flag6;
            } else {
               flag = true;
               flag3 |= flag6;
            }
         }

         Map<String, String> map = b.passages.get(slot);
         if (map == null) {
            map = b.passages.get(b.displayNumber(slot));
         }

         if (map != null) {
            for (String s1 : map.values()) {
               if ("stairs_up".equals(s1) || "stairs_down".equals(s1)) {
                  flag = true;
                  flag3 = true;
               }
            }
         }

         if (flag) {
            list.add(new BlockMarks.Mark("stairs", flag3));
         }

         if (flag1) {
            list.add(new BlockMarks.Mark("elevator", flag4));
         }

         if (flag2) {
            list.add(new BlockMarks.Mark("ladder", flag5));
         }

         for (String s : TILE_PLACES) {
            boolean flag7 = false;
            boolean flag8 = false;

            for (MapData.Place mapdata$place : b.places) {
               if (s.equals(mapdata$place.type)) {
                  flag7 = true;
                  if (b.placeOnSlot(mapdata$place, slot)) {
                     flag8 = true;
                  }
               }
            }

            if (flag7) {
               list.add(new BlockMarks.Mark(s, flag8));
            }
         }

         if (b.hasSafePlace()) {
            list.add(new BlockMarks.Mark("safe", b.safeOnSlot(slot)));
         }

         if (b.hasRoof) {
            list.add(new BlockMarks.Mark("roof", false));
         }

         if (b.hasBalcony && b.displayNumber(slot) == b.maxFloor) {
            list.add(new BlockMarks.Mark("balcony", true));
         }

         if (b.floodFloor != null) {
            list.add(new BlockMarks.Mark("flood", b.flooded(slot)));
         }

         return list;
      } else {
         return list;
      }
   }

   public static void paintCell(GuiGraphicsExtractor g, Font font, MapData.Block b, int[] r, int layer, boolean you, boolean dest, boolean next, boolean hud) {
      paintCell(g, font, b, r, layer, you, dest, next, hud, null);
   }

   public static void paintCell(
      GuiGraphicsExtractor g, Font font, MapData.Block b, int[] r, int layer, boolean you, boolean dest, boolean next, boolean hud, Integer slotOverride
   ) {
      try {
         String s = "";
         if ("place".equals(NavApp.destKind) && (NavApp.destId < 0 || NavApp.destId == b.id)) {
            s = ShopBook.is(NavApp.destType) ? "shop" : NavApp.destType;
         }

         SiteBlock.draw(g, font, b, r, layer, you, dest, next, hud, s, slotOverride);
      } catch (RuntimeException runtimeexception) {
         NavIo.warnOnce("cell-" + b.id, "сбой отрисовки корпуса " + b.name, runtimeexception);
      }
   }

   private static int parseFloor(String display, MapData.Block b) {
      if (display != null && !display.isEmpty()) {
         int i = display.indexOf(47);

         try {
            return b.firstSlotOfDisplay(Integer.parseInt(i < 0 ? display : display.substring(0, i)));
         } catch (NumberFormatException numberformatexception) {
            return b.minSlot();
         }
      } else {
         return b.minSlot();
      }
   }

   public static String leftover(RouteState.Step step, WorldGuess.Hit hit) {
      if (step != null && "flight".equals(step.kind)) {
         int i = hit != null && hit.block.id == step.fromId ? hit.localFloor : step.fromFloor;
         int j = Math.abs(step.toFloor - i);
         MapData.Block mapdata$block = MapData.byId(step.fromId);
         String s = mapdata$block != null ? mapdata$block.displayFloor(i) : String.valueOf(i);
         String s1 = mapdata$block != null ? mapdata$block.displayFloor(step.toFloor) : String.valueOf(step.toFloor);
         return j <= 0 ? "этаж · переход" : j + " эт. " + (step.toFloor > i ? "вверх" : "вниз") + "  " + s + "→" + s1;
      } else {
         return null;
      }
   }

   @Environment(EnvType.CLIENT)
   public record Mark(String icon, boolean here) {
   }
}
