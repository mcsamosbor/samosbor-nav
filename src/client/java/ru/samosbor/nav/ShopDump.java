package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Запись меню торгомата в файл, чтобы понять, как сервер показывает товары и цены. Срабатывает на следующее открытое
 * меню после /sbscan shop, а при автоскане — на каждое меню торговли; вещи самого игрока не записываются, в сеть
 * ничего не уходит.
 */
@Environment(EnvType.CLIENT)
final class ShopDump {
   /** Предметы в меню приходят чуть позже самого окна. */
   private static final int SETTLE = 20;
   /** Сколько ждать список сделок, если он задержался. */
   private static final int GIVE_UP = 100;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static boolean armed;
   private static int open;
   private static boolean written;
   private static JsonObject target;

   private ShopDump() {
   }

   static String arm() {
      armed = true;
      open = 0;
      return "откройте торгомат: запишу одно следующее меню";
   }

   static void tick(Minecraft mc) {
      if (!armed && !WorldScan.auto() || mc.player == null) {
         return;
      }

      if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen) || screen.getMenu() == mc.player.inventoryMenu) {
         open = 0;
         written = false;
         target = target(mc.hitResult);
      } else if (!written && (armed || screen.getMenu() instanceof MerchantMenu) && ++open >= SETTLE) {
         // Сделки приходят отдельно от окна: пустой список не записываем, пока есть надежда.
         if (open >= GIVE_UP || !(screen.getMenu() instanceof MerchantMenu m) || !m.getOffers().isEmpty()) {
            armed = false;
            written = true;
            write(mc, screen);
         }
      }
   }

   private static JsonObject target(HitResult hit) {
      JsonObject o = new JsonObject();
      if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
         o.addProperty("block", block.getBlockPos().toShortString());
         o.addProperty("state", Minecraft.getInstance().level.getBlockState(block.getBlockPos()).toString());
      } else if (hit instanceof EntityHitResult entity) {
         o.addProperty("entity", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getEntity().getType()).toString());
         o.addProperty("pos", entity.getEntity().blockPosition().toShortString());
      }

      return o;
   }

   private static void write(Minecraft mc, AbstractContainerScreen<?> screen) {
      JsonObject root = new JsonObject();
      root.addProperty("map", GridConfig.mapId);
      root.addProperty("title", screen.getTitle().getString());
      root.addProperty("menu", screen.getMenu().getClass().getSimpleName());
      WorldScan.Area area = WorldScan.area(mc);
      root.addProperty("place", area == null ? "" : area.title());
      root.add("target", target);
      int count;
      if (screen.getMenu() instanceof MerchantMenu merchant) {
         // В ячейках такого меню может лежать плата самого игрока, поэтому берутся только сделки.
         JsonArray offers = new JsonArray();
         merchant.getOffers().forEach(offer -> offers.add(offer(offer)));
         root.addProperty("level", merchant.getTraderLevel());
         root.add("offers", offers);
         count = offers.size();
      } else {
         JsonArray slots = slots(mc, screen);
         root.add("slots", slots);
         count = slots.size();
      }

      String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
      boolean ok = NavIo.writeAtomic(WorldScan.dir().resolve(GridConfig.mapId).resolve("shop_" + stamp + ".json"), GSON.toJson(root), "меню торгомата");
      if (ok) {
         ShopBook.changed();
         NavIo.tell("меню «" + screen.getTitle().getString() + "» записано, предметов: " + count);
      }
   }

   private static JsonArray slots(Minecraft mc, AbstractContainerScreen<?> screen) {
      JsonArray slots = new JsonArray();
      for (Slot slot : screen.getMenu().slots) {
         if (slot.container != mc.player.getInventory() && !slot.getItem().isEmpty()) {
            JsonObject o = item(slot.getItem());
            o.addProperty("slot", slot.index);
            slots.add(o);
         }
      }

      return slots;
   }

   private static JsonObject offer(MerchantOffer offer) {
      JsonObject o = new JsonObject();
      o.add("sells", item(offer.getResult()));
      o.add("price", item(offer.getCostA()));
      if (!offer.getCostB().isEmpty()) {
         o.add("price_extra", item(offer.getCostB()));
      }

      if (offer.getBaseCostA().getCount() != offer.getCostA().getCount()) {
         o.addProperty("price_base", offer.getBaseCostA().getCount());
      }

      o.addProperty("uses", offer.getUses());
      o.addProperty("max_uses", offer.getMaxUses());
      o.addProperty("sold_out", offer.isOutOfStock());
      return o;
   }

   private static JsonObject item(ItemStack stack) {
      JsonObject o = new JsonObject();
      o.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
      o.addProperty("count", stack.getCount());
      o.addProperty("name", stack.getHoverName().getString());
      ItemLore lore = stack.get(DataComponents.LORE);
      if (lore != null && !lore.lines().isEmpty()) {
         JsonArray lines = new JsonArray();
         lore.lines().forEach(line -> lines.add(line.getString()));
         o.add("lore", lines);
      }

      if (stack.get(DataComponents.ITEM_MODEL) != null) {
         o.addProperty("model", stack.get(DataComponents.ITEM_MODEL).toString());
      }

      if (stack.get(DataComponents.CUSTOM_MODEL_DATA) != null) {
         o.addProperty("model_data", stack.get(DataComponents.CUSTOM_MODEL_DATA).toString());
      }

      return o;
   }
}
