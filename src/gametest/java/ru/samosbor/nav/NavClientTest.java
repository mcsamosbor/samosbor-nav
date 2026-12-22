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
   /** NAV_ONLY=slime, scale или hall — прогнать только эту часть. */
   static boolean skip(String part) {
      String only = System.getenv("NAV_ONLY");
      return only != null && !only.isBlank() && !only.equals(part);
   }

   @Override
   public void runTest(ClientGameTestContext ctx) {
      ctx.getInput().resizeWindow(1600, 900);
      if (skip("")) {
         if (!skip("hall")) {
            try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
               ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
               world.getServer().runCommand("gamemode spectator @a");
               hallStairs(ctx, world);
            }
         }

         return;
      }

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

         scans(ctx, world, from);

         realFloors(ctx, world);
         shop(ctx, world);
         edits(ctx, world);
         hallStairs(ctx, world);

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
         NavScaleTest.click(ctx, "btn.legend", 0);
         ctx.waitTicks(10);
         ctx.takeScreenshot("6-help");
         NavScaleTest.click(ctx, "help.topic", 6);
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

   /** Настоящие этажи: NAV_SCANS — снимки через «;». Восстанавливаем их в мире и смотрим подсказки глазами игрока. */
   private static void realFloors(ClientGameTestContext ctx, TestSingleplayerContext world) {
      String files = System.getenv("NAV_SCANS");
      if (files == null || files.isBlank()) {
         return;
      }

      ctx.runOnClient(mc -> cartographer(true));
      int n = 0;
      for (String file : files.split(";")) {
         JsonObject scan;
         try (var in = new java.io.InputStreamReader(new java.util.zip.GZIPInputStream(Files.newInputStream(Path.of(file))), java.nio.charset.StandardCharsets.UTF_8)) {
            scan = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }

         JsonArray player = scan.getAsJsonArray("player");
         String at = player.get(0).getAsDouble() + " " + player.get(1).getAsDouble() + " " + player.get(2).getAsDouble();
         world.getServer().runCommand("tp @a " + at);
         ctx.waitTicks(60);
         world.getServer().runOnServer(server -> place(server.overworld(), scan));
         ctx.waitTicks(120);
         world.getServer().runCommand("tp @a " + at);
         JsonObject place = scan.getAsJsonObject("place");
         String title = place.get("name").getAsString() + " эт. " + place.get("floor").getAsString();
         ctx.waitFor(mc -> FloorWatch.shown().size() > 1 && FloorWatch.shown().getFirst().equals(title) && !FloorWatch.shown().get(1).startsWith("смотрю"), 400);
         ctx.waitTicks(70);
         log("подсказки: " + ctx.computeOnClient(mc -> FloorWatch.shown().toString()));
         ctx.runOnClient(mc -> {
            WorldScan.Area area = WorldScan.area(mc);
            FloorRead.Result r = FloorRead.read(WorldScan.grid(mc.level, area), area.block().direction, (int)Math.round(WorldGuess.xMinD(area.block())), (int)Math.round(WorldGuess.zMinD(area.block())), area.y() + 1, WorldScan.readSigns(mc.level, area));
            for (MapData.Flight f : area.block().flights) {
               // Заваленная лестница: у ступеней стоять негде.
               if (!("left_flight".equals(f.pos) ? r.leftFree() : r.rightFree())) {
                  continue;
               }
               double[] aim = Geom.toWorld(Geom.landing(area.block(), f.pos));
               var foot = net.minecraft.core.BlockPos.containing(aim[0], area.y() + 1, aim[1]);
               boolean free = mc.level.getBlockState(foot).getCollisionShape(mc.level, foot).isEmpty() || mc.level.getBlockState(foot.above()).getCollisionShape(mc.level, foot.above()).isEmpty();
               if (!free || !mc.level.getBlockState(foot.above(1)).getCollisionShape(mc.level, foot.above(1)).isEmpty()) {
                  throw new AssertionError("Метка лестницы в стене: " + area.title() + " " + f.pos + " " + foot);
               }
            }
            log("метки лестниц на месте: " + area.title());
         });
         ctx.takeScreenshot("9-real-" + ++n);
         log("чтение этажа, мс: " + ctx.computeOnClient(mc -> {
            WorldScan.Area area = WorldScan.area(mc);
            long start = System.nanoTime();
            for (int i = 0; i < 20; i++) {
               FloorRead.read(WorldScan.grid(mc.level, area), area.block().direction, (int)Math.round(WorldGuess.xMinD(area.block())), (int)Math.round(WorldGuess.zMinD(area.block())), area.y() + 1, WorldScan.readSigns(mc.level, area));
            }
            return (System.nanoTime() - start) / 20 / 1000 / 1000.0;
         }));
      }
      log(ctx.computeOnClient(mc -> WorldScan.status()));
      ctx.runOnClient(mc -> cartographer(false));
   }

   /** Меню записывается один раз, без вещей игрока. */
   private static void shop(ClientGameTestContext ctx, TestSingleplayerContext world) {
      ctx.runOnClient(mc -> ShopDump.arm());
      world.getServer().runOnServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
         var box = new net.minecraft.world.SimpleContainer(27);
         var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER, 3);
         item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Батарейка"));
         item.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(net.minecraft.network.chat.Component.literal("Цена: 1 талон"))));
         box.setItem(11, item);
         player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory, box), net.minecraft.network.chat.Component.literal("Торгомат")));
      });
      ctx.waitTicks(60);
      ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
      ctx.waitFor(mc -> mc.gui.screen() == null);
      try (var files = Files.list(WorldScan.dir().resolve("main"))) {
         var list = files.filter(p -> p.getFileName().toString().startsWith("shop_")).toList();
         String text = list.size() == 1 ? Files.readString(list.getFirst()) : "";
         if (!text.contains("Батарейка") || !text.contains("Цена: 1 талон") || !text.contains("\"count\": 3") || text.contains("diamond")) {
            throw new AssertionError("Меню записалось неверно: " + list + text);
         }
         log("меню торгомата записано");
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }

      // Автомагазин сервера — меню торговли: при автоскане записывается само, один раз за открытие.
      ctx.runOnClient(mc -> cartographer(true));
      ctx.waitTicks(25);
      world.getServer().runOnServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         var goods = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER, 2);
         goods.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Сахар рязанский"));
         var offers = new net.minecraft.world.item.trading.MerchantOffers();
         offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(net.minecraft.world.item.Items.GOLD_NUGGET, 5), goods, 7, 1, 0.0F));
         var merchant = new net.minecraft.world.entity.npc.ClientSideMerchant(player);
         merchant.overrideOffers(offers);
         merchant.openTradingScreen(player, net.minecraft.network.chat.Component.literal("Автомагазин 5-го уровня"), 5);
      });
      ctx.waitTicks(130);
      ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
      ctx.waitFor(mc -> mc.gui.screen() == null);
      ctx.runOnClient(mc -> cartographer(false));
      try (var files = Files.list(WorldScan.dir().resolve("main"))) {
         var list = files.filter(p -> p.getFileName().toString().startsWith("shop_")).sorted().toList();
         String text = list.size() == 2 ? Files.readString(list.getLast()) : "";
         if (!text.contains("Сахар рязанский") || !text.contains("gold_nugget") || !text.contains("\"count\": 5") || !text.contains("\"max_uses\": 7") || text.contains("diamond")) {
            throw new AssertionError("Сделки записались неверно: " + list + text);
         }
         log("меню автомагазина записано");
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }
   }

   /** Вход, отправка и отмена на локальной копии базы: NAV_API — её адрес, NAV_SCAN_DIR — папка снимков игрока. */
   private static void edits(ClientGameTestContext ctx, TestSingleplayerContext world) {
      String api = System.getenv("NAV_API");
      if (api == null || api.isBlank()) {
         return;
      }

      Path from = Path.of(System.getenv("NAV_SCAN_DIR"));
      ctx.runOnClient(mc -> {
         try (var files = Files.walk(from)) {
            for (Path p : files.filter(p -> p.toString().endsWith(".json.gz") || p.getFileName().toString().startsWith("shop_")).toList()) {
               Path to = WorldScan.dir().resolve(from.relativize(p).toString());
               Files.createDirectories(to.getParent());
               Files.copy(p, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }

         Account.api = api;
         // Вместо браузера: так же идём по перенаправлению на адрес мода.
         Account.browser = uri -> Thread.ofVirtual().start(() -> {
            try (var http = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.ALWAYS).build()) {
               http.send(java.net.http.HttpRequest.newBuilder(uri).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            } catch (IOException | InterruptedException e) {
               throw new IllegalStateException(e);
            }
         });
      });
      for (String map : new String[]{"main", "pve"}) {
         ctx.runOnClient(mc -> GridConfig.setWorld(map));
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         int version = ctx.computeOnClient(mc -> MapData.version());
         ctx.runOnClient(mc -> MapData.refresh());
         ctx.waitTicks(60);
         ctx.getInput().pressKey(InputConstants.KEY_J);
         ctx.waitForScreen(FixScreen.class);
         ctx.waitTicks(60);
         if ("main".equals(map)) {
            ctx.takeScreenshot("a-fixes-out");
            press(ctx, "Войти через Discord");
            ctx.waitFor(mc -> Account.state() == Account.State.IN, 400);
            log("вход: " + ctx.computeOnClient(mc -> Account.status()));
         }
         ctx.waitTicks(5);
         ctx.takeScreenshot("a-fixes-" + map);
         int sent = 0;
         for (int round = 1; round <= 5; round++) {
            String button = ctx.computeOnClient(mc -> button(mc, "Отправить").getMessage().getString());
            if (button.equals("Отправить 0")) {
               break;
            }
            press(ctx, "Отправить");
            ctx.waitTicks(2);
            press(ctx, "Точно");
            ctx.waitFor(mc -> !FixScreen.busy(), 1200);
            ctx.waitTicks(60);
            sent++;
            log(map + " раунд " + round + ": " + button + " → " + ctx.computeOnClient(mc -> FixScreen.status()));
         }
         ctx.takeScreenshot("a-fixes-" + map + "-sent");
         dump(api, map + "-sent");
         for (int i = 0; i < 60 && !ctx.computeOnClient(mc -> FixScreen.status()).equals("отменять нечего"); i++) {
            press(ctx, "Отменить");
            ctx.waitFor(mc -> !FixScreen.busy(), 1200);
            ctx.waitTicks(5);
            if (ctx.computeOnClient(mc -> FixScreen.status()).startsWith("не отменилось")) {
               throw new AssertionError(ctx.computeOnClient(mc -> FixScreen.status()));
            }
         }
         dump(api, map + "-undone");
         log(map + ": отправок " + sent + ", после отмены: " + ctx.computeOnClient(mc -> FixScreen.status()));
         ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
         ctx.waitFor(mc -> mc.gui.screen() == null);
         if ("pve".equals(map)) {
            buy(ctx);
            mark(ctx, world);
         }
      }
      ctx.runOnClient(mc -> GridConfig.setWorld("main"));
      ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
   }

   /** Отметка места на этаже под ногами, её снятие и сообщение о новом виде места. */
   private static void mark(ClientGameTestContext ctx, TestSingleplayerContext world) {
      MapData.Block b = ctx.computeOnClient(mc -> MapData.BLOCKS.stream().filter(x -> x.name.equals("УК-5")).findFirst().orElseThrow());
      tp(ctx, world, b, -8);
      ctx.waitTicks(10);
      ctx.getInput().pressKey(InputConstants.KEY_J);
      ctx.waitForScreen(FixScreen.class);
      ctx.waitTicks(5);
      press(ctx, "Отметить место");
      ctx.waitForScreen(PlaceScreen.class);
      ctx.waitTicks(5);
      press(ctx, "уборщик");
      ctx.waitFor(mc -> !PlaceScreen.busy() && here("cleaner"), 400);
      ctx.waitTicks(5);
      ctx.takeScreenshot("c-places");
      log("место: " + ctx.computeOnClient(mc -> PlaceScreen.status()));
      press(ctx, "[x] уборщик");
      ctx.waitTicks(3);
      press(ctx, "Убрать?");
      ctx.waitFor(mc -> !PlaceScreen.busy() && !here("cleaner"), 400);
      log("место: " + ctx.computeOnClient(mc -> PlaceScreen.status()));
      ctx.runOnClient(mc -> ((net.minecraft.client.gui.components.EditBox)mc.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow()).setValue("зал с колоннами"));
      ctx.waitTicks(3);
      press(ctx, "Сообщить");
      ctx.waitFor(mc -> !PlaceScreen.busy(), 400);
      String said = ctx.computeOnClient(mc -> PlaceScreen.status());
      if (!said.startsWith("комментарий")) {
         throw new AssertionError("Новое место: " + said);
      }
      log("новое место: " + said);
      press(ctx, "Назад");
      ctx.waitForScreen(FixScreen.class);
      ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
      ctx.waitFor(mc -> mc.gui.screen() == null);
   }

   private static boolean here(String type) {
      MapData.Block b = MapData.BLOCKS.stream().filter(x -> x.name.equals("УК-5")).findFirst().orElseThrow();
      return b.places.stream().anyMatch(p -> p.type.equals(type) && b.placeOnSlot(p, -8));
   }

   /** Поиск предмета и путь к торгомату: записанному и угаданному. */
   private static void buy(ClientGameTestContext ctx) {
      ctx.runOnClient(mc -> ShopBook.fetch());
      ctx.waitTicks(40);
      for (String word : new String[]{"вата", "кусачек", "калаш", "еда"}) {
         String found = ctx.computeOnClient(mc -> {
            MapData.Block from = MapData.BLOCKS.stream().filter(b -> b.name.equals("УК-5")).findFirst().orElseThrow();
            List<ShopList.Item> items = ShopBook.search(word);
            if (items.isEmpty()) {
               throw new AssertionError("Не нашлось: " + word);
            }
            NavApp.setFrom(from, -8);
            NavApp.setDestPlace(ShopBook.type(items.getFirst()));
            if (NavApp.current == null) {
               throw new AssertionError("Нет пути к товару " + word + ": " + NavApp.status);
            }
            return items.getFirst().name() + " → " + NavApp.destLabel() + " | " + NavApp.status;
         });
         log("где купить «" + word + "»: " + found);
      }
      ctx.runOnClient(mc -> mc.gui.setScreen(new NavScreen()));
      ctx.waitTicks(30);
      ctx.takeScreenshot("b-shop-route");
      ctx.runOnClient(mc -> {
         mc.gui.setScreen(null);
         NavApp.setFrom(MapData.BLOCKS.getFirst(), 0);
      });
      ctx.waitTicks(5);
   }

   private static void dump(String api, String name) {
      try (var http = java.net.http.HttpClient.newHttpClient()) {
         http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(api + "/_dump")).build(), java.net.http.HttpResponse.BodyHandlers.ofFile(Path.of("dump-" + name + ".json")));
      } catch (IOException | InterruptedException e) {
         throw new IllegalStateException(e);
      }
   }

   private static net.minecraft.client.gui.components.Button button(net.minecraft.client.Minecraft mc, String text) {
      for (var child : mc.gui.screen().children()) {
         if (child instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith(text)) {
            return b;
         }
      }
      throw new AssertionError("Нет кнопки: " + text);
   }

   /** Настоящий клик мышью по кнопке: неактивная не сработает. */
   private static void press(ClientGameTestContext ctx, String text) {
      double[] at = ctx.computeOnClient(mc -> {
         var b = button(mc, text);
         double scale = (double)mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
         return new double[]{(b.getX() + b.getWidth() / 2.0) * scale, (b.getY() + b.getHeight() / 2.0) * scale};
      });
      ctx.getInput().setCursorPos(at[0], at[1]);
      ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
      ctx.waitTicks(3);
   }

   private static void place(net.minecraft.server.level.ServerLevel level, JsonObject scan) {
      JsonArray from = scan.getAsJsonArray("from");
      JsonArray size = scan.getAsJsonArray("size");
      JsonArray runs = scan.getAsJsonArray("runs");
      JsonArray palette = scan.getAsJsonArray("palette");
      var states = new net.minecraft.world.level.block.state.BlockState[palette.size()];
      for (int i = 1; i < states.length; i++) {
         // В стенах сервера лежит динамит рядом с редстоуном: здесь он бы взорвался.
         String state = palette.get(i).getAsString().startsWith("minecraft:tnt") ? "minecraft:stone" : palette.get(i).getAsString();
         try {
            states[i] = net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(net.minecraft.core.registries.BuiltInRegistries.BLOCK, state, false).blockState();
         } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError(state, e);
         }
      }

      int dx = size.get(0).getAsInt();
      int dz = size.get(2).getAsInt();
      int at = 0;
      var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
      for (int i = 0; i < runs.size(); i += 2) {
         for (int k = 0; k < runs.get(i + 1).getAsInt(); k++, at++) {
            var state = states[runs.get(i).getAsInt()];
            if (state != null) {
               // 2 — отправить клиенту, 16 — не трогать соседей: иначе ковры и двери осыплются.
               level.setBlock(pos.set(from.get(0).getAsInt() + at % dx, from.get(1).getAsInt() + at / (dx * dz), from.get(2).getAsInt() + at / dx % dz), state, 2 | 16);
            }
         }
      }

      for (var e : scan.getAsJsonArray("signs")) {
         JsonArray p = e.getAsJsonObject().getAsJsonArray("pos");
         JsonArray text = new JsonArray();
         for (int i = 4; i < 8; i++) {
            text.add(e.getAsJsonObject().getAsJsonArray("text").get(i));
         }
         level.getServer().getCommands().performPrefixedCommand(
            level.getServer().createCommandSourceStack().withSuppressedOutput(),
            "data merge block " + p.get(0).getAsInt() + " " + p.get(1).getAsInt() + " " + p.get(2).getAsInt() + " {front_text:{messages:" + text + "}}"
         );
      }
   }

   /** Снимок этажа: расставляем известное и оставляем файл, который проверяет tools/read-scan.mjs. */
   private static void scans(ClientGameTestContext ctx, TestSingleplayerContext world, MapData.Block b) {
      int x = (int)Math.floor(WorldGuess.xMinD(b)) + 5;
      int z = (int)Math.floor(WorldGuess.zMinD(b)) + 5;
      int slot = b.minSlot();
      int y = GridConfig.y0 + (b.layer + slot - GridConfig.layer0) * GridConfig.floorH;
      tp(ctx, world, b, slot);
      for (String command : new String[]{
         "setblock " + x + " " + y + " " + z + " minecraft:iron_door[facing=east,half=lower]",
         "fill " + (x + 2) + " " + y + " " + z + " " + (x + 4) + " " + (y + 2) + " " + z + " minecraft:green_concrete",
         "setblock " + (x + 6) + " " + y + " " + z + " minecraft:oak_sign{front_text:{messages:[\"Тест-1\",\"\",\"\",\"\"]}}",
         "summon minecraft:text_display " + (x + 8) + " " + y + " " + z + " {text:\"А-84\"}",
         "summon minecraft:item_display " + (x + 9) + " " + y + " " + z + " {item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"samosbor:board\"}}}",
         "summon minecraft:cow " + (x + 10) + " " + y + " " + z
      }) {
         world.getServer().runCommand(command);
      }
      world.getServer().runOnServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         player.getInventory().add(net.minecraft.world.item.MapItem.create(player.level(), x, z, (byte)0, true, false));
      });
      ctx.waitTicks(40);
      log(ctx.computeOnClient(mc -> WorldScan.now()) + " · блоки от " + x + " " + y + " " + z);
      ctx.waitTicks(20);
      // Без роли редактора проверка молчит и ничего не пишет, даже если снимки включены.
      log(ctx.computeOnClient(mc -> WorldScan.toggleSave()));
      tp(ctx, world, b, slot + 1);
      ctx.waitTicks(100);
      if (ctx.computeOnClient(mc -> WorldScan.count() != 1 || !FloorWatch.shown().isEmpty())) {
         throw new AssertionError("Проверка этажей работает без роли редактора");
      }
      ctx.runOnClient(mc -> cartographer(true));
      ctx.waitFor(mc -> WorldScan.count() == 2, 400);
      ctx.waitTicks(60);
      if (ctx.computeOnClient(mc -> WorldScan.count()) != 2) {
         throw new AssertionError("Автоснимок повторился на том же этаже");
      }
      ctx.takeScreenshot("0-scan");
      ctx.runOnClient(mc -> {
         WorldScan.toggleSave();
         cartographer(false);
      });
      log(ctx.computeOnClient(mc -> WorldScan.status()));
   }

   private static void cartographer(boolean on) {
      Account.open = on;
      GridConfig.scanAuto = on || GridConfig.scanAuto;
   }

   private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, MapData.Block b, int slot) {
      double x = (WorldGuess.xMinD(b) + WorldGuess.xMaxD(b)) / 2.0;
      double z = (WorldGuess.zMinD(b) + WorldGuess.zMaxD(b)) / 2.0;
      int y = GridConfig.y0 + (b.layer + slot - GridConfig.layer0) * GridConfig.floorH + 2;
      world.getServer().runCommand("tp @a " + x + " " + y + " " + z);
      ctx.waitFor(mc -> mc.player != null && Math.abs(mc.player.getX() - x) < 0.5 && Math.abs(mc.player.getY() - y) < 0.5, 200);
   }

   /** Лестница посреди коридора: на живой карте их пока нет, поэтому отмечаем сами и оставляем в корпусе по одному выходу на половину. */
   private static void hallStairs(ClientGameTestContext ctx, TestSingleplayerContext world) {
      // Карта могла только что смениться: ждём ответа сети, иначе он сотрёт наши отметки.
      ctx.runOnClient(mc -> MapData.refresh());
      ctx.waitTicks(100);
      MapData.Link[] ends = new MapData.Link[2];
      MapData.Block b = ctx.computeOnClient(mc -> {
         for (MapData.Block x : MapData.BLOCKS) {
            for (int s = x.minSlot(); s < x.maxSlot() && x.flights.size() == 2; s++) {
               ends[0] = door(x, s, "left");
               ends[1] = door(x, s + 1, "right");
               if (ends[0] != null && ends[1] != null) {
                  return x;
               }
            }
         }

         throw new AssertionError("Нет корпуса с выходами в разных половинах соседних этажей");
      });
      int slot = ends[0].fromId == b.id ? ends[0].fromFloor : ends[0].toFloor;
      ctx.runOnClient(mc -> {
         b.fences.clear();
         b.fences.put(slot, "stairs_right");
         for (int s = b.minSlot(); s <= b.maxSlot(); s++) {
            b.flightStatus.put(s, new java.util.HashMap<>(java.util.Map.of("left_flight", "blocked", "right_flight", "blocked")));
         }
         MapData.LINKS.removeIf(l -> (l.fromId == b.id || l.toId == b.id) && l != ends[0] && l != ends[1]);
         NavApp.clearRoute();
      });
      boolean out = ends[1].fromId == b.id;
      MapData.Block to = MapData.byId(out ? ends[1].toId : ends[1].fromId);
      along(ctx, world, b, slot, 10.5);
      ctx.runOnClient(mc -> {
         NavApp.setFrom(b, slot, true);
         NavApp.setDestBlock(to, out ? ends[1].toFloor : ends[1].fromFloor);
      });
      ctx.waitTicks(40);
      expect(ctx, "путь построен", mc -> NavApp.current != null);
      log("лестница посреди коридора: " + b.name + " эт. " + b.displayFloor(slot) + " " + b.direction + " → " + to.name + ": " + ctx.computeOnClient(mc -> NavApp.current.steps.stream().map(s -> s.title).toList().toString()));
      expect(ctx, "отметки на месте", mc -> MapData.byId(b.id) == b);
      expect(ctx, "путь идёт по ней", mc -> !NavApp.current.wall && MapData.HALL.equals(RouteState.action().fromPos));
      expect(ctx, "сначала к нижней ступени", mc -> Math.abs(aim(mc, b) - 25.5) < 1.0);
      ctx.takeScreenshot("d-hall-foot");
      ctx.getInput().pressKey(InputConstants.KEY_K);
      ctx.waitForScreen(NavScreen.class);
      ctx.waitTicks(30);
      ctx.takeScreenshot("d-hall-map");
      ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
      ctx.waitFor(mc -> mc.gui.screen() == null);
      along(ctx, world, b, slot, 27.5);
      expect(ctx, "со ступеней — к верхней", mc -> Math.abs(aim(mc, b) - 35.5) < 1.0);
      along(ctx, world, b, slot + 1, 44.5);
      ctx.waitTicks(40);
      expect(ctx, "поднялся — дальше к выходу", mc -> RouteState.action().fromFloor == slot + 1 && !MapData.HALL.equals(RouteState.action().fromPos));
      ctx.takeScreenshot("d-hall-top");
      along(ctx, world, b, slot, 50.5);
      ctx.waitTicks(80);
      expect(ctx, "за лестницей пути нет, об этом сказано", mc -> NavApp.current != null && NavApp.current.wall && NavApp.status.contains("перегорожен"));
      along(ctx, world, b, slot, 10.5);
      ctx.runOnClient(mc -> NavApp.setFrom(b, slot, true));
      ctx.waitTicks(20);
      expect(ctx, "вернулся — путь снова честный", mc -> !NavApp.current.wall);
      ctx.runOnClient(mc -> {
         NavApp.clearRoute();
         GridConfig.setWorld("pve");
      });
      ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
      ctx.runOnClient(mc -> GridConfig.setWorld("main"));
      ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
   }

   private static String where(net.minecraft.client.Minecraft mc) {
      WorldGuess.Hit hit = WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ());
      return (hit == null ? "корпус не узнан" : hit.block.name + " слот " + hit.localFloor + " " + hit.block.fences + " половина " + Pathfinder.playerHalf(hit.block, hit.localFloor))
         + " у " + mc.player.position() + ", откуда " + NavApp.fromId + ":" + NavApp.fromFloor + ", куда " + NavApp.destKind + " " + NavApp.destId + ":" + NavApp.destFloor + ", карта " + GridConfig.summary() + " | ";
   }

   private static MapData.Link door(MapData.Block b, int slot, String half) {
      return MapData.LINKS.stream()
         .filter(l -> l.fromId == b.id && l.fromFloor == slot && l.fromPos.contains(half) && dry(l.toId, l.toFloor) || l.toId == b.id && l.toFloor == slot && l.toPos.contains(half) && dry(l.fromId, l.fromFloor))
         .filter(l -> !b.flooded(slot))
         .findFirst()
         .orElse(null);
   }

   private static boolean dry(int id, int slot) {
      return MapData.byId(id) != null && !MapData.byId(id).flooded(slot);
   }

   private static double aim(net.minecraft.client.Minecraft mc, MapData.Block b) {
      double[] p = MapDraw.worldAim(RouteState.action(), mc.player.getX(), mc.player.getZ());
      return Geom.alongHall(b, p[0], p[1]);
   }

   private static void along(ClientGameTestContext ctx, TestSingleplayerContext world, MapData.Block b, int slot, double u) {
      double[] p = FloorRead.turn(b.direction, u, 16.5);
      double x = WorldGuess.xMinD(b) + p[0];
      double z = WorldGuess.zMinD(b) + p[1];
      int y = GridConfig.y0 + (b.layer + slot - GridConfig.layer0) * GridConfig.floorH;
      world.getServer().runCommand("tp @a " + x + " " + y + " " + z);
      ctx.waitFor(mc -> Math.abs(mc.player.getX() - x) < 0.5 && Math.abs(mc.player.getY() - y) < 0.5 && Math.abs(mc.player.getZ() - z) < 0.5, 200);
   }

   private static void expect(ClientGameTestContext ctx, String what, java.util.function.Predicate<net.minecraft.client.Minecraft> ok) {
      if (!ctx.computeOnClient(ok::test)) {
         throw new AssertionError(what + ": нет. " + ctx.computeOnClient(mc -> where(mc) + NavApp.status + " | " + (RouteState.action() == null ? "" : RouteState.action().title)));
      }

      log(what);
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
