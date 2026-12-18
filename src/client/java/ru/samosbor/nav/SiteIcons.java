package ru.samosbor.nav;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

@Environment(EnvType.CLIENT)
public final class SiteIcons {
   public static final int HERE = -12727186;
   public static final int ELSE = -1;
   private static final Set<String> KNOWN = Set.of(
      "stairs",
      "elevator",
      "ladder",
      "cleaner",
      "liquidator",
      "repairman",
      "plumber",
      "hospital",
      "theatre",
      "party",
      "safe",
      "generator",
      "board",
      "mail",
      "gym",
      "laundry",
      "postal",
      "shower",
      "toilet",
      "warehouse",
      "gallery",
      "overview",
      "racing",
      "hockey",
      "spleef",
      "pool",
      "shop",
      "roof",
      "flood",
      "balcony",
      "circle_up",
      "circle_down"
   );
   private static final Map<String, Identifier> IDS = new HashMap<>();

   private SiteIcons() {
   }

   public static boolean has(String name) {
      return name != null && KNOWN.contains(name);
   }

   public static String place(String type) {
      if (type == null || type.isEmpty()) {
         return null;
      } else if ("mail".equals(type)) {
         return "mail";
      } else {
         return KNOWN.contains(type) ? type : null;
      }
   }

   public static void draw(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
      blit(g, name, x, y, size, color, size >= 18);
   }

   public static void draw(GuiGraphicsExtractor g, String name, int x, int y, int size, int color, boolean outline) {
      blit(g, name, x, y, size, color, outline);
   }

   public static void pin(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
      blit(g, name, x, y, size, color, size >= 5);
   }

   private static void blit(GuiGraphicsExtractor g, String name, int x, int y, int size, int color, boolean outline) {
      if (has(name) && size >= 4) {
         Identifier identifier = IDS.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("samosbor-nav", "icons/" + n));
         if (outline) {
            int i = -16777216;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, identifier, x - 1, y, size, size, i);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, identifier, x + 1, y, size, size, i);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, identifier, x, y - 1, size, size, i);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, identifier, x, y + 1, size, size, i);
         }

         g.blitSprite(RenderPipelines.GUI_TEXTURED, identifier, x, y, size, size, color);
      }
   }
}
