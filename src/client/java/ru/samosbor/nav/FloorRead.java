package ru.samosbor.nav;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Распознаёт этаж корпуса по блокам: выходы, лестничные пролёты, лифты и таблички.
 * От игры не зависит, поэтому одинаково работает с живым миром и со снимками /sbscan (tools/CheckRead.java).
 *
 * Правила выведены по 33 этажам основной карты. Координаты u, v — положение в корпусе 66×33, смотрящем вверх.
 */
public final class FloorRead {
   public static final byte SOFT = 1;
   public static final byte DOOR = 2;
   public static final byte SOLID = 4;
   public static final byte FRAME = 8;
   /** Блок, который есть только на постах ликвидаторов (4 этажа из 4, больше нигде). */
   public static final byte LIQUIDATOR = 16;
   /** Берёзовая калитка: три в ряд через один блок стоят только у поста ремонтников (5 этажей из 5, больше нигде). */
   public static final byte GATE = 32;
   public static final byte STEP = 64;
   /** Посты, которые мод узнаёт уверенно, названия те же, что в базе карты. Об остальных он молчит. */
   static final List<String> POSTS = List.of("liquidator", "repairman");
   /** Выходы в системе координат корпуса, названия те же, что в базе карты. */
   static final Map<String, double[]> EXITS = new LinkedHashMap<>();
   private static final Pattern AIR = Pattern.compile("(^|:)(cave_|void_)?air$");
   /** Решётки тоже проход: выходы с ними картографы отмечают открытыми (16 отметок из 16). */
   private static final Pattern PASSABLE = Pattern.compile(
      "carpet|snow\\[|_sign|button|tripwire|:light|torch|_pressure_plate|lever|:vine|glow_lichen|short_grass|fern|_rail|:rail|redstone_wire|cobweb|:water(\\[|$)|:ladder|structure_void|skull|_head|banner|coral_wall_fan|coral_fan|candle|sculk_vein|hanging_roots|seagrass|:kelp|_trapdoor\\[.*open=true|_bars(\\[|$)"
   );
   private static final Pattern DOORS = Pattern.compile("_door\\[|fence_gate");
   private static final Pattern FLOOR_SIGN = Pattern.compile("(-?\\d{1,2})(?:/\\d)?");
   private static final Pattern NAME_SIGN = Pattern.compile("\\p{Lu}{1,3}-\\d{1,3}");
   /** Сколько клеток оси коридора должно быть проходимо, чтобы этаж считался обычным, а не залом. */
   private static final int HALL_MIN = 26;
   /** Сколько ступеней подряд — уже лестница на этаж, а не возвышение. */
   private static final int RAMP = 7;

   static {
      EXITS.put("up_left", new double[]{16.5, 0.0});
      EXITS.put("up_right", new double[]{49.5, 0.0});
      EXITS.put("right", new double[]{66.0, 16.5});
      EXITS.put("down_right", new double[]{49.5, 33.0});
      EXITS.put("down_left", new double[]{16.5, 33.0});
      EXITS.put("left", new double[]{0.0, 16.5});
   }

   private FloorRead() {
   }

   public enum Exit {
      /** Сквозной проход или соединённая с соседом рамка. */
      OPEN,
      /** Рамка с закрытой дверью. */
      GATE,
      WALL
   }

   public record Sign(int x, int y, int z, String text) {
   }

   /**
    * @param special вместо коридора зал или глухая перегородка: о стенах и пролётах судить нельзя
    * @param leftStairs по левому пролёту можно подняться: лестница точно есть
    * @param farLeft лестница у левого торца, но с противоположной стороны: у верно повёрнутого корпуса такого не бывает
    * @param posts какие посты из {@link #POSTS} есть на этаже
    * @param ramp лестница на этаж выше во всю ширину коридора: 1 — поднимается к правому торцу, -1 — к левому, 0 — её нет
    * @param signFloor этаж по табличкам или null, если их нет или они спорят друг с другом
    */
   public record Result(
      Map<String, Exit> exits,
      boolean leftFree,
      boolean rightFree,
      boolean leftStairs,
      boolean rightStairs,
      boolean leftLift,
      boolean rightLift,
      boolean farLeft,
      boolean farRight,
      boolean special,
      List<String> posts,
      int ramp,
      Integer signFloor,
      String signName
   ) {
      /** Лестницы стоят с другой стороны корпуса, то есть на карте он повёрнут на 180°. */
      public boolean turned() {
         return (this.farLeft || this.farRight) && !this.leftStairs && !this.rightStairs;
      }

      /** Тот же этаж в названиях корпуса, повёрнутого на 180°. */
      Result opposite() {
         Map<String, Exit> map = new LinkedHashMap<>();

         for (String pos : EXITS.keySet()) {
            map.put(pos, this.exits.get(FloorRead.opposite(pos)));
         }

         return new Result(
            map,
            // Свободен ли пролёт на дальней стороне, не измерялось: о перекрытых лестницах тут судить нельзя.
            true,
            true,
            this.farRight,
            this.farLeft,
            this.rightLift,
            this.leftLift,
            this.rightStairs,
            this.leftStairs,
            this.special,
            this.posts,
            -this.ramp,
            this.signFloor,
            this.signName
         );
      }
   }

