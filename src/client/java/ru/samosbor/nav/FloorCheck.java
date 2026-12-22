package ru.samosbor.nav;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Сравнивает распознанный этаж с картой и формулирует правки. Стороны называются так, как корпус виден на карте сайта. */
@Environment(EnvType.CLIENT)
final class FloorCheck {
   private FloorCheck() {
   }

   enum Level {
      /** Карта противоречит миру или в ней чего-то нет. */
      FIX,
      /** Неотмеченный глухой торец: правка нужна, но срочности нет. */
      END,
      /** Сведения для картографа, карту править не обязательно. */
      INFO
   }

   /**
    * @param edit правка для apply_map_edits или null, если такое правят только на сайте
    * @param hold почему правку пока нельзя отправить, или null
    * @param doubt похоже на правду, но стоит проверить глазами: по умолчанию не отправляется
    */
   record Finding(Level level, JsonObject edit, String hold, boolean doubt, String text) {
      Finding(Level level, JsonObject edit, String hold, String text) {
         this(level, edit, hold, false, text);
      }

      boolean kind(String kind) {
         return this.edit != null && kind.equals(this.edit.get("kind").getAsString());
      }

      boolean ready() {
         return this.edit != null && this.hold == null;
      }

      Finding held(String reason) {
         return this.edit == null || this.hold != null ? this : new Finding(this.level, this.edit, reason, this.doubt, this.text);
      }
   }

   /** Подтверждает, что соседний корпус стоит на карте на своём слое и проём с его стороны действительно есть. */
   interface Neighbors {
      boolean sure(MapData.Block n, int layer, String pos);
   }

   /** @param moved посты, которые в этом корпусе нашлись на другом, не отмеченном этаже: тогда старая отметка точно лишняя */
   static List<Finding> compare(MapData.Block b, int slot, FloorRead.Result r, Neighbors neighbors, Set<String> moved) {
      List<Finding> out = new ArrayList<>();
      if (r.turned()) {
         JsonObject edit = new JsonObject();
         edit.addProperty("kind", "turn");
         out.add(new Finding(Level.FIX, edit, null, "корпус повёрнут: лестницы с другой стороны"));
      }

      r.exits().forEach((pos, exit) -> exit(out, b, slot, r, pos, exit, neighbors));
      if (!r.turned()) {
         flight(out, b, slot, r, "left_flight", r.leftFree(), r.leftStairs(), r.leftLift());
         flight(out, b, slot, r, "right_flight", r.rightFree(), r.rightStairs(), r.rightLift());
      }

      if (r.signFloor() != null && r.signFloor() != b.displayNumber(slot)) {
         out.add(new Finding(Level.FIX, null, null, "на табличке этаж " + r.signFloor() + ", на карте " + b.displayFloor(slot)));
      }

      if (r.signName() != null && !r.signName().equalsIgnoreCase(b.name)) {
         out.add(new Finding(Level.FIX, null, null, "на табличке корпус " + r.signName() + ", на карте " + b.name));
      }

      hall(out, b, slot, r.hall());

      int floor = b.displayNumber(slot);

      for (String type : FloorRead.POSTS) {
         if (unmarked(b, slot, r, type)) {
            out.add(new Finding(Level.FIX, place(type, floor, "add"), null, post(type) + ": на карте не отмечен"));
         } else if (!r.posts().contains(type)
            && b.tallFloors.getOrDefault(floor, 1) == 1
            && b.places.stream().anyMatch(p -> type.equals(p.type) && p.floor == floor)) {
            out.add(new Finding(Level.FIX, place(type, floor, "remove"), null, !moved.contains(type), post(type) + ": отмечен на карте, здесь его нет"));
         }
      }

      return out;
   }

