package ru.samosbor.nav;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Навигатор на разных окнах при масштабе интерфейса «авто»: ничего не налезает и не вылезает за край. */
public final class NavScaleTest implements FabricClientGameTest {
   /** Ширина, высота, ожидаемый масштаб навигатора. Первое окно — со скриншота игрока. */
   private static final int[][] WINDOWS = {{1920, 1009, 2}, {1920, 1080, 2}, {1366, 768, 2}, {1280, 720, 2}, {1000, 680, 2}, {854, 480, 1}, {2560, 1440, 3}};

   @Override
   public void runTest(ClientGameTestContext ctx) {
      if (NavClientTest.skip("scale")) {
         return;
      }

      try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
         ctx.waitFor(mc -> MapData.ready && !MapData.BLOCKS.isEmpty(), 1200);
         ctx.runOnClient(mc -> mc.options.guiScale().set(0));
         for (int[] w : WINDOWS) {
            window(ctx, w[0], w[1], w[2]);
         }

         // Меток больше, чем влезает: места остаются доступны прокруткой.
         ctx.runOnClient(mc -> {
            for (int i = 0; i < PinStore.MAX; i++) {
               PinStore.add("метка " + i, MapData.BLOCKS.get(i).id, MapData.BLOCKS.get(i).minSlot());
            }
         });
         window(ctx, 1280, 720, 2);
         ctx.runOnClient(mc -> {
            while (PinStore.remove(0)) {
            }
         });

         // Длинный список обхода сжимается до высоты окна, остальное — прокруткой.
         ctx.runOnClient(mc -> MapData.BLOCKS.stream().limit(20).forEach(b -> Detour.banBlock(b.id)));
         ctx.getInput().resizeWindow(1280, 720);
         open(ctx);
         click(ctx, "btn.bans", 0);
         ctx.waitTicks(5);
         inside(ctx, "ban.", "обход");
         ctx.takeScreenshot("scale-bans");
         ctx.runOnClient(mc -> Detour.clear());
         close(ctx);
      }
   }

   private static void window(ClientGameTestContext ctx, int w, int h, int scale) {
      String name = w + "x" + h;
      ctx.getInput().resizeWindow(w, h);
      ctx.waitTicks(3);
      int game = scale(ctx);
      open(ctx);
      expect(scale(ctx) == scale, name + ": масштаб навигатора " + scale(ctx) + ", ждали " + scale);
      ctx.takeScreenshot("scale-" + name + "-1-map");

      click(ctx, "btn.settings", 0);
      ctx.waitTicks(5);
      for (String id : List.of("set.", "avoid", "elev", "slime")) {
         inside(ctx, id, name + " настройки");
      }
      ctx.takeScreenshot("scale-" + name + "-2-settings");
      click(ctx, "set.close", 0);
      ctx.waitTicks(3);

      click(ctx, "field.to", 0);
      ctx.waitTicks(5);
      inside(ctx, "pin.add", name + " метки");
      ctx.takeScreenshot("scale-" + name + "-3-places");
      int[] palette = spots(ctx, "palette").getFirst();
      ctx.getInput().setCursorPos((palette[0] + palette[2] / 2.0) * scale, (palette[1] + palette[3] / 2.0) * scale);
      for (int i = 0; i < 20; i++) {
         ctx.getInput().scroll(-1.0);
         ctx.waitTick();
      }
      inside(ctx, "place", name + " места после прокрутки");
      ctx.takeScreenshot("scale-" + name + "-4-scrolled");
      // Последнее место в списке нажимается.
      List<int[]> places = spots(ctx, "place");
      click(ctx, "place", places.size() - 1);
      ctx.waitTicks(3);
      String last = Style.placeKeys().getLast();
      expect(ctx.computeOnClient(mc -> last.equals(NavApp.destType)), name + ": не выбралось место " + last);
      ctx.runOnClient(mc -> NavApp.clearRoute());

      // Смена размера при открытом окне не возвращает крупный масштаб.
      ctx.getInput().resizeWindow(w, h - 20);
      ctx.waitTicks(3);
      ctx.getInput().resizeWindow(w, h);
      ctx.waitTicks(3);
      expect(scale(ctx) == scale, name + ": масштаб сбился при смене размера окна: " + scale(ctx));
      close(ctx);
      expect(scale(ctx) == game, name + ": масштаб игры не вернулся: " + scale(ctx) + " вместо " + game);
      System.out.println("[nav-test] " + name + ": игра " + game + ", навигатор " + scale);
   }

   private static void open(ClientGameTestContext ctx) {
      ctx.getInput().pressKey(InputConstants.KEY_K);
      ctx.waitForScreen(NavScreen.class);
      ctx.waitTicks(15);
   }

   private static void close(ClientGameTestContext ctx) {
      for (int i = 0; i < 4 && ctx.computeOnClient(mc -> mc.gui.screen() != null); i++) {
         ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
         ctx.waitTicks(2);
      }
      ctx.waitFor(mc -> mc.gui.screen() == null);
   }

   /** Кнопки с этим началом id целиком внутри своей панели и экрана и не перекрывают друг друга. */
   private static void inside(ClientGameTestContext ctx, String id, String where) {
      List<int[]> spots = id.equals("ban.") ? spots(ctx, id).stream().skip(1).toList() : spots(ctx, id);
      String panel = id.equals("ban.") ? "ban.panel" : id.equals("place") || id.equals("pin.add") ? "palette" : "modal";
      int[] p = spots(ctx, panel).getFirst();
      int height = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
      expect(!spots.isEmpty(), where + ": нет кнопок " + id);
      expect(p[1] >= 0 && p[1] + p[3] <= height, where + ": панель за краем экрана");
      for (int i = 0; i < spots.size(); i++) {
         int[] a = spots.get(i);
         expect(a[0] >= p[0] && a[1] >= p[1] && a[0] + a[2] <= p[0] + p[2] && a[1] + a[3] <= p[1] + p[3], where + ": кнопка " + id + " №" + i + " вылезла из панели");
         for (int[] b : spots.subList(i + 1, spots.size())) {
            expect(a[0] + a[2] <= b[0] || b[0] + b[2] <= a[0] || a[1] + a[3] <= b[1] || b[1] + b[3] <= a[1], where + ": кнопки " + id + " налезают");
         }
      }
   }

   /** Нажимает n-ю зону с этим началом id. */
   static void click(ClientGameTestContext ctx, String id, int n) {
      int[] a = spots(ctx, id).get(n);
      int scale = scale(ctx);
      ctx.getInput().setCursorPos((a[0] + a[2] / 2.0) * scale, (a[1] + a[3] / 2.0) * scale);
      ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
   }

   private static List<int[]> spots(ClientGameTestContext ctx, String id) {
      return ctx.computeOnClient(mc -> ((NavScreen)mc.gui.screen()).spots(id));
   }

   private static int scale(ClientGameTestContext ctx) {
      return ctx.computeOnClient(mc -> {
         Window window = mc.getWindow();
         return window.getGuiScale();
      });
   }

   private static void expect(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }
}
