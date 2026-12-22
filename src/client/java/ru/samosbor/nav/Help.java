package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Environment(EnvType.CLIENT)
public final class Help {
   public static final String MAP_DISCORD = "https://discord.gg/9SMG9gSaW8";
   public static final String MAP_DISCORD_HINT = "ошибка мода или карты → дискорд картографов";
   public static final String NII_DISCORD = "https://discord.gg/Cwsaut4YT9";
   public static final String AUTHOR = "автор мода — nemoza.";

   private Help() {
   }

   public static Help.Page[] book() {
      String s = SamosborNavClient.key(SamosborNavClient.voice);
      String s1 = SamosborNavClient.key(SamosborNavClient.toggle);
      return new Help.Page[]{
         new Help.Page(
            "старт",
            "start",
            e("from", "1. откуда", "Левое поле. «здесь» подставит корпус, в котором ты стоишь. Или набери имя — Т-78 — и выбери из списка."),
            e(
               "to",
               "2. куда",
               "Правое поле: корпус, место (почта, больница) или твоя метка.\nСчётчик справа задаёт этаж корпуса; «любой» — мод сам возьмёт ближайший. У места и метки этаж уже известен, счётчик гаснет."
            ),
            e(
               "route",
               "3. путь",
               "• жёлтая линия — маршрут\n• красная рамка — цель\n• зелёные уголки — следующий корпус\n• квадрат со штрихом — ты\nСправа список шагов, ← и → листают его."
            ),
            e(
               "hud",
               "4. в мире",
               "Закрой окно — сверху останется плашка: стрелка и подсказка «прямо», «налево», «на лестницу».\nМини-карта в углу: твой корпус и выходы из него."
            ),
            e("guide", "5. за мной", "Кнопка внизу. Путь считается от тебя и перестраивается на ходу.")
         ),
         new Help.Page("клавиши", "keys"),
         new Help.Page(
            "на карте",
            "signs",
            e("kinds", "корпуса", "Цвет корпуса — его тип. Опасные — зараза, грибы, руины, лёд — можно обходить: настройки (≡) → «куда не ходим»."),
            e(
               "flights",
               "пролёты",
               "Значки в углах корпуса. Шахта лифта — кабина и скобы рядом: по скобам можно пройти пешком, поэтому «лифт: обходить» её не трогает.\nТусклый значок — на этом этаже пролёт закрыт."
            ),
            e(
               "line",
               "маршрут",
               "• жёлтая — путь по этому этажу\n• серая — уже пройдено\n• пунктир — кусок пути на другом этаже\n• плашка «+2→14» — подняться на два этажа, до 14-го"
            ),
            e(
               "you",
               "ты и метки",
               "• штрих на квадрате смотрит туда же, куда ты\n• у метки полное имя видно при наведении\n• иконки мест включает булавка в шапке"
            )
         ),
         new Help.Page(
            "путь",
            "route",
            e(
               "guide",
               "за мной / от точки",
               "Одна кнопка внизу.\n• «за мной» — путь считается от тебя и обновляется на ходу\n• «от точки» — старт остаётся в корпусе из поля «откуда»"
            ),
            e("follow", "карта следом", "Кнопка в шапке. Схема едет за тобой по миру, маршрут при этом не пересчитывается."),
            e("steps", "шаги", "Список справа.\n• «шаг: сам» — текущий шаг переключается, когда доходишь до него\n• «вручную» — листаешь сам клавишами ← и →"),
            e(
               "alts",
               "другие пути",
               "Плитки с числом этажей под списком шагов — запасные маршруты: с лифтом, без лифта, в обход опасных корпусов, напрямик через слизь. Клик переключает."
            ),
            e(
               "bans",
               "обход",
               "Клавиши убирают из пути этот этаж, весь корпус или один проход — лестницу, лифт, дверь. Те же кнопки — в панели «обход» внизу.\nОбычный обход живёт до сброса цели, «насовсем» — остаётся всегда."
            )
         ),
         new Help.Page(
            "метки",
            "pins",
            e(
               "pin",
               "своя метка",
               "Поставить: список в поле «куда» → «+ новая метка», или кнопка «метка» на карточке корпуса. Метка встаёт там, где стоишь, либо кликом по схеме.\nНа схеме это короткий шильдик, полное имя — при наведении.\n• клик — идти сюда\n• ПКМ — переименовать\n• крестик в списке «куда» — удалить\nВсего до шестнадцати."
            ),
            e(
               "places",
               "места",
               "Булавка в шапке открывает список типов мест. Выбранный тип отмечается иконками на схеме; клик по иконке показывает нужный этаж, маршрут не ставит."
            ),
            e("card", "карточка", "Клик по корпусу на схеме: этажи, переходы и кнопки «отсюда», «сюда», «метка».")
         ),
         new Help.Page(
            "голос",
            "voice",
            e("voice", "зачем", "Читает текущий шаг: куда идти, на какую лестницу, сколько этажей."),
            e(
               "key",
               "ключ",
               "Настройки (≡) → «озвучка»:\n• «сайт» — откроется fish.audio, создай там ключ\n• вставь ключ в поле\n• «проверка» — голос ответил, значит готово"
            ),
            e("voicekey", "повторить", "Клавиша «" + s + "» повторяет текущий шаг голосом.")
         ),
         new Help.Page(
            "прочее",
            "more",
            e(
               "avoid",
               "куда не ходим",
               "Настройки (≡). У грибов, заразы, руин, льда и лифта три положения:\n• можно — как обычно\n• обходить — только если иначе никак\n• нельзя — никогда"
            ),
            e(
               "slime",
               "слизь",
               "Настройки (≡) → «слизь: обходить». Путь огибает чёрную и фиолетовую слизь, если есть другая дорога.\n• мод видит слизь только рядом с тобой, поэтому путь может поменяться на ходу\n• если обойти нельзя, об этом скажут строка состояния и плашка"
            ),
            e(
               "shop",
               "где купить",
               "Впиши в поле «куда» предмет: «вата», «еда», «сварка». Путь пойдёт к ближайшему торгомату, внизу будет цена.\n• «видели 20.12» — картографы открывали этот торгомат\n• «скорее всего» — догадка: у постов одного вида товары одинаковы"
            ),
            e(
               "mapper",
               "картографам",
               "Клавиша J → «Войти через Discord», нужна роль редактора карты. Дальше ходи по этажам: слева видно, чем этаж отличается от карты: двери, лестницы, перегородки, посты. На J — список правок с галочками. Отправленное сразу появляется на сайте, последнюю отправку можно отменить.\n«Отметить место» на том же экране ставит на этот этаж почту, уборщика и всё остальное. Места нет в списке — опиши его, на сайте появится комментарий к корпусу."
            ),
            e("hud", "плашка", "Клавиша «" + s1 + "» прячет и показывает плашку со стрелкой. Угол и размер мини-карты — в настройках (≡)."),
            e("grid", "сетка", "«Привязка карты» нужна, только если корпуса на схеме не совпадают с миром."),
            e(
               "bug",
               "если что-то не так",
               "Ошибка мода — линия, кнопки, голос.\nОшибка карты — дверь в мире не там, где на схеме.\nИ о том, и о другом пиши картографам в дискорд, ссылка внизу."
            )
         )
      };
   }

