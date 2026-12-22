package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Найденные расхождения: отметить, какие отправить в карту, и отменить последнюю отправку. */
@Environment(EnvType.CLIENT)
public final class FixScreen extends Screen {
   private static final int ROW = 11;
   private static final int TOP = 34;
   private static final int BOTTOM = 52;
   private static final int HEAD = 0xFFE6DCC4;
   private static final int TEXT = 0xFFE09A32;
   private static final int WEAK = 0xFF8A8370;
   private static final int GOOD = 0xFF7FBF6A;
   private static final int CONFIRM_MS = 5000;
   /** Что снято вручную. Живёт до выхода из игры, чтобы отказ от правки не забывался при повторном открытии. */
   private static final Set<String> SKIPPED = new HashSet<>();
   /** Сомнительные правки, которые уже показывались: галочка снимается с них только один раз. */
   private static final Set<String> OFFERED = new HashSet<>();
   private static final Set<String> IMPORTED = new HashSet<>();
   private static String status = "";
   private static boolean busy;
   private final List<Row> rows = new ArrayList<>();
   private int scroll;
   private int seenVersion = -1;
   private int seenShops;
   private long confirmUntil;
   private Button login;
   private Button send;
   private Button undo;
   private Button check;
   private Button places;

   public FixScreen() {
      super(Component.literal("Правки карты"));
   }

   /** Строка списка: заголовок этажа, правка с галочкой (edit) или пояснение. */
   private record Row(String text, int color, int blockId, JsonObject edit, String key) {
      boolean ready() {
         return this.edit != null;
      }
   }

   /** Новые корпуса, слои и посты уходят отдельно от проходов: если база их не примет, остальное не пострадает. */
   private record Call(int blockId, String name, String group) {
   }

   /** Чем отправлено: пишется в журнал правок. */
   static String source() {
      return "samosbor-nav " + FabricLoader.getInstance().getModContainer("samosbor-nav").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
   }

   static boolean busy() {
      return busy;
   }

   static String status() {
      return status;
   }

