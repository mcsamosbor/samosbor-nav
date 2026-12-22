package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Решает, можно ли верить внутриигровой карте. Иногда она застывает: игрок ушёл на другой этаж, а на карте прежний.
 * Надёжнее всего корпуса, чей этаж уже подтверждён табличкой. Если таких на карте нет, номера должны меняться вместе
 * со слоем игрока. От игры не зависит: проверяется на снимках через tools/CheckTrust.java.
 */
public final class MapTrust {
   /** Чтение карты вместе со слоем, на котором был игрок. */
   public record Reading(List<MapRead.Label> labels, int layer) {
   }

   public interface Signed {
      /** Номер этажа корпуса на этом слое, если слой корпуса подтверждён табличкой, иначе null. */
      Integer floor(MapRead.Label label, int layer);
   }

   private Reading last;
   private boolean lastGood;
   private String stale;

   /** Что не так с картой, или null. */
   public String stale() {
      return this.stale;
   }

   /** Возвращает чтения, которым теперь можно верить: новое, а иногда и предыдущее, которое оно подтвердило. */
   public List<Reading> add(Reading now, Signed signed) {
      int good = 0;
      MapRead.Label wrong = null;
      Integer real = null;

      for (MapRead.Label l : now.labels()) {
         Integer floor = l.floors().isEmpty() ? null : signed.floor(l, now.layer());
         if (floor != null) {
            if (l.floors().contains(floor)) {
               good++;
            } else if (wrong == null) {
               wrong = l;
               real = floor;
            }
         }
      }

      List<Reading> out = new ArrayList<>();
      this.stale = null;
      if (wrong != null) {
         this.stale = "отстала: на ней " + wrong.name() + " эт. " + wrong.floors().getFirst() + ", а здесь эт. " + real;
         this.lastGood = false;
      } else if (good > 0) {
         out.add(now);
         this.lastGood = true;
      } else {
         int moved = this.last == null ? 0 : moved(this.last, now);
         boolean sameLayer = this.last != null && this.last.layer() == now.layer();
         if (moved > 0) {
            // Картинка обновилась: вместе со слоем игрока или прямо у него в руках.
            if (!sameLayer && !this.lastGood) {
               out.add(this.last);
            }

            out.add(now);
            this.lastGood = true;
         } else if (moved == 0 && sameLayer && this.lastGood) {
            out.add(now);
         } else {
            this.lastGood = false;
         }
      }

      this.last = now;
      return out;
   }

   /**
    * Сдвинулись ли номера так, как сдвинулся игрок: больше нуля — да, меньше — нет, ноль — сравнить не с чем.
    * Если слой тот же, а номера другие, карта только что обновилась.
    */
   private static int moved(Reading a, Reading b) {
      Map<String, Integer> old = new HashMap<>();
      a.labels().stream().filter(l -> l.floors().size() == 1).forEach(l -> old.put(l.name() + l.col() + ":" + l.row(), l.floors().getFirst()));
      int step = b.layer() - a.layer();
      int votes = 0;

      for (MapRead.Label l : b.labels()) {
         Integer before = old.get(l.name() + l.col() + ":" + l.row());
         if (before != null && l.floors().size() == 1) {
            int shift = l.floors().getFirst() - before;
            if (step == 0) {
               votes += shift == 0 ? 0 : 1;
            } else {
               votes += shift == step ? 1 : -1;
            }
         }
      }

      return votes;
   }
}
