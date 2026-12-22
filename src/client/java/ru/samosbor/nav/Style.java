package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Style {
   public static final Map<String, String> TYPE_RU = Map.of(
      "residential", "жилой", "frozen", "замёрзший", "infected", "заражённый", "destroyed", "разрушенный", "mushroom", "грибной"
   );
   public static final Map<String, Integer> TYPE_COL = Map.of(
      "residential", -8355712, "frozen", -12756370, "infected", -8764348, "destroyed", -8753606, "mushroom", -7710152
   );
   public static final Map<String, String> PLACE_RU = new LinkedHashMap<>();
   public static final Map<String, String> PLACE_ICON = new LinkedHashMap<>();
   public static final String[] PLACE_TOP = new String[]{"postal", "hospital", "toilet", "generator", "repairman", "liquidator"};
   public static final String[] AVOID = new String[]{"mushroom", "infected", "destroyed", "frozen"};
   public static final int[] AVOID_COST = new int[]{100000, 10000, 1000, 100};

   public static List<String> placeKeys() {
      return new ArrayList<>(PLACE_RU.keySet());
   }

   public static String avoidLabel(int i, int mode) {
      String s = switch (i) {
         case 0 -> "грибы";
         case 1 -> "зараза";
         case 2 -> "руины";
         default -> "лёд";
      };

      return switch (mode) {
         case 1 -> s + ": обходить";
         case 2 -> s + ": нельзя";
         default -> s + ": можно";
      };
   }

   private Style() {
   }

   public static int cell(MapData.Block b) {
      if (b != null && b.isPipe) {
         return -12960700;
      }

      String s = b == null ? "residential" : b.type;
      return s != null && !"residential".equals(s) ? TYPE_COL.getOrDefault(s, -11907498) : -11907498;
   }

   public static int avoidCost(String type) {
      for (int i = 0; i < AVOID.length; i++) {
         if (AVOID[i].equals(type)) {
            return AVOID_COST[i];
         }
      }

      return 1;
   }

   public static boolean safe(String type) {
      return "theatre".equals(type)
         || "party".equals(type)
         || "gym".equals(type)
         || "overview".equals(type)
         || "gallery".equals(type)
         || "racing".equals(type)
         || "hockey".equals(type)
         || "spleef".equals(type)
         || "pool".equals(type)
         || "warehouse".equals(type)
         || "liquidator".equals(type)
         || "plumber".equals(type);
   }

   static {
      PLACE_RU.put("hospital", "больница");
      PLACE_RU.put("theatre", "театр");
      PLACE_RU.put("party", "партийка");
      PLACE_RU.put("gym", "спортзал");
      PLACE_RU.put("laundry", "прачечная");
      PLACE_RU.put("postal", "почта");
      PLACE_RU.put("mail", "почтовый ящик");
      PLACE_RU.put("overview", "смотровая");
      PLACE_RU.put("racing", "гонки");
      PLACE_RU.put("hockey", "хоккей");
      PLACE_RU.put("spleef", "сплиф");
      PLACE_RU.put("pool", "бассейн");
      PLACE_RU.put("warehouse", "склад");
      PLACE_RU.put("shower", "душ");
      PLACE_RU.put("toilet", "туалет");
      PLACE_RU.put("gallery", "галерея");
      PLACE_RU.put("generator", "генератор");
      PLACE_RU.put("board", "доска");
      PLACE_RU.put("liquidator", "ликвидатор");
      PLACE_RU.put("repairman", "ремонтник");
      PLACE_RU.put("cleaner", "уборщик");
      PLACE_RU.put("plumber", "сантехник");
      PLACE_ICON.put("hospital", "+");
      PLACE_ICON.put("theatre", "Т");
      PLACE_ICON.put("party", "*");
      PLACE_ICON.put("gym", "Г");
      PLACE_ICON.put("laundry", "пр");
      PLACE_ICON.put("postal", "@");
      PLACE_ICON.put("mail", "@");
      PLACE_ICON.put("overview", "о");
      PLACE_ICON.put("racing", "гн");
      PLACE_ICON.put("hockey", "хк");
      PLACE_ICON.put("spleef", "сп");
      PLACE_ICON.put("pool", "~");
      PLACE_ICON.put("warehouse", "#");
      PLACE_ICON.put("shower", "д");
      PLACE_ICON.put("toilet", "WC");
      PLACE_ICON.put("gallery", "г");
      PLACE_ICON.put("generator", "*");
      PLACE_ICON.put("board", "=");
      PLACE_ICON.put("liquidator", "Л");
      PLACE_ICON.put("repairman", "Р");
      PLACE_ICON.put("cleaner", "М");
      PLACE_ICON.put("plumber", "ЦХ");
   }
}
