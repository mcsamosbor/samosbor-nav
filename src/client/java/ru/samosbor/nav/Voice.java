package ru.samosbor.nav;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class Voice {
   static final Voice ALICE = new Voice("alice", "алиса", "a8c977dc83f6470ab9e1956cac24d000", "Алиса. Навигатор готов.");
   static final Voice SUNBOY = new Voice("sunboy", "санбой", "921c1d2f483e45f4a49be00e24244e7f", "Санбой на связи. Куда идём.");
   static final Voice[] ALL = new Voice[]{ALICE, SUNBOY};
   final String id;
   final String label;
   final String fishId;
   final String hello;

   private Voice(String id, String label, String fishId, String hello) {
      this.id = id;
      this.label = label;
      this.fishId = fishId;
      this.hello = hello;
   }

   static Voice get() {
      return of(GridConfig.ttsVoice);
   }

   static Voice of(String id) {
      Voice voice = find(id);
      return voice == null ? ALICE : voice;
   }

   static Voice find(String id) {
      if (id == null) {
         return null;
      }

      String s = id.trim().toLowerCase(Locale.ROOT);
      if (s.isEmpty()) {
         return null;
      }

      for (Voice voice : ALL) {
         if (voice.id.equals(s) || voice.label.equals(s)) {
            return voice;
         }
      }

      return null;
   }

   static Voice next() {
      Voice voice = get();
      int i = 0;

      for (int j = 0; j < ALL.length; j++) {
         if (ALL[j].id.equals(voice.id)) {
            i = j;
            break;
         }
      }

      Voice voice1 = ALL[(i + 1) % ALL.length];
      GridConfig.ttsVoice = voice1.id;
      GridConfig.save();
      return voice1;
   }

   String label() {
      return this.label;
   }

   String listen() {
      return this == SUNBOY ? "Слушаю, братан." : "Слушаю.";
   }

   String cancel() {
      return this == SUNBOY ? "Путь сброшен. Так решено." : "Маршрут сброшен.";
   }

   String arrived() {
      return this == SUNBOY ? "Пришли. Мы у цели." : "Мы у цели.";
   }
}