   /** Перегородка, решётка, завал или лестница посреди коридора. */
   private static void hall(List<Finding> out, MapData.Block b, int slot, FloorRead.Hall hall) {
      String mark = b.fence(slot);
      if (hall == FloorRead.Hall.PIT && b.hallStairs(slot - 1) == null) {
         out.add(new Finding(Level.INFO, null, null, "посреди коридора яма во всю ширину: пол провалился или это лестница с этажа ниже"));
      } else if (hall == FloorRead.Hall.RUBBLE) {
         out.add(new Finding(Level.INFO, null, null, "посреди коридора завал, сейчас насквозь не пройти"));
      }

      if (hall.mark == null || hall.mark.equals(mark == null ? "missing" : mark)) {
         return;
      }

      String what = switch (hall) {
         case CLEAR -> "свободно";
         case GRATE -> "решётка с проходом";
         case WALL -> "глухая перегородка";
         case BUILT -> "застройка, насквозь не пройти";
         default -> "лестница на этаж выше, верхний край " + side(b.direction, hall == FloorRead.Hall.STAIRS_LEFT ? "left" : "right");
      };
      String now = switch (mark == null ? "missing" : mark) {
         case "missing" -> "не отмечено";
         case "hole" -> "решётка с проходом";
         case "solid" -> "глухая перегородка";
         default -> "лестница";
      };
      JsonObject edit = new JsonObject();
      edit.addProperty("kind", "fence");
      edit.addProperty("slot", slot);
      edit.add("was", mark == null ? JsonNull.INSTANCE : new JsonPrimitive(mark));
      edit.addProperty("set", hall.mark);
      // Решёткой картографы отмечали и другое, например яму, поэтому стирать её стоит только своими глазами.
      out.add(new Finding(Level.FIX, edit, null, !hall.sure || hall == FloorRead.Hall.CLEAR && "hole".equals(mark), "посреди коридора " + what + ", на карте " + now));
   }

   static boolean unmarked(MapData.Block b, int slot, FloorRead.Result r, String type) {
      return r.posts().contains(type) && b.places.stream().noneMatch(p -> type.equals(p.type) && b.placeOnSlot(p, slot));
   }

   private static String post(String type) {
      return "liquidator".equals(type) ? "пост ликвидаторов" : "пост ремонтников";
   }

   private static JsonObject place(String type, int floor, String set) {
      JsonObject o = new JsonObject();
      o.addProperty("kind", "place");
      o.addProperty("type", type);
      o.addProperty("floor", floor);
      o.addProperty("set", set);
      return o;
   }

   private static void exit(List<Finding> out, MapData.Block b, int slot, FloorRead.Result r, String pos, FloorRead.Exit exit, Neighbors neighbors) {
      String side = side(b.direction, pos);
      Map<String, String> passages = b.passages.get(slot);
      String mark = passages == null ? null : passages.get(pos);
      boolean end = "left".equals(pos) || "right".equals(pos);
      boolean shown = mark == null ? end : !"noway".equals(mark);
      MapData.Link link = link(b.id, slot, pos);
      switch (exit) {
         case WALL -> {
            if (!r.special()) {
               if (link != null) {
                  out.add(new Finding(Level.FIX, null, null, side + ": стена, на карте переход"));
               } else if (mark != null && shown) {
                  out.add(new Finding(Level.FIX, edit("passage", slot, pos, mark, "noway"), null, side + ": стена, на карте проход"));
               } else if (shown) {
                  out.add(new Finding(Level.END, edit("passage", slot, pos, null, "noway"), null, side));
               }
            }
         }
         case GATE -> {
            if (!shown && link == null) {
               out.add(new Finding(Level.FIX, edit("passage", slot, pos, mark, "normal"), null, side + ": закрытая дверь, на карте стена"));
            }
         }
         case OPEN -> {
            if (link == null) {
               open(out, b, slot, pos, side, mark, shown, neighbors);
            }
         }
      }
   }

   private static void open(List<Finding> out, MapData.Block b, int slot, String pos, String side, String mark, boolean shown, Neighbors neighbors) {
      int layer = b.layer + slot;
      double[] p = portal(b, pos);
      boolean wide = FloorRead.wide(b.direction);
      double w = wide ? 66.0 : 33.0;
      double h = wide ? 33.0 : 66.0;
      double x = p[0] + (p[2] == 0.0 ? -4.0 : p[2] == w ? 4.0 : 0.0);
      double z = p[1] + (p[3] == 0.0 ? -4.0 : p[3] == h ? 4.0 : 0.0);

      for (MapData.Block n : MapData.BLOCKS) {
         if (n.id != b.id && n.visibleOn(layer) && WorldGuess.contains(n, x, z)) {
            String other = nearest(n, p[0], p[1]);
            JsonObject edit = new JsonObject();
            edit.addProperty("kind", "transition");
            edit.addProperty("slot", slot);
            edit.addProperty("pos", pos);
            edit.addProperty("to_block_id", n.id);
            edit.addProperty("to_slot", layer - n.layer);
            edit.addProperty("to_pos", other);
            String hold = other.isEmpty()
               ? "у соседа нет выхода в этом месте"
               : link(n.id, layer - n.layer, other) != null
                  ? "выход соседа уже занят"
                  : neighbors.sure(n, layer, other) ? null : "проверьте соседа: зайдите на этот этаж " + n.name + " или возьмите карту в руку";
            out.add(new Finding(Level.FIX, edit, hold, side + ": проход в " + n.name + " эт. " + n.displayFloor(layer - n.layer) + ", перехода нет"));
            return;
         }
      }

      if (shown) {
         out.add(new Finding(Level.INFO, null, null, side + ": за проходом нет корпуса на карте"));
      } else {
         // Может быть и просто пролом в стене: корпуса с другой стороны на карте нет.
         out.add(new Finding(Level.FIX, edit("passage", slot, pos, mark, "normal"), null, true, side + ": открытый проход, на карте стена и соседа нет"));
      }
   }

