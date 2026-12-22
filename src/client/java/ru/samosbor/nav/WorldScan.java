package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;

/**
 * Разведка для автосбора карты: снимок этажа, на котором стоит игрок, в файл. В сеть ничего не отправляется.
 * В снимок попадают блоки корпуса с небольшим запасом по краям, таблички, декоративные сущности и внутриигровая
 * карта из инвентаря. Игроки и мобы не записываются. Непрогруженное помечается {@link #UNKNOWN}, а не воздухом.
 */
@Environment(EnvType.CLIENT)
public final class WorldScan {
   private static final int FORMAT = 1;
   /** Запас по краям, чтобы было видно проёмы к соседям. */
   private static final int MARGIN = 3;
   private static final String UNKNOWN = "?";
   private static final int PERIOD = 10;
   /** Сколько тиков простоять на этаже до автоснимка и сколько ждать непрогруженные чанки. */
   private static final int SETTLE = 40;
   private static final int GIVE_UP = 200;
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private static final Gson GSON = new Gson();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread thread = new Thread(r, "samosbor-scan");
      thread.setDaemon(true);
      return thread;
   });
   private static final Set<String> DONE = new HashSet<>();
   private static String standing = "";
   private static int standTicks;

   private WorldScan() {
   }

   public static Path dir() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-scans");
   }

   public static int count() {
      return DONE.size();
   }

   public static void toggleAuto() {
      GridConfig.scanAuto = !GridConfig.scanAuto;
      GridConfig.save();
   }

   /** Снимки всех этажей подряд: только для отладки, картографу они не нужны. */
   public static String toggleSave() {
      GridConfig.scanSave = !GridConfig.scanSave;
      GridConfig.save();
      standing = "";
      return GridConfig.scanSave ? "каждый этаж сохраняется в " + dir() : "снимки этажей не сохраняются";
   }

   static boolean auto() {
      return GridConfig.scanAuto && Account.cartographer();
   }

   public static String status() {
      return "проверка " + (auto() ? "вкл" : "выкл") + " · снято за сеанс: " + DONE.size() + " · " + FixList.summary();
   }

   /** Снимок по команде: этаж снимается, даже если уже был снят. */
   public static String now() {
      Minecraft minecraft = Minecraft.getInstance();
      Area area = area(minecraft);
      if (area == null) {
         return "снимок: здесь не карта самосбора";
      }

      scan(minecraft, area);
      return "снимаю " + area.title();
   }

   public static void tick(Minecraft mc) {
      if (GridConfig.scanSave && auto() && mc.player != null && mc.player.tickCount % PERIOD == 0) {
         Area area = area(mc);
         if (area == null || DONE.contains(area.key())) {
            standing = "";
         } else if (!area.key().equals(standing)) {
            standing = area.key();
            standTicks = 0;
         } else {
            standTicks += PERIOD;
            if (standTicks >= SETTLE && (loaded(mc.level, area) || standTicks >= GIVE_UP)) {
               standing = "";
               scan(mc, area);
            }
         }
      }
   }

   /** Этаж корпуса под игроком, а если корпуса на карте нет — клетка сетки. */
   static Area area(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || WorldDetect.outside()) {
         return null;
      }

      int layer = WorldGuess.worldLayer(player.getY());
      int y = GridConfig.y0 + (layer - GridConfig.layer0) * GridConfig.floorH;
      for (MapData.Block b : MapData.BLOCKS) {
         if (b.visibleOn(layer) && WorldGuess.contains(b, player.getX(), player.getZ())) {
            return area(b, layer);
         }
      }

      double x0 = GridConfig.x0 + Math.floor((player.getX() - GridConfig.x0) / GridConfig.cell) * GridConfig.cell;
      double z0 = GridConfig.z0 + Math.floor((player.getZ() - GridConfig.z0) / GridConfig.cellZ) * GridConfig.cellZ;
      return Area.of(null, layer, x0, x0 + GridConfig.cell, z0, z0 + GridConfig.cellZ, y);
   }

   /** Этаж корпуса на этом слое карты. */
   static Area area(MapData.Block b, int layer) {
      int y = GridConfig.y0 + (layer - GridConfig.layer0) * GridConfig.floorH;
      return Area.of(b, layer, WorldGuess.xMinD(b), WorldGuess.xMaxD(b), WorldGuess.zMinD(b), WorldGuess.zMaxD(b), y);
   }

   private static LevelChunk chunk(ClientLevel level, int cx, int cz) {
      return level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
   }

   static boolean loaded(ClientLevel level, Area a) {
      for (int cx = a.x >> 4; cx <= a.x + a.dx - 1 >> 4; cx++) {
         for (int cz = a.z >> 4; cz <= a.z + a.dz - 1 >> 4; cz++) {
            if (chunk(level, cx, cz) == null) {
               return false;
            }
         }
      }

      return true;
   }

   private static void scan(Minecraft mc, Area a) {
      JsonObject root = new JsonObject();
      root.addProperty("format", FORMAT);
      root.addProperty("map", GridConfig.mapId);
      root.addProperty("time", LocalDateTime.now().toString());
      root.add("player", numbers(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
      root.add("place", a.json());
      root.add("from", numbers(a.x, a.y, a.z));
      root.add("size", numbers(a.dx, a.dy, a.dz));
      int known = blocks(mc.level, a, root);
      root.add("signs", signs(mc.level, a));
      JsonArray entities = entities(mc.level, a);
      root.add("entities", entities);
      JsonObject map = heldMap(mc);
      if (map != null) {
         root.add("item_map", map);
      }

      DONE.add(a.key());
      String percent = known * 100L / a.volume() + "%";
      String done = "снимок " + a.title() + " · прогружено " + percent + " · сущностей " + entities.size() + " · карта " + (map == null ? "нет" : "есть") + " · всего " + DONE.size();
      Path path = dir().resolve(GridConfig.mapId).resolve(a.file() + "_" + LocalDateTime.now().format(STAMP) + ".json.gz");
      POOL.execute(() -> {
         try {
            Files.createDirectories(path.getParent());
            try (Writer writer = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(path)), StandardCharsets.UTF_8)) {
               GSON.toJson(root, writer);
            }

            mc.execute(() -> {
               NavIo.note(done + " · " + path.getFileName());
               if (mc.player != null) {
                  mc.player.sendOverlayMessage(Component.literal("§bнавигатор §8· §a" + done));
               }

               Sfx.confirm();
            });
         } catch (IOException ioexception) {
            mc.execute(() -> {
               DONE.remove(a.key());
               NavIo.warn("снимок не записался", ioexception);
               NavIo.tell("снимок не записался: " + ioexception.getMessage());
            });
         }
      });
   }

   /** Блоки по порядку y, z, x: палитра и серии «индекс, сколько подряд». Возвращает число прогруженных блоков. */
   private static int blocks(ClientLevel level, Area a, JsonObject root) {
      Map<BlockState, Integer> ids = new HashMap<>();
      JsonArray palette = new JsonArray();
      palette.add(UNKNOWN);
      JsonArray runs = new JsonArray();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      int known = 0;
      int last = -1;
      int length = 0;

      for (int y = a.y; y < a.y + a.dy; y++) {
         for (int z = a.z; z < a.z + a.dz; z++) {
            LevelChunk chunk = null;
            int cx = Integer.MIN_VALUE;

            for (int x = a.x; x < a.x + a.dx; x++) {
               if (x >> 4 != cx) {
                  cx = x >> 4;
                  chunk = chunk(level, cx, z >> 4);
               }

               int id = 0;
               if (chunk != null) {
                  known++;
                  BlockState state = chunk.getBlockState(pos.set(x, y, z));
                  Integer found = ids.get(state);
                  if (found == null) {
                     found = palette.size();
                     ids.put(state, found);
                     palette.add(BlockStateParser.serialize(state));
                  }

                  id = found;
               }

               if (id == last) {
                  length++;
               } else {
                  if (length > 0) {
                     runs.add(last);
                     runs.add(length);
                  }

                  last = id;
                  length = 1;
               }
            }
         }
      }

      runs.add(last);
      runs.add(length);
      root.add("palette", palette);
      root.add("runs", runs);
      return known;
   }

   /** Тот же куб блоков, что в снимке, но сразу в признаках для распознавания. */
   static FloorRead.Grid grid(ClientLevel level, Area a) {
      byte[] cells = new byte[a.dx * a.dy * a.dz];
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      int i = 0;

      for (int y = a.y; y < a.y + a.dy; y++) {
         for (int z = a.z; z < a.z + a.dz; z++) {
            LevelChunk chunk = null;
            int cx = Integer.MIN_VALUE;

            for (int x = a.x; x < a.x + a.dx; x++) {
               if (x >> 4 != cx) {
                  cx = x >> 4;
                  chunk = chunk(level, cx, z >> 4);
               }

               if (chunk != null) {
                  BlockState state = chunk.getBlockState(pos.set(x, y, z));
                  Byte kind = FloorWatch.known(state);
                  cells[i] = kind != null ? kind : FloorWatch.kind(state, BlockStateParser.serialize(state));
               }

               i++;
            }
         }
      }

      return new FloorRead.Grid(a.x, a.y, a.z, a.dx, a.dy, a.dz, cells);
   }

   static List<FloorRead.Sign> readSigns(ClientLevel level, Area a) {
      List<FloorRead.Sign> out = new ArrayList<>();

      for (JsonElement e : signs(level, a)) {
         JsonObject o = e.getAsJsonObject();
         JsonArray pos = o.getAsJsonArray("pos");
         StringBuilder text = new StringBuilder();
         o.getAsJsonArray("text").forEach(line -> text.append(line.getAsString()));
         out.add(new FloorRead.Sign(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt(), text.toString()));
      }

      return out;
   }

   private static JsonArray signs(ClientLevel level, Area a) {
      JsonArray out = new JsonArray();

      for (int cx = a.x >> 4; cx <= a.x + a.dx - 1 >> 4; cx++) {
         for (int cz = a.z >> 4; cz <= a.z + a.dz - 1 >> 4; cz++) {
            LevelChunk chunk = chunk(level, cx, cz);
            if (chunk != null) {
               for (BlockEntity be : chunk.getBlockEntities().values()) {
                  if (be instanceof SignBlockEntity sign && a.contains(be.getBlockPos())) {
                     JsonObject o = new JsonObject();
                     o.add("pos", numbers(be.getBlockPos().getX(), be.getBlockPos().getY(), be.getBlockPos().getZ()));
                     JsonArray text = new JsonArray();

                     for (SignTextSlot slot : SignTextSlot.values()) {
                        sign.getText(slot).getMessages(false).forEach(line -> text.add(line.getString()));
                     }

                     o.add("text", text);
                     out.add(o);
                  }
               }
            }
         }
      }

      return out;
   }

   /** Только декорации: дисплеи, рамки, стойки и зоны нажатия. Игроков и мобов здесь быть не должно. */
   private static JsonArray entities(ClientLevel level, Area a) {
      JsonArray out = new JsonArray();
      AABB box = new AABB(a.x, a.y, a.z, a.x + a.dx, a.y + a.dy, a.z + a.dz);

      for (Entity e : level.getEntities((Entity)null, box, e -> e instanceof Display || e instanceof ItemFrame || e instanceof ArmorStand || e instanceof Interaction)) {
         JsonObject o = new JsonObject();
         o.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
         o.add("pos", numbers(e.getX(), e.getY(), e.getZ()));
         o.add("rot", numbers(e.getYRot(), e.getXRot()));
         switch (e) {
            case Display.TextDisplay text -> o.addProperty("text", text.getText().getString());
            case Display.ItemDisplay item -> item(o, item.getItemStack());
            case Display.BlockDisplay block -> o.addProperty("block", BlockStateParser.serialize(block.getBlockState()));
            case ItemFrame frame -> item(o, frame.getItem());
            case ArmorStand stand -> item(o, stand.getItemBySlot(EquipmentSlot.HEAD));
            default -> {
            }
         }

         out.add(o);
      }

      return out;
   }

   private static void item(JsonObject o, ItemStack stack) {
      if (!stack.isEmpty()) {
         o.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
         if (stack.get(DataComponents.ITEM_MODEL) != null) {
            o.addProperty("model", stack.get(DataComponents.ITEM_MODEL).toString());
         }

         if (stack.get(DataComponents.CUSTOM_MODEL_DATA) != null) {
            o.addProperty("model_data", stack.get(DataComponents.CUSTOM_MODEL_DATA).toString());
         }
      }
   }

   /** Внутриигровая карта: сервер сам рисует на ней названия корпусов и этажи. */
   private static JsonObject heldMap(Minecraft mc) {
      JsonObject found = mapOf(mc, mc.player.getMainHandItem());
      if (found == null) {
         found = mapOf(mc, mc.player.getOffhandItem());
      }

      for (int i = 0; found == null && i < mc.player.getInventory().getContainerSize(); i++) {
         found = mapOf(mc, mc.player.getInventory().getItem(i));
      }

      return found;
   }

   private static JsonObject mapOf(Minecraft mc, ItemStack stack) {
      MapId id = stack.get(DataComponents.MAP_ID);
      MapItemSavedData data = id == null ? null : MapItem.getSavedData(id, mc.level);
      if (data == null) {
         return null;
      }

      JsonObject o = new JsonObject();
      o.addProperty("id", id.id());
      o.addProperty("scale", data.scale);
      o.addProperty("in_hand", stack == mc.player.getMainHandItem() || stack == mc.player.getOffhandItem());
      o.addProperty("colors", Base64.getEncoder().encodeToString(data.colors));
      JsonArray marks = new JsonArray();
      data.getDecorations().forEach(d -> {
         JsonObject mark = new JsonObject();
         mark.addProperty("sprite", d.getSpriteLocation().toString());
         mark.add("at", numbers(d.x(), d.y(), d.rot()));
         marks.add(mark);
      });
      o.add("marks", marks);
      return o;
   }

   private static JsonArray numbers(double... values) {
      JsonArray out = new JsonArray();

      for (double d : values) {
         double r = Math.round(d * 1000.0) / 1000.0;
         if (r == Math.rint(r)) {
            out.add((long)r);
         } else {
            out.add(r);
         }
      }

      return out;
   }

   @Environment(EnvType.CLIENT)
   record Area(MapData.Block block, int layer, int x, int y, int z, int dx, int dy, int dz) {
      static Area of(MapData.Block b, int layer, double xMin, double xMax, double zMin, double zMax, int y) {
         int x = (int)Math.floor(xMin) - MARGIN;
         int z = (int)Math.floor(zMin) - MARGIN;
         return new Area(b, layer, x, y - 1, z, (int)Math.ceil(xMax) + MARGIN - x, GridConfig.floorH + 2, (int)Math.ceil(zMax) + MARGIN - z);
      }


      long volume() {
         return (long)this.dx * this.dy * this.dz;
      }

      boolean contains(BlockPos p) {
         return p.getX() >= this.x && p.getX() < this.x + this.dx && p.getY() >= this.y && p.getY() < this.y + this.dy && p.getZ() >= this.z && p.getZ() < this.z + this.dz;
      }

      String key() {
         return GridConfig.mapId + ":" + (this.block == null ? this.x + "," + this.z : this.block.id) + ":" + this.layer;
      }

      String title() {
         return this.block == null ? "неизвестный корпус, слой " + this.layer : this.block.name + " эт. " + this.block.displayFloor(this.layer - this.block.layer);
      }

      String file() {
         String s = this.block == null ? "cell_" + this.x + "_" + this.z + "_L" + this.layer : this.block.name + "_" + this.block.id + "_L" + this.layer;
         return s.replaceAll("[\\\\/:*?\"<>|\\s]", "_");
      }

      JsonObject json() {
         JsonObject o = new JsonObject();
         o.addProperty("layer", this.layer);
         if (this.block != null) {
            o.addProperty("id", this.block.id);
            o.addProperty("name", this.block.name);
            o.addProperty("direction", this.block.direction);
            o.addProperty("slot", this.layer - this.block.layer);
            o.addProperty("floor", this.block.displayFloor(this.layer - this.block.layer));
         }

         return o;
      }
   }
}