   public static Help.Step[] walk() {
      return new Help.Step[0];
   }

   public static void drawKeys(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
      int i = w / 2;
      String[][] astring = new String[][]{
         {o(), "открыть навигатор", hud(), "плашка вкл / выкл"},
         {cancel(), "сбросить маршрут", voice(), "повторить шаг голосом"},
         {skipF(), "обойти этаж", skipB(), "обойти корпус"},
         {skipS(), "обойти проход", "ПКМ по шагу", "обойти проход из списка"},
         {map(), "угол мини-карты", zoomIn() + "|" + zoomOut(), "зум мини-карты"},
         {"↑|↓", "этаж на схеме", "←|→", "шаг маршрута"},
         {"колесо", "зум схемы", "ЛКМ", "карточка корпуса"}
      };
      int j = y;
      int k = 12;

      for (String[] astring1 : astring) {
         if (j + 16 > y + h - k) {
            break;
         }

         int l = bind(g, font, x, j, i - 6, astring1[0], astring1[1]);
         int i1 = 0;
         if (!astring1[2].isEmpty()) {
            i1 = bind(g, font, x + i, j, w - i, astring1[2], astring1[3]);
         }

         j += Math.max(l, i1) + 4;
      }

      if (y + h - 10 >= y) {
         g.text(font, "переназначить: настройки Minecraft → управление", x, y + h - 10, -10857144, false);
      }
   }

   private static int bind(GuiGraphicsExtractor g, Font font, int x, int y, int w, String key, String label) {
      if (key != null && !key.isEmpty()) {
         int i = x;

         for (String s : key.split("\\|")) {
            if (!s.isEmpty()) {
               i += key(g, font, i, y, s) + 3;
            }
         }

         int l = Math.max(8, w - (i - x) - 4);
         boolean flag = font.width(label) > l;
         int i1 = flag ? x : i + 4;
         int j1 = flag ? y + 17 : Ui.labelY(y, 16);
         int j = flag ? w : l;
         List<String> list = wrap(font, label, j);
         if (list.isEmpty()) {
            return 16;
         }

         for (int k = 0; k < list.size(); k++) {
            g.text(font, list.get(k), i1, j1 + k * 10, -1647420, false);
         }

         return Math.max(16, j1 + list.size() * 10 - y + 2);
      } else {
         return 0;
      }
   }

