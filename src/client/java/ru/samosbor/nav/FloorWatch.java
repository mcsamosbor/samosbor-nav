package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.level.block.state.BlockState;

/** Подсказки картографу: чем этаж под ногами отличается от карты. Работает вместе с автоснимками. */
@Environment(EnvType.CLIENT)
public final class FloorWatch {
   private static final int PERIOD = 10;
   private static final int FIRST = 20;
   /** Этаж перепроверяется, пока игрок на нём: двери открывают, карту правят. */
   private static final int AGAIN = 60;
   private static final int MAX_LINES = 12;
   private static final int HEAD = 0xFFE6DCC4;
   private static final int OK = 0xFF7FBF6A;
   private static final int FIX = 0xFFE09A32;
   private static final int WEAK = 0xFF8A8370;
   private static final Map<BlockState, Byte> KINDS = new IdentityHashMap<>();
   private static final Set<String> HEARD = new HashSet<>();
   /** Когда читали соседний этаж. */
   private static final Map<String, Long> READ = new HashMap<>();
   private static final long REREAD_MS = 60000L;
   /** До середины соседнего корпуса, в блоках: дальше чтение не проверялось. */
   private static final double REACH = 85.0;
   private static String key = "";
   private static int ticks;
   private static List<Line> lines = List.of();

   private FloorWatch() {
   }

   private record Line(String text, int color) {
   }

   /** Что сейчас показано, построчно. */
   static List<String> shown() {
      return lines.stream().map(Line::text).toList();
   }

   static byte kind(BlockState state, String serialized) {
      return KINDS.computeIfAbsent(state, s -> FloorRead.classify(serialized));
   }

   static Byte known(BlockState state) {
      return KINDS.get(state);
   }

   public static void tick(Minecraft mc) {
      if (!WorldScan.auto() || mc.player == null) {
         clear();
      } else if (mc.player.tickCount % PERIOD == 0) {
         WorldScan.Area area = WorldScan.area(mc);
         if (area == null) {
            clear();
            return;
         }

         if (!area.key().equals(key)) {
            key = area.key();
            ticks = 0;
            lines = List.of(new Line(area.title(), HEAD), new Line("смотрю этаж…", WEAK));
         }

         ticks += PERIOD;
         if (ticks >= FIRST && (ticks - FIRST) % AGAIN == 0) {
            if (WorldScan.loaded(mc.level, area)) {
               check(mc, area);
            } else {
               // Не всё прогрузилось: пробуем на следующем проходе, а не судим по части этажа.
               ticks = FIRST - PERIOD;
            }
         } else if (ticks > FIRST) {
            neighbor(mc, area.layer(), area.block());
         }
      }
   }

   private static String readKey(MapData.Block b, int layer) {
      return GridConfig.mapId + ":" + b.id + ":" + layer;
   }

   /**
    * Читает один соседний корпус на той же высоте, ближний первым. По снимкам этаж издалека распознаётся так же, как
    * вблизи (44 пары из 44, до 81 блока), прячутся только торгоматы.
    */
   private static void neighbor(Minecraft mc, int layer, MapData.Block own) {
      long now = System.currentTimeMillis();
      MapData.Block next = null;
      double best = REACH;

      for (MapData.Block b : MapData.BLOCKS) {
         if (b != own && b.visibleOn(layer) && now - READ.getOrDefault(readKey(b, layer), 0L) > REREAD_MS) {
            double d = Math.hypot((WorldGuess.xMinD(b) + WorldGuess.xMaxD(b)) / 2.0 - mc.player.getX(), (WorldGuess.zMinD(b) + WorldGuess.zMaxD(b)) / 2.0 - mc.player.getZ());
            if (d < best && WorldScan.loaded(mc.level, WorldScan.area(b, layer))) {
               best = d;
               next = b;
            }
         }
      }

      if (next != null) {
         READ.put(readKey(next, layer), now);
         WorldScan.Area a = WorldScan.area(next, layer);
         FloorRead.Result r = FloorRead.read(
            WorldScan.grid(mc.level, a), next.direction, (int)Math.round(WorldGuess.xMinD(next)), (int)Math.round(WorldGuess.zMinD(next)), a.y() + 1, WorldScan.readSigns(mc.level, a)
         );
         FixList.put(next, layer, r, true);
      }
   }

   private static void clear() {
      key = "";
      lines = List.of();
   }

