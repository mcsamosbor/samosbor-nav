package ru.samosbor.nav;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

@Environment(EnvType.CLIENT)
public class SamosborNavClient implements ClientModInitializer {
   private static Category category;
   static KeyMapping toggle;
   static KeyMapping cancel;
   static KeyMapping mapPos;
   static KeyMapping open;
   static KeyMapping fixes;
   static KeyMapping zoomIn;
   static KeyMapping zoomOut;
   static KeyMapping voice;
   static KeyMapping skipFloor;
   static KeyMapping skipBlock;
   static KeyMapping skipStep;

   private static boolean undo() {
      return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
   }

   public static String keySignature() {
      return key(toggle) + key(cancel) + key(mapPos) + key(open) + key(zoomIn) + key(zoomOut) + key(voice) + key(skipFloor) + key(skipBlock) + key(skipStep);
   }

   public static String key(KeyMapping m) {
      if (m == null) {
         return "?";
      }

      String s = latinKey(KeyMappingHelper.getBoundKeyOf(m));
      if (s != null) {
         return s;
      }

      String s1 = m.getTranslatedKeyMessage().getString().trim();
      return s1.isEmpty() ? "?" : s1;
   }

   /** Латинская подпись клавиши независимо от раскладки; коды в 26.x — сканкоды SDL, а не символы. */
   private static String latinKey(Key k) {
      if (k == null || k.getType() != Type.KEYBOARD) {
         return null;
      }

      int i = k.getValue();
      if (i >= InputConstants.KEY_A && i <= InputConstants.KEY_Z) {
         return String.valueOf((char)('A' + i - InputConstants.KEY_A));
      }

      if (i >= InputConstants.KEY_1 && i <= InputConstants.KEY_9) {
         return String.valueOf((char)('1' + i - InputConstants.KEY_1));
      }

      return switch (i) {
         case InputConstants.KEY_0 -> "0";
         case InputConstants.KEY_APOSTROPHE -> "'";
         case InputConstants.KEY_COMMA -> ",";
         case InputConstants.KEY_MINUS -> "-";
         case InputConstants.KEY_PERIOD -> ".";
         case InputConstants.KEY_SLASH -> "/";
         case InputConstants.KEY_SEMICOLON -> ";";
         case InputConstants.KEY_EQUALS -> "=";
         case InputConstants.KEY_LBRACKET -> "[";
         case InputConstants.KEY_BACKSLASH -> "\\";
         case InputConstants.KEY_RBRACKET -> "]";
         case InputConstants.KEY_GRAVE -> "`";
         default -> null;
      };
   }

   @Override
   public void onInitializeClient() {
      NavSounds.register();
      CalibStore.load();
      GridConfig.load();
      NavApp.syncFromConfig();
      PinStore.load();
      Detour.load();
      AtlasStore.load();
      ServerLoc.register();
      MapData.ensure(ok -> {});
      category = Category.register(Identifier.fromNamespaceAndPath("samosbor-nav", "main"));
      // Не O: в 26.x это ванильный список друзей. Имя сменено с .open, чтобы старая привязка O не подхватилась из options.txt.
      open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.menu", Type.KEYBOARD, InputConstants.KEY_K, category));
      fixes = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.fixes", Type.KEYBOARD, InputConstants.KEY_J, category));
      toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.toggle", Type.KEYBOARD, InputConstants.KEY_MINUS, category));
      cancel = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.cancel", Type.KEYBOARD, InputConstants.KEY_BACKSLASH, category));
      mapPos = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.map", Type.KEYBOARD, InputConstants.KEY_APOSTROPHE, category));
      zoomIn = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.zoom-in", Type.KEYBOARD, InputConstants.KEY_PAGEUP, category));
      zoomOut = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.zoom-out", Type.KEYBOARD, InputConstants.KEY_PAGEDOWN, category));
      voice = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.voice", Type.KEYBOARD, InputConstants.KEY_EQUALS, category));
      skipFloor = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.skip-floor", Type.KEYBOARD, InputConstants.KEY_LBRACKET, category));
      skipBlock = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.skip-block", Type.KEYBOARD, InputConstants.KEY_RBRACKET, category));
      skipStep = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.samosbor-nav.skip-step", Type.KEYBOARD, InputConstants.KEY_SEMICOLON, category));
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("samosbor-nav", "hud"), NavHud::render);
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("samosbor-nav", "floor-check"), FloorWatch::render);
      NavCommands.register();
      ClientPreAttackCallback.EVENT.register((client, player, clicks) -> ZoneEditor.onAttack(client, player, clicks));
      UseBlockCallback.EVENT
         .register((player, world, hand, hit) -> (InteractionResult)(world.isClientSide() && ZoneEditor.on ? InteractionResult.FAIL : InteractionResult.PASS));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         WorldDetect.tick(client);
         WorldScan.tick(client);
         FloorWatch.tick(client);
         MapWatch.tick(client);
         ShopDump.tick(client);
         ShopBook.tick(client);
         MapData.tick();
         NavIo.flushTell(client);
         if (client.player != null) {
            RouteFollow.tick(client);
            Slime.tick(client);
            AliceNav.tick(client);
            NavApp.tickArrival();
            if (client.player.tickCount % 20 == 0) {
               ServerLoc.tick();
               if (!ZoneEditor.on && GridConfig.poll()) {
                  hint(client, "сетка: " + GridConfig.summary());
               }
            }
         } else {
            AliceTts.stop();
         }

         while (open.consumeClick()) {
            if (client.gui.screen() == null) {
               client.gui.setScreen(new NavScreen());
            }
         }

         while (fixes.consumeClick()) {
            if (client.gui.screen() == null) {
               client.gui.setScreen(new FixScreen());
            }
         }

         while (cancel.consumeClick()) {
            if (!(client.gui.screen() instanceof NavScreen)) {
               NavApp.clearRoute();
               hint(client, "маршрут сброшен");
            }
         }

         while (mapPos.consumeClick()) {
            hint(client, "карта " + GridConfig.cycleMap());
         }

         while (toggle.consumeClick()) {
            hint(client, GridConfig.toggleHud());
         }

         while (zoomIn.consumeClick()) {
            if (client.gui.screen() == null) {
               hint(client, GridConfig.nudgeHudZoom(1));
            }
         }

         while (zoomOut.consumeClick()) {
            if (client.gui.screen() == null) {
               hint(client, GridConfig.nudgeHudZoom(-1));
            }
         }

         while (voice.consumeClick()) {
            hint(client, AliceNav.repeat());
         }

         while (skipFloor.consumeClick()) {
            if (client.gui.screen() == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipFloor());
            }
         }

         while (skipBlock.consumeClick()) {
            if (client.gui.screen() == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipBlock());
            }
         }

         while (skipStep.consumeClick()) {
            if (client.gui.screen() == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipStep());
            }
         }

         ZoneEditor.tick(client);
      });
   }

   private static void hint(Minecraft client, String text) {
      LocalPlayer localplayer = client.player;
      if (localplayer != null) {
         localplayer.sendOverlayMessage(Component.literal("§bнавигатор §8· §7" + text));
      }
   }
}
