package ru.samosbor.nav;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
final class NavIo {
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private static final Set<String> SAID = ConcurrentHashMap.newKeySet();
   private static final Deque<String> PENDING = new ArrayDeque<>();
   private static final int PENDING_MAX = 8;

   private NavIo() {
   }

   static void note(String what) {
      System.err.println("[samosbor-nav] " + what);
   }

   static void warn(String what, Throwable err) {
      System.err.println("[samosbor-nav] " + what + ": " + err);
   }

   static void warnOnce(String tag, String what, Throwable err) {
      if (SAID.add(tag)) {
         warn(what, err);
      }
   }

   static void noteOnce(String tag, String what) {
      if (SAID.add(tag)) {
         note(what);
      }
   }

   static void tell(String text) {
      if (text != null && !text.isBlank()) {
         synchronized (PENDING) {
            if (PENDING.size() < 8 && !PENDING.contains(text)) {
               PENDING.add(text);
            }
         }
      }
   }

   static void flushTell(Minecraft mc) {
      LocalPlayer localplayer = mc == null ? null : mc.player;
      if (localplayer != null) {
         while (true) {
            String s;
            synchronized (PENDING) {
               s = PENDING.poll();
            }

            if (s == null) {
               return;
            }

            localplayer.displayClientMessage(Component.literal("§bнавигатор §8· §7" + s), false);
         }
      }
   }

   static JsonObject readObject(Path path, String human) {
      if (!Files.exists(path)) {
         return null;
      }

      String s;
      try {
         s = Files.readString(path, StandardCharsets.UTF_8);
      } catch (Exception exception) {
         warn(human + ": файл не прочитался", exception);
         tell(human + ": файл не прочитался, беру значения по умолчанию");
         return null;
      }

      if (s.isBlank()) {
         return null;
      }

      try {
         JsonObject jsonobject = JsonParser.parseString(s).getAsJsonObject();
         if (jsonobject != null) {
            return jsonobject;
         }
      } catch (Exception exception1) {
         warn(human + ": json испорчен", exception1);
         tell(human + ": файл испорчен, беру значения по умолчанию" + quarantine(path, human));
         return null;
      }

      warn(human + ": в файле не объект", new IllegalStateException(path.toString()));
      tell(human + ": файл испорчен, беру значения по умолчанию" + quarantine(path, human));
      return null;
   }

   private static String quarantine(Path path, String human) {
      Path pathx = path.resolveSibling(path.getFileName() + "." + LocalDateTime.now().format(STAMP) + ".bad");

      try {
         Files.move(path, pathx, StandardCopyOption.REPLACE_EXISTING);
         note(human + ": копия испорченного файла — " + pathx);
         return " · копия: " + pathx.getFileName();
      } catch (Exception exception) {
         warn(human + ": копию испорченного файла сделать не удалось", exception);
         return "";
      }
   }

   static boolean writeAtomic(Path path, String text, String human) {
      Path pathx = path.resolveSibling(path.getFileName() + ".tmp");

      try {
         Path path1 = path.getParent();
         if (path1 != null) {
            Files.createDirectories(path1);
         }

         Files.writeString(pathx, text, StandardCharsets.UTF_8);

         try {
            Files.move(pathx, path, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException atomicmovenotsupportedexception) {
            Files.move(pathx, path, StandardCopyOption.REPLACE_EXISTING);
         }

         return true;
      } catch (Exception exception1) {
         warn(human + ": файл не записался", exception1);
         tell(human + ": не удалось сохранить файл");

         try {
            Files.deleteIfExists(pathx);
         } catch (Exception exception) {
            warnOnce("tmp:" + path, human + ": временный файл не удалился", exception);
         }

         return false;
      }
   }

   static String str(JsonObject o, String k, String def) {
      if (o != null && o.has(k) && !o.get(k).isJsonNull()) {
         try {
            return o.get(k).getAsString();
         } catch (Exception exception) {
            return def;
         }
      } else {
         return def;
      }
   }

   static int integer(JsonObject o, String k, int def) {
      if (o != null && o.has(k) && !o.get(k).isJsonNull()) {
         try {
            return o.get(k).getAsInt();
         } catch (Exception exception) {
            return def;
         }
      } else {
         return def;
      }
   }

   static double real(JsonObject o, String k, double def) {
      if (o != null && o.has(k) && !o.get(k).isJsonNull()) {
         try {
            return o.get(k).getAsDouble();
         } catch (Exception exception) {
            return def;
         }
      } else {
         return def;
      }
   }

   static boolean flag(JsonObject o, String k, boolean def) {
      if (o != null && o.has(k) && !o.get(k).isJsonNull()) {
         try {
            return o.get(k).getAsBoolean();
         } catch (Exception exception) {
            return def;
         }
      } else {
         return def;
      }
   }
}