   private static void check(Minecraft mc, WorldScan.Area area) {
      List<FloorRead.Sign> signs = WorldScan.readSigns(mc.level, area);
      List<Line> out = new ArrayList<>();
      MapData.Block b = area.block();
      if (b == null) {
         String text = signs.stream().map(s -> FloorRead.clean(s.text())).filter(s -> s.matches("\\p{Lu}{1,3}-\\d{1,3}|-?\\d{1,2}(/\\d)?")).distinct().collect(Collectors.joining(", "));
         out.add(new Line("корпуса нет на карте", FIX));
         if (!text.isEmpty()) {
            out.add(new Line("на табличках: " + text, HEAD));
         }
      } else {
         int slot = area.layer() - b.layer;
         FloorRead.Result r = FloorRead.read(
            WorldScan.grid(mc.level, area), b.direction, (int)Math.round(WorldGuess.xMinD(b)), (int)Math.round(WorldGuess.zMinD(b)), area.y() + 1, signs
         );
         FixList.put(b, area.layer(), r, false);
         List<FixList.Entry> entries = FixList.entries();
         List<FloorCheck.Finding> findings = entries.stream()
            .filter(e -> e.block() == b && e.slot() == slot)
            .findFirst()
            .map(FixList.Entry::findings)
            .orElse(List.of());
         out.add(new Line(area.title(), HEAD));
         if (r.special()) {
            boolean halves = r.hall().stairs() || r.hall() == FloorRead.Hall.WALL;
            out.add(new Line(halves ? "коридор перегорожен: вижу только двери" : "этаж без коридора: вижу только двери", WEAK));
            // Вместо коридора обычно что-то есть: известное место или вид, которого на сайте ещё нет.
            if (!halves && b.places.stream().noneMatch(p -> b.placeOnSlot(p, slot))) {
               out.add(new Line("что здесь, на карте не отмечено: J, «Отметить место»", FIX));
            }
         }

         for (FloorCheck.Finding f : findings) {
            if (f.level() == FloorCheck.Level.FIX) {
               out.add(new Line(f.text(), FIX));
            }
         }

         boolean clean = out.stream().noneMatch(l -> l.color() == FIX);
         if (!clean && HEARD.add(key)) {
            Sfx.ping();
         }

         String ends = findings.stream().filter(f -> f.level() == FloorCheck.Level.END).map(FloorCheck.Finding::text).collect(Collectors.joining(", "));
         if (clean) {
            boolean blind = r.special() && r.exits().values().stream().allMatch(e -> e == FloorRead.Exit.WALL);
            out.add(blind ? new Line("сравнить не с чем", WEAK) : new Line(r.special() ? "двери верны" : ends.isEmpty() ? "карта верна" : "остальное верно", OK));
         }

         if (!ends.isEmpty()) {
            out.add(new Line("глухой торец: " + ends, WEAK));
         }

         findings.stream().filter(f -> f.level() == FloorCheck.Level.INFO).forEach(f -> out.add(new Line(f.text(), WEAK)));
         List<FixList.Entry> around = entries.stream().filter(e -> READ.containsKey(readKey(e.block(), area.layer())) && e.slot() == area.layer() - e.block().layer).toList();
         if (!around.isEmpty()) {
            long fix = around.stream().filter(e -> e.findings().stream().anyMatch(FloorCheck.Finding::ready)).count();
            out.add(new Line("соседей проверено: " + around.size() + (fix == 0 ? "" : ", с правками: " + fix), WEAK));
         }
      }

      lines = out;
   }

   /** Перенос по словам; продолжение строки сдвинуто, чтобы не путать его с новой подсказкой. */
   private static List<Line> wrap(Font font, List<Line> lines, int max) {
      List<Line> out = new ArrayList<>();

      for (Line line : lines) {
         StringBuilder row = new StringBuilder();

         for (String word : line.text().split(" ")) {
            if (!row.isEmpty() && font.width(row + " " + word) > max) {
               out.add(new Line(row.toString(), line.color()));
               row = new StringBuilder("  ");
            } else if (!row.isEmpty()) {
               row.append(' ');
            }

            row.append(word);
         }

         out.add(new Line(row.toString(), line.color()));
      }

      return out;
   }

   public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      if (!lines.isEmpty() && !mc.gui.hud.isHidden() && mc.gui.screen() == null && !WorldDetect.outside()) {
         Font font = mc.font;
         int max = mc.getWindow().getGuiScaledWidth() * 2 / 5;
         List<Line> all = new ArrayList<>(lines);
         MapWatch.lines().forEach(s -> all.add(new Line("карта: " + s, FIX)));
         List<Line> show = wrap(font, all, max);
         List<Line> cut = show.size() <= MAX_LINES ? show : show.subList(0, MAX_LINES);
         int width = cut.stream().mapToInt(l -> Math.min(max, font.width(l.text()))).max().orElse(0);
         int height = cut.size() * 10 + (show.size() > cut.size() ? 10 : 0) + 6;
         int x = 4;
         int y = Math.max(4, mc.getWindow().getGuiScaledHeight() / 4);
         g.fill(x, y, x + width + 10, y + height, 0xB0080A10);
         g.fill(x, y, x + 2, y + height, cut.stream().anyMatch(l -> l.color() == FIX) ? FIX : OK);

         for (int i = 0; i < cut.size(); i++) {
            g.text(font, Ui.fit(font, cut.get(i).text(), max), x + 6, y + 4 + i * 10, cut.get(i).color(), false);
         }

         if (show.size() > cut.size()) {
            g.text(font, "и ещё " + (show.size() - cut.size()), x + 6, y + 4 + cut.size() * 10, WEAK, false);
         }
      }
   }
}
