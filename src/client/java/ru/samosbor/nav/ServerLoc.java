package ru.samosbor.nav;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

@Environment(EnvType.CLIENT)
public final class ServerLoc {
   public static String lastText = "";
   public static String source = "";
   public static String block;
   public static Integer floor;
   public static String rawDump = "";
   private static final Pattern BLOCK = Pattern.compile("([А-ЯЁа-яёA-Za-z])[\\-–—−]\\s*(\\d{1,3})");
   private static final Pattern FLOOR = Pattern.compile("(?:эт(?:аж)?|floor)\\s*[.:]?\\s*(-?\\d{1,3})", 66);

   private ServerLoc() {
   }

   public static void register() {
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         String s = flat(message);
         if (!s.isBlank() && overlay) {
            ingest(s, "actionbar");
         }
      });
   }

   public static void tick() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null && minecraft.level != null) {
         StringBuilder stringbuilder = new StringBuilder();
         Scoreboard scoreboard = minecraft.level.getScoreboard();

         for (DisplaySlot displayslot : DisplaySlot.values()) {
            Objective objective = scoreboard.getDisplayObjective(displayslot);
            if (objective != null) {
               String s = flat(objective.getDisplayName());
               stringbuilder.append(displayslot).append(" title=").append(s).append('\n');
               ingest(s, "score:" + displayslot);
               scoreboard.listPlayerScores(objective).forEach(e -> {
                  String s1 = e.owner() + " " + e.value();
                  stringbuilder.append("  ").append(s1).append('\n');
                  ingest(e.owner(), "score:" + displayslot);
                  ingest(s1, "score:" + displayslot);
               });
            }
         }

         rawDump = stringbuilder.toString();
      }
   }

   public static String label() {
      return block == null ? "" : block + (floor != null ? " эт." + floor : "") + " · " + source;
   }

   private static void ingest(String s, String src) {
      if (s != null) {
         Matcher matcher = BLOCK.matcher(s);
         if (matcher.find()) {
            String sx = matcher.group(1).toUpperCase().replace('Ё', 'Е') + "-" + matcher.group(2);
            if (!MapData.ready || MapData.byName(sx) != null) {
               Integer integer = null;
               Matcher matcher1 = FLOOR.matcher(s);
               if (matcher1.find()) {
                  try {
                     integer = Integer.parseInt(matcher1.group(1));
                  } catch (NumberFormatException numberformatexception) {
                  }
               }

               lastText = s;
               source = src;
               block = sx;
               floor = integer;
            }
         }
      }
   }

   private static String flat(Component c) {
      return c == null ? "" : c.getString();
   }
}
