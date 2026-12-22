package ru.samosbor.nav;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Считает, сколько раз придётся наступить в слизь между дверями и лестницами одного этажа.
 * От игры не зависит: клетки приносит {@link Slime}.
 *
 * Координаты u, v — положение в корпусе 66×33, смотрящем вверх: коридор идёт вдоль v = 16.5, лестницы стоят в верхних углах.
 */
public final class SlimeRead {
   public static final byte WALL = 0;
   /** Пустая клетка. */
   public static final byte AIR = 1;
   /** Низкий блок, на котором стоят: ковёр, плита. */
   public static final byte LOW = 2;
   public static final byte SLIME = 3;
   /** Дверь: через неё идём, только если иначе не пройти. */
   public static final byte DOOR = 4;
   /** Середина этажа: туда приходят, когда точное место цели неизвестно. */
   public static final String HUB = "";
   /** Пути нет: точки этажа не связаны или не нашлись. */
   public static final int NO_WAY = -1;
   /** На столько уровней ниже пола начинаются клетки. */
   public static final int BELOW = 2;
   /** Выше этого над полом коридора не бывает, только лестницы. */
   private static final int HALL = 3;
   private static final int FAR = Integer.MAX_VALUE;
   /** Точки этажа: u и v середины, полуразмеры области. */
   private static final Map<String, double[]> SPOTS = Map.of(
      "up_left", new double[]{16.5, 0.5, 2.0, 1.5},
      "up_right", new double[]{49.5, 0.5, 2.0, 1.5},
      "right", new double[]{65.5, 16.5, 1.5, 2.0},
      "down_right", new double[]{49.5, 32.5, 2.0, 1.5},
      "down_left", new double[]{16.5, 32.5, 2.0, 1.5},
      "left", new double[]{0.5, 16.5, 1.5, 2.0},
      "left_flight", new double[]{6.0, 5.5, 4.5, 4.0},
      "right_flight", new double[]{60.0, 5.5, 4.5, 4.0},
      "middle_flight", new double[]{33.0, 8.0, 5.0, 5.0},
      HUB, new double[]{33.0, 16.5, 6.0, 2.0}
   );

   private final int x0;
   private final int y0;
   private final int z0;
   private final int dx;
   private final int dz;
   private final int level;
   private final int rise;
   private final byte[] cells;
   private final String direction;
   private final Map<String, List<Integer>> places = new HashMap<>();
   private final Map<String, int[]> fields = new HashMap<>();
   private final Map<String, int[]> doorFields = new HashMap<>();
   /** Лестничная клетка, за пределы которой подъём не выходит. */
   private double[] shaft;
   private int top;
   private boolean doors;

   /**
    * @param x0 западный край корпуса
    * @param z0 северный край корпуса
    * @param floor высота, на которой стоят ноги игрока
    * @param rise высота этажа
    * @param cells клетки по порядку y, z, x: {@link #width}×{@link #depth} с запасом в блок со всех сторон,
    *    {@link #levels} уровней, начиная с floor - {@link #BELOW}
    */
   public SlimeRead(String direction, int x0, int z0, int floor, int rise, byte[] cells) {
      this.direction = direction;
      this.x0 = x0 - 1;
      this.y0 = floor - BELOW;
      this.z0 = z0 - 1;
      this.dx = width(direction);
      this.dz = depth(direction);
      this.level = this.dx * this.dz;
      this.rise = rise;
      this.cells = cells;
      if (cells.length != this.level * levels(rise)) {
         throw new IllegalArgumentException("Клеток " + cells.length + ", а нужно " + this.level * levels(rise));
      }
   }

   public static int width(String direction) {
      return ("left".equals(direction) || "right".equals(direction) ? 33 : 66) + 2;
   }

   public static int depth(String direction) {
      return 33 + 66 + 4 - width(direction);
   }

   public static int levels(int rise) {
      return BELOW + rise + 3;
   }

   public boolean hasSlime() {
      for (byte b : this.cells) {
         if (b == SLIME) {
            return true;
         }
      }

      return false;
   }

   /** Сколько клеток слизи на самом чистом пути между двумя точками этажа или {@link #NO_WAY}. */
   public int between(String a, String b) {
      if (this.spot(a).isEmpty() || this.spot(b).isEmpty()) {
         return NO_WAY;
      }

      int n = least(this.fields.computeIfAbsent(a, s -> this.hall(this.spot(s))), this.spot(b));
      return n == NO_WAY ? least(this.doorFields.computeIfAbsent(a, s -> this.throughDoors(this.spot(s))), this.spot(b)) : n;
   }

   /** То же, но от места, где стоит игрок. */
   public int from(int x, int y, int z, String b) {
      List<Integer> start = this.near(x, y, z);
      int n = least(this.hall(start), this.spot(b));
      return n == NO_WAY ? least(this.throughDoors(start), this.spot(b)) : n;
   }

   /** Сколько клеток слизи на самой чистой лестнице отсюда на этаж выше или {@link #NO_WAY}. */
   public int climb(String flight) {
      this.shaft = SPOTS.get(flight);
      if (this.shaft == null) {
         return NO_WAY;
      }

      try {
         this.top = BELOW + this.rise;
         int[] field = this.flow(this.spot(flight));
         int best = FAR;

         // Последняя ступенька на блок ниже следующего этажа.
         for (int i = (this.top - 1) * this.level; i < (this.top + 1) * this.level; i++) {
            best = Math.min(best, field[i]);
         }

         return best == FAR ? NO_WAY : best;
      } finally {
         this.shaft = null;
      }
   }