   @Override
   protected void init() {
      int y = this.height - 24;
      int w = Math.min(130, (this.width - 32) / 5);
      this.login = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.toggleLogin()).bounds(6, y, w, 20).build());
      this.send = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.send()).bounds(10 + w, y, w, 20).build());
      this.undo = this.addRenderableWidget(
         Button.builder(Component.literal("Отменить"), b -> this.undo()).bounds(14 + w * 2, y, w, 20).build()
      );
      this.check = this.addRenderableWidget(Button.builder(Component.empty(), b -> WorldScan.toggleAuto()).bounds(18 + w * 3, y, w, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> this.onClose()).bounds(22 + w * 4, y, w, 20).build());
      this.places = this.addRenderableWidget(
         Button.builder(Component.literal("Отметить место"), b -> status = PlaceScreen.open(this)).bounds(this.width - 126, 6, 120, 20).build()
      );
      if (this.seenVersion < 0) {
         status = "";
         if (IMPORTED.add(GridConfig.mapId)) {
            int added = FixList.importScans();
            if (added > 0) {
               status = "из старых снимков добавлено этажей: " + added;
            }
         }

         MapData.refresh();
      }

      this.rebuild();
   }

   private void rebuild() {
      this.seenVersion = MapData.version();
      this.seenShops = ShopBook.version();
      this.rows.clear();
      Set<String> known = new HashSet<>();
      List<BlockCheck.Fix> blocks = FixList.blockFixes();
      if (!blocks.isEmpty()) {
         // Корпуса первыми: пока слой неверен, остальные правки корпуса ждут.
         this.rows.add(new Row("Корпуса по внутриигровой карте", HEAD, 0, null, ""));

         for (BlockCheck.Fix f : blocks) {
            if (f.edit() != null && f.hold() == null) {
               String key = key(f.blockId(), f.edit());
               if (f.doubt() && OFFERED.add(key)) {
                  SKIPPED.add(key);
               }

               this.rows.add(new Row(f.text(), TEXT, f.blockId(), f.edit(), key));
            } else {
               this.rows.add(new Row(f.text() + " · " + (f.hold() == null ? "правится на сайте" : f.hold()), WEAK, 0, null, ""));
            }
         }
      }

      for (FixList.Entry e : FixList.entries()) {
         List<Row> add = new ArrayList<>();

         for (FloorCheck.Finding f : e.findings()) {
            String text = f.level() == FloorCheck.Level.END ? f.text() + ": глухой торец" : f.text();
            if (f.edit() == null) {
               if (f.level() != FloorCheck.Level.INFO) {
                  add.add(new Row(text + " · правится на сайте", WEAK, 0, null, ""));
               }
            } else {
               String key = key(e.block().id, f.edit());
               if (known.add(key)) {
                  if (f.doubt() && OFFERED.add(key)) {
                     SKIPPED.add(key);
                  }

                  add.add(f.ready() ? new Row(text, TEXT, e.block().id, f.edit(), key) : new Row(text + " · " + f.hold(), WEAK, 0, null, ""));
               }
            }
         }

         if (!add.isEmpty()) {
            this.rows.add(new Row(e.title(), HEAD, 0, null, ""));
            this.rows.addAll(add);
         }
      }

      List<ShopList.Shop> shops = ShopBook.unsent();
      if (!shops.isEmpty()) {
         this.rows.add(new Row("Торгоматы", HEAD, 0, null, ""));

         for (ShopList.Shop s : shops) {
            JsonObject edit = s.json();
            edit.addProperty("kind", "shop");
            this.rows.add(new Row(ShopBook.title(s), TEXT, 0, edit, key(0, edit)));
         }
      }

      this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
   }

   /** Один и тот же переход виден с обеих сторон, а поворот и лестницы — на каждом этаже: в списке они нужны один раз. */
   private static String key(int block, JsonObject edit) {
      if ("transition".equals(edit.get("kind").getAsString())) {
         String a = block + ":" + edit.get("slot").getAsInt() + ":" + edit.get("pos").getAsString();
         String b = edit.get("to_block_id").getAsInt() + ":" + edit.get("to_slot").getAsInt() + ":" + edit.get("to_pos").getAsString();
         return GridConfig.mapId + (a.compareTo(b) < 0 ? a + ">" + b : b + ">" + a);
      }

      return GridConfig.mapId + block + edit;
   }

   private Stream<Row> selected() {
      return this.rows.stream().filter(r -> r.ready() && !SKIPPED.contains(r.key()));
   }

   private void toggleLogin() {
      if (Account.state() == Account.State.OUT) {
         Account.login();
      } else {
         Account.logout();
      }
   }

   private void send() {
      List<Row> chosen = this.selected().toList();
      if (busy || chosen.isEmpty()) {
         return;
      }

      if (System.currentTimeMillis() > this.confirmUntil) {
         this.confirmUntil = System.currentTimeMillis() + CONFIRM_MS;
         return;
      }

      this.confirmUntil = 0L;
      Map<Call, JsonArray> calls = new LinkedHashMap<>();

      for (Row r : chosen) {
         String kind = r.edit().get("kind").getAsString();
         String group = switch (kind) {
            case "create", "place", "shop" -> kind;
            case "floors" -> "block";
            case "move" -> String.valueOf(r.edit().hashCode());
            default -> "";
         };
         String name = switch (kind) {
            case "create" -> r.edit().get("name").getAsString();
            case "shop" -> "торгоматы";
            default -> MapData.byId(r.blockId()).name;
         };
         calls.computeIfAbsent(new Call(r.blockId(), name, group), c -> new JsonArray()).add(r.edit());
      }

      busy = true;
      status = "отправляю…";
      String map = GridConfig.mapId;
      String source = source();
      Account.run(() -> {
         int done = 0;
         List<String> failed = new ArrayList<>();

         for (Map.Entry<Call, JsonArray> e : calls.entrySet()) {
            try {
               JsonObject body = new JsonObject();
               body.addProperty("p_source", source);
               if ("create".equals(e.getKey().group())) {
                  body.addProperty("p_map_id", map);
                  body.add("p_block", e.getValue().get(0));
                  Account.send("POST", "/rest/v1/rpc/create_map_block", body);
               } else if ("shop".equals(e.getKey().group())) {
                  body.addProperty("p_map_id", map);
                  body.add("p_shops", e.getValue());
                  Account.send("POST", "/rest/v1/rpc/save_shops", body);
                  ShopBook.fetch();
               } else if ("move".equals(e.getValue().get(0).getAsJsonObject().get("kind").getAsString())) {
                  body.add("p_blocks", e.getValue().get(0).getAsJsonObject().get("blocks"));
                  Account.send("POST", "/rest/v1/rpc/move_map_blocks", body);
               } else {
                  body.addProperty("p_block_id", e.getKey().blockId());
                  body.add("p_edits", e.getValue());
                  Account.send("POST", "/rest/v1/rpc/apply_map_edits", body);
               }

               done += e.getValue().size();
               status = "отправлено правок: " + done;
            } catch (Exception exception) {
               String text = Account.message(exception);
               failed.add(e.getKey().name() + ": " + (text.contains("Неизвестная правка") ? "база карты ещё не умеет такие правки" : text));
            }
         }

         status = "отправлено правок: " + done + (failed.isEmpty() ? "" : " · не принято: " + String.join("; ", failed));
         finish();
      });
   }

   private void undo() {
      if (!busy) {
         busy = true;
         status = "ищу последнюю правку…";
         Account.run(() -> {
            try {
               JsonArray last = Account.send(
                     "GET",
                     "/rest/v1/map_edits?select=id,block_id,edits&undone_at=is.null&map_id=eq." + GridConfig.mapId + "&author_id=eq." + Account.userId() + "&order=id.desc&limit=1",
                     null
                  )
                  .getAsJsonArray();
               if (last.isEmpty()) {
                  status = "отменять нечего";
               } else {
                  JsonObject row = last.get(0).getAsJsonObject();
                  JsonObject body = new JsonObject();
                  body.addProperty("p_id", row.get("id").getAsLong());
                  Account.send("POST", "/rest/v1/rpc/undo_map_edit", body);
                  MapData.Block b = MapData.byId(row.get("block_id").getAsInt());
                  status = "отменена отправка по корпусу " + (b == null ? "?" : b.name) + ", правок: " + row.getAsJsonArray("edits").size();
               }
            } catch (Exception exception) {
               status = "не отменилось: " + Account.message(exception);
            }

            finish();
         });
      }
   }

   private static void finish() {
      Minecraft.getInstance().execute(() -> {
         busy = false;
         MapData.refresh();
      });
   }

   @Override
   public void tick() {
      if (this.seenVersion != MapData.version() || this.seenShops != ShopBook.version()) {
         this.rebuild();
      }

      long n = this.selected().count();
      boolean sure = System.currentTimeMillis() < this.confirmUntil;
      this.login.setMessage(Component.literal(switch (Account.state()) {
         case OUT -> "Войти через Discord";
         case WAITING -> "Отменить вход";
         case IN -> "Выйти";
      }));
      this.send.setMessage(Component.literal(busy ? "…" : sure ? "Точно отправить " + n + "?" : "Отправить " + n));
      this.send.active = !busy && n > 0 && Account.editor();
      this.undo.active = !busy && Account.editor();
      this.check.setMessage(Component.literal(GridConfig.scanAuto ? "Проверка: вкл" : "Проверка: выкл"));
      this.check.active = Account.cartographer();
      this.places.active = Account.editor();
   }

   private int visibleRows() {
      return Math.max(1, (this.height - TOP - BOTTOM) / ROW);
   }

   private int maxScroll() {
      return Math.max(0, this.rows.size() - this.visibleRows());
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
      g.fill(0, 0, this.width, this.height, 0xD0080A10);
      super.extractRenderState(g, mx, my, delta);
      g.text(this.font, "Правки карты · " + GridConfig.mapName(), 8, 6, HEAD, false);
      g.text(this.font, Ui.fit(this.font, Account.status(), this.width - 144), 8, 18, Account.editor() ? GOOD : WEAK, false);
      g.fill(6, TOP - 2, this.width - 6, this.height - BOTTOM + 2, 0xB0080A10);
      if (this.rows.isEmpty()) {
         String hint = !Account.cartographer() ? "Здесь картографы исправляют карту прямо из игры. Войдите через Discord, нужна роль редактора."
            : GridConfig.scanAuto ? "Расхождений нет. Ходите по этажам: мод сам сравнит их с картой." : "Проверка этажей выключена.";
         g.text(this.font, Ui.fit(this.font, hint, this.width - 24), 12, TOP + 4, WEAK, false);
      }

      for (int i = 0; i < this.visibleRows() && i + this.scroll < this.rows.size(); i++) {
         Row r = this.rows.get(i + this.scroll);
         int y = TOP + i * ROW;
         int x = r.color() == HEAD ? 10 : 34;
         if (r.ready()) {
            boolean on = !SKIPPED.contains(r.key());
            if (my >= y && my < y + ROW && mx >= 10 && mx < this.width - 10) {
               g.fill(8, y - 1, this.width - 8, y + ROW - 1, 0x30FFFFFF);
            }

            g.text(this.font, on ? "[x]" : "[ ]", 14, y, on ? GOOD : WEAK, false);
         }

         g.text(this.font, Ui.fit(this.font, r.text(), this.width - x - 14), x, y, r.ready() && SKIPPED.contains(r.key()) ? WEAK : r.color(), false);
      }

      g.text(this.font, Ui.fit(this.font, status, this.width - 16), 8, this.height - BOTTOM + 8, WEAK, false);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent ev, boolean doubled) {
      int i = ((int)ev.y() - TOP) / ROW;
      if (ev.button() == InputConstants.MOUSE_BUTTON_LEFT && ev.y() >= TOP && i < this.visibleRows() && i + this.scroll < this.rows.size()) {
         Row r = this.rows.get(i + this.scroll);
         if (r.ready()) {
            if (!SKIPPED.remove(r.key())) {
               SKIPPED.add(r.key());
            }

            this.confirmUntil = 0L;
            Sfx.click();
            return true;
         }
      }

      return super.mouseClicked(ev, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(sy) * 3));
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent ev) {
      if (SamosborNavClient.fixes.matches(ev)) {
         this.onClose();
         return true;
      }

      return super.keyPressed(ev);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
