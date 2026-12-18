package ru.samosbor.nav;

import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Узнаёт, на какой карте игрок. Миры PvP и PvE на сервере называются одинаково ({@link #MAP_DIMENSION}),
 * поэтому различаются по хешу сида, который сервер присылает при входе в мир.
 */
@Environment(EnvType.CLIENT)
public final class WorldDetect {
   private static final String MAP_DIMENSION = "minecraft:samosbor";
   /**
    * Хеш сида → карта. После вайпа мира сид сменится: новый хеш мод пишет в лог при входе («отпечаток»).
    * До обновления списка игроку достаточно один раз выбрать карту в /sbworld.
    */
   static final Map<String, String> KNOWN = Map.of("e94d604e5409d1a7", "main", "e36f2a627e9165ad", "pve");
   private static ClientLevel level;
   private static boolean outside;

   private WorldDetect() {
   }

   public static void tick(Minecraft mc) {
      if (mc.level != level) {
         level = mc.level;
         outside = false;
         if (level != null) {
            enter(mc);
         }
      }
   }

   /** Игрок на сервере, но не на карте: лобби, вход, капча. */
   public static boolean outside() {
      return outside;
   }

   /** Запомнить карту, которую игрок выбрал сам, если этот мир мод ещё не знает. В знакомом мире выбор временный. */
   public static void remember(String mapId) {
      if (level != null && !outside && !KNOWN.containsKey(seed())) {
         GridConfig.worlds.put(seed(), mapId);
         GridConfig.save();
      }
   }

   private static void enter(Minecraft mc) {
      String dimension = level.dimension().identifier().toString();
      outside = !mc.isLocalServer() && !MAP_DIMENSION.equals(dimension);
      if (!outside) {
         String mapId = KNOWN.getOrDefault(seed(), GridConfig.worlds.get(seed()));
         if (mapId != null && !mapId.equals(GridConfig.mapId)) {
            NavIo.tell(GridConfig.setWorld(mapId));
         }
      }

      NavIo.note("мир " + dimension + " · отпечаток " + seed() + " · карта " + (outside ? "нет" : GridConfig.mapId));
   }

   private static String seed() {
      return Long.toHexString(level.getBiomeManager().biomeZoomSeed);
   }
}
