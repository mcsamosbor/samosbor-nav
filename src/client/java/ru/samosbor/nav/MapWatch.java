package ru.samosbor.nav;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Читает внутриигровую карту, пока она в руке: каких корпусов нет на сайте и у каких неверный слой. */
@Environment(EnvType.CLIENT)
final class MapWatch {
   private static final int PERIOD = 20;
   private static List<String> lines = List.of();

   private MapWatch() {
   }

   static List<String> lines() {
      return lines;
   }

   static void tick(Minecraft mc) {
      if (!WorldScan.auto() || mc.player == null || WorldDetect.outside()) {
         lines = List.of();
      } else if (mc.player.tickCount % PERIOD == 0) {
         MapItemSavedData map = held(mc);
         if (map == null) {
            lines = List.of();
            return;
         }

         // На лестнице между этажами неясно, какой слой сервер нарисовал: читаем, только когда игрок у пола.
         int layer = WorldGuess.worldLayer(mc.player.getY());
         double above = mc.player.getY() - (GridConfig.y0 + (layer - GridConfig.layer0) * GridConfig.floorH);
         List<MapRead.Label> labels = above < 2.5 ? read(mc, map) : List.of();
         if (!labels.isEmpty()) {
            String stale = FixList.see(labels, layer);
            lines = stale == null ? FixList.blocks(labels) : List.of(stale);
         }
      }
   }

   private static List<MapRead.Label> read(Minecraft mc, MapItemSavedData map) {
      for (MapDecoration d : map.getDecorations()) {
         if (d.getSpriteLocation().getPath().equals("player")) {
            return MapRead.read(
               map.colors,
               mc.player.getX() - d.x() / 2.0 - 64.0,
               mc.player.getZ() - d.y() / 2.0 - 64.0,
               (int)Math.round(GridConfig.x0),
               (int)Math.round(GridConfig.z0)
            );
         }
      }

      return List.of();
   }

   private static MapItemSavedData held(Minecraft mc) {
      for (ItemStack stack : List.of(mc.player.getMainHandItem(), mc.player.getOffhandItem())) {
         MapId id = stack.get(DataComponents.MAP_ID);
         MapItemSavedData data = id == null ? null : MapItem.getSavedData(id, mc.level);
         if (data != null && data.scale == 0) {
            return data;
         }
      }

      return null;
   }
}
