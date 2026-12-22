package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Читает внутриигровую карту: рамки корпусов, их названия и этажи. Карта выровнена с миром, 1 пиксель — 1 блок.
 * Шрифт у сервера свой, но пиксели букв всегда одинаковы, поэтому они сравниваются точно, без догадок.
 * От игры не зависит: проверяется на снимках через tools/CheckMap.java.
 */
public final class MapRead {
   private static final int SIZE = 128;
   private static final int CELL = 33;
   /** Буквы по столбцам, верхняя строка — младший бит. Собраны с карт, названия на которых известны; остальные читаются как «?». */
   private static final Map<String, Character> LETTERS = table(
      "А:124,18,17,17,127 Б:127,73,73,73,48 В:127,73,73,73,54 Г:127,1,1,1,1 Д:192,126,65,127,192 Ж:119,8,127,8,119 И:127,64,32,24,127 К:127,8,20,34,65"
         + " Л:124,2,1,1,127 М:127,2,4,2,127 Н:127,8,8,8,127 П:127,1,1,1,127 Р:127,9,9,9,6 С:62,65,65,65,34 Т:1,1,127,1,1 У:39,72,72,72,63"
         + " Ф:12,18,127,18,12 Ч:7,8,8,8,127 Ш:127,64,127,64,127 Щ:127,64,127,64,127,192 Э:34,65,73,73,62 Ю:127,8,62,65,65,62 Я:70,41,25,9,127"
   );
   private static final Map<String, Character> DIGITS = table(
      "0:62,81,73,69,62 1:64,66,127,64,64 2:98,81,73,73,102 3:34,65,73,73,54 4:24,20,18,17,127 5:39,69,69,69,57 6:60,74,73,73,48 7:3,1,113,9,7"
         + " 8:54,73,73,73,54 9:6,73,73,41,30"
   );
   private static final String DASH = "8,8,8,8,8";
   private static final String COMMA = "224";
   /** Пунктирная рамка закрашена примерно на 41 %, сплошная — полностью. */
   private static final double DASHED = 0.33;
   private static final double FULL = 0.97;

   private MapRead() {
   }

   /**
    * Корпус на карте. col, row — клетка в тех же координатах, что position_x и position_y в базе.
    *
    * @param name название; «?» вместо букв, которых нет в таблице
    * @param floors номера этажей на слое игрока: несколько, если игрок стоит на двойном или тройном этаже
    */
   public record Label(String name, int col, int row, boolean wide, boolean solid, List<Integer> floors) {
   }

   private static Map<String, Character> table(String text) {
      Map<String, Character> out = new HashMap<>();

      for (String s : text.split(" ")) {
         out.put(s.substring(2), s.charAt(0));
      }

      return out;
   }

   /**
    * @param x0 мировая координата левого пикселя карты
    * @param z0 мировая координата верхнего пикселя карты
    * @param gridX мировая координата угла клетки (0, 0)
    */
   public static List<Label> read(byte[] colors, double x0, double z0, int gridX, int gridZ) {
      List<Label> best = List.of();

      // Метка игрока хранится с шагом в полблока и может отставать на ходу: подбираем сдвиг, при котором читается больше всего.
      for (int dx = -4; dx <= 4; dx++) {
         for (int dz = -4; dz <= 4; dz++) {
            List<Label> found = read(colors, (int)Math.round(gridX - x0) + dx, (int)Math.round(gridZ - z0) + dz);
            if (found.size() > best.size()) {
               best = found;
            }
         }
      }

      return best;
   }

