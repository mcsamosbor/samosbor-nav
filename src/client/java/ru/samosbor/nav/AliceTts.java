package ru.samosbor.nav;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.FloatControl.Type;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

@Environment(EnvType.CLIENT)
final class AliceTts {
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread thread = new Thread(r, "samosbor-alice");
      thread.setDaemon(true);
      return thread;
   });
   private static final int PHRASE_MAX = 280;
   private static final int CACHE_KEEP = 80;
   private static final int RATE_DEF = 48000;
   private static final int RATE_MIN = 8000;
   private static final int RATE_MAX = 192000;
   private static final long REPEAT_HOLD_MS = 1200L;
   private static final AtomicInteger GEN = new AtomicInteger();
   private static final AtomicBoolean TALKING = new AtomicBoolean();
   private static volatile SourceDataLine line;
   private static volatile boolean warned;
   private static volatile String lastPhrase = "";
   private static volatile long lastPhraseAt;

   private AliceTts() {
   }

   static void clearWarn() {
      warned = false;
   }

   static boolean busy() {
      return TALKING.get();
   }

   static void stop() {
      TALKING.set(false);
      GEN.incrementAndGet();
      lastPhrase = "";
      lastPhraseAt = 0L;
      closeLine(swapLine(null));
   }

   static void speak(String text) {
      speak(text, false);
   }

   static void speak(String text, boolean force) {
      if (text != null && !text.isBlank() && GridConfig.ttsOn) {
         String s = text.replaceAll("\\s+", " ").trim();
         if (s.length() > 280) {
            s = s.substring(0, 280);
         }

         long i = System.currentTimeMillis();
         if (force || !s.equals(lastPhrase) || !TALKING.get() && i - lastPhraseAt >= 1200L) {
            lastPhrase = s;
            lastPhraseAt = i;
            int j = GEN.incrementAndGet();
            TALKING.set(true);
            closeLine(swapLine(null));
            String s1 = s;
            POOL.execute(() -> {
               try {
                  if (j != GEN.get()) {
                     return;
                  }

                  AliceTts.Clip alicetts$clip = fetch(s1, j);
                  if (j != GEN.get()) {
                     return;
                  }

                  if (alicetts$clip != null) {
                     play(alicetts$clip, j);
                     warned = false;
                     return;
                  }

                  failOnce(FishAlice.lastError());
               } catch (AliceTts.Bad alicetts$bad) {
                  NavIo.warn("озвучка: " + alicetts$bad.getMessage(), alicetts$bad);
                  failOnce(alicetts$bad.getMessage());
                  return;
               } catch (Exception exception) {
                  NavIo.warn("озвучка сорвалась", exception);
                  failOnce("голос не заговорил, подробности в логе");
                  return;
               } finally {
                  if (j == GEN.get()) {
                     TALKING.set(false);
                  }
               }
            });
         }
      }
   }

   private static AliceTts.Clip fetch(String say, int gen) throws Exception {
      Path path = cacheFile(Voice.get().id + "-fish", say);
      if (Files.exists(path) && Files.size(path) > 64L) {
         try {
            return decode(Files.readAllBytes(path));
         } catch (Exception exception) {
            NavIo.warn("озвучка: кэш повреждён, качаю заново (" + path.getFileName() + ")", exception);
            Files.deleteIfExists(path);
         }
      }

      if (gen != GEN.get()) {
         return null;
      }

      byte[] abyte = FishAlice.speak(say);
      if (abyte == null) {
         return null;
      }

      store(path, abyte);
      return decode(abyte);
   }

   private static void store(Path cache, byte[] raw) {
      try {
         Files.createDirectories(cache.getParent());
         Files.write(cache, raw);
         trimCache(cache.getParent());
      } catch (Exception exception) {
         NavIo.warnOnce("tts-cache-write", "озвучка: фраза не записалась в кэш", exception);
      }
   }

   private static AliceTts.Clip decode(byte[] raw) throws Exception {
      return raw.length > 12 && raw[0] == 82 && raw[1] == 73 && raw[2] == 70 && raw[3] == 70 ? wav(raw) : mp3(raw);
   }

   private static AliceTts.Clip mp3(byte[] raw) throws Exception {
      Bitstream bitstream = new Bitstream(new ByteArrayInputStream(raw));
      Decoder decoder = new Decoder();
      ByteArrayOutputStream bytearrayoutputstream = new ByteArrayOutputStream();
      int i = 44100;
      int j = 1;

      Header header;
      while ((header = bitstream.readFrame()) != null) {
         SampleBuffer samplebuffer = (SampleBuffer)decoder.decodeFrame(header, bitstream);
         i = samplebuffer.getSampleFrequency();
         j = samplebuffer.getChannelCount();
         short[] ashort = samplebuffer.getBuffer();
         int k = samplebuffer.getBufferLength();

         for (int l = 0; l < k; l++) {
            short short1 = ashort[l];
            bytearrayoutputstream.write(short1 & 255);
            bytearrayoutputstream.write(short1 >> 8 & 0xFF);
         }

         bitstream.closeFrame();
      }

      return clip(i, j, bytearrayoutputstream.toByteArray());
   }

   private static AliceTts.Clip wav(byte[] raw) throws AliceTts.Bad {
      int i = 48000;
      int j = 1;
      int k = 16;
      int l = -1;
      int i1 = -1;
      int j1 = 12;

      while (j1 + 8 <= raw.length) {
         int k1 = le32(raw, j1 + 4);
         int l1 = j1 + 8;
         if (k1 < 0 || k1 > raw.length - l1) {
            k1 = raw.length - l1;
         }

         if (tag(raw, j1, "fmt ") && k1 >= 16) {
            j = le16(raw, l1 + 2);
            i = le32(raw, l1 + 4);
            k = le16(raw, l1 + 14);
         } else if (tag(raw, j1, "data")) {
            l = l1;
            i1 = k1;
            break;
         }

         j1 = l1 + k1 + (k1 & 1);
      }

      if (k != 16) {
         throw new AliceTts.Bad("сервис отдал wav на " + k + " бит, играем только 16");
      }

      if (l < 0) {
         if (raw.length <= 44) {
            throw new AliceTts.Bad("в ответе нет звука");
         }

         l = 44;
         i1 = raw.length - 44;
         NavIo.noteOnce("wav-no-data", "озвучка: в wav не нашёлся чанк data, читаю звук с 44-го байта");
      }

      byte[] abyte = new byte[Math.max(0, i1)];
      System.arraycopy(raw, l, abyte, 0, abyte.length);
      return clip(i, j, abyte);
   }

   private static AliceTts.Clip clip(int rate, int ch, byte[] pcm) {
      int i = rate >= 8000 && rate <= 192000 ? rate : 48000;
      if (i != rate) {
         NavIo.noteOnce("wav-rate", "озвучка: частота " + rate + " Гц выглядит мусором, беру 48000");
      }

      return new AliceTts.Clip(i, Math.max(1, Math.min(2, ch)), pcm);
   }

   private static boolean tag(byte[] raw, int at, String name) {
      for (int i = 0; i < 4; i++) {
         if (at + i >= raw.length || raw[at + i] != (byte)name.charAt(i)) {
            return false;
         }
      }

      return true;
   }

   private static int le16(byte[] raw, int at) {
      return at + 1 < raw.length ? raw[at] & 0xFF | (raw[at + 1] & 0xFF) << 8 : 0;
   }

   private static int le32(byte[] raw, int at) {
      return at + 3 < raw.length ? raw[at] & 0xFF | (raw[at + 1] & 0xFF) << 8 | (raw[at + 2] & 0xFF) << 16 | (raw[at + 3] & 0xFF) << 24 : 0;
   }

   private static void play(AliceTts.Clip clip, int gen) throws Exception {
      float f = volume();
      if (!(f < 0.02F) && clip.pcm.length != 0) {
         AudioFormat audioformat = new AudioFormat(clip.rate, 16, clip.ch, true, false);

         SourceDataLine sourcedataline;
         try {
            sourcedataline = AudioSystem.getSourceDataLine(audioformat);
            sourcedataline.open(audioformat);
         } catch (LineUnavailableException | IllegalArgumentException exception) {
            throw new AliceTts.Bad("звуковая карта не приняла " + clip.rate + " Гц · " + exception.getClass().getSimpleName());
         }

         try {
            if (sourcedataline.isControlSupported(Type.MASTER_GAIN)) {
               FloatControl floatcontrol = (FloatControl)sourcedataline.getControl(Type.MASTER_GAIN);
               float f1 = (float)(20.0 * Math.log10(Math.max(0.02, f)));
               floatcontrol.setValue(Math.max(floatcontrol.getMinimum(), Math.min(floatcontrol.getMaximum(), f1)));
            }

            line = sourcedataline;
            sourcedataline.start();
            byte[] abyte = clip.pcm;
            int k = 0;

            while (k < abyte.length && gen == GEN.get()) {
               int i = Math.min(4096, abyte.length - k);
               int j = sourcedataline.write(abyte, k, i);
               if (j <= 0) {
                  break;
               }

               k += j;
            }

            if (gen == GEN.get()) {
               sourcedataline.drain();
            }
         } finally {
            if (line == sourcedataline) {
               line = null;
            }

            closeLine(sourcedataline);
         }
      }
   }

   private static synchronized SourceDataLine swapLine(SourceDataLine next) {
      SourceDataLine sourcedataline = line;
      line = next;
      return sourcedataline;
   }

   private static void closeLine(SourceDataLine l) {
      if (l != null) {
         try {
            l.stop();
            l.flush();
         } catch (Exception exception1) {
            NavIo.warnOnce("tts-line-stop", "озвучка: звуковой канал не остановился", exception1);
         }

         try {
            l.close();
         } catch (Exception exception) {
            NavIo.warnOnce("tts-line-close", "озвучка: звуковой канал не закрылся", exception);
         }
      }
   }

   private static float volume() {
      Minecraft minecraft = Minecraft.getInstance();
      float f = 1.0F;
      if (minecraft != null && minecraft.options != null) {
         f = minecraft.options.getSoundSourceVolume(SoundSource.MASTER);
      }

      return Math.max(0.0F, Math.min(1.0F, f * GridConfig.ttsVol));
   }

   private static Path cacheFile(String voice, String text) throws Exception {
      MessageDigest messagedigest = MessageDigest.getInstance("SHA-1");
      byte[] abyte = messagedigest.digest((voice + "\n" + text).getBytes(StandardCharsets.UTF_8));
      StringBuilder stringbuilder = new StringBuilder();

      for (int i = 0; i < 10; i++) {
         stringbuilder.append(String.format(Locale.ROOT, "%02x", abyte[i]));
      }

      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav-tts").resolve(stringbuilder + ".bin");
   }

   private static void trimCache(Path dir) {
      try {
         label68: {
            try (DirectoryStream<Path> directorystream = Files.newDirectoryStream(dir, "*.bin")) {
               ArrayList<Path> arraylist = new ArrayList<>();

               for (Path path : directorystream) {
                  arraylist.add(path);
               }

               if (arraylist.size() > 80) {
                  arraylist.sort((a, b) -> {
                     try {
                        return Files.getLastModifiedTime(a).compareTo(Files.getLastModifiedTime(b));
                     } catch (Exception exception1) {
                        NavIo.warnOnce("tts-cache-time", "озвучка: не читается дата файла кэша", exception1);
                        return 0;
                     }
                  });

                  for (int i = 0; i < arraylist.size() - 80; i++) {
                     Files.deleteIfExists(arraylist.get(i));
                  }
                  break label68;
               }
            }

            return;
         }
      } catch (Exception exception) {
         NavIo.warnOnce("tts-cache-trim", "озвучка: кэш не почистился", exception);
      }
   }

   private static void failOnce(String text) {
      if (!warned) {
         warned = true;
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft == null) {
            NavIo.note("озвучка: " + text);
         } else {
            minecraft.execute(() -> {
               LocalPlayer localplayer = minecraft.player;
               if (localplayer != null) {
                  localplayer.displayClientMessage(Component.literal("§bнавигатор §8· §7" + text), false);
               } else {
                  NavIo.note("озвучка: " + text);
               }
            });
         }
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Bad extends Exception {
      Bad(String message) {
         super(message);
      }
   }

   @Environment(EnvType.CLIENT)
   private record Clip(int rate, int ch, byte[] pcm) {
   }
}
