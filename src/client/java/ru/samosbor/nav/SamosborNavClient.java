package ru.samosbor.nav;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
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
   static KeyMapping zoomIn;
   static KeyMapping zoomOut;
   static KeyMapping voice;
   static KeyMapping skipFloor;
   static KeyMapping skipBlock;
   static KeyMapping skipStep;

   private static boolean undo() {
      Window window = Minecraft.getInstance().getWindow();
      return InputConstants.isKeyDown(window, 340) || InputConstants.isKeyDown(window, 344);
   }

   public static String keySignature() {
      return key(toggle) + key(cancel) + key(mapPos) + key(open) + key(zoomIn) + key(zoomOut) + key(voice) + key(skipFloor) + key(skipBlock) + key(skipStep);
   }

   public static String key(KeyMapping m) {
      if (m == null) {
         return "?";
      }

      String s = latinKey(KeyBindingHelper.getBoundKeyOf(m));
      if (s != null) {
         return s;
      }

      String s1 = m.getTranslatedKeyMessage().getString().trim();
      return s1.isEmpty() ? "?" : s1;
   }

   private static String latinKey(Key k) {
      if (k != null && k.getType() == Type.KEYSYM) {
         int i = k.getValue();
         if ((i < 65 || i > 90) && (i < 48 || i > 57)) {
            return switch (i) {
               case 39 -> "'";
               case 44 -> ",";
               case 45 -> "-";
               case 46 -> ".";
               case 47 -> "/";
               case 59 -> ";";
               case 61 -> "=";
               case 91 -> "[";
               case 92 -> "\\";
               case 93 -> "]";
               case 96 -> "`";
               default -> null;
            };
         } else {
            return String.valueOf((char)i);
         }
      } else {
         return null;
      }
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
      open = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.open", Type.KEYSYM, 79, category));
      toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.toggle", Type.KEYSYM, 45, category));
      cancel = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.cancel", Type.KEYSYM, 92, category));
      mapPos = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.map", Type.KEYSYM, 39, category));
      zoomIn = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.zoom-in", Type.KEYSYM, 266, category));
      zoomOut = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.zoom-out", Type.KEYSYM, 267, category));
      voice = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.voice", Type.KEYSYM, 61, category));
      skipFloor = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.skip-floor", Type.KEYSYM, 91, category));
      skipBlock = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.skip-block", Type.KEYSYM, 93, category));
      skipStep = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.samosbor-nav.skip-step", Type.KEYSYM, 59, category));
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("samosbor-nav", "hud"), NavHud::render);
      NavCommands.register();
      ClientPreAttackCallback.EVENT.register((client, player, clicks) -> ZoneEditor.onAttack(client, player, clicks));
      UseBlockCallback.EVENT
         .register((player, world, hand, hit) -> (InteractionResult)(world.isClientSide() && ZoneEditor.on ? InteractionResult.FAIL : InteractionResult.PASS));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         MapData.tick();
         NavIo.flushTell(client);
         if (client.player != null) {
            RouteFollow.tick(client);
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
            if (client.screen == null) {
               client.setScreen(new NavScreen());
            }
         }

         while (cancel.consumeClick()) {
            if (!(client.screen instanceof NavScreen)) {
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
            if (client.screen == null) {
               hint(client, GridConfig.nudgeHudZoom(1));
            }
         }

         while (zoomOut.consumeClick()) {
            if (client.screen == null) {
               hint(client, GridConfig.nudgeHudZoom(-1));
            }
         }

         while (voice.consumeClick()) {
            hint(client, AliceNav.repeat());
         }

         while (skipFloor.consumeClick()) {
            if (client.screen == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipFloor());
            }
         }

         while (skipBlock.consumeClick()) {
            if (client.screen == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipBlock());
            }
         }

         while (skipStep.consumeClick()) {
            if (client.screen == null) {
               hint(client, undo() ? Detour.undoLast() : Detour.skipStep());
            }
         }

         ZoneEditor.tick(client);
      });
   }

   private static void hint(Minecraft client, String text) {
      LocalPlayer localplayer = client.player;
      if (localplayer != null) {
         localplayer.displayClientMessage(Component.literal("§bнавигатор §8· §7" + text), true);
      }
   }
}