   static String opposite(String pos) {
      return switch (pos) {
         case "up" -> "down";
         case "down" -> "up";
         case "left" -> "right";
         case "right" -> "left";
         case "up_left" -> "down_right";
         case "down_right" -> "up_left";
         case "up_right" -> "down_left";
         case "down_left" -> "up_right";
         default -> pos;
      };
   }

   /** Куб клеток с признаками {@link #SOFT} и т. д.; 0 — не прогружено или за краем. */
   public static final class Grid {
      final int x;
      final int y;
      final int z;
      final int dx;
      final int dy;
      final int dz;
      final byte[] cells;

      public Grid(int x, int y, int z, int dx, int dy, int dz, byte[] cells) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.dx = dx;
         this.dy = dy;
         this.dz = dz;
         this.cells = cells;
      }

      /** Часть куба: одному корпусу соседи не нужны, иначе обход уходит в них. */
      public Grid crop(int x, int z, int dx, int dz) {
         byte[] out = new byte[dx * this.dy * dz];
         int i = 0;

         for (int py = this.y; py < this.y + this.dy; py++) {
            for (int pz = z; pz < z + dz; pz++) {
               for (int px = x; px < x + dx; px++) {
                  out[i++] = this.at(px, py, pz);
               }
            }
         }

         return new Grid(x, this.y, z, dx, this.dy, dz, out);
      }

      byte at(int px, int py, int pz) {
         int i = px - this.x;
         int j = py - this.y;
         int k = pz - this.z;
         return i < 0 || j < 0 || k < 0 || i >= this.dx || j >= this.dy || k >= this.dz ? 0 : this.cells[(j * this.dz + k) * this.dx + i];
      }

      boolean soft(int px, int py, int pz) {
         return (this.at(px, py, pz) & SOFT) != 0;
      }

