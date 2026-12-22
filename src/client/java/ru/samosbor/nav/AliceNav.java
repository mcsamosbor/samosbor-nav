package ru.samosbor.nav;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

@Environment(EnvType.CLIENT)
final class AliceNav {
   private static final Pattern BLOCK = Pattern.compile("^([А-ЯЁA-Za-zа-яё])-(-?\\d+)$");
   private static final String[] ONES = new String[]{"ноль", "один", "два", "три", "четыре", "пять", "шесть", "семь", "восемь", "девять"};
   private static final String[] TEENS = new String[]{
      "десять", "одиннадцать", "двенадцать", "тринадцать", "четырнадцать", "пятнадцать", "шестнадцать", "семнадцать", "восемнадцать", "девятнадцать"
   };
   private static final String[] TENS = new String[]{
      "", "", "двадцать", "тридцать", "сорок", "пятьдесят", "шестьдесят", "семьдесят", "восемьдесят", "девяносто"
   };
   private static String lastSig = "";
   private static String lastDest = "";
   private static String lastClimbKey = "";
   private static boolean hadRoute;
   private static boolean skipCancel;

   private AliceNav() {
   }

   static void tick(Minecraft mc) {
      if (!GridConfig.ttsOn) {
         forget();
         hadRoute = RouteState.hasRoute();
         hush();
      } else {
         LocalPlayer localplayer = mc.player;
         if (localplayer == null) {
            hush();
         } else {
            boolean flag = RouteState.hasRoute() && !NavApp.destKind.isEmpty();
            if (hadRoute && !flag) {
               boolean flag3 = skipCancel;
               skipCancel = false;
               hadRoute = false;
               forget();
               if (!flag3) {
                  AliceTts.speak(Voice.get().cancel());
               }
            } else {
               hadRoute = flag;
               if (flag) {
                  WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
                  RouteState.Step routestate$step = RouteState.action();
                  String s = spokenDest();
                  boolean flag1 = !s.isEmpty() && !s.equals(lastDest);
                  if (flag1) {
                     lastClimbKey = "";
                  }

                  String s1 = sig(routestate$step);
                  boolean flag2 = lastClimbKey.isEmpty()
                     && routestate$step != null
                     && "flight".equals(routestate$step.kind)
                     && climbFloors(routestate$step, worldguess$hit) > 0;
                  if (!s1.equals(lastSig) || flag1 || flag2) {
                     String s2 = spokenAction(routestate$step, worldguess$hit);
                     lastSig = s1;
                     if (flag1) {
                        lastDest = s;
                        AliceTts.speak(s2.isEmpty() ? "Цель — " + s : "Цель — " + s + ". " + cap(s2));
                     } else if (!s2.isEmpty()) {
                        AliceTts.speak(cap(s2));
                     }
                  }
               }
            }
         }
      }
   }

   static void quietEnd() {
      skipCancel = true;
      hadRoute = false;
      forget();
   }

   static void say(String text) {
      if (GridConfig.ttsOn) {
         lastSig = "say:" + text;
         AliceTts.speak(text, true);
      }
   }

   static String repeat() {
      if (!GridConfig.ttsOn) {
         return "голос выключен: включи в настройках (≡)";
      }

      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer localplayer = minecraft == null ? null : minecraft.player;
      if (localplayer == null) {
         return "голос шага";
      }

      WorldGuess.Hit worldguess$hit = WorldGuess.guess(localplayer.getX(), localplayer.getY(), localplayer.getZ());
      RouteState.Step routestate$step = RouteState.action();
      String s = spokenDest();
      boolean flag = RouteState.hasRoute() && !NavApp.destKind.isEmpty();
      lastClimbKey = "";
      String s1 = spokenAction(routestate$step, worldguess$hit, true);
      String s2;
      if (!flag) {
         s2 = Voice.get().listen();
      } else if (s.isEmpty()) {
         s2 = s1.isEmpty() ? Voice.get().listen() : cap(s1);
      } else if (s1.isEmpty()) {
         s2 = "Цель — " + s;
      } else {
         s2 = "Цель — " + s + ". " + cap(s1);
      }

      lastDest = s;
      lastSig = sig(routestate$step);
      AliceTts.speak(s2, true);
      return "голос шага";
   }

   static String spokenAction(RouteState.Step s, WorldGuess.Hit hit) {
      return spokenAction(s, hit, false);
   }

   static String spokenAction(RouteState.Step s, WorldGuess.Hit hit, boolean force) {
      if (s == null) {
         return "";
      }

      MapData.Block mapdata$block = MapData.byId(s.toId);

      return switch (s.kind) {
         case "flight" -> climbOnce(s, hit, force);
         case "transition" -> "переходи в " + speakBlock(mapdata$block != null ? mapdata$block.name : "соседний корпус");
         case "arrive" -> Voice.get().arrived();
         case "start" -> "";
         default -> s.title == null ? "" : s.title;
      };
   }

   static String spokenDest() {
      if ("place".equals(NavApp.destKind)) {
         String s = ShopBook.placeName(NavApp.destType);
         return NavApp.current != null ? s + " в " + speakBlock(NavApp.current.destName) + ", этаж " + speakFloor(NavApp.current.destFloor) : s;
      } else if ("blockType".equals(NavApp.destKind)) {
         return "любой " + Style.TYPE_RU.getOrDefault(NavApp.destType, NavApp.destType);
      } else {
         MapData.Block mapdata$block = MapData.byId(NavApp.destId);
         if (mapdata$block == null) {
            return "";
         } else {
            return NavApp.destFloor == null
               ? speakBlock(mapdata$block.name) + ", любой этаж"
               : speakBlock(mapdata$block.name) + ", этаж " + speakFloor(mapdata$block.displayFloor(NavApp.destFloor));
         }
      }
   }

