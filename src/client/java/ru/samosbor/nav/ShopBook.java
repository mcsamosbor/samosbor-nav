package ru.samosbor.nav;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Торгоматы: общая таблица с сайта и свои записи. Отвечает, где купить предмет, и что ещё не отправлено. */
@Environment(EnvType.CLIENT)
public final class ShopBook {
   /** Предмет как цель маршрута — это «место» с таким началом вида. */
   private static final String KIND = "shop:";
   private static final String KEY = "sb_publishable_rLlqUor9OeTy_EkqFUBZhQ_rb5ON9aY";
   private static final String COLUMNS = "map_id,x,y,z,layer,level,goods,block_id,post,seen_at";
   private static final long FRESH_MS = 600000L;
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static List<ShopList.Shop> remote = List.of();
   private static List<ShopList.Shop> local = List.of();
   private static ShopList list = new ShopList(List.of(), "", s -> null, List.of());
   private static String builtMap = "";
   private static int builtVersion = -1;
   private static boolean dirty = true;
   private static boolean cached;
   private static long fetchedAt;
   private static int version;

   private ShopBook() {
   }

   static void tick(Minecraft mc) {
      if (mc.player != null && mc.player.tickCount % 20 == 0 && System.currentTimeMillis() - fetchedAt > FRESH_MS) {
         fetch();
      }
   }

   /** Записан новый торгомат: перечитать свои записи. */
   static void changed() {
      dirty = true;
      version++;
   }

   /** Растёт, когда меняются записи: открытым спискам пора обновиться. */
   static int version() {
      return version;
   }

   /** Обновить общую таблицу. Если её нет или сети нет, остаётся прошлая. */
   static void fetch() {
      fetchedAt = System.currentTimeMillis();
      HttpRequest request = HttpRequest.newBuilder(URI.create(Account.api + "/rest/v1/shops?select=" + COLUMNS + "&order=id&limit=5000"))
         .timeout(Duration.ofSeconds(15L)).header("apikey", KEY).header("User-Agent", "samosbor-nav").GET().build();
      HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenAccept(r -> {
         if (r.statusCode() == 200) {
            List<ShopList.Shop> shops = parse(r.body());
            Minecraft.getInstance().execute(() -> {
               remote = shops;
               cached = true;
               changed();
               NavIo.writeAtomic(cache(), r.body(), "торгоматы");
            });
         }
      }).exceptionally(e -> {
         NavIo.warnOnce("shops", "торгоматы не загрузились", e);
         return null;
      });
   }

