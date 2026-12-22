package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Чёрная и фиолетовая слизь на этажах. На карте сайта её нет: она появляется после самосбора, а ликвидаторы её убирают.
 * Поэтому мод смотрит на неё сам, в загруженной вокруг игрока части мира, и недолго помнит этажи, которые видел.
 */
@Environment(EnvType.CLIENT)
public final class Slime {
   /** Сколько верить прочитанному этажу, не перечитывая его. */
   private static final long FRESH_MS = 3000L;
   /** Сколько помнить этаж, который уже не виден. */
   private static final long KEEP_MS = 900000L;
   /** Обойти слизь выгодно, даже если для этого надо пройти лишних 20 этажей по лестнице. */
   private static final int COST = 20;
   private static final int CELL = 33;
   private static final Map<Long, Slime.Look> SEEN = new HashMap<>();
   private static final Map<BlockState, Byte> KINDS = new IdentityHashMap<>();
   private static ClientLevel world;
   private static SlimeRead here;
   private static long hereKey;
   private static long hereAt;
   private static boolean ahead;
   private static int cursor;
   private static int coolTicks;

   private Slime() {
   }

   /** Что видно на этаже: слизь на пути между парами точек и на подъёме отсюда на этаж выше. */
   private record Look(long at, Map<String, Integer> steps) {
   }

   public static String label(boolean avoid) {
      return I18n.get(avoid ? "samosbor-nav.slime.avoid" : "samosbor-nav.slime.allow");
   }

   /** Забыть увиденное и прочитать этажи заново. */
   static void forget() {
      SEEN.clear();
      here = null;
   }

   /** Слизь на пути к следующему проходу: для плашки. */
   public static boolean ahead() {
      return ahead;
   }

   /** Надбавка к пути. Две надбавки не меньше одной общей, поэтому дробить переход через слизь невыгодно. */
   static int cost(int steps) {
      return steps <= 0 ? 0 : COST + Math.min(steps, COST);
   }

   /** Сколько раз придётся наступить в слизь между точками этажа; 0 — чисто или этаж не виден. */
   static int steps(MapData.Block b, int slot, String from, String to) {
      Slime.Look look = look(b, slot);
      return look == null ? 0 : look.steps.getOrDefault(pair(from, to), 0);
   }

   static int climb(MapData.Block b, int slot, String flight) {
      Slime.Look look = look(b, slot);
      return look == null ? 0 : look.steps.getOrDefault("^" + flight, 0);
   }

