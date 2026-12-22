import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import ru.samosbor.nav.*;

/** Отсев застывших карт: java -cp <classes>;<gson.jar> tools/CheckTrust.java <корпус=x,y,слой;...> <файлы по времени>. */
public class CheckTrust {
   public static void main(String[] a) throws Exception {
      PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
      Map<String, int[]> known = new HashMap<>();
      for (String s : a[0].split(";")) if (s.contains("=")) known.put(s.split("=")[0], Arrays.stream(s.split("=")[1].split(",")).mapToInt(Integer::parseInt).toArray());
      MapTrust trust = new MapTrust();
      Map<String, TreeMap<Integer, Integer>> seen = new TreeMap<>();
      int good = 0, all = 0;
      for (String f : Arrays.copyOfRange(a, 1, a.length)) {
         JsonObject o = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(Path.of(f))), StandardCharsets.UTF_8)).getAsJsonObject();
         if (!o.has("item_map") || !o.getAsJsonObject("item_map").get("in_hand").getAsBoolean()) continue;
         JsonObject m = o.getAsJsonObject("item_map");
         JsonArray at = null, p = o.getAsJsonArray("player");
         for (JsonElement e : m.getAsJsonArray("marks")) if (e.getAsJsonObject().get("sprite").getAsString().equals("minecraft:player")) at = e.getAsJsonObject().getAsJsonArray("at");
         int layer = o.getAsJsonObject("place").get("layer").getAsInt(), g = o.get("map").getAsString().equals("pve") ? 17 : -16;
         if (at == null || p.get(1).getAsDouble() - (33 + (layer + (g == 17 ? 4 : 5)) * 8) >= 2.5) continue;
         var labels = MapRead.read(Base64.getDecoder().decode(m.get("colors").getAsString()), p.get(0).getAsDouble() - at.get(0).getAsDouble() / 2 - 64, p.get(2).getAsDouble() - at.get(1).getAsDouble() / 2 - 64, g, g);
         var ok = trust.add(new MapTrust.Reading(labels, layer), (l, n) -> { int[] k = known.get(l.name()); return k != null && k[0] == l.col() && k[1] == l.row() ? n - k[2] : null; });
         all++;
         good += ok.size();
         for (var r : ok) for (var l : r.labels()) if (l.floors().size() == 1) seen.computeIfAbsent(l.name() + " " + l.col() + "," + l.row(), x -> new TreeMap<>()).put(r.layer(), l.floors().get(0));
         if (ok.size() != 1 || trust.stale() != null) out.println(o.get("time").getAsString().substring(11, 19) + " слой " + layer + " принято " + ok.size() + " " + (trust.stale() == null ? "(сравнить не с чем)" : trust.stale()));
      }
      out.println("карт " + all + ", принято " + good);
      seen.forEach((n, t) -> out.println("  " + n + " слой " + t.entrySet().stream().mapToInt(e -> e.getKey() - e.getValue()).min().getAsInt() + (t.entrySet().stream().mapToInt(e -> e.getKey() - e.getValue()).distinct().count() > 1 ? "  разный сдвиг " + t : "") + " (слоёв " + t.size() + ")"));
   }
}
