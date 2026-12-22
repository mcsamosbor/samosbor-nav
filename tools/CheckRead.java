import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import ru.samosbor.nav.FloorRead;

/** Прогон распознавания мода на снимках: java -cp <classes>;<gson.jar> tools/CheckRead.java <id=x,y,направление;...> <файлы>. */
public class CheckRead {
   public static void main(String[] a) throws Exception {
      Map<Integer, String[]> blocks = new HashMap<>();
      for (String s : a[0].split(";")) { String[] p = s.split("="); blocks.put(Integer.parseInt(p[0]), p[1].split(",")); }
      PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
      for (String f : Arrays.copyOfRange(a, 1, a.length)) {
         JsonObject o = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(Path.of(f))), StandardCharsets.UTF_8)).getAsJsonObject();
         JsonArray from = o.getAsJsonArray("from"), size = o.getAsJsonArray("size"), runs = o.getAsJsonArray("runs"), pal = o.getAsJsonArray("palette");
         byte[] kinds = new byte[pal.size()];
         for (int i = 1; i < kinds.length; i++) kinds[i] = FloorRead.classify(pal.get(i).getAsString());
         int dx = size.get(0).getAsInt(), dy = size.get(1).getAsInt(), dz = size.get(2).getAsInt(), at = 0;
         byte[] cells = new byte[dx * dy * dz];
         for (int i = 0; i < runs.size(); i += 2) { int n = runs.get(i + 1).getAsInt(); Arrays.fill(cells, at, at + n, kinds[runs.get(i).getAsInt()]); at += n; }
         List<FloorRead.Sign> signs = new ArrayList<>();
         for (JsonElement e : o.getAsJsonArray("signs")) { JsonArray p = e.getAsJsonObject().getAsJsonArray("pos"); StringBuilder t = new StringBuilder(); e.getAsJsonObject().getAsJsonArray("text").forEach(x -> t.append(x.getAsString())); signs.add(new FloorRead.Sign(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt(), t.toString())); }
         JsonObject place = o.getAsJsonObject("place");
         String[] b = blocks.get(place.get("id").getAsInt());
         boolean pve = "pve".equals(o.get("map").getAsString());
         int x0 = (pve ? 17 : -16) + Integer.parseInt(b[0]) * 33, z0 = (pve ? 17 : -16) - (Integer.parseInt(b[1]) + 1) * 33;
         var r = FloorRead.read(new FloorRead.Grid(from.get(0).getAsInt(), from.get(1).getAsInt(), from.get(2).getAsInt(), dx, dy, dz, cells), b[2], x0, z0, from.get(1).getAsInt() + 1, signs);
         out.println(place.get("name").getAsString() + " " + place.get("floor").getAsString() + " " + r.exits().values().toString().toLowerCase().replace("wall", "closed") + " L" + r.leftFree() + " R" + r.rightFree() + (r.special() ? " special" : "") + " | " + (r.turned() ? "ПОВЁРНУТ" : "лестн " + (r.leftStairs() ? "L" : "") + (r.rightStairs() ? "R" : "")) + (r.posts().isEmpty() ? "" : " ПОСТЫ " + r.posts()) + (r.ramp() == 0 ? "" : " ЛЕСТНИЦА ПОСРЕДИ " + r.ramp()) + " | лифт " + (r.leftLift() ? "L" : "") + (r.rightLift() ? "R" : "") + " табл " + r.signFloor() + " " + r.signName());
      }
   }
}
