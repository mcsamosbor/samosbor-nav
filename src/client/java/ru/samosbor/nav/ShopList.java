package ru.samosbor.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Товары торгоматов и где их искать. От игры не зависит.
 *
 * Игра всегда показывает товары в одном порядке: товары первой необходимости, товары корпуса (их столько же, какой
 * уровень торгомата, и у всех торгоматов корпуса они одни), товары поста (одни у всех постов этого вида), игры и
 * лотерея. Поэтому по нескольким записям известны и товары торгоматов, которые ещё никто не открывал.
 */
public final class ShopList {
   /** Здесь торгомат есть всегда. Порядок важен: если на этаже два таких места, товары поста относятся к первому. */
   static final List<String> POSTS = List.of("liquidator", "repairman", "cleaner", "plumber", "hospital");
   /** Торгоматы стоят на этом блоке, остальные меню торговли — не они. */
   static final String BLOCK = "end_portal_frame";
   private static final String UPGRADE = "Улучшить автомагазин";
   private static final Pattern LEVEL = Pattern.compile("(\\d+)-го уровня");
   private static final Pattern RANK = Pattern.compile("Недостаточный разряд.*?(\\d+)");
   private static final Pattern MODEL = Pattern.compile("floats=\\[([\\d.]+)");

   /**
    * @param key вид предмета, его модель и её номер. У всех чертежей они одинаковы, поэтому предмет узнаётся ещё и по названию
    * @param name пусто, если игра скрыла название от игрока без разряда
    * @param rank нужный разряд профессии, 0 — не нужен или уже есть
    */
   public record Good(String key, String name, int count, int price, String currency, String extra, int extraCount, int rank) {
      JsonObject json() {
         JsonObject o = new JsonObject();
         o.addProperty("key", this.key);
         if (!this.name.isEmpty()) {
            o.addProperty("name", this.name);
         }

         o.addProperty("count", this.count);
         o.addProperty("price", this.price);
         o.addProperty("currency", this.currency);
         if (!this.extra.isEmpty()) {
            JsonObject e = new JsonObject();
            e.addProperty("name", this.extra);
            e.addProperty("count", this.extraCount);
            o.add("extra", e);
         }

         if (this.rank > 0) {
            o.addProperty("rank", this.rank);
         }

         return o;
      }

      String cost() {
         String coin = this.currency.startsWith("Продовольственный талон") ? " тал." : " × " + this.currency;
         return this.price + coin + (this.extra.isEmpty() ? "" : " + " + this.extraCount + " × " + this.extra);
      }
   }

   /**
    * @param blockId корпус, 0 — неизвестен
    * @param post вид поста на этом этаже из {@link #POSTS} или пусто
    */
   public record Shop(String map, int x, int y, int z, int layer, int level, List<Good> goods, OffsetDateTime seen, int blockId, String post) {
      Shop at(int blockId, String post) {
         return new Shop(this.map, this.x, this.y, this.z, this.layer, this.level, this.goods, this.seen, blockId, post);
      }

      String place() {
         return this.map + ":" + this.x + ":" + this.y + ":" + this.z;
      }

      JsonObject json() {
         JsonObject o = new JsonObject();
         o.addProperty("x", this.x);
         o.addProperty("y", this.y);
         o.addProperty("z", this.z);
         o.addProperty("layer", this.layer);
         o.addProperty("level", this.level);
         o.addProperty("seen_at", this.seen.toString());
         if (this.blockId > 0) {
            o.addProperty("block_id", this.blockId);
         }

         if (!this.post.isEmpty()) {
            o.addProperty("post", this.post);
         }

         JsonArray list = new JsonArray();
         this.goods.forEach(g -> list.add(g.json()));
         o.add("goods", list);
         return o;
      }
   }

   /** Корпус и слот этажа, где стоит торгомат этой карты, или null. */
   public interface Where {
      int[] find(Shop shop);
   }

   /** Пост на карте, возле которого должен быть торгомат. */
   public record Post(int blockId, int slot, String type) {
   }

   /**
    * @param seen когда видели, null — догадка
    * @param why откуда догадка: «другие посты ремонтников»
    */
   public record Offer(int blockId, int slot, Good good, OffsetDateTime seen, String why) {
   }

   /** Предмет со всеми местами, где он продаётся. */
   public record Item(String key, String name, int rank, List<Offer> offers) {
      long floors() {
         return this.offers.stream().map(o -> o.blockId() + ":" + o.slot()).distinct().count();
      }
   }

   private final Map<String, Item> items = new LinkedHashMap<>();
   private final Map<String, Set<String>> names = new HashMap<>();
   private final Map<String, Integer> ranks = new HashMap<>();

