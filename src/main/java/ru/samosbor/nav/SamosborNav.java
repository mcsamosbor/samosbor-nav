package ru.samosbor.nav;

import net.fabricmc.api.ModInitializer;

public final class SamosborNav implements ModInitializer {
   public static final String ID = "samosbor-nav";

   @Override
   public void onInitialize() {
      NavSounds.register();
   }
}