   private static void flight(List<Finding> out, MapData.Block b, int slot, FloorRead.Result r, String pos, boolean free, boolean stairs, boolean lift) {
      String type = null;

      for (MapData.Flight f : b.flights) {
         if (pos.equals(f.pos)) {
            type = f.type;
         }
      }

      String side = flightSide(b.direction, pos);
      boolean elevator = type != null && type.contains("elevator");
      if (lift && !elevator) {
         out.add(new Finding(Level.FIX, null, null, side + ": лифт, на карте " + (type == null ? "пусто" : "лестница")));
      } else if (type == null) {
         if (stairs && !b.middleOnly && !b.isPipe) {
            JsonObject edit = new JsonObject();
            edit.addProperty("kind", "stairs");
            edit.addProperty("pos", pos);
            out.add(new Finding(Level.FIX, edit, null, "лестница " + side + ": на карте не отмечена"));
         }
      } else if (!elevator && !r.special()) {
         Map<String, String> statuses = b.flightStatus.get(slot);
         String mark = statuses == null ? null : statuses.get(pos);
         boolean blocked = "blocked".equals(mark);
         if (!free && !blocked) {
            out.add(new Finding(Level.FIX, edit("flight", slot, pos, mark, "blocked"), null, "лестница " + side + ": не пройти из коридора, на карте свободна"));
         } else if (free && blocked) {
            out.add(new Finding(Level.FIX, edit("flight", slot, pos, mark, "free"), null, "лестница " + side + ": свободна, на карте перекрыта"));
         }
      }
   }

   private static MapData.Link link(int id, int slot, String pos) {
      for (MapData.Link l : MapData.LINKS) {
         if (l.fromId == id && l.fromFloor == slot && pos.equals(l.fromPos) || l.toId == id && l.toFloor == slot && pos.equals(l.toPos)) {
            return l;
         }
      }

      return null;
   }

   /** Точка выхода в мире и её же положение внутри корпуса: x, z, смещение x, смещение z. */
   private static double[] portal(MapData.Block b, String pos) {
      double[] uv = FloorRead.EXITS.get(pos);
      double[] p = FloorRead.turn(b.direction, uv[0], uv[1]);
      return new double[]{Math.round(WorldGuess.xMinD(b)) + p[0], Math.round(WorldGuess.zMinD(b)) + p[1], p[0], p[1]};
   }

   private static String nearest(MapData.Block n, double x, double z) {
      String best = "";
      double d = Double.MAX_VALUE;

      for (String pos : FloorRead.EXITS.keySet()) {
         double[] p = portal(n, pos);
         double d1 = Math.hypot(p[0] - x, p[1] - z);
         if (d1 < d) {
            d = d1;
            best = pos;
         }
      }

      return d <= 4.0 ? best : "";
   }

   static String side(String direction, String pos) {
      double[] uv = FloorRead.EXITS.get(pos);
      double[] p = FloorRead.turn(direction, uv[0], uv[1]);
      boolean end = "left".equals(pos) || "right".equals(pos);
      if (FloorRead.wide(direction)) {
         return end ? (p[0] == 0.0 ? "слева" : "справа") : (p[1] == 0.0 ? "сверху " : "снизу ") + (p[0] < 33.0 ? "слева" : "справа");
      } else {
         return end ? (p[1] == 0.0 ? "сверху" : "снизу") : (p[0] == 0.0 ? "слева " : "справа ") + (p[1] < 33.0 ? "сверху" : "снизу");
      }
   }

   static String flightSide(String direction, String pos) {
      double[] p = FloorRead.turn(direction, "left_flight".equals(pos) ? 5.0 : 61.0, 8.0);
      return FloorRead.wide(direction) ? (p[0] < 33.0 ? "слева" : "справа") : (p[1] < 33.0 ? "сверху" : "снизу");
   }

   private static JsonObject edit(String kind, int slot, String pos, String was, String set) {
      JsonObject o = new JsonObject();
      o.addProperty("kind", kind);
      o.addProperty("slot", slot);
      o.addProperty("pos", pos);
      o.add("was", was == null ? JsonNull.INSTANCE : new JsonPrimitive(was));
      o.addProperty("set", set);
      return o;
   }
}
