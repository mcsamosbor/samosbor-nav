package ru.samosbor.nav;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Обход слизи на своей маленькой карте: два корпуса рядом, А (x -16..49) и Б (x 50..115), по два этажа (ноги на y 33 и 41).
 * Соединены на обоих этажах, стен нет, поэтому перекрыть этаж можно только полосой слизи во всю ширину.
 */
public final class NavSlimeTest implements FabricClientGameTest {
   private static final int A = 900001;
   private static final int B = 900002;

   @Override
   public void runTest(ClientGameTestContext ctx) {
      if (NavClientTest.skip("slime")) {
         return;
      }

      ctx.getInput().resizeWindow(1600, 900);
      try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
         int distance = ctx.computeOnClient(mc -> mc.options.renderDistance().get());
         view(ctx, 12);
         run(world, "gamemode spectator @a");
         run(world, "tp @a 49.5 33 -32.5 -90 0");
         ctx.waitFor(mc -> loaded(mc.level, -2, -4) && loaded(mc.level, 7, -1), 1200);
         run(world, "fill -18 32 -51 117 32 -15 stone");
         run(world, "fill -18 40 -51 117 40 -15 stone");
         // Лестница в левом верхнем углу корпуса А, над верхними ступеньками проём.
         for (int i = 0; i < 8; i++) {
            run(world, "setblock " + (-14 + i) + " " + (33 + i) + " -44 stone");
         }
         run(world, "fill -10 40 -44 -8 40 -44 air");
         run(world, "gamemode creative @a");
         run(world, "tp @a 10.5 33 -32.5 -90 0");
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         ctx.waitFor(mc -> Math.abs(mc.player.getX() - 10.5) < 0.1 && loaded(mc.level, -2, -4) && loaded(mc.level, 7, -4), 1200);
         ctx.waitTicks(20);
         ctx.runOnClient(mc -> MapData.commit(List.of(block(A, "А-1", 0), block(B, "Б-2", 2)), List.of(link(0), link(1))));

         expect(ctx.computeOnClient(mc -> !GridConfig.slimeAvoid), "настройка должна быть выключена по умолчанию");
         List<String> plain = route(ctx, 0);
         expect(!plain.contains(A + ":1"), "без слизи путь должен идти по нижнему этажу: " + plain);

         // Фиолетовая слизь поперёк нижнего этажа.
         run(world, "fill 30 33 -50 30 33 -16 snow");
         expect(route(ctx, 0).equals(plain), "выключенная настройка изменила путь");
         expect(slime(ctx).isEmpty(), "выключенная настройка предупредила о слизи");
         ctx.runOnClient(mc -> NavApp.toggleSlime());
         List<String> dodge = route(ctx, 0);
         // Вверх по одной лестнице, над лужей и вниз по другой.
         expect(dodge.contains(A + ":1"), "путь не обошёл фиолетовую слизь: " + dodge);
         expect(slime(ctx).isEmpty(), "чистый путь помечен слизью: " + slime(ctx));
         expect(
            ctx.computeOnClient(mc -> NavApp.alts.stream().anyMatch(p -> p.nodes.stream().noneMatch(n -> n.startsWith(A + ":1")) && p.slime.contains(A + ":0"))),
            "нет запасного пути напрямик через слизь"
         );
         ctx.waitTicks(20);
         ctx.takeScreenshot("slime-1-detour");

         // Чёрная слизь.
         run(world, "fill 30 33 -50 30 33 -16 moss_carpet");
         expect(route(ctx, 0).equals(dodge), "путь не обошёл чёрную слизь");

         // Остался чистый проход у стены: крюк не нужен.
         run(world, "fill 30 33 -49 30 33 -47 air");
         expect(route(ctx, 0).equals(plain), "путь ушёл на другой этаж, хотя лужу можно обойти");
         expect(slime(ctx).isEmpty(), "лужа, которую можно обойти, названа препятствием");

         // Слизь на обоих этажах: идём прямо, но предупреждаем.
         run(world, "fill 30 33 -50 30 33 -16 moss_carpet");
         run(world, "fill 30 41 -50 30 41 -16 snow");
         expect(route(ctx, 0).equals(plain), "слизь везде, а путь всё равно пошёл в обход");
         expect(slime(ctx).equals(List.of(A + ":0")), "не та слизь на пути: " + slime(ctx));
         String status = ctx.computeOnClient(mc -> NavApp.status);
         expect(status.contains("А-1"), "в строке состояния нет предупреждения: " + status);
         System.out.println("[nav-test] " + status);
         ctx.waitFor(mc -> Slime.ahead(), 40);
         ctx.waitTicks(5);
         ctx.takeScreenshot("slime-2-ahead");

         // Прошли слизь — плашка гаснет.
         run(world, "tp @a 40.5 33 -32.5 -90 0");
         ctx.waitFor(mc -> !Slime.ahead(), 40);
         run(world, "tp @a 10.5 33 -32.5 -90 0");

         // Слизь появилась, когда маршрут уже идёт.
         run(world, "fill 30 33 -50 30 33 -16 air");
         run(world, "fill 30 41 -50 30 41 -16 air");
         expect(route(ctx, 0).equals(plain), "слизь убрали, а путь остался в обход");
         run(world, "fill 70 33 -50 70 33 -16 snow");
         ctx.waitTicks(5);
         ctx.runOnClient(mc -> Slime.forget());
         ctx.waitFor(mc -> NavApp.current.rooms().contains(A + ":1") || NavApp.current.rooms().contains(B + ":1"), 200);
         expect(slime(ctx).isEmpty(), "новый путь тоже идёт по слизи: " + slime(ctx));
         run(world, "fill 70 33 -50 70 33 -16 air");

         // Слизь на ступеньке: поднимаемся по другой лестнице.
         expect("left_flight".equals(climbBy(ctx)), "без слизи ближе левая лестница");
         run(world, "setblock -11 37 -44 snow");
         ctx.waitTicks(5);
         expect("right_flight".equals(climbBy(ctx)), "путь пошёл по лестнице со слизью");
         run(world, "setblock -11 37 -44 air");

         // Настройка переживает перезапуск: в файле и после перечитывания.
         ctx.runOnClient(mc -> {
            GridConfig.slimeAvoid = false;
            GridConfig.load();
         });
         expect(ctx.computeOnClient(mc -> GridConfig.slimeAvoid), "настройка не сохранилась");

         // Переключатель в окне настроек.
         ctx.getInput().pressKey(InputConstants.KEY_K);
         ctx.waitForScreen(NavScreen.class);
         ctx.waitTicks(15);
         NavScaleTest.click(ctx, "btn.settings", 0);
         ctx.waitTicks(5);
         ctx.takeScreenshot("slime-3-settings");
         NavScaleTest.click(ctx, "slime", 0);
         ctx.waitTicks(2);
         expect(ctx.computeOnClient(mc -> !GridConfig.slimeAvoid), "кнопка не выключила настройку");
         ctx.runOnClient(mc -> {
            GridConfig.slimeAvoid = true;
            GridConfig.load();
         });
         expect(ctx.computeOnClient(mc -> !GridConfig.slimeAvoid), "выключение не сохранилось");
         for (int i = 0; i < 3 && ctx.computeOnClient(mc -> mc.gui.screen() != null); i++) {
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTicks(2);
         }
         ctx.runOnClient(mc -> NavApp.clearRoute());
         view(ctx, distance);
         System.out.println("[nav-test] слизь: всё сошлось");
      }
      ctx.runOnClient(mc -> MapData.switchMap());
   }

   /** Заново строит путь из-под ног игрока до этажа корпуса Б и отдаёт этажи по порядку. */
   private static List<String> route(ClientGameTestContext ctx, int floor) {
      ctx.waitTicks(5);
      return ctx.computeOnClient(mc -> {
         Slime.forget();
         NavApp.setFrom(MapData.byId(A), 0, true);
         NavApp.setDestBlock(MapData.byId(B), floor);
         if (NavApp.current == null) {
            throw new AssertionError("Нет пути: " + NavApp.status);
         }
         return NavApp.current.rooms();
      });
   }

   private static String climbBy(ClientGameTestContext ctx) {
      return ctx.computeOnClient(mc -> {
         Slime.forget();
         NavApp.setFrom(MapData.byId(A), 0, true);
         NavApp.setDestBlock(MapData.byId(A), 1);
         return NavApp.current.steps.stream().filter(s -> "flight".equals(s.kind)).findFirst().orElseThrow().fromPos;
      });
   }

   private static List<String> slime(ClientGameTestContext ctx) {
      return ctx.computeOnClient(mc -> List.copyOf(NavApp.current.slime));
   }

   private static void view(ClientGameTestContext ctx, int chunks) {
      ctx.runOnClient(mc -> {
         mc.options.renderDistance().set(chunks);
         mc.options.broadcastOptions();
      });
   }

   private static boolean loaded(ClientLevel level, int cx, int cz) {
      return level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false) != null;
   }

   private static void run(TestSingleplayerContext world, String command) {
      world.getServer().runCommand(command);
   }

   private static MapData.Block block(int id, String name, int x) {
      MapData.Block b = new MapData.Block();
      b.id = id;
      b.name = name;
      b.positionX = x;
      b.layer = GridConfig.DEF_LAYER0;
      b.maxFloor = 1;
      b.flights.add(new MapData.Flight("left_flight", "stairs"));
      b.flights.add(new MapData.Flight("right_flight", "stairs"));
      return b;
   }

   private static MapData.Link link(int floor) {
      MapData.Link l = new MapData.Link();
      l.fromId = A;
      l.toId = B;
      l.fromFloor = floor;
      l.toFloor = floor;
      l.fromPos = "right";
      l.toPos = "left";
      return l;
   }

   private static void expect(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }
}
