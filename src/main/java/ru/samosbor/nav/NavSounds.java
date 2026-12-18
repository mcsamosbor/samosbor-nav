package ru.samosbor.nav;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class NavSounds {
   public static SoundEvent OPEN;
   public static SoundEvent CLOSE;
   public static SoundEvent CLICK;
   public static SoundEvent TICK;
   public static SoundEvent TOGGLE;
   public static SoundEvent CONFIRM;
   public static SoundEvent ROUTE;
   public static SoundEvent DENY;
   public static SoundEvent PING;
   public static SoundEvent STEP;
   public static SoundEvent SCAN;
   public static SoundEvent TYPE;
   public static SoundEvent GLITCH;
   public static SoundEvent FOCUS;
   public static SoundEvent SELECT;
   public static SoundEvent FLIP;
   public static SoundEvent FLOOR;
   public static SoundEvent PIN;
   public static SoundEvent ARRIVE;
   public static SoundEvent REROUTE;
   private static boolean done;

   private NavSounds() {
   }

   public static void register() {
      if (!done) {
         done = true;

         try {
            OPEN = reg("ui.open");
            CLOSE = reg("ui.close");
            CLICK = reg("ui.click");
            TICK = reg("ui.tick");
            TOGGLE = reg("ui.toggle");
            CONFIRM = reg("ui.confirm");
            ROUTE = reg("ui.route");
            DENY = reg("ui.deny");
            PING = reg("ui.ping");
            STEP = reg("ui.step");
            SCAN = reg("ui.scan");
            TYPE = reg("ui.type");
            GLITCH = reg("ui.glitch");
            FOCUS = reg("ui.focus");
            SELECT = reg("ui.select");
            FLIP = reg("ui.flip");
            FLOOR = reg("ui.floor");
            PIN = reg("ui.pin");
            ARRIVE = reg("ui.arrive");
            REROUTE = reg("ui.reroute");
         } catch (RuntimeException runtimeexception) {
            System.err.println("[samosbor-nav] звуки не зарегистрировались: " + runtimeexception);
         }
      }
   }

   private static SoundEvent reg(String path) {
      Identifier identifier = Identifier.fromNamespaceAndPath("samosbor-nav", path);
      return Registry.register(BuiltInRegistries.SOUND_EVENT, identifier, SoundEvent.createVariableRangeEvent(identifier));
   }
}