      /** Можно стоять: две свободные клетки и твёрдый пол. */
      boolean stand(int px, int py, int pz) {
         byte b = this.at(px, py - 1, pz);
         return b != 0 && (b & SOFT) == 0 && this.soft(px, py, pz) && this.soft(px, py + 1, pz);
      }
   }

   public static byte classify(String state) {
      if (AIR.matcher(state).find() || PASSABLE.matcher(state).find()) {
         return SOFT;
      }

      if (DOORS.matcher(state).find()) {
         return state.contains("birch_fence_gate") ? (byte)(DOOR | GATE) : DOOR;
      }

      if (state.contains("brown_glazed_terracotta")) {
         return SOLID | FRAME;
      }

      if (state.contains(":stone_stairs")) {
         return (byte)(SOLID | STEP);
      }

      return state.contains("medium_amethyst_bud") ? (byte)(SOLID | LIQUIDATOR) : SOLID;
   }

   /** Поворот из системы координат корпуса в смещение от его северо-западного угла. */
   static double[] turn(String direction, double u, double v) {
      return switch (direction) {
         case "down" -> new double[]{66.0 - u, 33.0 - v};
         case "right" -> new double[]{33.0 - v, u};
         case "left" -> new double[]{v, 66.0 - u};
         default -> new double[]{u, v};
      };
   }

   private static double[] back(String direction, double x, double z) {
      return switch (direction) {
         case "down" -> new double[]{66.0 - x, 33.0 - z};
         case "right" -> new double[]{z, 33.0 - x};
         case "left" -> new double[]{66.0 - z, x};
         default -> new double[]{x, z};
      };
   }

   static boolean wide(String direction) {
      return !"left".equals(direction) && !"right".equals(direction);
   }

   /**
    * @param x0 западный край корпуса
    * @param z0 северный край корпуса
    * @param floor уровень пола: высота, на которой стоят ноги игрока
    */
   public static Result read(Grid g, String direction, int x0, int z0, int floor, List<Sign> signs) {
      int w = wide(direction) ? 66 : 33;
      int h = wide(direction) ? 33 : 66;
      List<int[]> walk = walk(g, direction, x0, z0, floor);
      Map<String, Exit> exits = new LinkedHashMap<>();

      for (Map.Entry<String, double[]> e : EXITS.entrySet()) {
         double[] p = turn(direction, e.getValue()[0], e.getValue()[1]);
         double px = x0 + p[0];
         double pz = z0 + p[1];
         boolean through = walk.stream()
            .anyMatch(
               c -> Math.abs(c[0] + 0.5 - px) <= 3.5 && Math.abs(c[2] + 0.5 - pz) <= 3.5 && (c[0] < x0 || c[0] >= x0 + w || c[2] < z0 || c[2] >= z0 + h)
            );
         exits.put(e.getKey(), through ? Exit.OPEN : frame(g, px, pz, floor));
      }

      boolean left = false;
      boolean right = false;
      boolean leftStairs = false;
      boolean rightStairs = false;
      boolean farLeft = false;
      boolean farRight = false;

      for (int[] c : walk) {
         double[] p = back(direction, c[0] + 0.5 - x0, c[2] + 0.5 - z0);
         if (p[1] >= 2.0 && p[1] <= 9.0) {
            left |= p[0] >= 2.0 && p[0] <= 10.0;
            right |= p[0] >= 56.0 && p[0] <= 64.0;
         }

         // Почти на следующем этаже и у торца — значит, поднялись по лестнице.
         if (c[1] >= floor + 6 && (p[0] <= 12.0 || p[0] >= 54.0)) {
            if (p[1] <= 12.0) {
               leftStairs |= p[0] <= 12.0;
               rightStairs |= p[0] >= 54.0;
            } else if (p[1] >= 21.0) {
               farLeft |= p[0] <= 12.0;
               farRight |= p[0] >= 54.0;
            }
         }
      }

      int hall = 0;

      for (int u = 12; u <= 54; u++) {
         double[] p = turn(direction, u + 0.5, 16.5);
         int x = (int)Math.floor(x0 + p[0]);
         int z = (int)Math.floor(z0 + p[1]);
         if (g.stand(x, floor, z) || g.stand(x, floor + 1, z)) {
            hall++;
         }
      }

      return signs(direction, x0, z0, signs, new Result(exits, left, right, leftStairs, rightStairs, false, false, farLeft, farRight, hall < HALL_MIN, posts(g, x0, z0, w, h, floor), ramp(g, direction, x0, z0, floor), null, null));
   }

   /**
    * Лестница посреди коридора: пол поднимается по блоку на каждом шаге почти до следующего этажа, и так во всю ширину
    * прохода. С другой стороны от неё глухая стена, а этажом выше — заборчик и обрыв.
    */
   private static int ramp(Grid g, String direction, int x0, int z0, int floor) {
      for (int dir = 1; dir >= -1; dir -= 2) {
         for (int from = 12; from <= 54; from++) {
            int k = 0;

            while (k < RAMP && climbs(g, direction, x0, z0, from + dir * k, floor + k)) {
               k++;
            }

            if (k == RAMP) {
               return dir;
            }
         }
      }

      return 0;
   }

   private static boolean climbs(Grid g, String direction, int x0, int z0, int u, int y) {
      for (double v : new double[]{15.5, 16.5, 17.5}) {
         double[] p = turn(direction, u + 0.5, v);
         if (!g.stand((int)Math.floor(x0 + p[0]), y, (int)Math.floor(z0 + p[1]))) {
            return false;
         }
      }

      return true;
   }

   private static List<String> posts(Grid g, int x0, int z0, int w, int h, int floor) {
      boolean liquidators = false;
      boolean repairmen = false;

      for (int y = floor; y <= floor + 5; y++) {
         for (int z = z0; z < z0 + h; z++) {
            for (int x = x0; x < x0 + w; x++) {
               byte b = g.at(x, y, z);
               liquidators |= (b & LIQUIDATOR) != 0;
               repairmen |= (b & GATE) != 0 && (gates(g, x, y, z, 1, 0) || gates(g, x, y, z, 0, 1));
            }
         }
      }

      List<String> out = new ArrayList<>();
      if (liquidators) {
         out.add("liquidator");
      }

      if (repairmen) {
         out.add("repairman");
      }

      return out;
   }

   /** Ряд из трёх калиток и каменные ступени вокруг: одной калитки мало, такие бывают и в других местах. */
   private static boolean gates(Grid g, int x, int y, int z, int dx, int dz) {
      if ((g.at(x + dx * 2, y, z + dz * 2) & GATE) == 0 || (g.at(x + dx * 4, y, z + dz * 4) & GATE) == 0) {
         return false;
      }

      int steps = 0;

      for (int i = -4; i <= 4; i++) {
         for (int j = -2; j <= 3; j++) {
            for (int k = -4; k <= 4; k++) {
               if ((g.at(x + dx * 2 + i, y + j, z + dz * 2 + k) & STEP) != 0) {
                  steps++;
               }
            }
         }
      }

      return steps >= 6;
   }

   private static Result signs(String direction, int x0, int z0, List<Sign> signs, Result r) {
      Map<Integer, Integer> floors = new HashMap<>();
      String name = null;
      boolean liftLeft = false;
      boolean liftRight = false;

      for (Sign s : signs) {
         double[] p = back(direction, s.x() + 0.5 - x0, s.z() + 0.5 - z0);
         if (p[0] < 0.0 || p[0] > 66.0 || p[1] < 0.0 || p[1] > 33.0) {
            // Запас по краям захватывает и соседа: его таблички не наши.
            continue;
         }

         String text = clean(s.text());
         Matcher matcher = FLOOR_SIGN.matcher(text);
         if (matcher.matches()) {
            floors.merge(Integer.parseInt(matcher.group(1)), 1, Integer::sum);
            // Табличка у самой шахты есть только в корпусах с лифтом.
            if (Math.abs(p[1] - 8.0) <= 1.5) {
               liftLeft |= Math.abs(p[0] - 5.0) <= 1.5;
               liftRight |= Math.abs(p[0] - 61.0) <= 1.5;
            }
         } else if (NAME_SIGN.matcher(text).matches()) {
            name = text;
         }
      }

      Integer floor = floors.size() == 1 ? floors.keySet().iterator().next() : null;
      return new Result(
         r.exits(), r.leftFree(), r.rightFree(), r.leftStairs(), r.rightStairs(), liftLeft, liftRight, r.farLeft(), r.farRight(), r.special(), r.posts(), r.ramp(), floor, name
      );
   }

   /** Текст таблички без служебных символов ресурспака, которыми сервер рисует фон. */
   static String clean(String text) {
      return text.replaceAll("[^\\p{L}\\p{N}\\-/]", "");
   }

   /** Своя пара терракоты в проёме — дверь закрыта, вместе с соседской — корпуса соединены. */
   private static Exit frame(Grid g, double px, double pz, int floor) {
      int n = 0;

      for (int dx = -5; dx <= 4; dx++) {
         for (int dz = -5; dz <= 4; dz++) {
            if ((g.at((int)Math.floor(px) + dx, floor, (int)Math.floor(pz) + dz) & FRAME) != 0) {
               n++;
            }
         }
      }

      return n >= 4 ? Exit.OPEN : n >= 2 ? Exit.GATE : Exit.WALL;
   }

   /** Куда можно дойти из коридора: шаг вверх на блок, вниз до трёх, квартирные двери не открываем. */
   private static List<int[]> walk(Grid g, String direction, int x0, int z0, int floor) {
      boolean[] seen = new boolean[g.cells.length];
      List<int[]> out = new ArrayList<>();
      ArrayDeque<int[]> queue = new ArrayDeque<>();

      for (int u = 12; u <= 54; u++) {
         for (double v : new double[]{15.5, 16.5, 17.5}) {
            double[] p = turn(direction, u + 0.5, v);
            int x = (int)Math.floor(x0 + p[0]);
            int z = (int)Math.floor(z0 + p[1]);

            for (int y = floor; y <= floor + 1; y++) {
               if (g.stand(x, y, z)) {
                  visit(g, seen, out, queue, x, y, z);
                  break;
               }
            }
         }
      }

      while (!queue.isEmpty()) {
         int[] c = queue.poll();

         for (int side = 0; side < 4; side++) {
            int x = c[0] + (side == 0 ? 1 : side == 1 ? -1 : 0);
            int z = c[2] + (side == 2 ? 1 : side == 3 ? -1 : 0);

            for (int dy = 1; dy >= -3; dy--) {
               int y = c[1] + dy;
               if (g.stand(x, y, z) && fits(g, c, x, y, z)) {
                  visit(g, seen, out, queue, x, y, z);
               }
            }
         }
      }

      return out;
   }

   private static boolean fits(Grid g, int[] from, int x, int y, int z) {
      if (y > from[1]) {
         return g.soft(from[0], from[1] + 2, from[2]);
      }

      for (int i = y + 2; i <= from[1] + 1; i++) {
         if (!g.soft(x, i, z)) {
            return false;
         }
      }

      return true;
   }

   private static void visit(Grid g, boolean[] seen, List<int[]> out, ArrayDeque<int[]> queue, int x, int y, int z) {
      int i = ((y - g.y) * g.dz + z - g.z) * g.dx + x - g.x;
      if (!seen[i]) {
         seen[i] = true;
         int[] c = new int[]{x, y, z};
         out.add(c);
         queue.add(c);
      }
   }
}