   /** Запись меню, сделанная {@link ShopDump}; null, если это не торгомат или товары не записались. */
   public static Shop dumped(JsonObject o, OffsetDateTime seen, int y0, int floorH, int layer0) {
      JsonObject target = o.has("target") ? o.getAsJsonObject("target") : new JsonObject();
      if (!o.has("offers") || o.getAsJsonArray("offers").isEmpty() || !target.has("block") || !target.get("state").getAsString().contains(BLOCK)) {
         return null;
      }

      String[] at = target.get("block").getAsString().split(",\\s*");
      int y = Integer.parseInt(at[1]);
      Matcher level = LEVEL.matcher(o.get("title").getAsString());
      List<Good> goods = new ArrayList<>();

      for (JsonElement e : o.getAsJsonArray("offers")) {
         JsonObject offer = e.getAsJsonObject();
         JsonObject sells = offer.getAsJsonObject("sells");
         JsonObject price = offer.getAsJsonObject("price");
         JsonObject extra = offer.has("price_extra") ? offer.getAsJsonObject("price_extra") : null;
         String name = sells.get("name").getAsString();
         Matcher rank = RANK.matcher(name);
         boolean hidden = rank.find();
         goods.add(
            new Good(
               key(sells),
               hidden ? "" : name,
               sells.get("count").getAsInt(),
               price.get("count").getAsInt(),
               price.get("name").getAsString(),
               extra == null ? "" : extra.get("name").getAsString(),
               extra == null ? 0 : extra.get("count").getAsInt(),
               hidden ? Integer.parseInt(rank.group(1)) : 0
            )
         );
      }

      return new Shop(
         o.get("map").getAsString(), Integer.parseInt(at[0]), y, Integer.parseInt(at[2]), layer0 + Math.floorDiv(y - y0, floorH),
         level.find() ? Integer.parseInt(level.group(1)) : 0, goods, seen, 0, ""
      );
   }

   /** Строка таблицы shops. */
   public static Shop stored(JsonObject o) {
      List<Good> goods = new ArrayList<>();

      for (JsonElement e : o.getAsJsonArray("goods")) {
         JsonObject g = e.getAsJsonObject();
         JsonObject extra = g.has("extra") ? g.getAsJsonObject("extra") : new JsonObject();
         goods.add(
            new Good(
               text(g, "key"), text(g, "name"), g.get("count").getAsInt(), g.get("price").getAsInt(), text(g, "currency"), text(extra, "name"),
               extra.has("count") ? extra.get("count").getAsInt() : 0, g.has("rank") ? g.get("rank").getAsInt() : 0
            )
         );
      }

      return new Shop(
         text(o, "map_id"), o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(), o.get("layer").getAsInt(), o.get("level").getAsInt(),
         goods, OffsetDateTime.parse(o.get("seen_at").getAsString()), o.has("block_id") && !o.get("block_id").isJsonNull() ? o.get("block_id").getAsInt() : 0, text(o, "post")
      );
   }

   private static String text(JsonObject o, String key) {
      return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
   }

   private static String key(JsonObject sells) {
      String item = sells.get("item").getAsString().replace("minecraft:", "");
      String model = text(sells, "model").replace("minecraft:", "");
      Matcher number = MODEL.matcher(text(sells, "model_data"));
      // Предметы без своей модели различаются только названием.
      boolean plain = model.equals(item) || model.isEmpty();
      return item + (plain ? "" : "@" + model) + (number.find() ? "#" + (int)Double.parseDouble(number.group(1)) : "");
   }

   /** Самая свежая запись каждого торгомата. */
   public static List<Shop> newest(Collection<Shop> all) {
      Map<String, Shop> out = new TreeMap<>();
      all.forEach(s -> out.merge(s.place(), s, (a, b) -> a.seen().isBefore(b.seen()) ? b : a));
      return new ArrayList<>(out.values());
   }