   private static List<Label> read(byte[] colors, int px, int pz) {
      List<Label> out = new ArrayList<>();
      int c0 = Math.floorDiv(-px, CELL) - 1;
      int r0 = Math.floorDiv(-pz, CELL) - 1;

      for (int r = r0; r <= r0 + 5; r++) {
         for (int c = c0; c <= c0 + 5; c++) {
            for (boolean wide : new boolean[]{true, false}) {
               int x = px + c * CELL;
               int z = pz + r * CELL;
               int w = wide ? 2 * CELL - 1 : CELL - 1;
               int h = wide ? CELL - 1 : 2 * CELL - 1;
               double frame = frame(colors, x, z, w, h);
               if (frame >= DASHED && undivided(colors, x, z, wide)) {
                  // Подпись стоит по центру видимой части корпуса, а не всей рамки.
                  int from = Math.max(0, x + 1);
                  int to = Math.min(SIZE, x + w - 1);
                  int mid = (Math.max(0, z) + Math.min(SIZE, z + h)) / 2;
                  String name = text(colors, from, to, mid - 8, true);
                  String floors = text(colors, from, to, mid + 2, false);
                  if (name != null && floors != null) {
                     out.add(new Label(name, c, -r - 1, wide, frame >= FULL, Arrays.stream(floors.split(",")).map(Integer::valueOf).toList()));
                  }
               }
            }
         }
      }

      return out;
   }

   private static boolean on(byte[] colors, int x, int z) {
      return x >= 0 && z >= 0 && x < SIZE && z < SIZE && colors[z * SIZE + x] != 0;
   }

   private static boolean inside(int x, int z) {
      return x >= 0 && z >= 0 && x < SIZE && z < SIZE;
   }

   /** Доля закрашенных пикселей рамки; 0, если какой-то из видимых сторон нет или видно слишком мало. */
   private static double frame(byte[] colors, int x, int z, int w, int h) {
      int all = 0;
      int painted = 0;
      boolean across = false;
      boolean along = false;

      for (int side = 0; side < 4; side++) {
         int seen = 0;
         int hit = 0;

         for (int i = 0; i < (side < 2 ? w : h); i++) {
            int px = side < 2 ? x + i : side == 2 ? x : x + w - 1;
            int pz = side >= 2 ? z + i : side == 0 ? z : z + h - 1;
            if (inside(px, pz)) {
               seen++;
               hit += on(colors, px, pz) ? 1 : 0;
            }
         }

         if (seen >= 10) {
            if (hit < seen * DASHED) {
               return 0.0;
            }

            across |= side < 2;
            along |= side >= 2;
            all += seen;
            painted += hit;
         }
      }

      return across && along && all >= 40 ? (double)painted / all : 0.0;
   }

   /** Две соседние рамки похожи на одну двойную, но между ними есть черта: проверяем её там, где не бывает текста. */
   private static boolean undivided(byte[] colors, int x, int z, boolean wide) {
      int hit = 0;

      for (int line = CELL - 2; line <= CELL; line++) {
         for (int i : new int[]{2, 3, 4, 5, 6, CELL - 7, CELL - 6, CELL - 5, CELL - 4}) {
            hit += on(colors, wide ? x + line : x + i, wide ? z + i : z + line) ? 1 : 0;
         }
      }

      return hit == 0;
   }

   /** Строка текста с верхней границей около top или null, если это не подпись. */
   private static String text(byte[] colors, int from, int to, int top, boolean name) {
      for (int dy : new int[]{0, -1, 1}) {
         StringBuilder out = new StringBuilder();
         StringBuilder glyph = new StringBuilder();

         for (int x = from; x <= to; x++) {
            int col = 0;

            for (int y = 0; x < to && y < 8; y++) {
               if (on(colors, x, top + dy + y)) {
                  col |= 1 << y;
               }
            }

            if (col != 0) {
               glyph.append(glyph.isEmpty() ? "" : ",").append(col);
            } else if (!glyph.isEmpty()) {
               out.append(letter(glyph.toString(), name && out.indexOf("-") < 0));
               glyph.setLength(0);
            }
         }

         if (out.toString().matches(name ? "[А-Я?]{1,3}-\\d{1,3}" : "-?\\d{1,3}(,-?\\d{1,3}){0,2}")) {
            return out.toString();
         }
      }

      return null;
   }

   /** «З» и «3» почти одинаковы: до дефиса в названии идут буквы, после — цифры. */
   private static char letter(String glyph, boolean name) {
      if (glyph.equals(DASH)) {
         return '-';
      }

      if (glyph.equals(COMMA)) {
         return ',';
      }

      return (name ? LETTERS : DIGITS).getOrDefault(glyph, '?');
   }
}
