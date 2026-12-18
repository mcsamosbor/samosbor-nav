package ru.samosbor.nav;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class RouteState {
   private static final List<RouteState.Step> STEPS = new ArrayList<>();
   private static int index;
   private static int stamp;

   private RouteState() {
   }

   public static boolean hasRoute() {
      return !STEPS.isEmpty();
   }

   public static int stamp() {
      return stamp;
   }

   public static int index() {
      return index;
   }

   public static int size() {
      return STEPS.size();
   }

   public static RouteState.Step current() {
      return STEPS.isEmpty() ? null : STEPS.get(Math.min(index, STEPS.size() - 1));
   }

   public static RouteState.Step action() {
      RouteState.Step routestate$step = current();
      if (routestate$step == null) {
         return null;
      } else if ("arrive".equals(routestate$step.kind)) {
         return routestate$step;
      } else {
         return "start".equals(routestate$step.kind) && size() > 1 ? step(Math.min(index + 1, size() - 1)) : routestate$step;
      }
   }

   public static RouteState.Step step(int i) {
      return i >= 0 && i < STEPS.size() ? STEPS.get(i) : null;
   }

   public static boolean next() {
      if (STEPS.isEmpty()) {
         return false;
      }

      if (index >= STEPS.size() - 1) {
         return false;
      }

      index++;
      return true;
   }

   public static boolean prev() {
      if (!STEPS.isEmpty() && index > 0) {
         index--;
         return true;
      } else {
         return false;
      }
   }

   public static boolean jump(int i) {
      if (!STEPS.isEmpty() && i >= 0 && i < STEPS.size() && i != index) {
         index = i;
         return true;
      } else {
         return false;
      }
   }

   public static void set(List<RouteState.Step> steps) {
      STEPS.clear();
      if (steps != null) {
         for (RouteState.Step routestate$step : steps) {
            if (routestate$step != null) {
               STEPS.add(routestate$step);
            }
         }
      }

      index = 0;
      stamp++;
   }

   public static void clear() {
      boolean flag = !STEPS.isEmpty();
      STEPS.clear();
      index = 0;
      if (flag) {
         stamp++;
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Step {
      public final String title;
      public final String sub;
      public final int fromId;
      public final int fromFloor;
      public final int toId;
      public final int toFloor;
      public final String kind;
      public final String fromPos;
      public final String toPos;

      public Step(String title, String sub, int fromId, int fromFloor, int toId, int toFloor, String kind) {
         this(title, sub, fromId, fromFloor, toId, toFloor, kind, "", "");
      }

      public Step(String title, String sub, int fromId, int fromFloor, int toId, int toFloor, String kind, String fromPos, String toPos) {
         this.title = title;
         this.sub = sub;
         this.fromId = fromId;
         this.fromFloor = fromFloor;
         this.toId = toId;
         this.toFloor = toFloor;
         this.kind = kind;
         this.fromPos = fromPos == null ? "" : fromPos;
         this.toPos = toPos == null ? "" : toPos;
      }

      public static RouteState.Step from(Pathfinder.Step s) {
         return new RouteState.Step(s.title, s.sub, s.fromId, s.fromFloor, s.toId, s.toFloor, s.kind, s.fromPos, s.toPos);
      }
   }
}
