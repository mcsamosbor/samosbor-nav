package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

@Environment(EnvType.CLIENT)
public final class MapProbe {
   private MapProbe() {
   }

   public static List<String> dump() {
      List<String> list = new ArrayList<>();
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null && minecraft.level != null) {
         ItemStack itemstack = minecraft.player.getMainHandItem();
         list.add("рука: " + itemstack.getItem() + " x" + itemstack.getCount());
         list.add("имя: " + itemstack.getHoverName().getString());
         if (itemstack.isEmpty()) {
            return list;
         }

         ItemLore itemlore = itemstack.get(DataComponents.LORE);
         if (itemlore != null) {
            list.add("лор: " + itemlore);
         }

         Component component = itemstack.get(DataComponents.CUSTOM_NAME);
         if (component != null) {
            list.add("custom_name: " + component.getString());
         }

         CustomData customdata = itemstack.get(DataComponents.CUSTOM_DATA);
         if (customdata != null) {
            list.add("custom_data: " + customdata.copyTag());
         }

         itemstack.getComponents().forEach(typed -> {
            String s = String.valueOf(typed.type());
            if (!s.contains("lore") && !s.contains("custom_name") && !s.contains("custom_data")) {
               String s1 = String.valueOf(typed.value());
               if (s1.length() > 180) {
                  s1 = s1.substring(0, 180) + "…";
               }

               list.add("comp " + s + " = " + s1);
            }
         });
         MapId mapid = itemstack.get(DataComponents.MAP_ID);
         if (mapid == null) {
            list.add("это не filled_map (нет map_id) — картинка кастомная, текста в NBT может не быть");
            return list;
         }

         list.add("map_id: " + mapid);
         MapItemSavedData mapitemsaveddata = MapItem.getSavedData(mapid, minecraft.level);
         if (mapitemsaveddata == null) {
            list.add("map data ещё не пришла");
            return list;
         }

         list.add(
            "map center "
               + mapitemsaveddata.centerX
               + " "
               + mapitemsaveddata.centerZ
               + " scale "
               + mapitemsaveddata.scale
               + " dim "
               + mapitemsaveddata.dimension
         );
         mapitemsaveddata.getDecorations().forEach(d -> list.add("декор " + d + " type=" + d.type() + " x=" + d.x() + " y=" + d.y() + " rot=" + d.rot()));
         byte[] abyte = mapitemsaveddata.colors;
         int i = 0;

         for (byte b0 : abyte) {
            if (b0 != 0) {
               i++;
            }
         }

         list.add("пикселей закрашено " + i + "/" + abyte.length + " (подписи скорее всего нарисованы, не текстом)");
         return list;
      } else {
         list.add("нет игрока");
         return list;
      }
   }
}