   private static Path cache() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-shops.json");
   }

   private static List<ShopList.Shop> parse(String json) {
      List<ShopList.Shop> out = new ArrayList<>();

      for (JsonElement e : JsonParser.parseString(json).getAsJsonArray()) {
         out.add(ShopList.stored(e.getAsJsonObject()));
      }

      return out;
   }

   private static ShopList list() {
      if (dirty || !builtMap.equals(GridConfig.mapId) || builtVersion != MapData.version()) {
         dirty = false;
         builtMap = GridConfig.mapId;
         builtVersion = MapData.version();
         if (!cached) {
            cached = true;

            try {
               remote = Files.isRegularFile(cache()) ? parse(Files.readString(cache())) : List.of();
            } catch (Exception exception) {
               NavIo.warn("запомненные торгоматы не прочитались", exception);
            }
         }

         local = ShopList.newest(dumps().stream().map(ShopBook::placed).toList());
         List<ShopList.Shop> all = ShopList.newest(Stream.concat(remote.stream(), local.stream()).toList());
         List<ShopList.Post> posts = new ArrayList<>();

         for (MapData.Block b : MapData.BLOCKS) {
            for (MapData.Place p : b.places) {
               if (ShopList.POSTS.contains(p.type)) {
                  posts.add(new ShopList.Post(b.id, b.slotOfPlace(p), p.type));
               }
            }
         }

         list = new ShopList(all, GridConfig.mapId, ShopBook::find, posts);
      }

      return list;
   }

   /** Свои записи для текущей карты: слой считается по её сетке. */
   private static List<ShopList.Shop> dumps() {
      List<ShopList.Shop> out = new ArrayList<>();
      Path dir = WorldScan.dir().resolve(GridConfig.mapId);

      try (Stream<Path> files = Files.isDirectory(dir) ? Files.list(dir) : Stream.empty()) {
         for (Path p : files.filter(p -> p.getFileName().toString().matches("shop_\\d{8}-\\d{6}\\.json")).toList()) {
            try {
               OffsetDateTime seen = LocalDateTime.parse(p.getFileName().toString().substring(5, 20), STAMP).atZone(ZoneId.systemDefault()).toOffsetDateTime();
               ShopList.Shop s = ShopList.dumped(
                  JsonParser.parseString(Files.readString(p)).getAsJsonObject(), seen, GridConfig.y0, GridConfig.floorH, GridConfig.layer0
               );
               if (s != null) {
                  out.add(s);
               }
            } catch (RuntimeException exception) {
               NavIo.warn("запись торгомата " + p.getFileName() + " не прочиталась", exception);
            }
         }
      } catch (Exception exception) {
         NavIo.warn("записи торгоматов не прочитались", exception);
      }

      return out;
   }

   private static int[] find(ShopList.Shop s) {
      for (MapData.Block b : MapData.BLOCKS) {
         if (b.visibleOn(s.layer()) && WorldGuess.contains(b, s.x() + 0.5, s.z() + 0.5)) {
            return new int[]{b.id, s.layer() - b.layer};
         }
      }

      return null;
   }

   /** Дописывает корпус и вид поста по карте. */
   private static ShopList.Shop placed(ShopList.Shop s) {
      int[] at = find(s);
      if (at == null) {
         return s;
      }

      MapData.Block b = MapData.byId(at[0]);
      return s.at(
         at[0],
         b.places.stream().filter(p -> ShopList.POSTS.contains(p.type) && b.placeOnSlot(p, at[1])).map(p -> p.type)
            .min(Comparator.comparingInt(ShopList.POSTS::indexOf)).orElse("")
      );
   }

   /** Свои записи, которых нет в общей таблице или там они другие. */
   static List<ShopList.Shop> unsent() {
      list();
      Map<String, ShopList.Shop> known = remote.stream().collect(Collectors.toMap(ShopList.Shop::place, Function.identity(), (a, b) -> b));
      return local.stream().filter(s -> {
         ShopList.Shop old = known.get(s.place());
         return s.blockId() > 0 && (old == null || s.seen().isAfter(old.seen()) && !same(s, old));
      }).toList();
   }

   private static boolean same(ShopList.Shop a, ShopList.Shop b) {
      return a.level() == b.level() && a.post().equals(b.post()) && a.goods().stream().map(g -> g.key() + g.count() + ":" + g.price() + (g.name().startsWith("Чертеж") ? g.name() : "")).toList()
         .equals(b.goods().stream().map(g -> g.key() + g.count() + ":" + g.price() + (g.name().startsWith("Чертеж") ? g.name() : "")).toList())
         && a.goods().stream().noneMatch(g -> !g.name().isEmpty() && b.goods().stream().anyMatch(o -> o.key().equals(g.key()) && o.name().isEmpty()));
   }

   static String title(ShopList.Shop s) {
      MapData.Block b = MapData.byId(s.blockId());
      return b.name + " эт. " + b.displayFloor(s.layer() - b.layer) + ": торгомат " + s.level() + "-го уровня, товаров " + s.goods().size() + ", записан " + DAY.format(s.seen());
   }

   static List<ShopList.Item> search(String text) {
      return list().search(text);
   }

   static String type(ShopList.Item item) {
      return KIND + item.key();
   }

   static boolean is(String destType) {
      return destType != null && destType.startsWith(KIND);
   }

   private static ShopList.Item item(String destType) {
      return is(destType) ? list().item(destType.substring(KIND.length())) : null;
   }

   /** Название цели: предмет или обычное место. */
   static String placeName(String destType) {
      ShopList.Item item = item(destType);
      return item != null ? item.name() : is(destType) ? "предмет" : Style.PLACE_RU.getOrDefault(destType, destType);
   }

   /** Слоты корпуса, где есть это место или продаётся предмет. */
   static List<Integer> slots(MapData.Block b, String destType) {
      if (!is(destType)) {
         return b.places.stream().filter(p -> p.type != null && p.type.equals(destType)).map(p -> b.placeSlot(p.floor)).toList();
      }

      ShopList.Item item = item(destType);
      return item == null ? List.of() : item.offers().stream().filter(o -> o.blockId() == b.id).map(ShopList.Offer::slot).distinct().toList();
   }

   /** Сколько стоит и насколько это точно: «3 шт. за 2 тал. · видели 20.12». */
   static String note(String destType, int blockId, int slot) {
      ShopList.Item item = item(destType);
      if (item == null) {
         return "";
      }

      return item.offers().stream().filter(o -> o.blockId() == blockId && o.slot() == slot).min(Comparator.comparing(o -> o.seen() == null)).map(o -> {
         String cost = o.good().count() + " шт. за " + o.good().cost();
         return (o.seen() == null ? "скорее всего " + cost + " (" + o.why() + ")" : cost + " · видели " + DAY.format(o.seen().atZoneSameInstant(ZoneId.systemDefault())))
            + (item.rank() > 0 ? " · нужен разряд " + item.rank() : "");
      }).orElse("");
   }

   /** Подпись в списке поиска: «3 этажа · 8 тал.». */
   static String hint(ShopList.Item item) {
      long n = item.floors();
      String floors = n % 10 == 1 && n % 100 != 11 ? " этаж" : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? " этажа" : " этажей";
      return n + floors + " · " + item.offers().getFirst().good().cost();
   }
}