   private int[] throughDoors(List<Integer> start) {
      this.doors = true;

      try {
         return this.hall(start);
      } finally {
         this.doors = false;
      }
   }

   private static int least(int[] field, List<Integer> goal) {
      int best = FAR;

      for (int i : goal) {
         best = Math.min(best, field[i]);
      }

      return best == FAR ? NO_WAY : best;
   }

   /** Клетки, с которых начинается эта точка этажа. */
   private List<Integer> spot(String name) {
      return this.places.computeIfAbsent(name, this::find);
   }

   private List<Integer> find(String name) {
      double[] s = SPOTS.get(name);
      if (s == null) {
         return List.of();
      }

      List<Integer> out = new ArrayList<>();

      for (int z = 0; z < this.dz; z++) {
         for (int x = 0; x < this.dx; x++) {
            if (this.inside(s, x, z)) {
               for (int y = BELOW; y <= BELOW + 1; y++) {
                  int c = (y * this.dz + z) * this.dx + x;
                  if (this.stand(c)) {
                     out.add(c);
                     break;
                  }
               }
            }
         }
      }

      return out;
   }

   /** Клетка рядом с игроком: он мог стоять на краю блока или подпрыгнуть. */
   private List<Integer> near(int x, int y, int z) {
      for (int r = 0; r <= 2; r++) {
         List<Integer> out = new ArrayList<>();

         for (int nz = z - this.z0 - r; nz <= z - this.z0 + r; nz++) {
            for (int nx = x - this.x0 - r; nx <= x - this.x0 + r; nx++) {
               if (nx >= 0 && nz >= 0 && nx < this.dx && nz < this.dz) {
                  for (int ny = Math.max(0, y - this.y0 - 2); ny <= y - this.y0 + 1; ny++) {
                     int c = (ny * this.dz + nz) * this.dx + nx;
                     if (this.stand(c)) {
                        out.add(c);
                     }
                  }
               }
            }
         }

         if (!out.isEmpty()) {
            return out;
         }
      }

      return List.of();
   }

   private boolean inside(double[] spot, int x, int z) {
      // Клетка 0 лежит за краем корпуса, поэтому середина клетки — x - 0.5.
      double px = x - 0.5;
      double pz = z - 0.5;

      double[] p = switch (this.direction == null ? "up" : this.direction) {
         case "down" -> new double[]{66.0 - px, 33.0 - pz};
         case "right" -> new double[]{pz, 33.0 - px};
         case "left" -> new double[]{66.0 - pz, px};
         default -> new double[]{px, pz};
      };
      return Math.abs(p[0] - spot[0]) <= spot[2] && Math.abs(p[1] - spot[1]) <= spot[3];
   }

   private boolean open(int c) {
      return c >= 0 && c < this.cells.length && this.cells[c] != WALL && (this.doors || this.cells[c] != DOOR);
   }

   /** Можно стоять: места на два блока в высоту и есть на что опереться. */
   private boolean stand(int c) {
      if (!this.open(c) || !this.open(c + this.level)) {
         return false;
      }

      return this.cells[c] == LOW || this.cells[c] == SLIME || c >= this.level && this.cells[c - this.level] == WALL;
   }

   private int[] hall(List<Integer> start) {
      this.top = BELOW + HALL;
      return this.flow(start);
   }

   /** Наименьшее число клеток слизи до каждой клетки: шаг вверх на блок, вниз до двух. */
   private int[] flow(List<Integer> start) {
      int[] best = new int[this.cells.length];
      Arrays.fill(best, FAR);
      ArrayDeque<int[]> queue = new ArrayDeque<>();

      for (int c : start) {
         this.push(queue, best, c, 0);
      }

      while (!queue.isEmpty()) {
         int[] n = queue.poll();
         int c = n[0];
         if (n[1] != best[c]) {
            continue;
         }

         int y = c / this.level;
         int z = c % this.level / this.dx;
         int x = c % this.dx;

         for (int side = 0; side < 4; side++) {
            int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
            int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
            if (nx >= 0 && nz >= 0 && nx < this.dx && nz < this.dz && (this.shaft == null || this.inside(this.shaft, nx, nz))) {
               for (int dy = 1; dy >= -2; dy--) {
                  int to = c + (dy * this.dz + nz - z) * this.dx + nx - x;
                  if (y + dy >= 0 && y + dy <= this.top && this.stand(to) && this.fits(c, to, dy)) {
                     this.push(queue, best, to, n[1]);
                  }
               }
            }
         }
      }

      return best;
   }

   /** Чистые клетки идут в начало очереди, слизь — в конец: получается обход по возрастанию цены. */
   private void push(ArrayDeque<int[]> queue, int[] best, int c, int cost) {
      boolean slime = this.cells[c] == SLIME;
      int next = slime ? cost + 1 : cost;
      if (next < best[c]) {
         best[c] = next;
         if (slime) {
            queue.addLast(new int[]{c, next});
         } else {
            queue.addFirst(new int[]{c, next});
         }
      }
   }

   /** Хватает ли места над головой, чтобы запрыгнуть или спуститься. */
   private boolean fits(int from, int to, int dy) {
      if (dy > 0) {
         return this.open(from + 2 * this.level);
      }

      for (int i = 2; i < 2 - dy; i++) {
         if (!this.open(to + i * this.level)) {
            return false;
         }
      }

      return true;
   }
}
