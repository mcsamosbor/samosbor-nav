package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Места этажа, на котором стоит картограф: отметить, убрать, а о месте, которого на сайте ещё нет, оставить комментарий
 * к корпусу. Большинство мест мод по блокам не узнаёт, поэтому их отмечают вручную.
 */
@Environment(EnvType.CLIENT)
public final class PlaceScreen extends Screen {
   private static final int HEAD = 0xFFE6DCC4;
   private static final int WEAK = 0xFF8A8370;
   private static final int WARN = 0xFFE09A32;
   private static final int TOP = 36;
   private static final int ROW = 22;
   private static final long CONFIRM_MS = 5000L;
   /** По этому началу такие комментарии легко найти и разобрать. */
   private static final String NEW_PLACE = "Новое место";
   private static String status = "";
   private static boolean busy;
   private final Screen parent;
   private final MapData.Block block;
   private final int slot;
   private final Map<String, Button> buttons = new LinkedHashMap<>();
   private EditBox note;
   private Button tell;
   private String sure = "";
   private long sureUntil;

   private PlaceScreen(Screen parent, MapData.Block block, int slot) {
      super(Component.literal("Отметить место"));
      this.parent = parent;
      this.block = block;
      this.slot = slot;
   }

   /** Экран для этажа под ногами или объяснение, почему его нет. */
   static String open(Screen parent) {
      Minecraft mc = Minecraft.getInstance();
      WorldScan.Area area = WorldScan.area(mc);
      if (area == null || area.block() == null) {
         return "корпуса, в котором вы стоите, нет на карте";
      }

      String problem = FixList.mismatch(area.block());
      if (problem != null) {
         return area.block().name + ": " + problem + ", сначала поправьте слой";
      }

      status = "";
      mc.gui.setScreen(new PlaceScreen(parent, area.block(), area.layer() - area.block().layer));
      return "";
   }

   static boolean busy() {
      return busy;
   }

   static String status() {
      return status;
   }

   /** Корпус из свежей карты: после отправки она обновляется. */
   private MapData.Block now() {
      MapData.Block b = MapData.byId(this.block.id);
      return b == null ? this.block : b;
   }

   private MapData.Place marked(String type) {
      MapData.Block b = this.now();
      return b.places.stream().filter(p -> type.equals(p.type) && b.placeOnSlot(p, this.slot)).findFirst().orElse(null);
   }

   @Override
   protected void init() {
      this.buttons.clear();
      int columns = Math.max(2, Math.min(4, (this.width - 12) / 96));
      int w = Math.min(150, (this.width - 12) / columns - 4);
      int i = 0;

      for (Map.Entry<String, String> e : Style.PLACE_RU.entrySet()) {
         String type = e.getKey();
         this.buttons.put(
            type, this.addRenderableWidget(Button.builder(Component.empty(), b -> this.toggle(type)).bounds(8 + i % columns * (w + 4), TOP + i / columns * ROW, w, 20).build())
         );
         i++;
      }

      int y = this.height - 48;
      String text = this.note == null ? "" : this.note.getValue();
      this.note = this.addRenderableWidget(new EditBox(this.font, 8, y, Math.max(80, this.width - 130), 18, Component.literal(NEW_PLACE)));
      this.note.setMaxLength(300);
      this.note.setHint(Component.literal("нет в списке? опишите, что здесь"));
      this.note.setValue(text);
      this.tell = this.addRenderableWidget(Button.builder(Component.literal("Сообщить"), b -> this.report()).bounds(this.width - 116, y - 1, 108, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Назад"), b -> this.onClose()).bounds(this.width - 116, this.height - 24, 108, 20).build());
   }

   private void toggle(String type) {
      MapData.Place old = this.marked(type);
      if (busy) {
         return;
      }

      // Чужую отметку легко снять случайно, поэтому только со второго нажатия.
      if (old != null && (!type.equals(this.sure) || System.currentTimeMillis() > this.sureUntil)) {
         this.sure = type;
         this.sureUntil = System.currentTimeMillis() + CONFIRM_MS;
         return;
      }

      this.sure = "";
      JsonObject edit = new JsonObject();
      edit.addProperty("kind", "place");
      edit.addProperty("type", type);
      edit.addProperty("floor", old == null ? this.block.displayNumber(this.slot) : old.floor);
      edit.addProperty("set", old == null ? "add" : "remove");
      JsonArray edits = new JsonArray();
      edits.add(edit);
      JsonObject body = new JsonObject();
      body.addProperty("p_block_id", this.block.id);
      body.add("p_edits", edits);
      body.addProperty("p_source", FixScreen.source());
      this.send("/rest/v1/rpc/apply_map_edits", body, Style.PLACE_RU.get(type) + (old == null ? ": отмечено на карте" : ": отметка убрана"));
   }

   /** Комментарий к корпусу: его видят все на сайте, а вид места потом добавят. */
   private void report() {
      String text = this.note.getValue().trim();
      if (busy || text.isEmpty()) {
         return;
      }

      JsonObject body = new JsonObject();
      body.addProperty("author_id", Account.userId());
      body.addProperty("block_id", this.block.id);
      body.addProperty("map_id", GridConfig.mapId);
      body.addProperty("text", NEW_PLACE + ", эт. " + this.block.displayFloor(this.slot) + ": " + text);
      this.note.setValue("");
      this.send("/rest/v1/comments", body, "комментарий к корпусу добавлен, его видно на сайте");
   }

   private void send(String path, JsonObject body, String done) {
      busy = true;
      status = "отправляю…";
      Account.run(() -> {
         try {
            Account.send("POST", path, body);
            status = done;
         } catch (Exception exception) {
            status = "не отправилось: " + Account.message(exception);
         }

         Minecraft.getInstance().execute(() -> {
            busy = false;
            MapData.refresh();
         });
      });
   }

   @Override
   public void tick() {
      boolean waiting = System.currentTimeMillis() < this.sureUntil;
      this.buttons.forEach((type, button) -> {
         boolean on = this.marked(type) != null;
         String name = Style.PLACE_RU.get(type);
         button.setMessage(Component.literal(on && waiting && type.equals(this.sure) ? "Убрать?" : (on ? "[x] " : "") + name));
         button.active = !busy && Account.editor();
      });
      this.tell.active = !busy && Account.state() == Account.State.IN && !this.note.getValue().isBlank();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
      g.fill(0, 0, this.width, this.height, 0xD0080A10);
      super.extractRenderState(g, mx, my, delta);
      g.text(this.font, "Что здесь: " + this.block.name + " эт. " + this.block.displayFloor(this.slot) + " · " + GridConfig.mapName(), 8, 6, HEAD, false);
      List<String> marks = new ArrayList<>();
      MapData.Block b = this.now();
      b.places.stream().filter(p -> b.placeOnSlot(p, this.slot)).forEach(p -> marks.add(MapData.placeLabel(p.type)));
      g.text(this.font, Ui.fit(this.font, marks.isEmpty() ? "на карте пока ничего не отмечено" : "на карте: " + String.join(", ", marks), this.width - 16), 8, 20, WEAK, false);
      g.text(this.font, Ui.fit(this.font, status, this.width - 132), 8, this.height - 18, status.startsWith("не ") ? WARN : WEAK, false);
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
