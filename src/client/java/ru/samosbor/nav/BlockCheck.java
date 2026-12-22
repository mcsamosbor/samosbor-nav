package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Сравнивает корпус с внутриигровой карты с корпусами сайта: каких нет, у каких неверный слой или не все этажи. */
@Environment(EnvType.CLIENT)
final class BlockCheck {
   private BlockCheck() {
   }

   /**
    * Корпус, каким он нарисован на внутриигровой карте.
    *
    * @param floors слой → номер этажа, который был подписан на этом слое
    */
   record Drawn(String name, int col, int row, boolean wide, TreeMap<Integer, Integer> floors) {
      int lowest() {
         return this.floors.values().stream().mapToInt(Integer::intValue).min().orElse(0);
      }

      int highest() {
         return this.floors.values().stream().mapToInt(Integer::intValue).max().orElse(0);
      }

      private String votes() {
         return this.floors.size() == 1 ? "виден на одном слое" : "подтверждено слоёв: " + this.floors.size();
      }
   }

   /**
    * @param names корпуса, которых касается правка
    * @param blockId 0, если корпуса на сайте ещё нет
    * @param edit правка или null, если её делают на сайте
    * @param hold почему отправить пока нельзя, или null
    * @param doubt по умолчанию не отправлять
    */
   record Fix(List<String> names, String text, int blockId, JsonObject edit, String hold, boolean doubt) {
      Fix(MapData.Block b, String text, String hold) {
         this(List.of(b.name), text, b.id, null, hold, false);
      }
   }

   /** Куда переставить корпус сайта: слой и высокие этажи, которых на сайте нет. */
   private record Move(Drawn drawn, MapData.Block b, int layer, TreeMap<Integer, Integer> tall) {
      /** Слот после переезда: картограф не знал о высоком этаже, поэтому всё, что выше, сдвигается. */
      int slot(int old) {
         return old + this.tall.entrySet().stream().filter(e -> this.b.firstSlotOfDisplay(e.getKey()) < old).mapToInt(e -> e.getValue() - 1).sum();
      }

      String text() {
         return "слой " + this.layer + (this.layer == this.b.layer ? "" : " (на сайте " + this.b.layer + ")") + high(this.tall);
      }
   }

   /** Что не так с корпусами на внутриигровой карте. Связанные переходами переезжают одной правкой. */
   static List<Fix> check(List<Drawn> drawn, List<MapData.Block> blocks, List<MapData.Link> links) {
      List<Fix> out = new ArrayList<>();
      Map<Integer, Move> moves = new TreeMap<>();

      for (Drawn d : drawn) {
         MapData.Block named = null;
         MapData.Block same = null;

         for (MapData.Block b : blocks) {
            if (d.name().contains("?") ? b.name.matches(d.name().replace('?', '.')) : b.name.equalsIgnoreCase(d.name())) {
               named = b;
               if (b.positionX == d.col() && b.positionY == d.row() && b.vertical() != d.wide()) {
                  same = b;
               }
            }
         }

         if (same != null) {
            if (fits(same, d, same.layer)) {
               Fix f = floors(d, same);
               if (f != null) {
                  out.add(f);
               }
            } else {
               Move m = move(d, same);
               if (m == null) {
                  out.add(new Fix(same, same.name + ": этажи не сходятся с сайтом (" + d.votes() + ")", "пройдите с картой этажи без пропусков"));
               } else {
                  moves.put(same.id, m);
               }
            }
         } else if (named == null) {
            out.add(fresh(d, blocks));
         } else {
            out.add(new Fix(named, d.name() + ": стоит в другом месте, на карте x " + d.col() + ", y " + d.row() + ", на сайте x " + named.positionX + ", y " + named.positionY, null));
         }
      }

      Set<Integer> done = new HashSet<>();

      for (Move m : moves.values()) {
         if (!done.contains(m.b().id)) {
            out.add(group(m, moves, blocks, links, done));
         }
      }

      out.sort(Comparator.comparing(f -> f.names().getFirst()));
      return out;
   }

