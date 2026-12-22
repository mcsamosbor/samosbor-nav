import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import ru.samosbor.nav.MapRead;

/** Чтение внутриигровых карт из снимков: java -cp <classes>;<gson.jar> tools/CheckMap.java <файлы>. */
public class CheckMap {
   public static void main(String[] a) throws Exception {
      PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
      for (String f : a) {
         JsonObject o = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(Path.of(f))), StandardCharsets.UTF_8)).getAsJsonObject();
         if (!o.has("item_map") || !o.getAsJsonObject("item_map").get("in_hand").getAsBoolean()) continue;
         JsonObject m = o.getAsJsonObject("item_map");
         JsonArray at = null;
         for (JsonElement e : m.getAsJsonArray("marks")) if (e.getAsJsonObject().get("sprite").getAsString().equals("minecraft:player")) at = e.getAsJsonObject().getAsJsonArray("at");
         if (at == null) continue;
         JsonArray p = o.getAsJsonArray("player");
         int g = o.get("map").getAsString().equals("pve") ? 17 : -16;
         var labels = MapRead.read(Base64.getDecoder().decode(m.get("colors").getAsString()), p.get(0).getAsDouble() - at.get(0).getAsDouble() / 2 - 64, p.get(2).getAsDouble() - at.get(1).getAsDouble() / 2 - 64, g, g);
         int layer = o.getAsJsonObject("place").get("layer").getAsInt();
         StringBuilder s = new StringBuilder("слой " + layer + " y " + p.get(1).getAsDouble() + ":");
         for (var l : labels) s.append("  ").append(l.name()).append(" ").append(l.floors()).append(" (").append(l.col()).append(",").append(l.row()).append(l.wide() ? " гор" : " верт").append(l.solid() ? ")" : " пункт)").append(l.floors().size() == 1 ? " слой " + (layer - l.floors().get(0)) : "");
         out.println(s);
      }
   }
}
