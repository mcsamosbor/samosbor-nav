package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Words {
   private Words() {
   }

   public static String here() {
      return "здесь";
   }

   public static String takeHere() {
      return here();
   }

   public static String goalBanned() {
      return "цель стоит в обходе — сначала сними обход, потом иди";
   }

   public static String keepHint() {
      return "это уже в обходе «насовсем»; снять можно в окне «обход»";
   }

   public static String doors(int n) {
      int i = n % 10;
      int j = n % 100;
      String s = i == 1 && j != 11 ? "дверь" : (i < 2 || i > 4 || j >= 12 && j <= 14 ? "дверей" : "двери");
      return n + " " + s;
   }

   public static String mapFollow() {
      return "карта следом";
   }

   public static String clear() {
      return "сброс";
   }

   public static String skipFloor(boolean banned) {
      return banned ? "снять обход" : "обойти этаж";
   }

   public static String skipBlock(boolean banned) {
      return banned ? "снять обход" : "обойти корпус";
   }

   public static String skipStep() {
      return "обойти проход";
   }

   public static String keep() {
      return "насовсем";
   }

   public static String steps(boolean auto) {
      return auto ? "шаг: сам" : "шаг: вручную";
   }

   public static String guide(boolean on) {
      return on ? "за мной" : "от точки";
   }

   public static String ink(int mode) {
      return switch (mode) {
         case 0 -> "без линии";
         case 1 -> "линия";
         default -> "с подписями";
      };
   }

   public static String inkHint(int mode) {
      return switch (mode) {
         case 0 -> "линия маршрута скрыта; нажми — покажется";
         case 1 -> "линия без подписей; нажми — с подписями этажей";
         default -> "линия с подписями; нажми — спрятать линию";
      };
   }

   public static String guideStatus(boolean on) {
      return guide(on);
   }
}