   static String speakBlock(String name) {
      if (name != null && !name.isBlank()) {
         Matcher matcher = BLOCK.matcher(name.trim());
         return matcher.matches() ? letter(matcher.group(1).charAt(0)) + " " + num(Integer.parseInt(matcher.group(2))) : name.replace('-', ' ');
      } else {
         return "корпус";
      }
   }

   static String speakFloor(String display) {
      if (display != null && !display.isBlank()) {
         int i = display.indexOf(47);

         try {
            return i < 0
               ? num(Integer.parseInt(display.trim()))
               : num(Integer.parseInt(display.substring(0, i).trim())) + " дробь " + num(Integer.parseInt(display.substring(i + 1).trim()));
         } catch (NumberFormatException numberformatexception) {
            return display;
         }
      } else {
         return "";
      }
   }

   private static String sig(RouteState.Step act) {
      return NavApp.destKind
         + "|"
         + NavApp.destId
         + "|"
         + NavApp.destType
         + "|"
         + NavApp.destFloor
         + "|"
         + RouteState.index()
         + "|"
         + (act == null ? "" : act.kind + ":" + act.toId + ":" + act.toFloor);
   }

   private static void forget() {
      lastSig = "";
      lastDest = "";
      lastClimbKey = "";
   }

   private static void hush() {
      if (AliceTts.busy()) {
         AliceTts.stop();
      }
   }

   private static int climbFloors(RouteState.Step s, WorldGuess.Hit hit) {
      int i = hit != null && hit.block.id == s.fromId ? hit.localFloor : s.fromFloor;
      int j = Math.abs(s.toFloor - i);
      int k = Math.abs(s.toFloor - s.fromFloor);
      return j > 0 ? j : k;
   }

   private static String climbOnce(RouteState.Step s, WorldGuess.Hit hit, boolean force) {
      int i = climbFloors(s, hit);
      if (i <= 0) {
         return "";
      }

      String sx = s.fromId + ">" + s.toFloor + "|" + NavApp.destKind + "|" + NavApp.destId + "|" + NavApp.destType + "|" + NavApp.destFloor;
      if (!force && sx.equals(lastClimbKey)) {
         return "";
      }

      lastClimbKey = sx;
      int j = hit != null && hit.block.id == s.fromId ? hit.localFloor : s.fromFloor;
      boolean flag = s.toFloor > j || s.toFloor == j && s.toFloor > s.fromFloor;
      return (flag ? "поднимись на " : "спустись на ") + num(i) + " " + floorWord(i) + (MapData.HALL.equals(s.fromPos) ? " по лестнице посреди коридора" : "");
   }

   private static String floorWord(int n) {
      int i = Math.abs(n) % 100;
      int j = i % 10;
      if (i >= 11 && i <= 14) {
         return "этажей";
      } else if (j == 1) {
         return "этаж";
      } else {
         return j >= 2 && j <= 4 ? "этажа" : "этажей";
      }
   }

   private static String cap(String s) {
      return s != null && !s.isEmpty() ? Character.toUpperCase(s.charAt(0)) + s.substring(1) : "";
   }

   private static String letter(char c) {
      return switch (Character.toUpperCase(c)) {
         case 'Ё', 'Е' -> "е";
         default -> String.valueOf(Character.toLowerCase(c));
         case 'А' -> "а";
         case 'Б' -> "бэ";
         case 'В' -> "вэ";
         case 'Г' -> "гэ";
         case 'Д' -> "дэ";
         case 'Ж' -> "жэ";
         case 'З' -> "зэ";
         case 'И' -> "и";
         case 'Й' -> "й";
         case 'К' -> "ка";
         case 'Л' -> "эль";
         case 'М' -> "эм";
         case 'Н' -> "эн";
         case 'О' -> "о";
         case 'П' -> "пэ";
         case 'Р' -> "эр";
         case 'С' -> "эс";
         case 'Т' -> "тэ";
         case 'У' -> "у";
         case 'Ф' -> "эф";
         case 'Х' -> "ха";
         case 'Ц' -> "цэ";
         case 'Ч' -> "че";
         case 'Ш' -> "ша";
         case 'Щ' -> "ща";
         case 'Ы' -> "ы";
         case 'Э' -> "э";
         case 'Ю' -> "ю";
         case 'Я' -> "я";
      };
   }

   private static String num(int n) {
      if (n < 0) {
         return "минус " + num(-n);
      }

      if (n < 10) {
         return ONES[n];
      }

      if (n < 20) {
         return TEENS[n - 10];
      }

      if (n < 100) {
         int k = n % 10;
         return k == 0 ? TENS[n / 10] : TENS[n / 10] + " " + ONES[k];
      }

      if (n < 1000) {
         int i = n / 100;
         int j = n % 100;

         String s = switch (i) {
            case 1 -> "сто";
            case 2 -> "двести";
            case 3 -> "триста";
            case 4 -> "четыреста";
            default -> ONES[i] + "сот";
         };
         return j == 0 ? s : s + " " + num(j);
      } else {
         return String.valueOf(n);
      }
   }
}
