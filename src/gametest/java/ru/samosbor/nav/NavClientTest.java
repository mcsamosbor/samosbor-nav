package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

/** Прогон мода в настоящем клиенте на живой карте (нужен интернет, база только читается). */
public final class NavClientTest implements FabricClientGameTest {
   @Override
   public void runTest(ClientGameTestContext ctx) {
      ctx.getInput().resizeWindow(1600, 900);
      if (!WorldDetect.KNOWN.values().containsAll(GridConfig.MAP_IDS) || !GridConfig.MAP_IDS.containsAll(WorldDetect.KNOWN.values())) {
         throw new AssertionError("Список миров не совпадает со списком карт");
      }

      TestWorldSave save;
      try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
         save = world.getWorldSave();
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         world.getServer().runCommand("gamemode spectator @a");
         ctx.runOnClient(mc -> dumpFloors());

         MapData.Block from = ctx.computeOnClient(mc -> MapData.BLOCKS.stream().filter(b -> b.tallFloors.isEmpty()).findFirst().orElseThrow());
         check(ctx, world, from, from.minSlot());
         for (MapData.Block b : ctx.computeOnClient(mc -> List.copyOf(MapData.BLOCKS))) {
            if (b.tallFloors.containsValue(3)) {
               check(ctx, world, b, b.maxSlot());
            }
         }

         int slot = from.minSlot();
         tp(ctx, world, from, slot);
         MapData.Block to = ctx.computeOnClient(mc -> longestRoute(from, slot));
         ctx.waitTicks(30);
         log("маршрут " + from.name + " -> " + to.name + ", шагов " + ctx.computeOnClient(mc -> NavApp.current.steps.size()));
         ctx.takeScreenshot("1-hud-route");

         ctx.getInput().pressKey(InputConstants.KEY_K);
         ctx.waitForScreen(NavScreen.class);
         ctx.waitTicks(30);
         ctx.takeScreenshot("2-screen-route");
         for (int i = 0; i < 2; i++) {
            ctx.getInput().pressKey(InputConstants.KEY_RIGHT);
            ctx.waitTicks(5);
         }
         ctx.takeScreenshot("3-screen-step");
         clickMap(ctx);
         ctx.takeScreenshot("4-screen-clicked");
         ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
         ctx.waitFor(mc -> mc.gui.screen() == null);

         int main = ctx.computeOnClient(mc -> MapData.BLOCKS.size());
         ctx.runOnClient(mc -> GridConfig.setWorld("pve"));
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         int pve = ctx.computeOnClient(mc -> MapData.BLOCKS.size());
         // Точка со скриншота игрока: на внутриигровой карте это УК-5, этаж -8, у северного края.
         world.getServer().runCommand("tp @a -129.0 35.0 -46.5");
         ctx.waitFor(mc -> Math.abs(mc.player.getX() + 129) < 0.5 && Math.abs(mc.player.getY() - 35) < 0.5, 200);
         WorldGuess.Hit hit = ctx.computeOnClient(mc -> WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
         if (hit == null || !"УК-5".equals(hit.block.name) || !"-8".equals(hit.block.displayFloor(hit.localFloor))) {
            throw new AssertionError("PvE: ожидал УК-5 эт. -8, а вышло " + (hit == null ? "ничего" : hit.block.name + " слот " + hit.localFloor));
         }
         log("PvE: узнал УК-5 эт. -8");
         ctx.getInput().pressKey(InputConstants.KEY_K);
         ctx.waitForScreen(NavScreen.class);
         ctx.waitTicks(30);
         ctx.takeScreenshot("5-pve");
         ctx.getInput().setCursorPos(1463, 148);
         ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
         ctx.waitTicks(10);
         ctx.takeScreenshot("6-help");
         ctx.getInput().setCursorPos(287, 480);
         ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
         ctx.waitTicks(5);
         ctx.getInput().setCursorPos(900, 450);
         for (int i = 0; i < 40; i++) {
            ctx.getInput().scroll(-1.0);
            ctx.waitTick();
         }
         ctx.takeScreenshot("7-help-bugs");
         ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
         ctx.waitTicks(5);
         ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
         ctx.waitFor(mc -> mc.gui.screen() == null);
         // Сетки карт хранятся раздельно и переживают перечитывание файла.
         String grid = ctx.computeOnClient(mc -> {
            GridConfig.x0 += 1.0;
            GridConfig.save();
            GridConfig.load();
            return GridConfig.summary();
         });
         log("сетка PvE после правки: " + grid);
         ctx.runOnClient(mc -> GridConfig.setWorld("main"));
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         check(ctx, world, from, from.minSlot());
         log("сетка main: " + ctx.computeOnClient(mc -> GridConfig.summary()));
         log("блоков: main " + main + ", pve " + pve + ", снова main " + ctx.computeOnClient(mc -> MapData.BLOCKS.size()));
         // Игрок сам выбрал для этого мира PvE, потом заглянул на основную карту.
         ctx.runOnClient(mc -> {
            GridConfig.setWorld("pve");
            WorldDetect.remember("pve");
            GridConfig.setWorld("main");
            GridConfig.load();
         });
      }

      try (TestSingleplayerContext world = save.open()) {
         ctx.waitFor(mc -> "pve".equals(GridConfig.mapId), 200);
         ctx.waitFor(mc -> MapData.ready && MapData.BLOCKS.stream().anyMatch(b -> "УК-5".equals(b.name)), 1200);
         log("при повторном входе узнал мир: " + ctx.computeOnClient(mc -> GridConfig.mapName()));
         ctx.waitTicks(120);
      }

      // Чужое измерение на сервере — это лобби: там мод молчит.
      try (TestDedicatedServerContext server = ctx.worldBuilder().createServer(); TestDedicatedServerConnection connection = server.connect()) {
         ctx.waitTicks(120);
         if (!ctx.computeOnClient(mc -> WorldDetect.outside() && WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ()) == null)) {
            throw new AssertionError("Не узнал лобби");
         }
         log("лобби узнано");
         ctx.takeScreenshot("8-lobby");
      }
   }

   /** Правый клик по корпусу назначает цель, левый — нет: в 26.x у кнопок мыши сменились номера. */
   private static void clickMap(ClientGameTestContext ctx) {
      int before = destId(ctx);
      ctx.getInput().setCursorPos(700, 400);
      ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
      ctx.waitTicks(2);
      if (destId(ctx) != before) {
         throw new AssertionError("Левый клик сменил цель");
      }
      for (int x = 200; x < 840; x += 80) {
         ctx.getInput().setCursorPos(x, 690);
         ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
         ctx.waitTicks(2);
         int after = destId(ctx);
         if (after != before) {
            log("правый клик назначил цель: " + ctx.computeOnClient(mc -> MapData.byId(after).name));
            return;
         }
         // Первый клик мог попасть в открытую карточку: закрываем её пустым кликом по краю.
         ctx.getInput().setCursorPos(x, 250);
         ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
         ctx.waitTicks(2);
         int second = destId(ctx);
         if (second != before) {
            log("правый клик назначил цель: " + ctx.computeOnClient(mc -> MapData.byId(second).name));
            return;
         }
      }
      throw new AssertionError("Правый клик не назначил цель");
   }

   private static int destId(ClientGameTestContext ctx) {
      return ctx.computeOnClient(mc -> NavApp.destId);
   }

   private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, MapData.Block b, int slot) {
      double x = (WorldGuess.xMinD(b) + WorldGuess.xMaxD(b)) / 2.0;
      double z = (WorldGuess.zMinD(b) + WorldGuess.zMaxD(b)) / 2.0;
      int y = GridConfig.y0 + (b.layer + slot - GridConfig.layer0) * GridConfig.floorH + 2;
      world.getServer().runCommand("tp @a " + x + " " + y + " " + z);
      ctx.waitFor(mc -> mc.player != null && Math.abs(mc.player.getX() - x) < 0.5 && Math.abs(mc.player.getY() - y) < 0.5, 200);
   }

   private static void check(ClientGameTestContext ctx, TestSingleplayerContext world, MapData.Block b, int slot) {
      tp(ctx, world, b, slot);
      WorldGuess.Hit hit = ctx.computeOnClient(mc -> WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
      if (hit == null || hit.block.id != b.id || hit.localFloor != slot) {
         throw new AssertionError("Не узнал корпус " + b.name + " слот " + slot + ": " + (hit == null ? "ничего" : hit.block.name + " слот " + hit.localFloor));
      }
      log("узнал " + b.name + " эт. " + b.displayFloor(slot));
   }

   private static MapData.Block longestRoute(MapData.Block from, int slot) {
      MapData.Block best = null;
      int steps = 0;
      int found = 0;
      for (MapData.Block b : MapData.BLOCKS) {
         if (b.id != from.id) {
            NavApp.setFrom(from, slot, true);
            NavApp.setDestBlock(b, null);
            NavApp.recompute();
            if (NavApp.current != null) {
               found++;
               if (NavApp.current.steps.size() > steps) {
                  steps = NavApp.current.steps.size();
                  best = b;
               }
            }
         }
      }
      log("маршрут найден до " + found + " из " + (MapData.BLOCKS.size() - 1) + " корпусов");
      if (best == null) {
         throw new AssertionError("Ни одного маршрута");
      }
      NavApp.setFrom(from, slot, true);
      NavApp.setDestBlock(best, null);
      NavApp.recompute();
      return best;
   }

   /** Подписи этажей всех корпусов: сверяются с тем, что показывает сайт. */
   private static void dumpFloors() {
      JsonObject all = new JsonObject();
      for (MapData.Block b : MapData.BLOCKS) {
         JsonArray labels = new JsonArray();
         for (int i = b.minSlot(); i <= b.maxSlot(); i++) {
            labels.add(b.displayFloor(i));
         }
         all.add(String.valueOf(b.id), labels);
      }
      try {
         Files.writeString(Path.of("floors.json"), all.toString());
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }
   }

   private static void log(String s) {
      System.out.println("[nav-test] " + s);
   }
}