   /** Собирает всех, кто должен ехать вместе: концы каждого перехода обязаны остаться друг против друга. */
   private static Fix group(Move first, Map<Integer, Move> moves, List<MapData.Block> blocks, List<MapData.Link> links, Set<Integer> done) {
      Map<Integer, MapData.Block> byId = new HashMap<>();
      blocks.forEach(b -> byId.put(b.id, b));
      Map<Integer, Move> all = new TreeMap<>(Map.of(first.b().id, first));
      String hold = null;
      int kept = 0;

      for (boolean grew = true; grew && hold == null; ) {
         grew = false;
         kept = 0;

         for (MapData.Link l : links) {
            if (byId.containsKey(l.fromId) && byId.containsKey(l.toId) && (all.containsKey(l.fromId) || all.containsKey(l.toId))) {
               kept++;
               MapData.Block from = byId.get(l.fromId);
               MapData.Block to = byId.get(l.toId);
               // Обычно концы на одном слое, а у выхода по лестнице на соседних: эта разница и должна сохраниться.
               int was = layer(from, null, l.fromFloor) - layer(to, null, l.toFloor);
               if (layer(from, all.get(l.fromId), l.fromFloor) - layer(to, all.get(l.toId), l.toFloor) != was) {
                  int other = all.containsKey(l.fromId) ? l.toId : l.fromId;
                  if (!all.containsKey(other) && moves.containsKey(other)) {
                     all.put(other, moves.get(other));
                     grew = true;
                     break;
                  }

                  hold = "переход " + from.name + " — " + to.name + " не сходится: посмотрите на карте и " + byId.get(other).name;
               }
            }
         }
      }

      done.addAll(all.keySet());
      JsonArray list = new JsonArray();

      for (Move m : all.values()) {
         JsonObject o = new JsonObject();
         o.addProperty("block_id", m.b().id);
         o.addProperty("was", m.b().layer);
         o.addProperty("set", m.layer());
         JsonObject tall = new JsonObject();
         m.tall().forEach((floor, height) -> tall.addProperty(floor.toString(), height));
         o.add("tall", tall);
         list.add(o);
      }

      JsonObject edit = new JsonObject();
      edit.addProperty("kind", "move");
      edit.add("blocks", list);
      List<String> names = all.values().stream().map(m -> m.b().name).toList();
      String text = String.join(" и ", names) + ": " + all.values().stream().map(m -> (all.size() == 1 ? "" : m.b().name + " ") + m.text()).collect(Collectors.joining("; "))
         + (kept == 0 ? "" : " · переходы сохранятся: " + kept)
         + " (" + all.values().stream().map(m -> m.drawn().votes()).distinct().collect(Collectors.joining("; ")) + ")";
      return new Fix(names, text, first.b().id, edit, hold, all.values().stream().anyMatch(m -> m.drawn().floors().size() == 1));
   }

   private static int layer(MapData.Block b, Move m, int slot) {
      return m == null ? b.layer + slot : m.layer() + m.slot(slot);
   }

   /** Слой, на котором корпус объясняет все подписи, вместе с высокими этажами, которых на сайте нет. */
   private static Move move(Drawn d, MapData.Block b) {
      TreeMap<Integer, Integer> tall = new TreeMap<>();
      d.floors().values().stream().collect(Collectors.groupingBy(f -> f, Collectors.counting())).forEach((floor, n) -> {
         if (n > 1 && !b.tallFloors.containsKey(floor)) {
            tall.put(floor, n.intValue());
         }
      });
      if (tall.entrySet().stream().anyMatch(e -> e.getValue() > 3 || e.getKey() < b.minFloor || e.getKey() > b.maxFloor)) {
         return null;
      }

      MapData.Block fixed = new MapData.Block();
      fixed.minFloor = b.minFloor;
      fixed.maxFloor = b.maxFloor;
      fixed.tallFloors.putAll(b.tallFloors);
      fixed.tallFloors.putAll(tall);
      List<Integer> layers = new ArrayList<>();

      for (int layer = -60; layer <= 60; layer++) {
         if (fits(fixed, d, layer)) {
            layers.add(layer);
         }
      }

      return layers.size() == 1 ? new Move(d, b, layers.getFirst(), tall) : null;
   }

