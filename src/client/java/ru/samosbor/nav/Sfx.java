package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

@Environment(EnvType.CLIENT)
public final class Sfx {
   private static final long HOVER_GAP = 90L;
   private static long lastHover;
   private static long lastAny;

   private Sfx() {
   }

   public static void open() {
      play(NavSounds.OPEN, 1.0F, 0.58F);
   }

   public static void close() {
      play(NavSounds.CLOSE, 1.0F, 0.5F);
   }

   public static void click() {
      play(NavSounds.CLICK, rnd(0.03F), 0.46F);
   }

   public static void toggle(boolean on) {
      play(NavSounds.TOGGLE, on ? 1.04F : 0.96F, 0.44F);
   }

   public static void confirm() {
      play(NavSounds.CONFIRM, 1.0F, 0.5F);
   }

   public static void route() {
      play(NavSounds.ROUTE, 1.0F, 0.52F);
   }

   public static void deny() {
      play(NavSounds.DENY, 1.0F, 0.42F);
   }

   public static void ping() {
      play(NavSounds.PING, 1.0F, 0.42F);
   }

   public static void step() {
      play(NavSounds.STEP, rnd(0.04F), 0.38F);
   }

   public static void scan() {
      play(NavSounds.SCAN, 1.0F, 0.26F);
   }

   public static void glitch() {
      play(NavSounds.GLITCH, rnd(0.08F), 0.2F);
   }

   public static void focus() {
      play(NavSounds.FOCUS, rnd(0.03F), 0.36F);
   }

   public static void select() {
      play(NavSounds.SELECT, rnd(0.03F), 0.5F);
   }

   public static void flip() {
      play(NavSounds.FLIP, rnd(0.05F), 0.42F);
   }

   public static void floor(int dir) {
      play(NavSounds.FLOOR, dir >= 0 ? 1.04F : 0.96F, 0.4F);
   }

   public static void pin() {
      play(NavSounds.PIN, 1.0F, 0.52F);
   }

   public static void arrive() {
      play(NavSounds.ARRIVE, 1.0F, 0.56F);
   }

   public static void reroute() {
      play(NavSounds.REROUTE, 1.0F, 0.42F);
   }

   public static void type() {
      play(NavSounds.TYPE, rnd(0.06F), 0.22F);
   }

   public static void hover() {
      long i = System.currentTimeMillis();
      if (i - lastHover >= 90L) {
         lastHover = i;
         play(NavSounds.TICK, rnd(0.06F), 0.22F);
      }
   }

   public static void scroll(int dir) {
      play(NavSounds.TICK, dir > 0 ? 1.12F : 0.9F, 0.32F);
   }

   private static float rnd(float spread) {
      return 1.0F + (float)((Math.random() - 0.5) * 2.0 * spread);
   }

   public static void play(SoundEvent event, float pitch, float volume) {
      if (event != null && GridConfig.sfxOn) {
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft != null && minecraft.getSoundManager() != null) {
            long i = System.currentTimeMillis();
            if (i != lastAny || event == NavSounds.TICK) {
               lastAny = i;
               float f = volume * GridConfig.sfxVol;
               if (!(f <= 0.001F)) {
                  minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, f));
               }
            }
         }
      }
   }
}