   private static int key(GuiGraphicsExtractor g, Font font, int x, int y, String s) {
      int i = Math.max(18, font.width(s) + 8);
      Ui.plate(g, x, y, i, 16, false, false, -2057678);
      g.text(font, s, x + (i - font.width(s)) / 2, Ui.labelY(y, 16), -1647420, false);
      return i;
   }

   private static String o() {
      return SamosborNavClient.key(SamosborNavClient.open);
   }

   private static String hud() {
      return SamosborNavClient.key(SamosborNavClient.toggle);
   }

   private static String cancel() {
      return SamosborNavClient.key(SamosborNavClient.cancel);
   }

   private static String voice() {
      return SamosborNavClient.key(SamosborNavClient.voice);
   }

   private static String skipF() {
      return SamosborNavClient.key(SamosborNavClient.skipFloor);
   }

   private static String skipB() {
      return SamosborNavClient.key(SamosborNavClient.skipBlock);
   }

   private static String skipS() {
      return SamosborNavClient.key(SamosborNavClient.skipStep);
   }

   private static String map() {
      return SamosborNavClient.key(SamosborNavClient.mapPos);
   }

   private static String zoomIn() {
      return SamosborNavClient.key(SamosborNavClient.zoomIn);
   }

   private static String zoomOut() {
      return SamosborNavClient.key(SamosborNavClient.zoomOut);
   }

   public static List<Help.Line> lines(Font font, String s, int maxW) {
      List<Help.Line> list = new ArrayList<>();
      if (s != null && !s.isEmpty()) {
         int i = font.width("• ");
         String[] astring = s.split("\n");

         for (int j = 0; j < astring.length; j++) {
            String sx = astring[j];
            boolean flag = sx.startsWith("• ");
            if (j > 0 && !flag) {
               list.add(new Help.Line("", 0, false));
            }

            String s1 = flag ? sx.substring(2) : sx;
            List<String> list1 = wrap(font, s1, flag ? Math.max(20, maxW - i) : maxW);

            for (int k = 0; k < list1.size(); k++) {
               list.add(new Help.Line(list1.get(k), flag ? i : 0, flag && k == 0));
            }
         }

         return list;
      } else {
         return list;
      }
   }

   public static int height(List<Help.Line> lines) {
      int i = 0;

      for (Help.Line help$line : lines) {
         i += help$line.text().isEmpty() ? 4 : 10;
      }

      return i;
   }

   public static int drawLines(GuiGraphicsExtractor g, Font font, List<Help.Line> lines, int x, int y, int color, int accent) {
      int i = y;

      for (Help.Line help$line : lines) {
         if (help$line.text().isEmpty()) {
            i += 4;
         } else {
            if (help$line.bullet()) {
               g.text(font, "•", x, i, accent, false);
            }

            g.text(font, help$line.text(), x + help$line.indent(), i, color, false);
            i += 10;
         }
      }

      return i - y;
   }

   public static List<String> wrap(Font font, String s, int maxW) {
      List<String> list = new ArrayList<>();
      if (s != null && !s.isEmpty()) {
         String[] astring = s.split(" ");
         String sx = "";

         for (String s1 : astring) {
            String s2 = sx.isEmpty() ? s1 : sx + " " + s1;
            if (!sx.isEmpty() && font.width(s2) > maxW) {
               list.add(sx);
               sx = s1;
            } else {
               sx = s2;
            }
         }

         if (!sx.isEmpty()) {
            list.add(sx);
         }

         return list;
      } else {
         return list;
      }
   }

   private static Help.Entry e(String fig, String head, String body) {
      return new Help.Entry(head, body, fig);
   }

   private static String needOf(String title) {
      return switch (title) {
         case "откуда" -> "field.from";
         case "корпус" -> "from.set";
         case "куда" -> "field.to";
         case "цель" -> "dest.set";
         case "карта" -> "map.zoom";
         case "этажи" -> "ladder";
         case "карточка" -> "card.open";
         case "сюда" -> "card.dest";
         case "за мной" -> "btn.guide";
         case "обход" -> "btn.bans";
         case "справка" -> "btn.legend";
         case "нии" -> "tour.nii";
         default -> "";
      };
   }

   @Environment(EnvType.CLIENT)
   public record Entry(String head, String body, String fig) {
   }

   @Environment(EnvType.CLIENT)
   public record Line(String text, int indent, boolean bullet) {
   }

   @Environment(EnvType.CLIENT)
   public record Page(String title, String kind, Help.Entry... lines) {
   }

   @Environment(EnvType.CLIENT)
   public record Step(String title, String say, String needDo, String need) {
      public Step(String title, String say, String needDo) {
         this(title, say, needDo, Help.needOf(title));
      }
   }
}