   private static Fix fresh(Drawn d, List<MapData.Block> blocks) {
      MapData.Block b = new MapData.Block();
      b.name = d.name();
      b.positionX = d.col();
      b.positionY = d.row();
      // С какой стороны лестницы, карта не показывает. Если окажется наоборот, мод потом предложит повернуть корпус.
      b.direction = d.wide() ? "up" : "right";
      b.minFloor = d.lowest();
      b.maxFloor = d.highest();
      // Высокий этаж ниже увеличивает разницу между слоем и этажом, поэтому верна наименьшая.
      b.layer = d.floors().entrySet().stream().mapToInt(e -> e.getKey() - e.getValue()).min().orElse(0);
      d.floors().values().stream().collect(Collectors.groupingBy(f -> f, Collectors.counting())).forEach((floor, n) -> {
         if (n > 1) {
            b.tallFloors.put(floor, n.intValue());
         }
      });
      String text = d.name() + ": нет на сайте · x " + d.col() + ", y " + d.row() + " · слой " + b.layer + " · этажи " + range(b.minFloor, b.maxFloor)
         + high(b.tallFloors) + (d.wide() ? " · горизонтально" : " · вертикально") + " (" + d.votes() + ")";
      String hold = null;
      if (d.name().contains("?")) {
         hold = "не прочиталась буква: создайте на сайте";
      } else if (!fits(b, d, b.layer) || b.tallFloors.values().stream().anyMatch(n -> n > 3)) {
         hold = "номера этажей идут не подряд: пройдите с картой этажи без пропусков";
      } else {
         List<String> busy = blocks.stream().filter(o -> overlap(b, o)).map(o -> o.name).toList();
         if (!busy.isEmpty()) {
            hold = "на сайте это место занимает " + String.join(", ", busy) + ": сначала поправьте его";
         }
      }

      JsonObject o = new JsonObject();
      o.addProperty("kind", "create");
      o.addProperty("name", b.name);
      o.addProperty("x", b.positionX);
      o.addProperty("y", b.positionY);
      o.addProperty("layer", b.layer);
      o.addProperty("direction", b.direction);
      o.addProperty("min", b.minFloor);
      o.addProperty("max", b.maxFloor);
      o.add("double", tall(b, 2));
      o.add("triple", tall(b, 3));
      return new Fix(List.of(b.name), text, 0, o, hold, d.floors().size() == 1);
   }

   private static Fix floors(Drawn d, MapData.Block b) {
      int min = Math.min(b.minFloor, d.lowest());
      int max = Math.max(b.maxFloor, d.highest());
      if (min == b.minFloor && max == b.maxFloor) {
         return null;
      }

      JsonObject o = new JsonObject();
      o.addProperty("kind", "floors");
      o.addProperty("was_min", b.minFloor);
      o.addProperty("was_max", b.maxFloor);
      o.addProperty("min", min);
      o.addProperty("max", max);
      return new Fix(
         List.of(b.name), b.name + ": этажи " + range(min, max) + ", на сайте " + range(b.minFloor, b.maxFloor) + " (" + d.votes() + ")", b.id, o, null, false
      );
   }

   /** Объясняет ли корпус на этом слое все подписи. Крайние этажи сайта не мешают: их может не хватать. */
   private static boolean fits(MapData.Block b, Drawn d, int layer) {
      return d.floors().entrySet().stream().allMatch(e -> b.displayNumber(e.getKey() - layer) == e.getValue());
   }

   private static boolean overlap(MapData.Block a, MapData.Block b) {
      int w = a.vertical() ? 1 : 2;
      int h = a.vertical() ? 2 : 1;
      int w1 = b.vertical() ? 1 : 2;
      int h1 = b.vertical() ? 2 : 1;
      // Корпус занимает клетки вправо и вниз от своей, а y на карте сайта растёт вверх.
      return a.positionX < b.positionX + w1 && b.positionX < a.positionX + w
         && a.positionY - h < b.positionY && b.positionY - h1 < a.positionY
         && a.layer + a.minSlot() <= b.layer + b.maxSlot() && b.layer + b.minSlot() <= a.layer + a.maxSlot();
   }

   private static String range(int min, int max) {
      return min == max ? String.valueOf(min) : "от " + min + " до " + max;
   }

   private static String high(Map<Integer, Integer> tall) {
      return tall.isEmpty() ? "" : ", " + tall.entrySet().stream()
         .map(e -> (e.getValue() == 2 ? "двойной этаж " : "тройной этаж ") + e.getKey()).collect(Collectors.joining(", "));
   }

   private static JsonArray tall(MapData.Block b, int height) {
      JsonArray out = new JsonArray();
      b.tallFloors.entrySet().stream().filter(e -> e.getValue() == height).map(Map.Entry::getKey).forEach(out::add);
      return out;
   }
}