   /**
    * @param shops торгоматы всех карт: товары постов одинаковы везде
    * @param map карта, для которой ищем
    * @param posts посты этой карты
    */
   public ShopList(List<Shop> shops, String map, Where where, List<Post> posts) {
      shops.forEach(s -> s.goods().forEach(g -> {
         if (g.name().isEmpty()) {
            this.ranks.put(g.key(), g.rank());
         } else {
            this.names.computeIfAbsent(g.key(), k -> new TreeSet<>()).add(g.name());
         }
      }));
      Set<String> base = this.base(shops);
      Map<Integer, List<Good>> ofBlock = new HashMap<>();
      Map<Integer, Integer> blockLevel = new HashMap<>();
      Map<String, List<Good>> ofPost = new HashMap<>();
      Map<String, Good> common = new LinkedHashMap<>();
      Map<String, Set<String>> known = new HashMap<>();

      for (Shop s : shops) {
         s.goods().stream().filter(g -> base.contains(this.id(g))).forEach(g -> common.putIfAbsent(this.id(g), g));
         int[] at = s.map().equals(map) ? where.find(s) : null;
         List<Good> own = s.goods().stream().filter(g -> !base.contains(this.id(g)) && !UPGRADE.equals(g.name())).toList();
         int split = base.isEmpty() ? own.size() : Math.min(s.level(), own.size());
         List<Good> post = own.subList(split, own.size());
         if (at != null) {
            s.goods().stream().filter(g -> !UPGRADE.equals(g.name())).forEach(g -> this.add(new Offer(at[0], at[1], g, s.seen(), "")));
            known.computeIfAbsent(at[0] + ":" + at[1], k -> new HashSet<>()).add(post.isEmpty() ? "" : "post");
            if (s.level() > blockLevel.getOrDefault(at[0], -1)) {
               blockLevel.put(at[0], s.level());
               ofBlock.put(at[0], own.subList(0, split));
            }

         }

         // Посты одинаковы на всех картах, поэтому здесь годится любая запись.
         if (!post.isEmpty() && !s.post().isEmpty()) {
            ofPost.put(s.post(), post);
         }
      }

      for (Post p : posts) {
         // На этаже поста торгомат уже открывали: гадать незачем.
         if (!known.getOrDefault(p.blockId() + ":" + p.slot(), Set.of()).contains("post")) {
            common.values().forEach(g -> this.add(new Offer(p.blockId(), p.slot(), g, null, "есть во всех торгоматах")));
            ofBlock.getOrDefault(p.blockId(), List.of()).forEach(g -> this.add(new Offer(p.blockId(), p.slot(), g, null, "так в других торгоматах корпуса")));
            ofPost.getOrDefault(p.type(), List.of()).forEach(g -> this.add(new Offer(p.blockId(), p.slot(), g, null, "так у других таких постов")));
         }
      }
   }

   /** Что есть в каждом торгомате. Пока записи из одного корпуса, общие товары не отличить от товаров корпуса. */
   private Set<String> base(List<Shop> shops) {
      if (shops.stream().map(Shop::blockId).filter(id -> id > 0).distinct().count() < 2 || shops.stream().map(Shop::post).distinct().count() < 2) {
         return Set.of();
      }

      Set<String> out = new HashSet<>();
      shops.getFirst().goods().forEach(g -> out.add(this.id(g)));
      shops.forEach(s -> out.retainAll(s.goods().stream().map(this::id).toList()));
      return out;
   }

   /** Название товара. Скрытое игрой узнаём, если кто-то с разрядом видел этот же предмет и спутать его не с чем. */
   private String name(Good g) {
      Set<String> known = this.names.getOrDefault(g.key(), Set.of());
      return !g.name().isEmpty() ? g.name() : known.size() == 1 ? known.iterator().next() : "";
   }

   private String id(Good g) {
      String name = this.name(g);
      return name.isEmpty() ? g.key() : g.key() + "|" + name;
   }

   private void add(Offer o) {
      Good g = o.good();
      String name = this.name(g);
      int rank = this.ranks.getOrDefault(g.key(), 0);
      this.items.computeIfAbsent(this.id(g), k -> new Item(k, name.isEmpty() ? hidden(g.key(), rank) : name, g.name().isEmpty() ? rank : 0, new ArrayList<>())).offers().add(o);
   }

   /** Название скрыто игрой, но по модели часто понятно, что это. */
   private static String hidden(String key, int rank) {
      String known = ShopWords.model(key);
      return (known.isEmpty() ? "Скрытый товар " + key.replaceAll(".*([@#])", "$1") : known) + " · нужен разряд " + rank;
   }

   public Item item(String key) {
      return this.items.get(key);
   }

   /**
    * Поиск по названию и синонимам. Сначала названия, которые начинаются с запроса, потом остальные названия, потом
    * синонимы. Одинаковые названия (фишки разных цветов) показываются раз.
    */
   public List<Item> search(String query) {
      List<Item> found = this.search(query, false);
      // Ничего не нашлось: может, дело в окончании («свечи», «кусачек»).
      return found.isEmpty() ? this.search(query, true) : found;
   }

   private List<Item> search(String query, boolean loose) {
      Map<Item, Integer> score = new HashMap<>();
      Set<String> shown = new HashSet<>();

      for (Item i : this.items.values()) {
         int s = ShopWords.score(query, i.name(), i.key(), loose);
         if (s >= 0 && shown.add(i.name())) {
            score.put(i, s);
         }
      }

      return score.keySet().stream().sorted(Comparator.comparing((Item i) -> score.get(i)).thenComparing(Item::name)).toList();
   }

   public int size() {
      return this.items.size();
   }
}
