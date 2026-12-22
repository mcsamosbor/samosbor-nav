package ru.samosbor.nav;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Синонимы товаров из shop_words.json и сравнение запроса с названием. От игры не зависит. */
final class ShopWords {
   private static final Map<String, List<String>> WORDS = new LinkedHashMap<>();
   private static final Map<String, String> MODELS = new LinkedHashMap<>();

   static {
      try (InputStream in = ShopWords.class.getResourceAsStream("/assets/samosbor-nav/shop_words.json")) {
         JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
         o.getAsJsonObject("words").entrySet().forEach(e -> WORDS.put(norm(e.getKey()), words(e.getValue().getAsString())));
         o.getAsJsonObject("models").entrySet().forEach(e -> MODELS.put(e.getKey(), e.getValue().getAsString()));
      } catch (Exception exception) {
         // Без синонимов поиск по названиям всё равно работает.
         System.err.println("[samosbor-nav] синонимы товаров не прочитались: " + exception);
      }
   }

   private ShopWords() {
   }

   static String norm(String s) {
      return s.trim().toLowerCase().replace('ё', 'е');
   }

   private static List<String> words(String s) {
      return Arrays.stream(norm(s).split("[^\\p{L}\\p{N}]+")).filter(w -> !w.isEmpty()).toList();
   }

   /** Модель из ключа «crossbow@ak74#1»: «@ak74». */
   private static String tag(String key) {
      int i = key.indexOf('@');
      return i < 0 ? "" : key.substring(i).replaceAll("[#|].*", "");
   }

   /** Понятное имя предмета, название которого скрыто, или пусто. */
   static String model(String key) {
      return MODELS.getOrDefault(tag(key), "");
   }

   /**
    * Насколько запрос подходит товару: 0 — название с него начинается, 1 — он есть в названии, 2 — в синонимах, -1 — нет.
    *
    * @param loose не придираться к окончаниям
    */
   static int score(String query, String name, String key, boolean loose) {
      String q = norm(query);
      List<String> ask = words(q);
      if (ask.isEmpty()) {
         return -1;
      }

      if (norm(name).startsWith(q)) {
         return 0;
      }

      List<String> own = words(name);
      if (norm(name).contains(q) || ask.stream().allMatch(w -> hit(w, own, loose))) {
         return 1;
      }

      List<String> all = new ArrayList<>(own);
      String tag = tag(key);
      WORDS.forEach((start, list) -> {
         if (start.startsWith("@") ? start.equals(tag) : norm(name).startsWith(start)) {
            all.addAll(list);
         }
      });
      return ask.stream().allMatch(w -> hit(w, all, loose)) ? 2 : -1;
   }

   private static boolean hit(String ask, List<String> words, boolean loose) {
      return words.stream().anyMatch(w -> w.startsWith(ask) || loose && ask.length() >= 4 && common(ask, w) >= (ask.length() == 4 ? 3 : Math.max(4, ask.length() - 2)));
   }

   private static int common(String a, String b) {
      int i = 0;

      while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) {
         i++;
      }

      return i;
   }
}
