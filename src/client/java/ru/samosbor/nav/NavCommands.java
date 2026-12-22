package ru.samosbor.nav;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public final class NavCommands {
   private NavCommands() {
   }

   public static void register() {
      ClientCommandRegistrationCallback.EVENT
         .register(
            (dispatcher, access) -> {
               dispatcher.register(
                  ClientCommands.literal("sbcal")
                     .then(
                        ClientCommands.argument("rest", StringArgumentType.greedyString())
                           .executes(ctx -> parseCal(StringArgumentType.getString(ctx, "rest")))
                     )
               );
               dispatcher.register(ClientCommands.literal("sblist").executes(ctx -> list()));
               dispatcher.register(ClientCommands.literal("sbcalreset").executes(ctx -> {
                  CalibStore.clear();
                  msg("калибровка стёрта");
                  return 1;
               }));
               dispatcher.register(ClientCommands.literal("sbprobe").executes(ctx -> probe()));
               dispatcher.register(
                  ClientCommands.literal("sbgrid")
                     .executes(ctx -> gridShow())
                     .then(
                        ClientCommands.argument("rest", StringArgumentType.greedyString())
                           .executes(ctx -> gridApply(StringArgumentType.getString(ctx, "rest")))
                     )
               );
               dispatcher.register(ClientCommands.literal("sbgridreload").executes(ctx -> {
                  GridConfig.load();
                  msg("сетка из файла: " + GridConfig.summary());
                  return 1;
               }));
               dispatcher.register(ClientCommands.literal("sbgridreset").executes(ctx -> {
                  GridConfig.reset();
                  msg("сетка сброшена: " + GridConfig.summary());
                  return 1;
               }));
               dispatcher.register(ClientCommands.literal("sbcancel").executes(ctx -> {
                  NavApp.clearRoute();
                  msg("маршрут сброшен");
                  return 1;
               }));
               dispatcher.register(ClientCommands.literal("sbmap").executes(ctx -> {
                  msg("карта HUD: " + GridConfig.cycleMap());
                  return 1;
               }).then(ClientCommands.argument("rest", StringArgumentType.greedyString()).executes(ctx -> {
                  msg("карта HUD: " + GridConfig.setMap(StringArgumentType.getString(ctx, "rest")));
                  return 1;
               })));
               dispatcher.register(ClientCommands.literal("sbfollow").executes(ctx -> {
                  RouteFollow.enabled = !RouteFollow.enabled;
                  msg(Words.guideStatus(RouteFollow.enabled));
                  return 1;
               }));
               dispatcher.register(
                  ClientCommands.literal("sbadd")
                     .then(
                        ClientCommands.argument("rest", StringArgumentType.greedyString())
                           .executes(ctx -> atlasAdd(StringArgumentType.getString(ctx, "rest")))
                     )
               );
               dispatcher.register(
                  ClientCommands.literal("sbdel").then(ClientCommands.argument("rest", StringArgumentType.greedyString()).executes(ctx -> {
                     msg(AtlasStore.remove(StringArgumentType.getString(ctx, "rest")));
                     return 1;
                  }))
               );
               var world = ClientCommands.literal("sbworld").executes(ctx -> {
                  msg("карта: " + GridConfig.mapName() + " · сменить: /sbworld main или /sbworld pve");
                  return 1;
               });
               for (String id : GridConfig.MAP_IDS) {
                  world.then(ClientCommands.literal(id).executes(ctx -> {
                     msg(GridConfig.setWorld(id));
                     WorldDetect.remember(id);
                     return 1;
                  }));
               }
               dispatcher.register(world);
               dispatcher.register(ClientCommands.literal("sbscan").executes(ctx -> {
                  msg(WorldScan.now());
                  return 1;
               }).then(ClientCommands.literal("auto").executes(ctx -> {
                  msg(WorldScan.toggleSave());
                  return 1;
               })).then(ClientCommands.literal("shop").executes(ctx -> {
                  msg(ShopDump.arm());
                  return 1;
               })).then(ClientCommands.literal("status").executes(ctx -> {
                  msg(WorldScan.status());
                  return 1;
               })));
               dispatcher.register(ClientCommands.literal("sbatlas").executes(ctx -> atlasList()));
               dispatcher.register(
                  ClientCommands.literal("sblink")
                     .then(
                        ClientCommands.argument("rest", StringArgumentType.greedyString())
                           .executes(ctx -> atlasLink(StringArgumentType.getString(ctx, "rest")))
                     )
               );
               dispatcher.register(ClientCommands.literal("sbnav").executes(ctx -> {
                  Minecraft.getInstance().gui.setScreen(new NavScreen());
                  return 1;
               }));
               dispatcher.register(
                  ClientCommands.literal("sbvoice")
                     .executes(ctx -> voice(""))
                     .then(
                        ClientCommands.argument("rest", StringArgumentType.greedyString())
                           .executes(ctx -> voice(StringArgumentType.getString(ctx, "rest")))
                     )
               );
               dispatcher.register(ClientCommands.literal("sbzones").executes(ctx -> {
                  msg(ZoneEditor.toggle());
                  return 1;
               }).then(ClientCommands.literal("reset").executes(ctx -> {
                  msg(ZoneEditor.resetLooked());
                  return 1;
               })).then(ClientCommands.literal("resetall").executes(ctx -> {
                  msg(ZoneEditor.resetAll());
                  return 1;
               })).then(ClientCommands.literal("size").then(ClientCommands.argument("rest", StringArgumentType.greedyString()).executes(ctx -> {
                  msg(ZoneEditor.setSize(StringArgumentType.getString(ctx, "rest")));
                  return 1;
               }))).then(ClientCommands.literal("pos").then(ClientCommands.argument("rest", StringArgumentType.greedyString()).executes(ctx -> {
                  msg(ZoneEditor.setPos(StringArgumentType.getString(ctx, "rest")));
                  return 1;
               }))).then(ClientCommands.argument("rest", StringArgumentType.greedyString()).executes(ctx -> {
                  msg(GridConfig.applyLine(StringArgumentType.getString(ctx, "rest")));
                  return 1;
               })));
            }
         );
   }

   private static int parseCal(String rest) {
      rest = rest.trim();
      if (rest.isEmpty()) {
         msg("напиши блок и этаж, например: /sbcal Н-73 -9");
         return 0;
      }

      String s = rest;
      int i = 0;
      int j = rest.lastIndexOf(32);
      if (j > 0) {
         try {
            i = Integer.parseInt(rest.substring(j + 1).trim());
            s = rest.substring(0, j).trim();
         } catch (NumberFormatException numberformatexception) {
            s = rest;
         }
      }

      return cal(s, i);
   }

   private static int cal(String block, int floor) {
      LocalPlayer localplayer = Minecraft.getInstance().player;
      if (localplayer == null) {
         return 0;
      }

      CalibStore.Point calibstore$point = CalibStore.add(block, floor, localplayer.getX(), localplayer.getY(), localplayer.getZ());
      MapData.Block mapdata$block = MapData.byName(block);
      if (mapdata$block != null) {
         NavApp.setFrom(mapdata$block, mapdata$block.placeSlot(floor));
      }

      msg(
         String.format(
            "запомнил %s эт.%d  (%.1f %.1f %.1f)", calibstore$point.block, calibstore$point.floor, calibstore$point.x, calibstore$point.y, calibstore$point.z
         )
      );
      return 1;
   }

   private static int list() {
      if (CalibStore.points().isEmpty()) {
         msg("точек калибровки нет. Открой навигатор: " + SamosborNavClient.key(SamosborNavClient.open));
         return 1;
      }

      int i = 1;

      for (CalibStore.Point calibstore$point : CalibStore.points()) {
         msg(
            String.format(
               "%d. %s эт.%d   %.0f %.0f %.0f", i++, calibstore$point.block, calibstore$point.floor, calibstore$point.x, calibstore$point.y, calibstore$point.z
            )
         );
      }

      return 1;
   }

   private static int probe() {
      LocalPlayer localplayer = Minecraft.getInstance().player;
      ServerLoc.tick();
      msg("сервер: " + (ServerLoc.block == null ? "блок не виден" : ServerLoc.label()));
      if (localplayer != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
         if (!MapData.ready) {
            msg("сетка: карта ещё не загрузилась — " + MapData.error);
         } else if (worldguess$hit == null) {
            msg("сетка: мимо клеток, блоков " + MapData.BLOCKS.size());
         } else {
            msg(
               "сетка: "
                  + worldguess$hit.block.name
                  + " эт."
                  + WorldGuess.floorLabel(worldguess$hit.block, localplayer.getY())
                  + " слой "
                  + worldguess$hit.worldLayer
                  + "  "
                  + WorldGuess.xMin(worldguess$hit.block)
                  + ".."
                  + WorldGuess.xMax(worldguess$hit.block)
                  + " / "
                  + WorldGuess.zMin(worldguess$hit.block)
                  + ".."
                  + WorldGuess.zMax(worldguess$hit.block)
            );
         }

         msg(
            String.format("xyz %.1f %.1f %.1f  слойY %d", localplayer.getX(), localplayer.getY(), localplayer.getZ(), WorldGuess.worldLayer(localplayer.getY()))
         );
      }

      if (!ServerLoc.lastText.isEmpty()) {
         msg("текст: " + ServerLoc.lastText);
      }

      for (String s : MapProbe.dump()) {
         msg(s);
      }

      if (ServerLoc.rawDump.isEmpty()) {
         msg("scoreboard пустой");
      } else {
         for (String s1 : ServerLoc.rawDump.split("\n")) {
            if (!s1.isBlank()) {
               msg(s1);
            }
         }
      }

      return 1;
   }

   private static int atlasAdd(String rest) {
      rest = rest.replace('−', '-').trim();
      if (rest.isEmpty()) {
         msg("пример: /sbadd Л-83 -16   или /sbadd Ф-30 -13 left frozen");
         return 0;
      }

      String[] astring = rest.split("\\s+");
      String s = astring[0];
      Integer integer = null;
      String s1 = "left";
      String s2 = "residential";

      for (int i = 1; i < astring.length; i++) {
         String s3 = AtlasStore.dirOf(astring[i]);
         String s4 = AtlasStore.typeOf(astring[i]);
         if (s3 != null) {
            s1 = s3;
         } else if (s4 != null) {
            s2 = s4;
         } else {
            try {
               integer = Integer.parseInt(astring[i]);
            } catch (NumberFormatException numberformatexception) {
               s = s + " " + astring[i];
            }
         }
      }

      if (integer == null) {
         msg("нужен этаж: /sbadd Л-83 -16");
         return 0;
      } else {
         msg(AtlasStore.upsertHere(s, integer, s1, s2));
         return 1;
      }
   }

   private static int atlasList() {
      if (AtlasStore.blocks().isEmpty()) {
         msg("атлас пуст. встань в новый блок и /sbadd Л-83 -16");
         return 1;
      }

      for (AtlasStore.Entry atlasstore$entry : AtlasStore.blocks()) {
         msg(
            atlasstore$entry.name
               + " эт."
               + atlasstore$entry.minFloor
               + ".."
               + atlasstore$entry.maxFloor
               + "  "
               + atlasstore$entry.direction
               + "  "
               + atlasstore$entry.type
               + "  "
               + atlasstore$entry.positionX
               + ","
               + atlasstore$entry.positionY
         );
      }

      for (AtlasStore.Link atlasstore$link : AtlasStore.links()) {
         msg("↔ " + atlasstore$link.from + " эт." + atlasstore$link.fromFloor + " — " + atlasstore$link.to + " эт." + atlasstore$link.toFloor);
      }

      return 1;
   }

   private static int atlasLink(String rest) {
      String[] astring = rest.trim().split("\\s+");
      if (astring.length < 2) {
         msg("пример: /sblink Л-83 Л-93   или /sblink Л-83 -16 Л-93 5");
         return 0;
      }

      if (astring.length >= 4) {
         try {
            msg(AtlasStore.link(astring[0], astring[2], Integer.parseInt(astring[1].replace('−', '-')), Integer.parseInt(astring[3].replace('−', '-'))));
            return 1;
         } catch (NumberFormatException numberformatexception) {
            msg("этажи должны быть числами");
            return 0;
         }
      } else {
         MapData.Block mapdata$block = MapData.byName(astring[0]);
         MapData.Block mapdata$block1 = MapData.byName(astring[1]);
         int i = mapdata$block != null ? mapdata$block.minFloor : 0;
         int j = mapdata$block1 != null ? mapdata$block1.minFloor : 0;
         LocalPlayer localplayer = Minecraft.getInstance().player;
         if (localplayer != null) {
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
            if (worldguess$hit != null && mapdata$block != null && worldguess$hit.block.id == mapdata$block.id) {
               i = worldguess$hit.localFloor;
            }
         }

         msg(AtlasStore.link(astring[0], astring[1], i, j));
         return 1;
      }
   }

   private static int gridShow() {
      msg(GridConfig.summary());
      LocalPlayer localplayer = Minecraft.getInstance().player;
      if (localplayer != null) {
         msg(String.format("карта: %s · мир %s · xyz %.1f %.1f %.1f", GridConfig.mapName(), localplayer.level().dimension().identifier(), localplayer.getX(), localplayer.getY(), localplayer.getZ()));
      }
      msg("вставь: /sbgrid X0=-28 Z0=-15   файл сам подхватится");
      return 1;
   }

   private static int gridApply(String rest) {
      msg(GridConfig.applyLine(rest));
      return 1;
   }

   private static int voice(String rest) {
      rest = rest.trim();
      if (rest.isEmpty()) {
         msg(GridConfig.toggleTts());
         if (GridConfig.ttsOn) {
            AliceNav.say(Voice.get().listen());
         } else {
            AliceTts.stop();
         }

         return 1;
      } else {
         String s = rest.toLowerCase();
         if (s.startsWith("key ") || s.startsWith("ключ ")) {
            String s1 = rest.substring(rest.indexOf(32) + 1).trim();
            AliceTts.clearWarn();
            if (!s1.isEmpty() && !s1.equalsIgnoreCase("clear") && !s1.equals("сброс")) {
               GridConfig.fishKey = s1;
               GridConfig.save();
               msg("ключ fish записан · /sbvoice test");
               return 1;
            } else {
               GridConfig.fishKey = "";
               GridConfig.save();
               msg("ключ fish стёрт");
               return 1;
            }
         } else {
            if (s.equals("test") || s.equals("тест")) {
               GridConfig.ttsOn = true;
               GridConfig.save();
               AliceTts.clearWarn();
               AliceNav.say(Voice.get().hello);
               msg("тест голоса · " + FishAlice.status());
               return 1;
            }

            if (s.equals("on") || s.equals("вкл")) {
               GridConfig.ttsOn = true;
               GridConfig.save();
               AliceNav.say(Voice.get().listen());
               msg("голос вкл · " + FishAlice.status());
               return 1;
            }

            if (s.equals("off") || s.equals("выкл")) {
               GridConfig.ttsOn = false;
               GridConfig.save();
               AliceTts.stop();
               msg("голос выкл");
               return 1;
            }

            if (!s.equals("status") && !s.equals("статус")) {
               for (Voice voice : Voice.ALL) {
                  if (voice.id.equals(s) || voice.label.equals(s)) {
                     GridConfig.ttsVoice = voice.id;
                     GridConfig.ttsOn = true;
                     GridConfig.save();
                     AliceTts.clearWarn();
                     AliceNav.say(voice.hello);
                     msg("голос " + voice.label() + " · " + FishAlice.status());
                     return 1;
                  }
               }

               if (!s.startsWith("vol ") && !s.startsWith("громкость ")) {
                  msg("ключ проще вставить в настройках (≡) → озвучка. Команды: /sbvoice test, /sbvoice алиса, /sbvoice key КЛЮЧ");
                  return 1;
               }

               try {
                  GridConfig.ttsVol = (float)Math.max(0.0, Math.min(1.0, Double.parseDouble(rest.substring(rest.indexOf(32) + 1).trim().replace(',', '.'))));
                  GridConfig.save();
                  msg("громкость " + GridConfig.ttsVol);
               } catch (NumberFormatException numberformatexception) {
                  msg("громкость 0…1");
               }

               return 1;
            } else {
               msg(FishAlice.status() + " · " + Voice.get().label());
               return 1;
            }
         }
      }
   }

   private static void msg(String s) {
      LocalPlayer localplayer = Minecraft.getInstance().player;
      if (localplayer != null) {
         localplayer.sendSystemMessage(Component.literal("§bнавигатор §8· §f" + s));
      }
   }
}
