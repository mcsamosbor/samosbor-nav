package ru.samosbor.nav;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class CalibStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<CalibStore.Point> POINTS = new ArrayList<>();
   private static final String HUMAN = "калибровка навигатора";

   private CalibStore() {
   }

   public static List<CalibStore.Point> points() {
      return POINTS;
   }

   public static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("samosbor-nav.json");
   }

   public static void load() {
      JsonObject jsonobject = NavIo.readObject(file(), "калибровка навигатора");
      if (jsonobject != null && jsonobject.has("points")) {
         List<CalibStore.Point> list = new ArrayList<>();
         int i = 0;

         try {
            for (JsonElement jsonelement : jsonobject.getAsJsonArray("points")) {
               if (!jsonelement.isJsonObject()) {
                  i++;
               } else {
                  JsonObject jsonobject1 = jsonelement.getAsJsonObject();
                  String s = NavIo.str(jsonobject1, "block", "");
                  if (!s.isBlank() && jsonobject1.has("x") && jsonobject1.has("y") && jsonobject1.has("z")) {
                     list.add(
                        new CalibStore.Point(
                           s,
                           NavIo.integer(jsonobject1, "floor", 0),
                           NavIo.real(jsonobject1, "x", 0.0),
                           NavIo.real(jsonobject1, "y", 0.0),
                           NavIo.real(jsonobject1, "z", 0.0)
                        )
                     );
                  } else {
                     i++;
                  }
               }
            }
         } catch (Exception exception) {
            NavIo.warn("калибровка навигатора: список точек не разобрался", exception);
            NavIo.tell("калибровка навигатора: список точек не читается, что успел — оставил");
         }

         POINTS.clear();
         POINTS.addAll(list);
         if (i > 0) {
            NavIo.note("калибровка навигатора: пропущено битых точек — " + i);
            NavIo.tell("калибровка навигатора: пропущено битых точек — " + i);
         }
      } else {
         POINTS.clear();
      }
   }

   public static void save() {
      JsonObject jsonobject = new JsonObject();
      JsonArray jsonarray = new JsonArray();

      for (CalibStore.Point calibstore$point : POINTS) {
         JsonObject jsonobject1 = new JsonObject();
         jsonobject1.addProperty("block", calibstore$point.block);
         jsonobject1.addProperty("floor", calibstore$point.floor);
         jsonobject1.addProperty("x", round(calibstore$point.x));
         jsonobject1.addProperty("y", round(calibstore$point.y));
         jsonobject1.addProperty("z", round(calibstore$point.z));
         jsonarray.add(jsonobject1);
      }

      jsonobject.add("points", jsonarray);
      NavIo.writeAtomic(file(), GSON.toJson(jsonobject), "калибровка навигатора");
   }

   public static CalibStore.Point add(String block, int floor, double x, double y, double z) {
      for (int i = 0; i < POINTS.size(); i++) {
         CalibStore.Point calibstore$point = POINTS.get(i);
         if (calibstore$point.block.equalsIgnoreCase(block) && calibstore$point.floor == floor) {
            CalibStore.Point calibstore$point1 = new CalibStore.Point(block, floor, x, y, z);
            POINTS.set(i, calibstore$point1);
            save();
            return calibstore$point1;
         }
      }

      CalibStore.Point calibstore$point2 = new CalibStore.Point(block, floor, x, y, z);
      POINTS.add(calibstore$point2);
      save();
      return calibstore$point2;
   }

   public static void clear() {
      POINTS.clear();
      save();
   }

   public static CalibStore.Guess guess(double x, double y, double z) {
      CalibStore.Point calibstore$point = null;
      double d0 = Double.MAX_VALUE;

      for (CalibStore.Point calibstore$point1 : POINTS) {
         double d1 = calibstore$point1.x - x;
         double d2 = calibstore$point1.z - z;
         double d3 = Math.sqrt(d1 * d1 + d2 * d2);
         if (d3 < d0) {
            d0 = d3;
            calibstore$point = calibstore$point1;
         }
      }

      return calibstore$point == null ? null : new CalibStore.Guess(calibstore$point, d0, y - calibstore$point.y);
   }

   private static double round(double v) {
      return Math.round(v * 10.0) / 10.0;
   }

   @Environment(EnvType.CLIENT)
   public static final class Guess {
      public final CalibStore.Point point;
      public final double distXz;
      public final double distY;

      public Guess(CalibStore.Point point, double distXz, double distY) {
         this.point = point;
         this.distXz = distXz;
         this.distY = distY;
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Point {
      public String block;
      public int floor;
      public double x;
      public double y;
      public double z;

      public Point(String block, int floor, double x, double y, double z) {
         this.block = block;
         this.floor = floor;
         this.x = x;
         this.y = y;
         this.z = z;
      }
   }
}