   /** То же, что {@link #steps}, но от игрока, если он на этом этаже. */
   static int fromPlayer(MapData.Block b, int slot, String to) {
      Minecraft minecraft = Minecraft.getInstance();
      WorldGuess.Hit hit = minecraft.player == null
         ? null
         : WorldGuess.guess(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
      if (hit == null || hit.block.id != b.id || hit.localFloor != slot) {
         return steps(b, slot, SlimeRead.HUB, to);
      }

      long now = System.currentTimeMillis();
      if (here == null || hereKey != key(b, slot) || now - hereAt > FRESH_MS || minecraft.level != world) {
         look(b, slot);
         here = read(minecraft.level, b, slot);
         hereKey = key(b, slot);
         hereAt = now;
      }

      if (here == null) {
         return 0;
      }

      BlockPos pos = minecraft.player.blockPosition();
      return Math.max(0, here.from(pos.getX(), pos.getY(), pos.getZ(), to));
   }

   static void tick(Minecraft mc) {
      if (coolTicks > 0) {
         coolTicks--;
      }

      if (!GridConfig.slimeAvoid || mc.player == null || NavApp.current == null) {
         ahead = false;
      } else {
         WorldGuess.Hit hit = WorldGuess.guess(mc.player.getX(), mc.player.getY(), mc.player.getZ());
         if (hit == null) {
            ahead = false;
         } else {
            if (mc.player.tickCount % 10 == 0) {
               ahead = onWay(hit);
            }

            if (RouteFollow.enabled && coolTicks == 0) {
               watch(hit);
            }
         }
      }
   }

   private static boolean onWay(WorldGuess.Hit hit) {
      RouteState.Step step = RouteState.action();
      if (step == null || step.fromId != hit.block.id || !"flight".equals(step.kind) && !"transition".equals(step.kind)) {
         return false;
      }

      boolean stairs = "flight".equals(step.kind) && hit.block.stairs(step.fromPos);
      boolean up = step.toFloor > step.fromFloor;
      int floor = hit.localFloor;
      if (floor == step.fromFloor && fromPlayer(hit.block, floor, step.fromPos) > 0) {
         return true;
      }

      return stairs && floor != step.toFloor && climb(hit.block, up ? floor : floor - 1, step.fromPos) > 0;
   }

   /** За тик проверяет один отрезок впереди: слизь могла показаться, когда догрузился мир. */
   private static void watch(WorldGuess.Hit hit) {
      Pathfinder.Packed route = NavApp.current;
      int first = route.lastNodeOn(hit.block.id, hit.localFloor);
      if (first < 0) {
         return;
      }

      cursor = cursor < first || cursor >= route.nodes.size() - 2 ? first : cursor + 1;
      if (route.newSlime(cursor)) {
         coolTicks = 20;
         NavApp.dodgeSlime(hit);
      }
   }

   private static long key(MapData.Block b, int slot) {
      return b.id * 1000L + slot;
   }

   private static String pair(String a, String b) {
      return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
   }

   private static Slime.Look look(MapData.Block b, int slot) {
      ClientLevel level = Minecraft.getInstance().level;
      if (level == null || WorldDetect.outside()) {
         return null;
      }

      if (level != world) {
         SEEN.clear();
         world = level;
      }

      long now = System.currentTimeMillis();
      Slime.Look old = SEEN.get(key(b, slot));
      if (old != null && now - old.at < FRESH_MS) {
         return old;
      }

      SlimeRead read = read(level, b, slot);
      if (read == null) {
         return old != null && now - old.at < KEEP_MS ? old : null;
      }

      Slime.Look look = new Slime.Look(now, read.hasSlime() ? measure(read, b, slot) : Map.of());
      SEEN.put(key(b, slot), look);
      return look;
   }

   private static Map<String, Integer> measure(SlimeRead read, MapData.Block b, int slot) {
      List<String> spots = new ArrayList<>();
      spots.add(SlimeRead.HUB);

      for (MapData.Flight flight : b.flights) {
         spots.add(flight.pos);
      }

      for (MapData.Link link : MapData.LINKS) {
         if (link.fromId == b.id && link.fromFloor == slot && !spots.contains(link.fromPos)) {
            spots.add(link.fromPos);
         }

         if (link.toId == b.id && link.toFloor == slot && !spots.contains(link.toPos)) {
            spots.add(link.toPos);
         }
      }

      Map<String, Integer> map = new HashMap<>();

      for (int i = 0; i < spots.size(); i++) {
         for (int j = i + 1; j < spots.size(); j++) {
            map.put(pair(spots.get(i), spots.get(j)), Math.max(0, read.between(spots.get(i), spots.get(j))));
         }
      }

      for (MapData.Flight flight : b.flights) {
         map.put("^" + flight.pos, Math.max(0, read.climb(flight.pos)));
      }

      return map;
   }

   /** Клетки этажа из загруженных чанков или null, если этаж виден не целиком. */
   private static SlimeRead read(ClientLevel level, MapData.Block b, int slot) {
      if (Math.round(GridConfig.cell) != CELL || Math.round(GridConfig.cellZ) != CELL) {
         return null;
      }

      int x0 = (int)Math.round(WorldGuess.xMinD(b));
      int z0 = (int)Math.round(WorldGuess.zMinD(b));
      int dx = SlimeRead.width(b.direction);
      int dz = SlimeRead.depth(b.direction);
      int cx = x0 - 1 >> 4;
      int cz = z0 - 1 >> 4;
      LevelChunk[][] chunks = new LevelChunk[(z0 - 2 + dz >> 4) - cz + 1][(x0 - 2 + dx >> 4) - cx + 1];

      for (int i = 0; i < chunks.length; i++) {
         for (int j = 0; j < chunks[i].length; j++) {
            chunks[i][j] = level.getChunkSource().getChunk(cx + j, cz + i, ChunkStatus.FULL, false);
            if (chunks[i][j] == null) {
               return null;
            }
         }
      }

      int rise = GridConfig.floorH;
      int floor = GridConfig.y0 + (b.layer + slot - GridConfig.layer0) * rise;
      int levels = SlimeRead.levels(rise);
      byte[] cells = new byte[dx * dz * levels];
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      int at = 0;

      for (int y = 0; y < levels; y++) {
         for (int z = z0 - 1; z < z0 - 1 + dz; z++) {
            for (int x = x0 - 1; x < x0 - 1 + dx; x++) {
               BlockState state = chunks[(z >> 4) - cz][(x >> 4) - cx].getBlockState(pos.set(x, floor - SlimeRead.BELOW + y, z));
               cells[at++] = KINDS.computeIfAbsent(state, Slime::kind);
            }
         }
      }

      return new SlimeRead(b.direction, x0, z0, floor, rise, cells);
   }

   /** Ресурспак сервера рисует слизью обычные блоки: снег — фиолетовая, моховой ковёр — чёрная. */
   private static byte kind(BlockState state) {
      if (state.is(Blocks.SNOW) || state.is(Blocks.MOSS_CARPET)) {
         return SlimeRead.SLIME;
      }

      if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock) {
         return SlimeRead.DOOR;
      }

      VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
      if (shape.isEmpty()) {
         return SlimeRead.AIR;
      }

      return shape.max(Direction.Axis.Y) <= 0.5 ? SlimeRead.LOW : SlimeRead.WALL;
   }
}
