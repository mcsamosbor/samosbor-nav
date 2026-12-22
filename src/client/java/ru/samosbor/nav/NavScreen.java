package ru.samosbor.nav;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
public class NavScreen extends Screen {
   private static final int TOP_H = 46;
   private static final int BOT_H = 44;
   private static final int LAD_X = 8;
   private static final int LAD_W = 38;
   private static final int TL_W = 226;
   private static final int CONN_W = 18;
   private static final int FIELD_H = 24;
   private static final int FIELD_Y = 11;
   private static final int IN = 8;
   private static final int WELL_PAD = 8;
   private static final int BOX_H = 8;
   private static final int PILL_W = 52;
   private static boolean stepAuto = true;
   private static int routeInk = 2;
   private static int routeInkPrev = 2;
   private static boolean legend;
   private static boolean introShown;
   private int helpPage;
   private int helpScroll;
   private int helpOver;
   private int tour = -1;
   private boolean pinDlg;
   private boolean pinPick;
   private EditBox pinName;
   private int pinBlock = -1;
   private int pinFloor;
   private String pinDraft = "";
   private String pinWhere = "";
   private String pinEditId;
   private boolean bans;
   private boolean banKeep;
   private boolean lookDlg;
   private String lookType;
   private int lookScroll;
   private final List<NavScreen.LookAt> lookHits = new ArrayList<>();
   private EditBox fromBox;
   private EditBox toBox;
   private EditBox x0Box;
   private EditBox z0Box;
   private EditBox cellBox;
   private EditBox cellZBox;
   private EditBox fishKeyBox;
   private boolean settings;
   private boolean mute = true;
   private boolean centered;
   private long openedAt;
   private String open;
   private int listScroll;
   private int listVis = 1;
   private int listSel;
   private int tileScroll;
   private int tileOver;
   private int banScroll;
   private int banOver;
   /** Верх и низ прокручиваемой области: то, что за краем, не нажимается. */
   private int[] zoneClip;
   private final List<NavScreen.Row> rows = new ArrayList<>();
   private boolean typedSince;
   private int layer;
   private double mapX;
   private double mapY;
   private double zoom = 32.0;
   private boolean dragging;
   private double lastMx;
   private double lastMy;
   private int inspectId = -1;
   private int inspectSlot;
   private int pingId = -1;
   private long pingUntil;
   private long pickFlashUntil;
   private float cabinY = -1.0F;
   private int lastGlitchLayer = Integer.MIN_VALUE;
   private long glitchUntil;
   private long floorSoundAt;
   private int railLo = Integer.MIN_VALUE;
   private int railHi;
   private int routeScroll;
   private boolean routeSnap = true;
   private int routeVis = 1;
   private int viewStep = -1;
   private int lastFocus = -1;
   private int altHover = -1;
   private Pathfinder.Packed lastRoute;
   private final List<NavScreen.Hot> hots = new ArrayList<>();
   private String hoverId = "";
   private String lastHoverId = "";
   private int paintMx;
   private int paintMy;
   private long lastFrameAt;
   private float frameDt = 1.0F;
   private String pressId = "";
   private long pressUntil;
   private long hoverSince;
   private String statusShown = "";
   private long statusAt;
   private float gaugeK;
   private long routeFlashUntil;
   private double[] gridBounds;
   private static final int[] GRID_DX = new int[]{0, 66, 132, 194};
   private static final int[] GRID_BW = new int[]{60, 60, 56, 56};
   private static final String[] GRID_CAP = new String[]{"сдвиг x", "сдвиг z", "клетка x", "клетка z"};
   private boolean crashed;
   /** Товары торгоматов в поиске. */
   private static final int SHOP_COL = -8399958;
   /** Фиолетовый, как слизь. */
   private static final int SLIME_COL = -5208629;
   private static final int SET_AVOID = 0;
   private static final int SET_ELEV = 1;
   private static final int SET_SOUND = 2;
   private static final int SET_KEY = 3;
   private static final int SET_HUD = 4;
   private static final int SET_GRID = 5;
   private String hoverHint;
   private Help.Page[] bookCache;
   private String bookKeys;

   public NavScreen() {
      super(Component.literal("Навигатор"));
   }

   /**
    * Масштаб окна навигатора. Вёрстке просторно от 640×400 и хватает 500×340, а при масштабе игры «авто»
    * остаётся меньше: на Full HD это 4, то есть 480×270. Поэтому окно само берёт масштаб помельче, но не крупнее игрового.
    */
   static int fitScale(int w, int h, int scale) {
      for (int i = scale; i > 2; i--) {
         if (w / i >= 640 && h / i >= 400) {
            return i;
         }
      }

      return scale >= 2 && w / 2 >= 500 && h / 2 >= 340 ? 2 : 1;
   }

   private int gameScale() {
      return this.minecraft.getWindow().calculateScale(this.minecraft.options.guiScale().get(), this.minecraft.isEnforceUnicode());
   }

   private void applyScale() {
      Window window = this.minecraft.getWindow();
      window.setGuiScale(fitScale(window.getWidth(), window.getHeight(), this.gameScale()));
   }

   /** Вызывается до init, поэтому экран сразу получает размеры в своём масштабе. */
   @Override
   public void added() {
      super.added();
      this.applyScale();
   }

   @Override
   public void removed() {
      super.removed();
      this.minecraft.getWindow().setGuiScale(this.gameScale());
   }

   /** При смене размера окна игра снова ставит свой масштаб. */
   @Override
   public void resize(int w, int h) {
      this.applyScale();
      super.resize(this.minecraft.getWindow().getGuiScaledWidth(), this.minecraft.getWindow().getGuiScaledHeight());
   }

   @Override
   protected void init() {
      if (this.openedAt == 0L) {
         this.openedAt = System.currentTimeMillis();
         Sfx.open();
      }

      String s = this.fromBox == null ? null : this.fromBox.getValue();
      String s1 = this.toBox == null ? null : this.toBox.getValue();
      if (this.settings) {
         this.initSettings();
      } else if (this.pinDlg) {
         this.fromBox = this.toBox = null;
         this.initPinBox();
      } else {
         this.initFields();
         if (this.typedSince && "from".equals(this.open) && s != null) {
            this.setFrom(s);
         }

         if (this.typedSince && "to".equals(this.open) && s1 != null) {
            this.setTo(s1);
         }
      }

      if (this.minecraft != null && this.minecraft.player != null && !this.centered) {
         this.layer = WorldGuess.worldLayer(this.minecraft.player.getY());
      }

      if (!this.pinDlg && (RouteFollow.enabled || NavApp.fromId < 0)) {
         this.takeHere();
      }

      MapData.ensure(ok -> {
         if (ok && !this.centered && this.minecraft != null && this.minecraft.gui.screen() == this) {
            this.centered = true;
            this.centerMap();
         }
      });
   }

   private int boxX(int[] f) {
      return f[0] + 8 + 12;
   }

   private int boxY(int[] f) {
      return f[1] + (f[3] - 8) / 2;
   }

   private int boxW(int[] f, boolean from) {
      return Math.max(8, f[2] - 52 - 16 - 14 - (from ? 0 : 14));
   }

   private void initFields() {
      this.x0Box = this.z0Box = this.cellBox = this.cellZBox = null;
      this.mute = true;
      int[] aint = this.fieldRect(true);
      this.fromBox = new EditBox(this.font, this.boxX(aint), this.boxY(aint), this.boxW(aint, true), 8, Component.empty());
      this.fromBox.setBordered(false);
      this.fromBox.setMaxLength(40);
      this.fromBox.setHint(Component.empty());
      this.fromBox.setTextColor(-1647420);
      this.fromBox.setTextColorUneditable(-7699600);
      this.fromBox.setValue(NavApp.fromId >= 0 && MapData.byId(NavApp.fromId) != null ? MapData.byId(NavApp.fromId).name : "");
      this.fromBox.setResponder(s -> {
         if (!this.mute) {
            Sfx.type();
            this.open = "from";
            this.listScroll = 0;
            this.typedSince = true;
            this.rebuildRows("from");
         }
      });
      this.addRenderableWidget(this.fromBox);
      int[] aint1 = this.fieldRect(false);
      this.toBox = new EditBox(this.font, this.boxX(aint1), this.boxY(aint1), this.boxW(aint1, false), 8, Component.empty());
      this.toBox.setBordered(false);
      this.toBox.setMaxLength(40);
      this.toBox.setHint(Component.empty());
      this.toBox.setTextColor(-1647420);
      this.toBox.setTextColorUneditable(-7699600);
      this.toBox.setValue(NavApp.destKind.isEmpty() ? "" : strip(NavApp.destLabel()));
      // Длинное название товара читают с начала.
      this.toBox.moveCursorToStart(false);
      this.toBox.setResponder(s -> {
         if (!this.mute) {
            Sfx.type();
            this.open = "to";
            this.listScroll = 0;
            this.typedSince = true;
            this.rebuildRows("to");
         }
      });
      this.addRenderableWidget(this.toBox);
      this.mute = false;
   }

   /** Верх каждого раздела настроек. Если высоты мало, сжимаются промежутки между разделами. */
   private int[] setsLay() {
      int[] aint = this.modalRect();
      int i = Math.max(2, Math.min(8, (aint[3] - 304) / 5));
      int j = aint[1] + Ui.inner() + 40;
      int k = j + 38 + i;
      int l = k + 30 + i;
      int i1 = l + 30 + i;
      int j1 = i1 + 42 + i;
      int k1 = j1 + 42 + i;
      return new int[]{j, k, l, i1, j1, k1};
   }

   private int[] gridOrigin() {
      return new int[]{this.modalRect()[0] + Ui.inner(), this.setsLay()[SET_GRID]};
   }

   private void initSettings() {
      this.fromBox = this.toBox = null;
      int[] aint = this.gridOrigin();
      this.x0Box = this.numBox(aint[0] + GRID_DX[0], aint[1], GRID_BW[0], prettyNum(GridConfig.x0));
      this.z0Box = this.numBox(aint[0] + GRID_DX[1], aint[1], GRID_BW[1], prettyNum(GridConfig.z0));
      this.cellBox = this.numBox(aint[0] + GRID_DX[2], aint[1], GRID_BW[2], prettyNum(GridConfig.cell));
      this.cellZBox = this.numBox(aint[0] + GRID_DX[3], aint[1], GRID_BW[3], prettyNum(GridConfig.cellZ));
      this.addRenderableWidget(this.x0Box);
      this.addRenderableWidget(this.z0Box);
      this.addRenderableWidget(this.cellBox);
      this.addRenderableWidget(this.cellZBox);
      int[] aint1 = this.fishKeyRect();
      this.fishKeyBox = new EditBox(this.font, aint1[0] + 4, aint1[1] + (aint1[3] - 8) / 2, Math.max(40, aint1[2] - 8), 12, Component.empty());
      this.fishKeyBox.setBordered(false);
      this.fishKeyBox.setMaxLength(96);
      this.fishKeyBox.setHint(Component.literal("вставь ключ: Ctrl+V"));
      this.fishKeyBox.setTextColor(-1647420);
      this.fishKeyBox.setTextColorUneditable(-7699600);
      this.fishKeyBox.setValue(GridConfig.fishKey == null ? "" : GridConfig.fishKey);
      this.addRenderableWidget(this.fishKeyBox);
   }

   private EditBox numBox(int x, int y, int w, String value) {
      EditBox editbox = new NumberBox(this.font, x, y + 2, w, 12);
      editbox.setBordered(false);
      editbox.setMaxLength(12);
      editbox.setTextColor(-1647420);
      editbox.setValue(value);
      return editbox;
   }

   @Override
   public void onClose() {
      legend = false;
      this.tour = -1;
      Sfx.close();
      super.onClose();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private boolean hasRoute() {
      return this.steps() != null;
   }

   private int tlW() {
      return Math.max(150, Math.min(226, this.width - 8 - 38 - 8 - 26 - 120));
   }

   private int timelineX() {
      return this.width - 12 - this.tlW();
   }

   private int viewL() {
      return 54;
   }

   private int viewT() {
      return this.topH() + 12;
   }

   private int viewR() {
      return this.width - 14 - (this.hasRoute() ? this.tlW() + 12 : 0);
   }

   private int viewB() {
      return this.height - 44 - 12;
   }

   private BlockCard.Place cardPlace(MapData.Block b, int slot, boolean full) {
      int i = (full ? 252 : 200) + 16;
      int j = this.viewR();
      if (j - this.viewL() < i) {
         j = Math.min(this.width - 8, this.viewL() + i);
      }

      return BlockCard.place(this.font, b, slot, full, this.viewL(), this.viewT(), this.viewB(), j);
   }

   private int logoW() {
      return this.width < 520 ? 48 : 50 + Ui.capsWidth(this.font, "навигатор", 1) + Skin.nameplateExtra();
   }

   private int toolsW() {
      return this.btnW(Words.here())
         + 4
         + this.btnW(this.width < 520 ? "карта" : Words.mapFollow())
         + 4
         + this.btnW(Words.ink(routeInk))
         + 10
         + 20
         + 4
         + this.btnW("?")
         + 4
         + this.btnW("≡")
         + 8;
   }

   private int fieldSpace() {
      return this.width - 30 - this.logoW() - 18 - this.toolsW();
   }

   private boolean twoRow() {
      return this.fieldSpace() < 170;
   }

   private int topH() {
      return this.twoRow() ? 66 : 46;
   }

   private int fieldW() {
      int i = this.twoRow() ? this.width - 8 - (8 + this.logoW() + 8) - 18 - 6 : this.fieldSpace();
      return Math.max(64, Math.min(200, i / 2));
   }

   private int[] fieldRect(boolean from) {
      int i = 8 + this.logoW() + 8;
      if (!from) {
         i += this.fieldW() + 18 + 6;
      }

      return new int[]{i, 11, this.fieldW(), 24};
   }

   private int[] modalRect() {
      int i = Math.min(452, this.width - 40);
      int j = Math.min(360, this.height - 16);
      return new int[]{(this.width - i) / 2, (this.height - j) / 2, i, j};
   }

   private boolean inMap(int mx, int my) {
      return mx >= this.viewL() && mx < this.viewR() && my >= this.viewT() && my < this.viewB();
   }

   private int[] blockRect(MapData.Block b) {
      return Geom.Grid.rect(b, this.zoom, this.mapX, this.mapY);
   }

   private double[] playerPoint() {
      if (this.minecraft != null && this.minecraft.player != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
         int[] aint = this.youOnCell(worldguess$hit);
         if (aint != null) {
            return new double[]{aint[0], aint[1]};
         }

         double d0 = this.minecraft.player.getX();
         double d1 = this.minecraft.player.getZ();
         double d2 = (d0 - GridConfig.x0) / Math.max(1.0E-6, GridConfig.cell);
         double d3 = (d1 - GridConfig.z0) / Math.max(1.0E-6, GridConfig.cellZ) + 1.0;
         return new double[]{d2 * this.zoom + this.mapX, d3 * this.zoom + this.mapY};
      } else {
         return null;
      }
   }

   private int[] youOnCell(WorldGuess.Hit hit) {
      if (hit != null && this.minecraft != null && this.minecraft.player != null) {
         double[] adouble = this.youZoomed(hit.block);
         return new int[]{(int)Math.round(adouble[0] + this.mapX), (int)Math.round(adouble[1] + this.mapY)};
      } else {
         return null;
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
      try {
         this.paint(g, mx, my, delta);
      } catch (Throwable throwable) {
         if (!this.crashed) {
            this.crashed = true;
            NavIo.warn("сбой отрисовки экрана", throwable);
            throwable.printStackTrace();
         }

         g.fill(0, 0, this.width, this.height, -267974129);
         String s = "что-то сломалось при отрисовке — нажми Esc и открой снова";
         g.text(this.font, s, this.width / 2 - this.font.width(s) / 2, this.height / 2, -5092814, false);
      }
   }

   private void paint(GuiGraphicsExtractor g, int mx, int my, float delta) {
      this.hots.clear();
      this.hoverId = "";
      this.altHover = -1;
      this.paintMx = mx;
      this.paintMy = my;
      long i = System.currentTimeMillis();
      this.frameDt = this.lastFrameAt == 0L ? 1.0F : Math.max(0.15F, Math.min(4.0F, (float)(i - this.lastFrameAt) / 16.7F));
      this.lastFrameAt = i;
      float f = Math.min(1.0F, (float)(i - this.openedAt) / (introShown ? 160.0F : 400.0F));
      if (this.lastGlitchLayer != Integer.MIN_VALUE && this.layer != this.lastGlitchLayer) {
         this.glitchUntil = i + 260L;
         if (GridConfig.crtOn) {
            Sfx.glitch();
         }

         if (i - this.floorSoundAt > 60L) {
            Sfx.floor(this.layer - this.lastGlitchLayer);
         }
      }

      this.lastGlitchLayer = this.layer;
      if (GridConfig.mapFollow && !this.dragging) {
         this.followYou(false);
      }

      if (RouteFollow.enabled && !this.dragging && !this.pinDlg) {
         this.snapHere();
      }

      this.syncFromBox();
      this.trackRoute();
      this.drawMapLayer(g, mx, my);
      this.drawTopBar(g, mx, my);
      this.drawLadder(g, mx, my);
      if (this.hasRoute()) {
         this.drawTimeline(g, mx, my);
      }

      this.drawBottomBar(g, mx, my);
      if (GridConfig.crtOn) {
         int j = this.viewL();
         int k = this.viewT();
         int l = Math.max(8, this.viewR() - this.viewL());
         int i1 = Math.max(8, this.viewB() - this.viewT());
         Skin.scan(g, j, k, l, i1);
         if (i < this.glitchUntil) {
            Tube.glitch(g, j, k, l, i1, (float)(this.glitchUntil - i) / 260.0F);
         }
      }

      this.drawInspectCard(g, mx, my);
      if (this.settings) {
         this.drawSettings(g, mx, my);
      }

      if (this.open != null && !this.settings) {
         this.drawPalette(g, mx, my);
      }

      if (this.bans && !this.settings) {
         this.drawBans(g, mx, my);
      }

      if (this.lookDlg && !this.settings && !this.pinDlg) {
         this.drawLookPanel(g, mx, my);
      }

      if (this.pinDlg && !this.settings) {
         this.drawPinDlg(g, mx, my);
      }

      super.extractRenderState(g, mx, my, delta);
      if (legend && this.tour < 0) {
         this.drawHelp(g, mx, my);
      }

      if (this.tour >= 0) {
         this.drawTour(g, mx, my);
      }

      this.intro(g, f);
      if (!this.hoverId.equals(this.lastHoverId)) {
         this.hoverSince = i;
         if (!this.hoverId.isEmpty()) {
            Sfx.hover();
            this.hintHover(this.hoverId);
         } else {
            this.hoverHint = null;
         }

         this.lastHoverId = this.hoverId;
      }
   }

   private void hintHover(String hover) {
      int i = hover.indexOf(58);
      String s = i < 0 ? hover : hover.substring(0, i);

      this.hoverHint = switch (s) {
         case "btn.follow" -> "схема едет за тобой, маршрут не пересчитывается";
         case "btn.guide" -> RouteFollow.enabled ? "путь идёт от тебя; нажми — пойдёт от поля «откуда»" : "путь идёт от поля «откуда»; нажми — пойдёт от тебя";
         case "btn.ink" -> Words.inkHint(routeInk);
         case "look.mark" -> this.lookHint(i < 0 ? -1 : parseHoverData(hover, i));
         case "map.pin" -> this.pinHint(i < 0 ? -1 : parseHoverData(hover, i));
         default -> null;
      };
   }

   private static int parseHoverData(String hover, int cut) {
      try {
         return Integer.parseInt(hover.substring(cut + 1));
      } catch (NumberFormatException numberformatexception) {
         return -1;
      }
   }

   private String pinHint(int i) {
      PinStore.Pin pinstore$pin = PinStore.get(i);
      String s = pinstore$pin == null ? "метка" : PinStore.title(pinstore$pin);
      return s + " · клик — идти сюда, ПКМ — переименовать";
   }

   private String lookHint(int i) {
      if (i >= 0 && i < this.lookHits.size()) {
         NavScreen.LookAt navscreen$lookat = this.lookHits.get(i);
         return navscreen$lookat.p.label()
            + " · "
            + navscreen$lookat.b.name
            + " эт."
            + navscreen$lookat.b.displayFloor(navscreen$lookat.slot)
            + " · клик — показать этот этаж";
      } else {
         return "клик — показать этаж этого места";
      }
   }

   private void intro(GuiGraphicsExtractor g, float t) {
      if (t >= 1.0F) {
         introShown = true;
      } else {
         int i = this.viewL();
         int j = this.viewT();
         int k = Math.max(8, this.viewR() - this.viewL());
         int l = Math.max(8, this.viewB() - this.viewT());
         g.enableScissor(i, j, i + k, j + l);

         try {
            Tube.boot(g, i, j, k, l, t);
         } finally {
            g.disableScissor();
         }
      }
   }

   private void trackRoute() {
      if (this.hasRoute()) {
         RouteState.action();
         int i = this.liveStep();
         if (stepAuto && i >= 0 && i != this.lastFocus) {
            this.focusStep(i, false);
         }

         this.lastFocus = i;
      } else {
         this.lastFocus = -1;
         this.viewStep = -1;
      }

      if (NavApp.current != this.lastRoute) {
         this.routeSnap = true;
         if (NavApp.current != null && this.lastRoute == null) {
            Sfx.route();
            this.routeFlashUntil = System.currentTimeMillis() + 1400L;
         }

         this.lastRoute = NavApp.current;
      }
   }

   private void drawMapLayer(GuiGraphicsExtractor g, int mx, int my) {
      int i = this.topH();
      int j = this.height - i - 44;
      Skin.chassis(g, 0, i, this.width, j);
      int k = this.viewL() - 4;
      int l = this.viewT() - 4;
      int i1 = Math.max(16, this.viewR() - this.viewL() + 8);
      int j1 = Math.max(16, this.viewB() - this.viewT() + 8);
      Skin.inset(g, k, l, i1, j1);
      float f = Math.max(0.0F, (float)(this.routeFlashUntil - System.currentTimeMillis()) / 1400.0F);
      Skin.bracket(g, k - 1, l - 1, i1 + 2, j1 + 2, 8 + (int)(f * 6.0F), Ui.alpha(-2057678, (this.hasRoute() ? 0.38F : 0.22F) + 0.5F * f));
      Tube.edgeTicks(g, k, l, i1, j1, 22, Ui.alpha(-11909832, 0.42F));
      int k1 = this.viewL();
      int l1 = this.viewT();
      int i2 = Math.max(8, this.viewR() - this.viewL());
      int j2 = Math.max(8, this.viewB() - this.viewT());
      if (!MapData.ready) {
         String s = Ui.fit(this.font, MapData.error.isEmpty() ? "карта корпусов ещё не загрузилась" : MapData.error, Math.max(24, i2 - 8));
         Ui.ink(g, this.font, s, k1 + Math.max(0, (i2 - this.font.width(s)) / 2), l1 + Math.max(0, j2 / 2 - 4), -7699600);
      } else {
         MapData.Block mapdata$block2 = this.hitBlock(mx, my);
         int k2 = -1;
         WorldGuess.Hit worldguess$hit = null;
         if (this.minecraft != null && this.minecraft.player != null) {
            worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
            if (worldguess$hit != null) {
               k2 = worldguess$hit.block.id;
            }
         }

         int l2 = this.previewRoute() != null ? this.previewRoute().destId : MapDraw.destId();
         int i3 = MapDraw.nextId();
         long j3 = System.currentTimeMillis();
         g.enableScissor(k1, l1, k1 + i2, l1 + j2);

         try {
            SiteBlock.setView(this.zoom, this.mapX, this.mapY);
            SiteBlock.setClip(k1, l1, k1 + i2, l1 + j2);
            this.ghostFloors(g);
            int[] aint = null;
            int[] aint1 = null;
            MapData.Block mapdata$block = null;
            int[] aint2 = null;
            int[] aint3 = null;
            int[] aint4 = null;

            for (MapData.Block mapdata$block1 : MapData.BLOCKS) {
               if (mapdata$block1.visibleOn(this.layer)) {
                  int[] aint5 = this.blockRect(mapdata$block1);
                  if (aint5[2] >= k1 && aint5[0] <= k1 + i2 && aint5[3] >= l1 && aint5[1] <= l1 + j2) {
                     boolean flag = k2 != -1 && mapdata$block1.id == k2;
                     boolean flag1 = l2 > 0 && mapdata$block1.id == l2;
                     boolean flag2 = i3 > 0 && mapdata$block1.id == i3 && !flag;
                     Integer integer = mapdata$block1.id == this.inspectId ? this.inspectSlot : null;
                     BlockMarks.paintCell(g, this.font, mapdata$block1, aint5, this.layer, flag, flag1, flag2, false, integer);
                     if (Detour.bannedBlock(mapdata$block1.id)) {
                        g.fill(aint5[0], aint5[1], aint5[2], aint5[3], -2002116576);
                        this.hatch(g, aint5, 1728014928);
                     } else if (Detour.hasFloorBan(mapdata$block1.id)) {
                        g.fill(aint5[0], aint5[1], aint5[2], aint5[3], 1437230624);
                     }

                     if (mapdata$block1.id == NavApp.fromId && !flag) {
                        aint4 = aint5;
                     }

                     if (mapdata$block2 != null && mapdata$block2.id == mapdata$block1.id) {
                        aint3 = aint5;
                     }

                     if (mapdata$block1.id == this.inspectId) {
                        aint1 = aint5;
                        mapdata$block = mapdata$block1;
                     }

                     if (flag1) {
                        aint = aint5;
                     }

                     if (this.pingId == mapdata$block1.id && j3 < this.pingUntil) {
                        aint2 = aint5;
                     }
                  }
               }
            }

            if (aint4 != null) {
               edge(g, aint4, -8760296, 2);
               g.fill(aint4[0], aint4[1], aint4[2], aint4[3], 870357554);
            }

            if (aint3 != null) {
               edge(g, aint3, Ui.alpha(-1647420, 0.7F), 1);
            }

            if (aint1 != null && mapdata$block != null) {
               edge(g, aint1, -1, 2);
               if (j3 < this.pickFlashUntil) {
                  int k3 = (int)(200L * (this.pickFlashUntil - j3) / 800.0);
                  g.fill(aint1[0], aint1[1], aint1[2], aint1[3], Math.max(40, k3) << 24 | 16777215);
               }

               if (aint1[2] - aint1[0] >= 36 && aint1[3] - aint1[1] >= 22) {
                  int l3 = aint1[3] - 12;
                  boolean flag3 = this.inspectSlot > mapdata$block.minSlot();
                  boolean flag4 = this.inspectSlot < mapdata$block.maxSlot();
                  boolean flag5 = this.zone(mx, my, "card.floor-", aint1[0] + 1, l3, 11, 11, 0);
                  boolean flag6 = this.zone(mx, my, "card.floor+", aint1[2] - 12, l3, 11, 11, 0);
                  g.text(this.font, "◀", aint1[0] + 2, l3 + 2, flag3 && flag5 ? -2057678 : -10857144, false);
                  g.text(this.font, "▶", aint1[2] - 10, l3 + 2, flag4 && flag6 ? -2057678 : -10857144, false);
               }
            }

            if (aint != null) {
               float f1 = 0.42F + 0.28F * Ui.pulse(1600);
               int i4 = aint[0] + 1;
               int j4 = aint[1] + 1;
               int k4 = aint[2] - aint[0] - 2;
               int l4 = aint[3] - aint[1] - 2;
               if (k4 >= 6 && l4 >= 6) {
                  Skin.bracket(g, i4, j4, k4, l4, 6, Ui.alpha(-1522361, f1));
               }
            }

            if (aint2 != null) {
               float f2 = Ui.pulse(900);
               edge(g, aint2, Ui.withAlpha(8052896, (int)(150.0F + 100.0F * f2)), 2);
            }

            this.drawPinsOnMap(g, mx, my);
            if (routeInk > 0) {
               int[] aint6 = this.youOnCell(worldguess$hit);
               MapDraw.route(
                  g,
                  new Geom.Grid(this.zoom, this.mapX, this.mapY),
                  this.font,
                  this.previewRoute(),
                  this.layer,
                  false,
                  true,
                  routeInk >= 2,
                  -1,
                  Integer.MIN_VALUE,
                  aint6 == null ? Integer.MIN_VALUE : aint6[0],
                  aint6 == null ? Integer.MIN_VALUE : aint6[1],
                  k2,
                  worldguess$hit != null ? worldguess$hit.localFloor : Integer.MIN_VALUE
               );
            }

            SiteBlock.flushLabels();
            NearbyPlayers.drawMap(g, this.font, this.zoom, this.mapX, this.mapY, this.layer, mx, my);
            this.drawLookMarks(g, mx, my);
            this.youMarker(g, worldguess$hit);
            if (GridConfig.crtOn && i2 * j2 >= 14000) {
               Tube.specks(g, k1, l1, i2, j2, Math.min(8, i2 * j2 / 16000), 671088726);
            }

            Ui.vignette(g, this.viewL(), this.viewT(), Math.max(8, this.viewR() - this.viewL()), Math.max(8, this.viewB() - this.viewT()), 7, 72);
         } finally {
            SiteBlock.clearView();
            g.disableScissor();
         }
      }
   }

   private void drawInspectCard(GuiGraphicsExtractor g, int mx, int my) {
      if (MapData.ready && !this.pinDlg) {
         MapData.Block mapdata$block = this.inspectId >= 0 ? MapData.byId(this.inspectId) : this.hitBlock(mx, my);
         if (mapdata$block != null) {
            int i = this.inspectId >= 0
               ? this.inspectSlot
               : Math.min(mapdata$block.maxSlot(), Math.max(mapdata$block.minSlot(), this.layer - mapdata$block.layer));
            boolean flag = this.inspectId >= 0;
            BlockCard.Place blockcard$place = this.cardPlace(mapdata$block, i, flag);
            int j = this.topH();
            Ui.clip(
               g,
               0,
               j,
               this.width,
               Math.max(8, this.height - j - 44),
               () -> BlockCard.draw(g, this.font, mapdata$block, i, blockcard$place, flag, mx, my, this::zoneSink)
            );
         }
      }
   }

   private void ghostFloors(GuiGraphicsExtractor g) {
      for (int i = -1; i <= 1; i += 2) {
         int j = this.layer + i;
         int k = 40;

         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            if (mapdata$block.visibleOn(j) && !mapdata$block.visibleOn(this.layer)) {
               int[] aint = this.blockRect(mapdata$block);
               if (aint[2] >= 0 && aint[0] <= this.width && aint[3] >= 0 && aint[1] <= this.height) {
                  int l = Ui.withAlpha(Ui.shade(Style.cell(mapdata$block), -0.45F) & 16777215, k);
                  g.fill(aint[0] + 1, aint[1] + 1, aint[2] - 1, aint[3] - 1, l);
               }
            }
         }
      }
   }

   private void youMarker(GuiGraphicsExtractor g, WorldGuess.Hit hit) {
      double[] adouble = this.playerPoint();
      if (adouble != null && hit != null) {
         int i = (int)Math.round(adouble[0]);
         int j = (int)Math.round(adouble[1]);
         if (i >= -40 && j >= -40 && i <= this.width + 40 && j <= this.height + 40) {
            Ui.ring(g, i, j, 6, Ui.alpha(-2057678, 0.2F));
            if (RouteFollow.enabled) {
               Ui.ring(g, i, j, 9, Ui.alpha(-2057678, 0.1F + 0.16F * Ui.pulse(1800)));
            }

            Skin.you(g, i, j, Math.toRadians(this.minecraft.player.getYRot()), -2057678, true);
         }
      }
   }

   private void hatch(GuiGraphicsExtractor g, int[] r, int color) {
      int i = r[3] - r[1];
      if (i >= 4) {
         for (int j = r[1] + 2; j < r[3] - 1; j += 6) {
            g.fill(r[0] + 1, j, r[2] - 1, j + 1, color);
         }
      }
   }

   private static void edge(GuiGraphicsExtractor g, int[] r, int c, int t) {
      if (r[2] - r[0] >= 3 && r[3] - r[1] >= 3) {
         g.fill(r[0], r[1], r[2], r[1] + t, c);
         g.fill(r[0], r[3] - t, r[2], r[3], c);
         g.fill(r[0], r[1], r[0] + t, r[3], c);
         g.fill(r[2] - t, r[1], r[2], r[3], c);
      }
   }

   private void drawTopBar(GuiGraphicsExtractor g, int mx, int my) {
      int i = this.topH();
      int j = 0;
      Skin.panel(g, 0, j, this.width, i);
      Skin.hazard(g, 0, j, this.width, 2);
      Ui.rivetRow(g, 14, j + i - 6, this.width - 28, 96);
      int k = 10;
      int l = j + 11 + 8;
      boolean flag = NavApp.fromId >= 0 && !NavApp.destKind.isEmpty();
      boolean flag1 = AliceTts.busy();
      Ui.lamp(g, k, l, -2057678, NavApp.fromId >= 0, 0, 8);
      Ui.lamp(g, k + 12, l, -9790904, this.hasRoute(), System.currentTimeMillis() < this.routeFlashUntil ? 350 : 0, 8);
      Ui.lamp(g, k + 24, l, -8760296, RouteFollow.enabled && flag, 0, 8);
      Ui.lamp(g, k + 36, l, -2057678, GridConfig.ttsOn && FishAlice.hasKey(), flag1 ? 700 : 0, 8);
      if (this.width >= 520) {
         Skin.nameplate(g, this.font, "навигатор", k + 50, l);
      }

      this.routeField(g, mx, my, true, j);
      this.routeField(g, mx, my, false, j);
      this.connector(g, j);
      this.topButtons(g, mx, my, j);
   }

   private void connector(GuiGraphicsExtractor g, int barY) {
      int i = this.fieldRect(true)[0] + this.fieldW() + 4;
      int j = barY + 11 + 8;
      boolean flag = NavApp.fromId >= 0 && !NavApp.destKind.isEmpty();
      Skin.chevrons(g, i + 2, j + 4, flag);
   }

   private void routeField(GuiGraphicsExtractor g, int mx, int my, boolean from, int barY) {
      int[] aint = this.fieldRect(from);
      int i = aint[0];
      int j = barY + aint[1];
      int k = aint[2];
      int l = aint[3];
      EditBox editbox = from ? this.fromBox : this.toBox;
      boolean flag = editbox != null && editbox.isFocused();
      int i1 = 52;
      boolean flag1 = this.zone(mx, my, from ? "field.from" : "field.to", i, j, k - i1 - 8 - 2, l, 0);
      Ui.well(g, i, j, k, l, flag || flag1);
      MapData.Block mapdata$block = from
         ? MapData.byId(NavApp.fromId)
         : (!"block".equals(NavApp.destKind) && !"pin".equals(NavApp.destKind) ? null : MapData.byId(NavApp.destId));
      int j1 = mapdata$block != null ? Style.cell(mapdata$block) : (!"place".equals(NavApp.destKind) && !"pin".equals(NavApp.destKind) ? -10857144 : -2057678);
      g.fill(i + 8, j + 5, i + 8 + 3, j + l - 5, j1);
      boolean flag2 = editbox == null || editbox.getValue().isEmpty();
      if (flag2 && !flag) {
         int k1 = this.boxX(aint);
         int l1 = this.boxW(aint, from);
         g.text(this.font, Ui.fit(this.font, from ? "корпус" : "цель", l1), k1, Ui.midY(j, l, 8), Ui.alpha(-10857144, 0.9F), false);
      }

      int k2 = i + k - 8 - i1;
      int l2 = j + 5;
      int i2 = l - 10;
      if (!from) {
         int j2 = k2 - 14;
         boolean flag3 = !NavApp.destKind.isEmpty();
         boolean flag4 = this.zone(mx, my, "btn.clear", j2, l2, 12, i2, 0);
         g.text(this.font, "×", j2 + 2, Ui.midY(l2, i2, 8), flag3 ? (flag4 ? -5092814 : -7699600) : -10857144, false);
      }

      boolean flag5 = this.floorPickable(from);
      boolean flag6 = this.zone(mx, my, from ? "floor.from" : "floor.to", k2, l2, i1, i2, 0);
      Skin.counter(g, this.font, this.floorLabel(from), k2, l2, i1, i2, flag6 && flag5 ? this.hoverK() : 0.0F, flag5);
   }

   private String floorLabel(boolean from) {
      if (from) {
         MapData.Block mapdata$block1 = MapData.byId(NavApp.fromId);
         return mapdata$block1 == null ? "—" : "эт." + mapdata$block1.displayFloor(NavApp.fromFloor);
      } else if (!"block".equals(NavApp.destKind) && !"pin".equals(NavApp.destKind)) {
         return "—";
      } else {
         MapData.Block mapdata$block = MapData.byId(NavApp.destId);
         if (mapdata$block == null) {
            return "—";
         } else {
            return NavApp.destFloor == null ? "любой" : "эт." + mapdata$block.displayFloor(NavApp.destFloor);
         }
      }
   }

   private boolean floorPickable(boolean from) {
      return from ? MapData.byId(NavApp.fromId) != null : "block".equals(NavApp.destKind) && MapData.byId(NavApp.destId) != null;
   }

   private void topButtons(GuiGraphicsExtractor g, int mx, int my, int barY) {
      boolean flag = this.twoRow();
      int i = 16;
      int j = barY + 11 + (flag ? 30 : (24 - i) / 2);
      int k = this.width - 8;
      k = this.btnRight(g, mx, my, "btn.settings", "≡", k, j, i, this.settings, -2057678);
      k = this.btnRight(g, mx, my, "btn.legend", "?", k, j, i, legend, -2057678);
      k = this.btnPin(g, mx, my, k, j, i, this.lookDlg || this.lookType != null);
      int l = flag ? 10 : this.fieldRect(false)[0] + this.fieldW() + 8;
      String s = Words.here();
      if (l + this.btnW(s) <= k) {
         l += this.btnAt(g, mx, my, "btn.ping", s, l, j, i, false, -9790904) + 4;
      }

      String s1 = this.width < 520 ? "карта" : Words.mapFollow();
      if (l + this.btnW(s1) <= k) {
         l += this.btnAt(g, mx, my, "btn.follow", s1, l, j, i, GridConfig.mapFollow, -9790904) + 4;
      }

      String s2 = Words.ink(routeInk);
      if (l + this.btnW(s2) <= k) {
         this.btnAt(g, mx, my, "btn.ink", s2, l, j, i, routeInk == 0, -2057678);
      }
   }

   private int btnPin(GuiGraphicsExtractor g, int mx, int my, int right, int y, int h, boolean on) {
      int i = h + 4;
      int j = right - i;
      boolean flag = this.zone(mx, my, "btn.look", j, y, i, h, 0);
      Ui.plate(g, j, y, i, h, flag, on, -2057678);
      Skin.mapPin(g, j + i / 2, y + h / 2, Ui.plateInk(on, flag, -2057678));
      return j - 4;
   }

   private int btnW(String label) {
      return Math.max(20, this.font.width(label) + 16);
   }

   private int btnAt(GuiGraphicsExtractor g, int mx, int my, String id, String label, int x, int y, int h, boolean on, int accent) {
      int i = this.btnW(label);
      this.btn(g, mx, my, id, label, x, y, i, h, on, accent);
      return i;
   }

   private int btnRight(GuiGraphicsExtractor g, int mx, int my, String id, String label, int right, int y, int h, boolean on, int accent) {
      int i = this.btnW(label);
      int j = right - i;
      this.btn(g, mx, my, id, label, j, y, i, h, on, accent);
      return j - 4;
   }

   private boolean btn(GuiGraphicsExtractor g, int mx, int my, String id, String label, int x, int y, int w, int h, boolean on, int accent) {
      boolean flag = this.zone(mx, my, id, x, y, w, h, 0);
      boolean flag1 = this.pressed(id);
      Ui.plate(g, x, y, w, h, flag ? this.hoverK() : 0.0F, on || flag1, accent);
      String s = Ui.fit(this.font, label, Math.max(1, w - 12));
      g.text(this.font, s, x + (w - this.font.width(s)) / 2, Ui.labelY(y, h) + (flag1 ? 1 : 0), Ui.plateInk(on, flag, accent), false);
      return flag;
   }

   private boolean pressed(String id) {
      return !this.pressId.isEmpty() && this.pressId.equals(id) && System.currentTimeMillis() < this.pressUntil;
   }

   private float hoverK() {
      return Ui.ease((float)(System.currentTimeMillis() - this.hoverSince) / 160.0F);
   }

   private void drawLadder(GuiGraphicsExtractor g, int mx, int my) {
      int[] aint = this.layerRange();
      if (aint != null) {
         int i = this.viewT();
         int j = this.viewB();
         int k = 11;
         int l = 8;
         int i1 = 38;
         int j1 = 13;
         int k1 = 3;
         int l1 = Math.max(5, (j - i - j1 - k1) / k);
         int i2 = aint[0];
         int j2 = aint[1];
         int k2 = Math.min(j2, Math.max(this.layer + l1 / 2, i2 + l1 - 1));
         int l2 = k2 - l1 + 1;
         if (l2 < i2) {
            l2 = i2;
            k2 = Math.min(j2, i2 + l1 - 1);
         }

         l1 = k2 - l2 + 1;
         int i3 = l1 * k;
         int j3 = j1 + i3 + k1;
         g.fill(l, i, l + i1, i + j3, -15330030);
         Ui.box(g, l, i, i1, j3, -11909832);
         Ui.hLine(g, l + 1, i + 1, i1 - 2, -13488346);
         this.zone(mx, my, "ladder", l, i, i1, j3, 0);
         String s = "эт";
         g.text(this.font, s, l + (i1 - this.font.width(s)) / 2, i + 3, -7699600, false);
         int k3 = l + 3;
         int l3 = i + j1;
         int i4 = i1 - 6;
         Skin.inset(g, k3, l3, i4, i3);
         if (GridConfig.crtOn) {
            Skin.scan(g, k3 + 1, l3 + 1, i4 - 2, i3 - 2);
         }

         int j4 = this.youLayer();
         int k4 = l3 + (k2 - this.layer) * k;
         if (this.cabinY < 0.0F || Math.abs(this.cabinY - k4) > i3) {
            this.cabinY = k4;
         }

         this.cabinY = this.cabinY + (k4 - this.cabinY) * 0.24F;
         int l4 = Math.round(this.cabinY);
         l4 = Math.max(l3, Math.min(l3 + i3 - k, l4));
         int i5 = k3 + 2;
         int j5 = k3 + i4 - 2;
         g.enableScissor(i5, l3 + 1, j5, l3 + i3 - 1);

         try {
            g.fill(i5, l4, j5, l4 + k - 1, Ui.shade(-2057678, -0.72F));
            Ui.box(g, i5, l4, j5 - i5, k - 1, -2057678);
            Ui.vLine(g, i5 + 6, l3 + 2, i3 - 4, Ui.alpha(-11909832, 0.8F));

            for (int k5 = 0; k5 < l1; k5++) {
               int l5 = k2 - k5;
               int i6 = l3 + k5 * k;
               boolean flag = l5 == this.layer;
               boolean flag1 = this.zone(mx, my, "floor.pick", k3, i6, i4, k, l5);
               if (flag1 && !flag) {
                  g.fill(i5, i6, j5, i6 + k - 1, 868530326);
               }

               String s1 = String.valueOf(l5);
               int j6 = flag ? -2057678 : (l5 == j4 ? -9790904 : -7699600);
               g.text(this.font, s1, j5 - 1 - this.font.width(s1), Ui.midY(i6, k, 8), j6, false);
            }
         } finally {
            g.disableScissor();
         }

         if (k2 < j2) {
            g.fill(k3 + 4, l3, k3 + i4 - 4, l3 + 1, -8760296);
         }

         if (l2 > i2) {
            g.fill(k3 + 4, l3 + i3 - 1, k3 + i4 - 4, l3 + i3, -8760296);
         }
      }
   }

   private void drawTimeline(GuiGraphicsExtractor g, int mx, int my) {
      List<Pathfinder.Step> list = this.steps();
      if (list != null) {
         int i = this.timelineX();
         int j = this.viewT();
         int k = 226;
         int l = Math.max(80, this.viewB() - j);
         int i1 = Ui.inner();
         int j1 = i1 + 24;
         int k1 = 22;
         int l1 = NavApp.alts.size();
         int i2 = l1 > 1 ? 36 : 0;
         int j2 = 16;
         int k2 = j + l - i1 - j2 - i2;
         int l2 = j + j1;
         int i3 = Math.max(k1, k2 - 6 - l2);
         int j3 = Math.max(1, Math.min(list.size(), i3 / k1));
         this.routeVis = j3;
         Ui.glass(g, i, j, k, l, -2057678);
         this.zone(mx, my, "timeline", i, j, k, l, 0);
         int k3 = this.viewStep();
         int l3 = this.liveStep();
         Ui.caps(g, this.font, "маршрут", i + i1, j + i1, -2057678, 1);
         String s = k3 + 1 + " / " + list.size();
         g.text(this.font, s, i + k - i1 - this.font.width(s), j + i1, -1647420, false);
         Pathfinder.Packed pathfinder$packed = NavApp.current;
         if (pathfinder$packed != null) {
            String s1 = pathfinder$packed.links + " переходов · " + pathfinder$packed.flights + " этажей · " + pathfinder$packed.hops + " шагов";
            g.text(this.font, Ui.fit(this.font, s1, k - i1 * 2), i + i1, j + i1 + 11, -10857144, false);
         }

         Ui.hLine(g, i + i1, j + j1 - 2, k - i1 * 2, Ui.alpha(-11909832, 0.9F));
         if (k3 >= 0 && this.routeSnap) {
            this.routeSnap = false;
            if (k3 < this.routeScroll) {
               this.routeScroll = k3;
            }

            if (k3 >= this.routeScroll + j3) {
               this.routeScroll = k3 - j3 + 1;
            }
         }

         this.routeScroll = Math.max(0, Math.min(Math.max(0, list.size() - j3), this.routeScroll));
         int j5 = i + i1;
         int i4 = k - i1 * 2;
         int j4 = j5 + 11;
         int k4 = j3 * k1;
         Ui.clip(g, j5, l2, i4, k4, () -> {
            Ui.vLine(g, j4, l2 + 4, k4 - 8, Ui.alpha(-11909832, 0.9F));

            for (int k5 = 0; k5 < j3; k5++) {
               int l5 = k5 + this.routeScroll;
               if (l5 >= list.size()) {
                  break;
               }

               Pathfinder.Step pathfinder$step = list.get(l5);
               int i6 = l2 + k5 * k1;
               boolean flag = l5 == k3;
               boolean flag1 = l5 == l3;
               boolean flag2 = l5 < l3;
               boolean flag3 = this.zone(mx, my, "step", j5, i6, i4, k1, l5);
               if (flag) {
                  Ui.scrim(g, j5, i6, i4, k1 - 2, Ui.alpha(-2057678, 0.18F + 0.1F * Ui.pulse(900)), 571608583);
                  Ui.vLine(g, j5, i6, k1 - 2, -2057678);
               } else if (flag3) {
                  Ui.scrim(g, j5, i6, i4, k1 - 2, 872415231, 301989887);
               }

               int j6 = flag ? -2057678 : (flag1 ? -9790904 : (flag2 ? -11116952 : -1647420));
               this.node(g, j4, i6 + k1 / 2 - 1, flag, flag1, flag2);
               int k6 = j5 + 22;
               int l6 = i4 - 30;
               Ui.full(g, this.font, pathfinder$step.title, k6, i6 + 3, l6, 9, j6);
               Ui.full(g, this.font, stepSub(pathfinder$step), k6, i6 + 12, l6, 9, flag2 ? -12103848 : Ui.alpha(-7699600, 0.95F));
            }

            if (list.size() > j3) {
               int i7 = j5 + i4 - 3;
               int j7 = k4 - 4;
               g.fill(i7, l2 + 2, i7 + 2, l2 + 2 + j7, -14801618);
               int k7 = Math.max(12, j7 * j3 / list.size());
               int l7 = l2 + 2 + (int)Math.round((j7 - k7) * ((double)this.routeScroll / (list.size() - j3)));
               g.fill(i7, l7, i7 + 2, l7 + k7, Ui.alpha(-2057678, 0.9F));
            }
         });
         String s2 = Words.steps(stepAuto);
         int l4 = Math.max(this.btnW(s2), 78);
         int i5 = Math.max(22, (i4 - 8 - l4) / 2);
         this.btn(g, mx, my, "route.prev", "◀", j5, k2, i5, 16, false, -2057678);
         this.btn(g, mx, my, "route.next", "▶", j5 + 4 + i5, k2, i5, 16, false, -2057678);
         this.btn(g, mx, my, "route.auto", s2, j5 + 8 + i5 * 2, k2, i4 - 8 - i5 * 2, 16, stepAuto, -9790904);
         if (i2 > 0) {
            String s3 = "другие пути";
            g.text(this.font, Ui.fit(this.font, s3, i4), j5, k2 + 20, -10857144, false);
            this.drawAlts(g, mx, my, j5, k2 + 30, i4);
         }
      }
   }

   private void node(GuiGraphicsExtractor g, int cx, int cy, boolean now, boolean me, boolean past) {
      int i = !now && !me ? 3 : 5;
      int j = now ? -2057678 : (me ? -9790904 : (past ? -11116952 : -8760296));
      int k = cx - i / 2;
      int l = cy - i / 2;
      g.fill(k, l, k + i, l + i, j);
      if (now) {
         Ui.box(g, cx - 3, cy - 3, 7, 7, -2057678);
      }
   }

   private void drawAlts(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
      int i = NavApp.alts.size();
      this.altHover = -1;
      int j = Math.min(i, 4);
      int k = w / j;

      for (int l = 0; l < j; l++) {
         int i1 = x + l * k;
         boolean flag = l == NavApp.altIndex;
         boolean flag1 = this.zone(mx, my, "alt", i1, y, k - 2, 16, l);
         if (flag1) {
            this.altHover = l;
         }

         Ui.plate(g, i1, y, k - 2, 16, flag1, flag, -2057678);
         Pathfinder.Packed pathfinder$packed = NavApp.alts.get(l);
         String s = pathfinder$packed.flights + " эт.";
         String s1 = Ui.fit(this.font, s, k - 10);
         g.text(this.font, s1, i1 + (k - 2 - this.font.width(s1)) / 2, Ui.midY(y, 16, 8), Ui.plateInk(flag, flag1, -2057678), false);
      }
   }

   private void drawBottomBar(GuiGraphicsExtractor g, int mx, int my) {
      int i = 44;
      int j = this.height - i;
      Skin.panel(g, 0, j, this.width, i);
      Skin.hazard(g, 0, j, this.width, 2);
      Ui.rivetRow(g, 14, j + i - 6, this.width - 28, 96);
      String s = null;
      if (RouteState.hasRoute() && this.minecraft != null && this.minecraft.player != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
         s = BlockMarks.leftover(RouteState.current(), worldguess$hit);
      }

      String s4 = this.hoverHint;
      String s1 = this.pinPick ? "кликни корпус на схеме" : (s4 != null ? s4 : (s != null ? s : (NavApp.status.isEmpty() ? MapData.error : NavApp.status)));
      int k = j + 14;
      int l = 16;
      int i1 = this.width - 8;
      boolean flag = !NavApp.destKind.isEmpty() || this.hasRoute() || Detour.active();
      if (flag || this.tour >= 0) {
         if (!NavApp.destKind.isEmpty() || this.hasRoute()) {
            i1 = this.btnRight(g, mx, my, "btn.clear", Words.clear(), i1, k, l, false, -5092814);
         }

         if (this.hasRoute() || this.tour >= 0) {
            i1 = this.btnRight(g, mx, my, "btn.guide", Words.guide(RouteFollow.enabled), i1, k, l, RouteFollow.enabled, -9790904);
         }
      }

      int j1 = Detour.size();
      String s2 = j1 == 0 ? "обход" : "обход " + j1;
      int k1 = j1 > 0 ? -5092814 : -2057678;
      i1 = this.btnRight(g, mx, my, "btn.bans", s2, i1, k, l, this.bans || j1 > 0, k1);
      float f = 0.0F;
      List<Pathfinder.Step> list = this.steps();
      if (list != null && !list.isEmpty()) {
         int l1 = this.liveStep();
         f = (float)Math.max(0, l1 + 1) / list.size();
      }

      this.gaugeK = this.gaugeK + (f - this.gaugeK) * Math.min(1.0F, 0.12F * this.frameDt);
      if (Math.abs(f - this.gaugeK) < 0.002F) {
         this.gaugeK = f;
      }

      int i3 = i1 - 56;
      boolean flag1 = i3 > 140;
      if (flag1) {
         Ui.gauge(g, i3, j + 17, 48, 10, this.gaugeK, this.hasRoute() ? -2057678 : -10857144);
      }

      long i2 = System.currentTimeMillis();
      if (!s1.equals(this.statusShown)) {
         this.statusShown = s1;
         this.statusAt = i2;
      }

      int j2 = (int)Math.min(s1.length(), (i2 - this.statusAt) / 9L);
      String s3 = j2 < s1.length() ? s1.substring(0, j2) + "▌" : s1;
      int k2 = 10;
      int l2 = Math.max(72, (flag1 ? i3 : i1) - k2 - 12);
      Ui.full(g, this.font, s3, k2, j + 18, l2, 9, s4 == null && s != null ? -9790904 : -7699600);
   }

   private int[] paletteRect() {
      boolean flag = "ff".equals(this.open) || "tf".equals(this.open);
      boolean flag1 = "from".equals(this.open) || "ff".equals(this.open);
      int[] aint = this.fieldRect(flag1);
      if (flag) {
         int k1 = 200;
         int l1 = Math.min(aint[0] + aint[2] - k1, this.viewR() - k1);
         l1 = Math.max(this.viewL(), l1);
         int i2 = this.viewT();
         int l = 16;
         int i1 = Ui.inner() * 2 + 18 + Math.max(1, this.rows.size()) * l + 6;
         int j1 = Math.min(this.viewB() - i2, Math.max(80, i1));
         return new int[]{l1, i2, k1, j1};
      } else {
         int i = Math.max(aint[2], 306);
         int j = Math.min(aint[0], this.width - i - 12);
         int k = Math.min(302, this.height - this.topH() - 44 - 24);
         return new int[]{j, this.topH() + 4, i, k};
      }
   }

   private void drawPalette(GuiGraphicsExtractor g, int mx, int my) {
      int[] aint = this.paletteRect();
      int i = aint[0];
      int j = aint[1];
      int k = aint[2];
      int l = aint[3];
      Ui.glass(g, i, j, k, l, Ui.alpha(-8760296, 0.9F));
      this.zone(mx, my, "palette", i, j, k, l, 0);
      int i1 = Ui.inner();
      boolean flag = "ff".equals(this.open) || "tf".equals(this.open);
      if (flag) {
         Ui.caps(g, this.font, "этаж", i + i1, j + i1, -2057678, 1);
         this.drawRows(g, mx, my, i, j + i1 + 14, k, l - i1 * 2 - 14, 16);
      } else {
         boolean flag1 = "to".equals(this.open);
         Ui.caps(g, this.font, flag1 ? "куда идёшь" : "где ты", i + i1, j + i1, -2057678, 1);
         int j1 = j + i1 + 16;
         if (!flag1) {
            int k1 = k - i1 * 2;
            boolean flag2 = this.zone(mx, my, "pick.here", i + i1, j1, k1, 16, 0);
            Ui.plate(g, i + i1, j1, k1, 16, flag2, false, -9790904);
            String s = Words.takeHere();
            g.text(this.font, s, i + i1 + Math.max(6, (k1 - this.font.width(s)) / 2), j1 + 4, flag2 ? -9790904 : -7699600, false);
            j1 += 22;
         }

         if (this.placesOpen()) {
            this.drawPlaces(g, mx, my, i, j1, k, j + l - i1 - j1);
         } else {
            this.drawRows(g, mx, my, i, j1, k, l - (j1 - j) - i1, 15);
         }
      }
   }

   /** В поле «куда» ещё ничего не введено: вместо строк поиска — метки и значки мест. */
   private boolean placesOpen() {
      return "to".equals(this.open) && (!this.typedSince || this.toBox == null || MapData.norm(this.toBox.getValue()).isEmpty());
   }

   /** Метки и места прокручиваются колесом, в нижней строке — название того, что под курсором. */
   private void drawPlaces(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
      int i = Ui.inner();
      int j = Math.max(16, h - 13);
      String[] astring = new String[]{null};
      int k = y - this.tileScroll;
      int l = 0;
      this.zoneClip = new int[]{y, y + j};
      g.enableScissor(x + 16, y, x + w - 16, y + j);

      try {
         l = this.drawPlaceTiles(g, mx, my, x, k, w, astring) - k;
      } finally {
         g.disableScissor();
         this.zoneClip = null;
      }

      this.tileOver = Math.max(0, l - j);
      this.tileScroll = Math.max(0, Math.min(this.tileOver, this.tileScroll));
      this.scrollBar(g, x + w - i + 2, y, j, j, l, this.tileScroll);
      String s = astring[0] != null ? astring[0] : "или впиши корпус в поле сверху";
      g.text(this.font, Ui.fit(this.font, s, w - i * 2), x + i, y + h - 9, astring[0] != null ? -1647420 : -10857144, false);
   }

   /** Полоса прокрутки: видно shown из total, прокручено на at. */
   private void scrollBar(GuiGraphicsExtractor g, int x, int y, int h, int shown, int total, int at) {
      if (total > shown) {
         int i = Math.max(12, h * shown / total);
         int j = y + (int)Math.round((h - i) * ((double)at / (total - shown)));
         g.fill(x, y, x + 2, y + h, -14801618);
         g.fill(x, j, x + 2, j + i, -2057678);
      }
   }

   private int drawPlaceTiles(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String[] astring) {
      int i = Ui.inner();
      y = this.drawPinSection(g, mx, my, x, y, w, astring);
      Ui.caps(g, this.font, "места", x + i, y, -7699600, 1);
      y += 13;
      List<String> list = Style.placeKeys();
      int j = list.size();
      int k = 28;
      int l = 3;
      int i1 = Math.max(1, (w - i * 2 + l) / (k + l));

      for (int j1 = 0; j1 < j; j1++) {
         int k1 = x + i + j1 % i1 * (k + l);
         int l1 = y + j1 / i1 * (k + l);
         String s = list.get(j1);
         boolean flag = "place".equals(NavApp.destKind) && s.equals(NavApp.destType);
         boolean flag1 = this.zone(mx, my, "place", k1, l1, k, k, j1);
         if (flag1) {
            astring[0] = Style.PLACE_RU.getOrDefault(s, s);
         }

         Ui.plate(g, k1, l1, k, k, flag1, flag, -2057678);
         String s1 = SiteIcons.place(s);
         int i2 = flag ? -2057678 : -1;
         if (s1 != null) {
            SiteIcons.draw(g, s1, k1 + (k - 16) / 2, l1 + (k - 16) / 2, 16, i2);
         } else {
            String s2 = Style.PLACE_ICON.getOrDefault(s, "?");
            g.text(this.font, s2, k1 + (k - this.font.width(s2)) / 2, l1 + k / 2 - 4, i2, false);
         }

         if (flag) {
            Ui.glow(g, k1, l1, k, k, -2057678, 3, 0.55F);
         }
      }

      return y + (j + i1 - 1) / i1 * (k + l);
   }

   private int drawPinSection(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String[] hover) {
      int i = Ui.inner();
      int j = w - i * 2;
      Ui.caps(g, this.font, "свои метки", x + i, y, -7699600, 1);
      y += 13;
      boolean flag = PinStore.all().size() >= 16;
      boolean flag1 = this.zone(mx, my, "pin.add", x + i, y, j, 16, 0);
      Ui.plate(g, x + i, y, j, 16, flag1, false, -9790904);
      String s = flag ? "уже 16 меток" : "+ новая метка";
      g.text(this.font, s, x + i + Math.max(6, (j - this.font.width(s)) / 2), y + 4, flag1 ? -9790904 : -1647420, false);
      y += 20;
      List<PinStore.Pin> list = PinStore.all();
      if (list.isEmpty()) {
         for (String s3 : Help.wrap(this.font, "меток пока нет. Нажми «+ новая метка» или кнопку «метка» на карточке корпуса.", j)) {
            g.text(this.font, s3, x + i, y, -7699600, false);
            y += 10;
         }

         return y + 4;
      } else {
         int k = 16;

         for (int l = 0; l < list.size(); l++) {
            PinStore.Pin pinstore$pin = list.get(l);
            int i1 = y + l * k;
            boolean flag2 = "pin".equals(NavApp.destKind) && pinstore$pin.id.equals(NavApp.destType);
            boolean flag3 = this.zone(mx, my, "pin", x + i, i1, j - 14, k, l);
            if (flag3) {
               hover[0] = PinStore.title(pinstore$pin) + " · клик — идти сюда";
               this.zone(mx, my, "pin.edit", x + w - i - 40, i1, 26, k, l);
               this.zone(mx, my, "pin.del", x + w - i - 12, i1, 12, k, l);
            }

            if (flag3 || flag2) {
               Ui.scrim(g, x + i, i1, j, k - 1, flag2 ? 872415231 : 352321535, 352321535);
            }

            String s1 = PinStore.title(pinstore$pin);
            String s2 = PinStore.where(pinstore$pin);
            MapData.Block mapdata$block = MapData.byId(pinstore$pin.blockId);
            boolean flag4 = mapdata$block != null && MapData.norm(s1).contains(MapData.norm(mapdata$block.name));
            int j1 = x + w - i - (flag3 ? 42 : 14);
            int k1 = Math.max(24, j1 - (x + i + 2) - 4 - (flag4 ? 0 : this.font.width(s2) + 6));
            Ui.full(g, this.font, s1, x + i + 2, i1 + 4, k1, 9, !flag3 && !flag2 ? -1647420 : -1);
            if (!flag4) {
               int l1 = this.font.width(s2);
               g.text(this.font, s2, j1 - l1, i1 + 4, -7699600, false);
            }

            if (flag3) {
               g.text(this.font, "имя", x + w - i - 36, i1 + 4, -2057678, false);
            }

            g.text(this.font, "×", x + w - i - 10, i1 + 4, flag3 ? -5092814 : -10857144, false);
         }

         return y + list.size() * k + 8;
      }
   }

   private void drawRows(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, int rowH) {
      int i = Ui.inner();
      int j = Math.max(1, (h - 4) / rowH);
      this.listVis = j;
      int k = this.rows.size();
      this.listScroll = Math.max(0, Math.min(Math.max(0, k - j), this.listScroll));

      for (int l = 0; l < j; l++) {
         int i1 = l + this.listScroll;
         if (i1 >= k) {
            break;
         }

         int j1 = y + l * rowH;
         boolean flag = this.zone(mx, my, "row", x + i, j1, w - i * 2, rowH, i1);
         if (flag) {
            Ui.scrim(g, x + i, j1, w - i * 2, rowH - 1, 872415231, 352321535);
         }

         NavScreen.Row navscreen$row = this.rows.get(i1);
         g.fill(x + i + 3, j1 + 3, x + i + 7, j1 + rowH - 4, navscreen$row.color);
         boolean flag1 = navscreen$row.sub != null && !navscreen$row.sub.isEmpty() && rowH >= 14;
         int k1 = w - i * 2 - 14 - (flag1 ? this.font.width(navscreen$row.sub) + 10 : 0);
         int l1 = j1 + (rowH - 8) / 2;
         int i2 = flag ? -1647420 : -4603188;
         if (MapData.byName(navscreen$row.label) != null) {
            Ui.full(g, this.font, navscreen$row.label, x + i + 10, l1, Math.max(24, k1), 9, i2);
         } else {
            g.text(this.font, Ui.fit(this.font, navscreen$row.label, Math.max(24, k1)), x + i + 10, l1, i2, false);
         }

         if (flag1) {
            int j2 = this.font.width(navscreen$row.sub);
            g.text(this.font, navscreen$row.sub, x + w - i - j2 - 2, j1 + (rowH - 8) / 2, -10857144, false);
         }
      }

      if (k > j) {
         int k2 = x + w - i - 2;
         int l2 = j * rowH - 2;
         g.fill(k2, y, k2 + 2, y + l2, -14801618);
         int i3 = Math.max(12, l2 * j / k);
         int j3 = y + (int)Math.round((l2 - i3) * ((double)this.listScroll / (k - j)));
         g.fill(k2, j3, k2 + 2, j3 + i3, -2057678);
      }
   }

   private void drawSettings(GuiGraphicsExtractor g, int mx, int my) {
      g.fill(0, 0, this.width, this.height, -1341847799);
      int[] aint = this.modalRect();
      int i = aint[0];
      int j = aint[1];
      int k = aint[2];
      int l = aint[3];
      Ui.glass(g, i, j, k, l, -2057678);
      this.zone(mx, my, "modal", i, j, k, l, 0);
      int i1 = Ui.inner();
      g.fill(i + i1, j + i1, i + i1 + 3, j + i1 + 12, -2057678);
      Ui.caps(g, this.font, "параметры", i + i1 + 8, j + i1, -2057678, 1);
      this.btn(g, mx, my, "set.close", "закрыть", i + k - i1 - 64, j + i1, 64, 17, false, -2057678);
      Ui.hLine(g, i + i1, j + i1 + 20, k - i1 * 2, Ui.alpha(-11909832, 0.9F));
      int[] aint3 = this.setsLay();
      int j1 = aint3[SET_AVOID];
      Ui.caps(g, this.font, "куда не ходим", i + i1, j1 - 12, -7699600, 1);
      int k1 = (k - i1 * 2 - 6) / 2;

      for (int l1 = 0; l1 < 4; l1++) {
         int i2 = i + i1 + l1 % 2 * (k1 + 6);
         int j2 = j1 + l1 / 2 * 20;
         int k2 = NavApp.avoid[l1];
         boolean flag = this.zone(mx, my, "avoid", i2, j2, k1, 18, l1);
         int l2 = Style.TYPE_COL.getOrDefault(Style.AVOID[l1], -2057678);
         int i3 = k2 == 2 ? -5092814 : l2;
         Ui.plate(g, i2, j2, k1, 18, flag, k2 != 0, i3);
         g.text(this.font, Style.avoidLabel(l1, k2), i2 + 8, j2 + 5, Ui.plateInk(k2 != 0, flag, i3), false);
      }

      j1 = aint3[SET_ELEV];
      boolean flag2 = this.zone(mx, my, "elev", i + i1, j1, k1, 18, 0);
      Ui.plate(g, i + i1, j1, k1, 18, flag2, NavApp.elevMode != 0, -2057678);
      g.text(this.font, NavApp.elevLabel(), i + i1 + 8, j1 + 5, NavApp.elevMode == 0 ? -7699600 : -2057678, false);
      boolean flag3 = this.zone(mx, my, "slime", i + i1 + k1 + 6, j1, k1, 18, 0);
      Ui.plate(g, i + i1 + k1 + 6, j1, k1, 18, flag3, GridConfig.slimeAvoid, SLIME_COL);
      g.text(this.font, Slime.label(GridConfig.slimeAvoid), i + i1 + k1 + 14, j1 + 5, Ui.plateInk(GridConfig.slimeAvoid, flag3, SLIME_COL), false);
      j1 = aint3[SET_SOUND];
      Ui.caps(g, this.font, "звук", i + i1, j1 - 12, -7699600, 1);
      int i4 = (k - i1 * 2 - 12) / 3;
      this.btn(g, mx, my, "set.sfx", GridConfig.sfxOn ? "звук вкл" : "звук выкл", i + i1, j1, i4, 18, GridConfig.sfxOn, -2057678);
      this.btn(g, mx, my, "set.sfxvol", "громкость " + Math.round(GridConfig.sfxVol * 100.0F) + "%", i + i1 + 6 + i4, j1, i4, 18, false, -2057678);
      this.btn(
         g,
         mx,
         my,
         "set.tts",
         GridConfig.ttsOn ? "голос: " + Voice.get().label() : "голос выкл",
         i + i1 + 12 + i4 * 2,
         j1,
         k - i1 * 2 - 12 - i4 * 2,
         18,
         GridConfig.ttsOn,
         -9790904
      );
      Ui.caps(g, this.font, "озвучка: ключ fish.audio", i + i1, aint3[SET_KEY] - 12, -7699600, 1);
      int[] aint2 = this.fishKeyRect();
      Ui.well(g, aint2[0], aint2[1], aint2[2], aint2[3], this.fishKeyBox != null && this.fishKeyBox.isFocused());
      this.zone(mx, my, "set.fishkey", aint2[0], aint2[1], aint2[2], aint2[3], 0);
      int j4 = aint2[0] + aint2[2] + 4;
      this.btn(g, mx, my, "set.fishsite", "сайт", j4, aint2[1], 52, 16, false, -2057678);
      this.btn(g, mx, my, "set.fishtest", "проверка", j4 + 56, aint2[1], 64, 16, FishAlice.hasKey(), -9790904);
      String s = FishAlice.hasKey() ? "ключ есть · " + Voice.get().label() : "ключа нет — голос молчит. Нажми «сайт», создай ключ и вставь его сюда";
      g.text(this.font, Ui.fit(this.font, s, k - i1 * 2), i + i1, aint2[1] + 18, -7699600, false);
      j1 = aint3[SET_HUD];
      Ui.caps(g, this.font, "плашка и мини-карта", i + i1, j1 - 12, -7699600, 1);
      int k4 = k - i1 * 2 - 12;
      int l4 = k4 * 2 / 5;
      int j3 = (k4 - l4) / 2;
      this.btn(g, mx, my, "set.map", GridConfig.mapBtn(), i + i1, j1, l4, 18, GridConfig.mapOn, -2057678);
      this.btn(g, mx, my, "set.mapwin", GridConfig.winLabel(), i + i1 + 6 + l4, j1, j3, 18, false, -2057678);
      this.btn(
         g, mx, my, "set.crt", GridConfig.crtOn ? "шум экрана вкл" : "шум экрана выкл", i + i1 + 12 + l4 + j3, j1, k4 - l4 - j3, 18, GridConfig.crtOn, -2057678
      );
      int[] aint1 = this.gridOrigin();
      int k3 = aint1[1];
      Ui.caps(g, this.font, "привязка карты", i + i1, k3 - 26, -7699600, 1);
      g.text(this.font, "сдвиг по X и Z, размер клетки в блоках", i + i1, k3 - 14, -7699600, false);

      for (int l3 = 0; l3 < 4; l3++) {
         boolean flag1 = l3 == 0
            ? this.x0Box != null && this.x0Box.isFocused()
            : (
               l3 == 1
                  ? this.z0Box != null && this.z0Box.isFocused()
                  : (l3 == 2 ? this.cellBox != null && this.cellBox.isFocused() : this.cellZBox != null && this.cellZBox.isFocused())
            );
         Ui.well(g, aint1[0] + GRID_DX[l3] - 4, k3 - 2, GRID_BW[l3] + 8, 16, flag1);
      }

      this.btn(g, mx, my, "set.grid", "применить", i + i1, k3 + 20, (k - i1 * 2 - 6) / 2, 18, false, -2057678);
      this.btn(g, mx, my, "set.anchors", "сбросить привязку", i + i1 + 6 + (k - i1 * 2 - 6) / 2, k3 + 20, (k - i1 * 2 - 6) / 2, 18, false, -5092814);
   }

   private void drawBans(GuiGraphicsExtractor g, int mx, int my) {
      int i = 16;
      List<Detour.Item> list = Detour.items();
      int k = 320;
      String s = this.banKeep ? "Обход навсегда: останется и после перезахода в игру." : "Обход только для этого маршрута: пропадёт, когда снимешь цель.";
      String s1 = "Кнопки внизу убирают из пути текущий этаж, весь корпус или один проход — эту лестницу, лифт или дверь.";
      List<String> list1 = new ArrayList<>(Help.wrap(this.font, s, k - i * 2));
      list1.addAll(Help.wrap(this.font, s1, k - i * 2));
      int l = list1.size() * 10;
      int i5 = i * 2 + 14 + 16 + 4 + l + 8 + 8 + 16;
      int j5 = (this.height - 44 - this.topH() - 8 - i5) / 13;
      int j = Math.max(1, Math.min(Math.min(12, j5), list.size()));
      this.banOver = Math.max(0, list.size() - j);
      this.banScroll = Math.max(0, Math.min(this.banOver, this.banScroll));
      int i1 = i5 + j * 13;
      int j1 = this.viewL();
      int k1 = this.height - 44 - i1 - 4;
      if (k1 < this.topH() + 4) {
         k1 = this.topH() + 4;
      }

      int l1 = list.isEmpty() ? -2057678 : -5092814;
      Ui.glass(g, j1, k1, k, i1, l1);
      this.zone(mx, my, "ban.panel", j1, k1, k, i1, 0);
      Ui.caps(g, this.font, "обход", j1 + i, k1 + i, l1, 1);
      int i2 = k1 + i + 14;
      int j2 = k - i * 2;
      int k2 = j2 / 2;
      boolean flag = this.zone(mx, my, "ban.keep", j1 + i, i2, k2, 16, 0);
      boolean flag1 = this.zone(mx, my, "ban.keep", j1 + i + k2, i2, j2 - k2, 16, 1);
      Ui.well(g, j1 + i, i2, j2, 16, false);
      if (!this.banKeep) {
         Ui.plate(g, j1 + i + 1, i2 + 1, k2 - 2, 14, flag, true, -2057678);
      } else {
         Ui.plate(g, j1 + i + k2 + 1, i2 + 1, j2 - k2 - 2, 14, flag1, true, -5092814);
      }

      g.text(
         this.font, "маршрут", j1 + i + (k2 - this.font.width("маршрут")) / 2, Ui.midY(i2, 16, 8), this.banKeep && !flag ? -10857144 : -1647420, false
      );
      String s2 = Words.keep();
      g.text(this.font, s2, j1 + i + k2 + (j2 - k2 - this.font.width(s2)) / 2, Ui.midY(i2, 16, 8), !this.banKeep && !flag1 ? -10857144 : -1647420, false);
      int l2 = this.banKeep ? -5092814 : -10857144;
      int i3 = i2 + 20;

      for (String s3 : list1) {
         g.text(this.font, s3, j1 + i, i3, l2, false);
         i3 += 10;
      }

      int l3 = i3 + 8;
      if (list.isEmpty()) {
         g.text(this.font, "список пуст: ничего не обходим", j1 + i, l3 + 2, -10857144, false);
      } else {
         for (int i4 = 0; i4 < j; i4++) {
            Detour.Item detour$item = list.get(i4 + this.banScroll);
            int j3 = l3 + i4 * 13;
            boolean flag2 = this.zone(mx, my, "ban.drop", j1 + i, j3, k - i * 2, 12, i4 + this.banScroll);
            String s4 = detour$item.keep() ? "●" : "·";
            int k3 = flag2 ? -1647420 : (detour$item.keep() ? -5092814 : -7699600);
            g.text(this.font, s4, j1 + i, j3, k3, false);
            Ui.full(g, this.font, detour$item.label(), j1 + i + 8, j3, k - i * 2 - 18, 9, k3);
            g.text(this.font, "×", j1 + k - i - 8, j3, flag2 ? -5092814 : -10857144, false);
         }

         this.scrollBar(g, j1 + k - i, l3, j * 13 - 3, j, list.size(), this.banScroll);
      }

      int j4 = k1 + i1 - i - 16;
      int k4 = (k - i * 2 - 8) / 3;
      int l4 = this.banKeep ? -5092814 : -2057678;
      this.btn(g, mx, my, "ban.floor", this.banKeep ? "этаж*" : "этаж", j1 + i, j4, k4, 16, false, l4);
      this.btn(g, mx, my, "ban.block", this.banKeep ? "корпус*" : "корпус", j1 + i + k4 + 4, j4, k4, 16, false, l4);
      this.btn(g, mx, my, "ban.step", this.banKeep ? "проход*" : "проход", j1 + i + (k4 + 4) * 2, j4, k4, 16, false, l4);
   }

   private Help.Page[] book() {
      String s = SamosborNavClient.keySignature();
      if (this.bookCache == null || !s.equals(this.bookKeys)) {
         this.bookCache = Help.book();
         this.bookKeys = s;
      }

      return this.bookCache;
   }

   private void drawHelp(GuiGraphicsExtractor g, int mx, int my) {
      Help.Page[] ahelp$page = this.book();
      this.helpPage = Math.max(0, Math.min(ahelp$page.length - 1, this.helpPage));
      Help.Page help$page = ahelp$page[this.helpPage];
      int i = Ui.inner();
      int j = Math.min(460, this.width - 20);
      int k = Math.min(372, this.height - 16);
      int l = (this.width - j) / 2;
      int i1 = (this.height - k) / 2;
      g.fill(0, 0, this.width, this.height, -1727723767);
      Ui.glass(g, l, i1, j, k, -2057678);
      this.zone(mx, my, "help", l, i1, j, k, 0);
      g.fill(l + i, i1 + i, l + i + 3, i1 + i + 10, -2057678);
      Ui.caps(g, this.font, "справка", l + i + 8, i1 + i, -2057678, 1);
      String s = this.helpPage + 1 + " / " + ahelp$page.length;
      int j1 = 78;
      this.btn(g, mx, my, "help.close", "закрыть", l + j - i - j1, i1 + i, j1, 16, false, -2057678);
      Ui.hLine(g, l + i, i1 + i + 20, j - i * 2, Ui.alpha(-11909832, 0.9F));
      int k1 = 74;
      int l1 = l + i;
      int i2 = l1 + k1 + 6;
      int j2 = j - i * 2 - k1 - 6;
      int k2 = i1 + i + 26;
      int l2 = 34;
      int i3 = k - i - k2 + i1 - l2;

      for (int j3 = 0; j3 < ahelp$page.length; j3++) {
         int k3 = k2 + j3 * 16;
         boolean flag = j3 == this.helpPage;
         boolean flag1 = this.zone(mx, my, "help.topic", l1, k3, k1, 15, j3);
         Ui.plate(g, l1, k3, k1, 15, flag1, flag, -2057678);
         String s1 = Ui.fit(this.font, ahelp$page[j3].title(), k1 - 8);
         g.text(this.font, s1, l1 + 4, Ui.labelY(k3, 15), Ui.plateInk(flag, flag1, -2057678), false);
      }

      Ui.well(g, i2, k2, j2, i3, false);
      int k5 = 12;
      this.helpOver = 0;
      if ("keys".equals(help$page.kind())) {
         Help.drawKeys(g, this.font, i2 + k5, k2 + k5, j2 - k5 * 2, i3 - k5 * 2);
      } else {
         int l5 = j2 - k5 * 2 - 8;
         int j6 = Math.min(92, l5 * 2 / 5);
         int l6 = 10;
         int j7 = i2 + k5 + j6 + l6;
         int l3 = l5 - j6 - l6;
         Help.Entry[] ahelp$entry = help$page.lines();
         List<List<Help.Line>> list = new ArrayList<>();
         int[] aint = new int[ahelp$entry.length];
         int i4 = 0;

         for (int j4 = 0; j4 < ahelp$entry.length; j4++) {
            boolean flag2 = HelpArt.wide(ahelp$entry[j4].fig());
            List<Help.Line> list1 = Help.lines(this.font, ahelp$entry[j4].body(), flag2 ? l5 : l3);
            list.add(list1);
            int k4 = 12 + Help.height(list1);
            if (flag2) {
               aint[j4] = 90 + k4 + 12;
            } else {
               int l4 = ahelp$entry[j4].fig().isEmpty() ? 0 : 62;
               aint[j4] = Math.max(k4, l4) + 12;
            }

            i4 += aint[j4];
         }

         int i8 = i3 - k5 * 2;
         this.helpOver = Math.max(0, i4 - 12 - i8);
         this.helpScroll = Math.max(0, Math.min(this.helpOver, this.helpScroll));
         int j8 = k2 + k5 - this.helpScroll;
         int k8 = i2 + k5;
         Ui.clip(g, k8, k2 + k5, j2 - k5 * 2, i8, () -> {
            int j9 = j8;

            for (int k9 = 0; k9 < ahelp$entry.length; k9++) {
               int l9 = aint[k9] - 12;
               if (j9 + l9 >= k2 && j9 <= k2 + i3) {
                  if (k9 > 0) {
                     Ui.hLine(g, k8, j9 - 6, l5, Ui.alpha(-11909832, 0.7F));
                  }

                  String s2 = ahelp$entry[k9].fig();
                  boolean flag5 = HelpArt.wide(s2);
                  int i10 = flag5 ? k8 : j7;
                  int j10 = j9;
                  if (flag5) {
                     g.fill(k8, j9, k8 + l5, j9 + 84, 771751936);
                     Ui.box(g, k8, j9, l5, 84, Ui.alpha(-11909832, 0.8F));
                     HelpArt.draw(g, this.font, s2, k8 + 6, j9 + 4, l5 - 12, 76);
                     j10 = j9 + 84 + 6;
                  } else if (!s2.isEmpty()) {
                     g.fill(k8, j9, k8 + j6, j9 + l9, 771751936);
                     Ui.box(g, k8, j9, j6, l9, Ui.alpha(-11909832, 0.8F));
                     HelpArt.draw(g, this.font, s2, k8 + 5, j9 + 4, j6 - 10, l9 - 8);
                  }

                  g.text(this.font, ahelp$entry[k9].head(), i10, j10 + 1, -2057678, false);
                  Help.drawLines(g, this.font, list.get(k9), i10, j10 + 13, -7699600, -2057678);
               }

               j9 += aint[k9];
            }
         });
         if (this.helpOver > 0) {
            int l8 = i2 + j2 - 5;
            int i9 = i8;
            g.fill(l8, k2 + k5, l8 + 2, k2 + k5 + i9, -14801618);
            int i5 = Math.max(12, i9 * i8 / Math.max(1, i4));
            int j5 = k2 + k5 + (int)Math.round((i9 - i5) * ((double)this.helpScroll / this.helpOver));
            g.fill(l8, j5, l8 + 2, j5 + i5, Ui.alpha(-2057678, 0.9F));
         }
      }

      int i6 = i1 + k - i - 28;
      int k6 = l + i;
      int i7 = this.font.width(Help.MAP_DISCORD_HINT);
      boolean flag3 = this.zone(mx, my, "help.discord", k6, i6 - 2, i7 + 2, 12, 0);
      g.text(this.font, Help.MAP_DISCORD_HINT, k6, i6, flag3 ? -2057678 : -7699600, false);
      g.text(this.font, s, k6 + i7 + 8, i6, -10857144, false);
      g.text(this.font, Help.AUTHOR, k6, i6 + 11, -10857144, false);
      this.btn(g, mx, my, "help.prev", "◀", l + j - i - 40 - 4 - 40, i1 + k - i - 16, 40, 16, false, -2057678);
      this.btn(g, mx, my, "help.next", "▶", l + j - i - 40, i1 + k - i - 16, 40, 16, false, -2057678);
   }

   private void drawTour(GuiGraphicsExtractor g, int mx, int my) {
      Help.Step[] ahelp$step = Help.walk();
      int i = ahelp$step.length;
      if (i == 0) {
         this.tour = -1;
      } else {
         int j = Math.max(0, Math.min(i - 1, this.tour));
         List<int[]> list = this.tourHoles(j);
         this.dimAround(g, list);
         Help.Step help$step = ahelp$step[j];
         int k = Ui.inner();
         int l = Math.min(340, this.width - 24);
         int i1 = l - k * 2;
         List<String> list1 = Help.wrap(this.font, help$step.say(), i1);
         if (list1.isEmpty()) {
            list1 = List.of("");
         }

         List<String> list2 = Help.wrap(this.font, help$step.needDo(), i1 - 10);
         if (list2.isEmpty()) {
            list2 = List.of("");
         }

         int j1 = Math.max(16, list2.size() * 10 + 6);
         int k1 = k + 14 + list1.size() * 10 + 6 + j1 + 8 + 16 + k;
         int[] aint = this.placeTourCard(l, k1, list);
         int l1 = aint[0];
         int i2 = aint[1];
         Ui.glass(g, l1, i2, l, k1, -2057678);
         this.zone(mx, my, "tour", l1, i2, l, k1, 0);
         Ui.caps(g, this.font, j + 1 + " · " + help$step.title(), l1 + k, i2 + k, -2057678, 1);
         String s = j + 1 + " / " + i;
         g.text(this.font, s, l1 + l - k - this.font.width(s), i2 + k, -10857144, false);
         int j2 = i2 + k + 16;

         for (String s1 : list1) {
            g.text(this.font, s1, l1 + k, j2, -1647420, false);
            j2 += 10;
         }

         int l2 = j2 + 4;
         int i3 = Ui.alpha(-2057678, 0.35F + 0.35F * Ui.pulse(1400));
         Ui.well(g, l1 + k, l2, l - k * 2, j1, true);
         g.fill(l1 + k, l2, l1 + k + 3, l2 + j1, i3);
         int k2 = l2 + 3;

         for (String s2 : list2) {
            g.text(this.font, s2, l1 + k + 6, k2, -2057678, false);
            k2 += 10;
         }

         int j3 = i2 + k1 - k - 16;
         int k3 = 72;
         if (j > 0) {
            this.btn(g, mx, my, "tour.prev", "назад", l1 + k, j3, k3, 16, false, -2057678);
         }

         if ("tour.nii".equals(help$step.need())) {
            this.btn(g, mx, my, "tour.nii", "вступить", l1 + (l - k3) / 2, j3, k3, 16, false, -9790904);
         }

         this.btn(g, mx, my, "tour.close", "закрыть", l1 + l - k - k3, j3, k3, 16, false, -10857144);
      }
   }

   private void dimAround(GuiGraphicsExtractor g, List<int[]> holes) {
      List<int[]> list = new ArrayList<>();
      list.add(new int[]{0, 0, this.width, this.height});
      List<int[]> list1 = new ArrayList<>();

      for (int[] aint : holes) {
         int[] aint1 = this.clampHole(aint);
         if (aint1 != null) {
            list = punch(list, aint1);
            list1.add(aint1);
         }
      }

      int i = -1728053248;

      for (int[] aint2 : list) {
         if (aint2[2] > 0 && aint2[3] > 0) {
            g.fill(aint2[0], aint2[1], aint2[0] + aint2[2], aint2[1] + aint2[3], i);
         }
      }

      for (int[] aint3 : list1) {
         Skin.bracket(g, aint3[0] - 2, aint3[1] - 2, aint3[2] + 4, aint3[3] + 4, 6, -2057678);
      }
   }

   private int[] clampHole(int[] r) {
      if (r == null) {
         return null;
      }

      int i = Math.max(0, r[0]);
      int j = Math.max(0, r[1]);
      int k = Math.min(r[2], this.width - i);
      int l = Math.min(r[3], this.height - j);
      return k >= 6 && l >= 6 ? new int[]{i, j, k, l} : null;
   }

   private static List<int[]> punch(List<int[]> dark, int[] hole) {
      List<int[]> list = new ArrayList<>();
      int i = hole[0];
      int j = hole[1];
      int k = hole[0] + hole[2];
      int l = hole[1] + hole[3];

      for (int[] aint : dark) {
         int i1 = Math.max(aint[0], i);
         int j1 = Math.max(aint[1], j);
         int k1 = Math.min(aint[0] + aint[2], k);
         int l1 = Math.min(aint[1] + aint[3], l);
         if (i1 < k1 && j1 < l1) {
            if (aint[1] < j1) {
               list.add(new int[]{aint[0], aint[1], aint[2], j1 - aint[1]});
            }

            if (aint[1] + aint[3] > l1) {
               list.add(new int[]{aint[0], l1, aint[2], aint[1] + aint[3] - l1});
            }

            if (aint[0] < i1) {
               list.add(new int[]{aint[0], j1, i1 - aint[0], l1 - j1});
            }

            if (aint[0] + aint[2] > k1) {
               list.add(new int[]{k1, j1, aint[0] + aint[2] - k1, l1 - j1});
            }
         } else {
            list.add(aint);
         }
      }

      return list;
   }

   private List<int[]> tourHoles(int i) {
      List<int[]> list = new ArrayList<>();
      int[] aint = this.open != null ? this.fat(this.paletteRect(), 3) : null;
      switch (i) {
         case 0:
            this.addHole(list, this.fieldHole(true));
            break;
         case 1:
            this.addHole(list, aint != null ? aint : this.fieldHole(true));
            break;
         case 2:
            this.addHole(list, this.fieldHole(false));
            break;
         case 3:
            this.addHole(list, aint != null ? aint : this.fieldHole(false));
            break;
         case 4:
            this.addHole(list, this.mapHole());
            break;
         case 5:
            this.addHole(list, this.ladderHole());
            break;
         case 6:
            this.addHole(list, this.inspectId >= 0 ? this.tourCardSpot() : this.mapHole());
            break;
         case 7:
            this.addHole(list, this.fat(this.hotPad("card.dest", this.tourCardSpot()), 3));
            break;
         case 8:
            this.addHole(list, this.fat(this.hotPad("btn.guide", this.bottomGuess("за мной", 72)), 3));
            break;
         case 9:
            this.addHole(list, this.fat(this.hotPad("btn.bans", this.bottomGuess("обход", 0)), 3));
            break;
         case 10:
            this.addHole(list, this.fat(this.hotPad("btn.legend", this.topGuess("?", 22)), 3));
            break;
         case 11:
            this.addHole(list, this.fat(this.hotPad("tour.nii", this.tourCardSpot()), 3));
            break;
         default:
            this.addHole(list, this.mapHole());
      }

      return list;
   }

   private List<int[]> tourClicks(int i) {
      List<int[]> list = new ArrayList<>(this.tourHoles(i));
      if (i == 6) {
         this.addHole(list, this.mapHole());
      }

      if ((i == 1 || i == 3) && this.open != null) {
         this.addHole(list, this.fat(this.paletteRect(), 3));
      }

      return list;
   }

   private boolean inTourHole(int mx, int my) {
      for (int[] aint : this.tourClicks(Math.max(0, this.tour))) {
         if (Ui.hit(mx, my, aint[0], aint[1], aint[2], aint[3])) {
            return true;
         }
      }

      return false;
   }

   private void addHole(List<int[]> out, int[] r) {
      int[] aint = this.clampHole(r);
      if (aint != null) {
         out.add(aint);
      }
   }

   private int[] fat(int[] r, int p) {
      return r == null ? null : new int[]{r[0] - p, r[1] - p, r[2] + p * 2, r[3] + p * 2};
   }

   private int[] fieldHole(boolean from) {
      int[] aint = this.fieldRect(from);
      return new int[]{aint[0] - 4, aint[1] - 4, aint[2] + 8, aint[3] + 8};
   }

   private int[] mapHole() {
      return new int[]{this.viewL() - 2, this.viewT() - 2, Math.max(40, this.viewR() - this.viewL() + 4), Math.max(40, this.viewB() - this.viewT() + 4)};
   }

   private int[] ladderHole() {
      return this.fat(this.hotPad("ladder", new int[]{8, this.viewT(), 38, 80}), 2);
   }

   private int[] placeTourCard(int cw, int ch, List<int[]> holes) {
      List<int[]> list = new ArrayList<>();
      if (!holes.isEmpty()) {
         int[] aint = holes.get(0);
         list.add(new int[]{this.clampX(aint[0], cw), aint[1] + aint[3] + 8});
         list.add(new int[]{this.clampX(aint[0], cw), aint[1] - ch - 8});
         list.add(new int[]{aint[0] + aint[2] + 8, this.clampY(aint[1], ch)});
         list.add(new int[]{aint[0] - cw - 8, this.clampY(aint[1], ch)});
      }

      list.add(new int[]{(this.width - cw) / 2, this.height - 44 - ch - 8});
      list.add(new int[]{this.viewL() + 6, this.viewB() - ch - 6});
      list.add(new int[]{8, this.topH() + 8});

      for (int[] aint1 : list) {
         if (this.cardFits(aint1[0], aint1[1], cw, ch, holes)) {
            return aint1;
         }
      }

      return new int[]{this.clampX(this.viewL() + 6, cw), this.clampY(this.viewB() - ch - 6, ch)};
   }

   private int clampX(int x, int cw) {
      return Math.max(4, Math.min(x, this.width - cw - 4));
   }

   private int clampY(int y, int ch) {
      return Math.max(4, Math.min(y, this.height - ch - 4));
   }

   private boolean cardFits(int x, int y, int cw, int ch, List<int[]> holes) {
      if (x >= 4 && y >= 4 && x + cw <= this.width - 4 && y + ch <= this.height - 4) {
         for (int[] aint : holes) {
            if (x < aint[0] + aint[2] && x + cw > aint[0] && y < aint[1] + aint[3] && y + ch > aint[1]) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private int[] bottomGuess(String label, int extraRight) {
      int i = this.btnW(label);
      return new int[]{this.width - 8 - extraRight - i, this.height - 44 + 14, i, 16};
   }

   private int[] topGuess(String label, int extraRight) {
      int i = this.btnW(label);
      return new int[]{this.width - 8 - extraRight - i, 13, i, 16};
   }

   private int[] hotPad(String id, int[] fallback) {
      for (int i = this.hots.size() - 1; i >= 0; i--) {
         NavScreen.Hot navscreen$hot = this.hots.get(i);
         if (id.equals(navscreen$hot.id())) {
            return new int[]{navscreen$hot.x() - 2, navscreen$hot.y() - 2, navscreen$hot.w() + 4, navscreen$hot.h() + 4};
         }
      }

      return fallback;
   }

   /** Нажимаемые зоны последнего кадра с этим началом id, {x, y, w, h}: для проверки в настоящем клиенте. */
   List<int[]> spots(String id) {
      return this.hots.stream().filter(h -> h.id().startsWith(id)).map(h -> new int[]{h.x(), h.y(), h.w(), h.h()}).toList();
   }

   private int[] tourCardSpot() {
      MapData.Block mapdata$block = this.inspectId >= 0 ? MapData.byId(this.inspectId) : null;
      if (mapdata$block != null) {
         BlockCard.Place blockcard$place = this.cardPlace(mapdata$block, this.inspectSlot, true);
         return new int[]{blockcard$place.x() - 2, blockcard$place.y() - 2, blockcard$place.w() + 4, blockcard$place.h() + 4};
      } else {
         return new int[]{this.viewL(), this.viewB() - 120, 240, 120};
      }
   }

   private void drawPinsOnMap(GuiGraphicsExtractor g, int mx, int my) {
      List<PinStore.Pin> list = PinStore.all();
      List<int[]> list1 = new ArrayList<>();
      int i = 0;
      int j = 0;
      String s = null;

      for (int k = 0; k < list.size(); k++) {
         PinStore.Pin pinstore$pin = list.get(k);
         MapData.Block mapdata$block = MapData.byId(pinstore$pin.blockId);
         if (mapdata$block != null && this.layer == mapdata$block.layer + pinstore$pin.floor) {
            int[] aint = this.blockRect(mapdata$block);
            String s1 = PinStore.mark(pinstore$pin);
            int l = Math.max(9, this.font.width(s1) + 4);
            int i1 = 9;
            int j1 = 0;

            for (int k1 = 0; k1 < k; k1++) {
               PinStore.Pin pinstore$pin1 = list.get(k1);
               if (pinstore$pin1.blockId == pinstore$pin.blockId && pinstore$pin1.floor == pinstore$pin.floor) {
                  j1++;
               }
            }

            int l2 = aint[2] - l + 1;
            int i3 = aint[1] - i1 + 2 - j1 * (i1 + 1);

            for (int[] aint1 : list1) {
               if (l2 < aint1[0] + aint1[2] && l2 + l > aint1[0] && i3 < aint1[1] + aint1[3] && i3 + i1 > aint1[1]) {
                  i3 = aint1[1] - i1 - 1;
               }
            }

            list1.add(new int[]{l2, i3, l, i1});
            boolean flag = "pin".equals(NavApp.destKind) && pinstore$pin.id.equals(NavApp.destType);
            boolean flag1 = this.zone(mx, my, "map.pin", l2, i3, l, i1, k);
            int l1 = !flag1 && !flag ? -2057678 : -9790904;
            g.fill(l2 - 1, i3 - 1, l2 + l + 1, i3 + i1 + 1, -939524096);
            g.fill(l2, i3, l2 + l, i3 + i1, !flag && !flag1 ? -938208756 : -535555572);
            Ui.box(g, l2, i3, l, i1, l1);
            g.text(this.font, s1, l2 + 2, i3 + 1, l1, false);
            if (flag1) {
               s = PinStore.title(pinstore$pin);
               i = l2;
               j = i3;
            }
         }
      }

      if (s != null) {
         int i2 = this.font.width(s) + 6;
         int j2 = i - i2 - 2;
         if (j2 < this.viewL()) {
            j2 = i + 12;
         }

         int k2 = j - 11;
         if (k2 < this.viewT()) {
            k2 = j + 11;
         }

         g.fill(j2 - 1, k2 - 1, j2 + i2 + 1, k2 + 11, -536870912);
         g.fill(j2, k2, j2 + i2, k2 + 10, -535555572);
         g.text(this.font, s, j2 + 3, k2 + 1, -1647420, false);
      }
   }

   private void drawLookMarks(GuiGraphicsExtractor g, int mx, int my) {
      this.lookHits.clear();
      if (this.lookType != null && MapData.ready) {
         int i = 0;
         int j = 0;
         String s = null;

         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            int k = 0;

            for (MapData.Place mapdata$place : mapdata$block.places) {
               if (this.lookType.equals(mapdata$place.type)) {
                  int l = mapdata$block.slotOfPlace(mapdata$place);
                  this.lookHits.add(new NavScreen.LookAt(mapdata$block, mapdata$place, l));
                  int[] aint = this.blockRect(mapdata$block);
                  int i1 = 10;
                  int j1 = aint[0] + 1;
                  int k1 = aint[1] + 1 + k * (i1 + 1);
                  k++;
                  boolean flag = this.layer == mapdata$block.layer + l;
                  int l1 = this.lookHits.size() - 1;
                  boolean flag1 = this.zone(mx, my, "look.mark", j1, k1, i1 + 2, i1 + 2, l1);
                  boolean flag2 = mapdata$block.hazardous();
                  int i2 = flag1 ? -1 : (flag2 ? -5092814 : (flag ? -2057678 : -8760296));
                  String s1 = SiteIcons.place(mapdata$place.type);
                  g.fill(j1, k1, j1 + i1 + 2, k1 + i1 + 2, !flag && !flag1 ? -1609297396 : -535555572);
                  if (s1 != null) {
                     SiteIcons.draw(g, s1, j1 + 1, k1 + 1, i1, i2, true);
                  } else {
                     String s2 = MapData.placeIcon(mapdata$place.type);
                     g.text(this.font, s2, j1 + 1, k1 + 2, i2, false);
                  }

                  if (flag1) {
                     s = mapdata$place.label()
                        + " · "
                        + mapdata$block.name
                        + " эт."
                        + mapdata$block.displayFloor(l)
                        + (flag2 ? " · не работает: корпус " + Style.TYPE_RU.getOrDefault(mapdata$block.type, mapdata$block.type) : "");
                     i = j1;
                     j = k1;
                  }
               }
            }
         }

         if (s != null) {
            int j2 = this.font.width(s) + 6;
            int k2 = i + 14;
            if (k2 + j2 > this.viewR()) {
               k2 = i - j2 - 2;
            }

            int l2 = j - 1;
            g.fill(k2 - 1, l2 - 1, k2 + j2 + 1, l2 + 11, -536870912);
            g.fill(k2, l2, k2 + j2, l2 + 10, -535555572);
            g.text(this.font, s, k2 + 3, l2 + 1, -1647420, false);
         }
      }
   }

   private void drawLookPanel(GuiGraphicsExtractor g, int mx, int my) {
      List<String> list = this.lookKeys();
      int i = Ui.inner();
      int j = 16;
      int k = Math.max(1, Math.min(list.size(), Math.max(8, (this.viewB() - this.viewT() - 56) / j)));
      this.lookScroll = Math.max(0, Math.min(Math.max(0, list.size() - k), this.lookScroll));
      int l = 220;
      int i1 = i * 2 + k * j + 22;
      int j1 = this.viewL();
      int k1 = this.topH() + 4;
      if (k1 + i1 > this.height - 44 - 4) {
         k1 = Math.max(this.topH() + 4, this.height - 44 - 4 - i1);
      }

      Ui.glass(g, j1, k1, l, i1, -2057678);
      this.zone(mx, my, "look.panel", j1, k1, l, i1, 0);
      int l1 = k1 + i;
      if (list.isEmpty()) {
         g.text(this.font, Ui.fit(this.font, "мест на карте пока нет", l - i * 2), j1 + i, l1 + 2, -10857144, false);
      } else {
         for (int i2 = 0; i2 < k; i2++) {
            int j2 = i2 + this.lookScroll;
            if (j2 >= list.size()) {
               break;
            }

            String s = list.get(j2);
            int k2 = l1 + i2 * j;
            boolean flag = s.equals(this.lookType);
            boolean flag1 = this.zone(mx, my, "look.row", j1 + i, k2, l - i * 2, j, j2);
            if (flag1 || flag) {
               Ui.scrim(g, j1 + i, k2, l - i * 2, j - 1, flag ? 872415231 : 352321535, 352321535);
            }

            String s1 = SiteIcons.place(s);
            int l2 = !flag && !flag1 ? -1647420 : -2057678;
            if (s1 != null) {
               SiteIcons.draw(g, s1, j1 + i + 1, k2 + 3, 10, l2);
            } else {
               g.text(this.font, MapData.placeIcon(s), j1 + i + 1, k2 + 4, l2, false);
            }

            int i3 = this.lookCount(s);
            String s2 = MapData.placeLabel(s);
            Ui.full(g, this.font, s2, j1 + i + 16, k2 + 4, l - i * 2 - 40, 9, l2);
            g.text(this.font, String.valueOf(i3), j1 + l - i - 4 - this.font.width(String.valueOf(i3)), k2 + 4, -7699600, false);
         }
      }

      int j3 = k1 + i1 - i - 16;
      this.btn(g, mx, my, "look.clear", this.lookType == null ? "закрыть" : "снять", j1 + i, j3, l - i * 2, 16, this.lookType != null, -5092814);
   }

   private List<String> lookKeys() {
      List<String> list = MapData.placeTypes();
      List<String> list1 = new ArrayList<>();

      for (String s : Style.PLACE_TOP) {
         if (list.contains(s)) {
            list1.add(s);
         }
      }

      List<String> list2 = new ArrayList<>();

      for (String s1 : list) {
         if (!list1.contains(s1)) {
            list2.add(s1);
         }
      }

      list2.sort(Comparator.comparing(MapData::placeLabel));
      list1.addAll(list2);
      return list1;
   }

   private int lookCount(String type) {
      int i = 0;

      for (MapData.Block mapdata$block : MapData.BLOCKS) {
         for (MapData.Place mapdata$place : mapdata$block.places) {
            if (type.equals(mapdata$place.type)) {
               i++;
            }
         }
      }

      return i;
   }

   private void pickLook(int i) {
      List<String> list = this.lookKeys();
      if (i >= 0 && i < list.size()) {
         String s = list.get(i);
         if (s.equals(this.lookType)) {
            this.lookType = null;
            NavApp.status = "точки калибровки стёрты";
            Sfx.click();
         } else {
            this.lookType = s;
            int ix = this.lookCount(s);
            NavApp.status = MapData.placeLabel(s) + " · " + ix;
            Sfx.confirm();
         }
      }
   }

   private void jumpLook(int i) {
      if (i >= 0 && i < this.lookHits.size()) {
         NavScreen.LookAt navscreen$lookat = this.lookHits.get(i);
         this.layer = navscreen$lookat.b.layer + navscreen$lookat.slot;
         this.clampLayer();
         this.disableFollow();
         this.inspectId = navscreen$lookat.b.id;
         this.inspectSlot = navscreen$lookat.slot;
         this.pingId = navscreen$lookat.b.id;
         this.pingUntil = System.currentTimeMillis() + 2800L;
         int[] aint = this.blockRect(navscreen$lookat.b);
         this.mapX = this.mapX + ((this.viewL() + this.viewR()) / 2.0 - (aint[0] + aint[2]) / 2.0);
         this.mapY = this.mapY + ((this.viewT() + this.viewB()) / 2.0 - (aint[1] + aint[3]) / 2.0);
         NavApp.status = navscreen$lookat.p.label() + " · " + navscreen$lookat.b.name + " эт." + navscreen$lookat.b.displayFloor(navscreen$lookat.slot);
         Sfx.ping();
      }
   }

   private int[] pinRect() {
      int i = Math.min(348, this.width - 36);
      int j = 276;
      return new int[]{(this.width - i) / 2, (this.height - j) / 2, i, j};
   }

   private void drawPinDlg(GuiGraphicsExtractor g, int mx, int my) {
      int[] aint = this.pinRect();
      int i = aint[0];
      int j = aint[1];
      int k = aint[2];
      int l = aint[3];
      int i1 = Ui.inner();
      g.fill(0, 0, this.width, this.height, -1727723767);
      Ui.glass(g, i, j, k, l, -2057678);
      this.zone(mx, my, "pin.dlg", i, j, k, l, 0);
      g.fill(i + i1, j + i1, i + i1 + 3, j + i1 + 10, -2057678);
      Ui.caps(g, this.font, this.pinEditId == null ? "новая метка" : "имя метки", i + i1 + 8, j + i1, -2057678, 1);
      MapData.Block mapdata$block = MapData.byId(this.pinBlock);
      String s = mapdata$block == null ? this.pinWhere : mapdata$block.name + " · эт. " + mapdata$block.displayFloor(this.pinFloor);
      boolean flag = mapdata$block != null && this.pinFloor > mapdata$block.minSlot();
      boolean flag1 = mapdata$block != null && this.pinFloor < mapdata$block.maxSlot();
      int j1 = j + i1 + 16;
      boolean flag2 = this.zone(mx, my, "pin.floor-", i + i1, j1, 16, 16, 0);
      boolean flag3 = this.zone(mx, my, "pin.floor+", i + k - i1 - 16, j1, 16, 16, 0);
      Ui.plate(g, i + i1, j1, 16, 16, flag2, flag, -2057678);
      Ui.plate(g, i + k - i1 - 16, j1, 16, 16, flag3, flag1, -2057678);
      g.text(this.font, "◀", i + i1 + 4, j1 + 4, flag ? (flag2 ? -1 : -1647420) : -7699600, false);
      g.text(this.font, "▶", i + k - i1 - 12, j1 + 4, flag1 ? (flag3 ? -1 : -1647420) : -7699600, false);
      Ui.full(g, this.font, s, i + i1 + 20, j1 + 4, k - i1 * 2 - 40, 9, -1647420);
      int k1 = j + i1 + 38;
      Ui.well(g, i + i1, k1, k - i1 * 2, 16, this.pinName != null && this.pinName.isFocused());
      this.zone(mx, my, "pin.field", i + i1, k1, k - i1 * 2, 16, 0);
      String s1 = this.pinEditId == null ? "напиши имя метки или корпус из списка. Enter — поставить." : "новое имя метки. Пусто — останутся корпус и этаж.";
      g.text(this.font, Ui.fit(this.font, s1, k - i1 * 2), i + i1, k1 + 20, -7699600, false);
      this.rebuildPinRows();
      int l1 = k1 + 32;
      int i2 = Math.max(16, j + l - i1 - 20 - l1);
      this.drawRows(g, mx, my, i, l1, k, i2, 15);
      int j2 = j + l - i1 - 16;
      int k2 = 4;
      int l2 = (k - i1 * 2 - k2 * 3) / 4;
      this.btn(g, mx, my, "pin.cancel", "отмена", i + i1, j2, l2, 16, false, -2057678);
      this.btn(g, mx, my, "pin.here", "здесь", i + i1 + l2 + k2, j2, l2, 16, false, -2057678);
      this.btn(g, mx, my, "pin.map", "на карте", i + i1 + (l2 + k2) * 2, j2, l2, 16, false, -2057678);
      this.btn(
         g, mx, my, "pin.ok", this.pinEditId == null ? "поставить" : "сохранить", i + i1 + (l2 + k2) * 3, j2, k - i1 * 2 - (l2 + k2) * 3, 16, false, -9790904
      );
   }

   private boolean zone(int mx, int my, String id, int x, int y, int w, int h, int data) {
      if (this.zoneClip != null) {
         int i = Math.max(y, this.zoneClip[0]);
         h = Math.min(y + h, this.zoneClip[1]) - i;
         y = i;
         if (h <= 0) {
            return false;
         }
      }

      this.hots.add(new NavScreen.Hot(id, x, y, w, h, data));
      boolean flag = Ui.hit(mx, my, x, y, w, h);
      if (flag) {
         this.hoverId = id + ":" + data;
      }

      return flag;
   }

   private boolean zoneSink(String id, int x, int y, int w, int h, int data) {
      return this.zone(this.paintMx, this.paintMy, id, x, y, w, h, data);
   }

   private NavScreen.Hot pick(int mx, int my) {
      return this.pick(mx, my, false);
   }

   private NavScreen.Hot pick(int mx, int my, boolean skipTour) {
      for (int i = this.hots.size() - 1; i >= 0; i--) {
         NavScreen.Hot navscreen$hot = this.hots.get(i);
         if ((!skipTour || !navscreen$hot.id().startsWith("tour"))
            && Ui.hit(mx, my, navscreen$hot.x(), navscreen$hot.y(), navscreen$hot.w(), navscreen$hot.h())) {
            return navscreen$hot;
         }
      }

      return null;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent ev, boolean doubled) {
      NavScreen.Hot navscreen$hot = this.pick((int)ev.x(), (int)ev.y());
      if (navscreen$hot != null) {
         this.pressId = navscreen$hot.id();
         this.pressUntil = System.currentTimeMillis() + 150L;
      }

      try {
         return this.onClick(ev, doubled);
      } catch (Throwable throwable) {
         System.err.println("[samosbor-nav] сбой клика: " + throwable);
         return true;
      }
   }

   private boolean onClick(MouseButtonEvent ev, boolean doubled) {
      int i = (int)ev.x();
      int j = (int)ev.y();
      if (this.tour >= 0) {
         NavScreen.Hot navscreen$hot = this.pick(i, j);
         String s = navscreen$hot == null ? "" : navscreen$hot.id();
         if ("tour.prev".equals(s)) {
            this.tour = Math.max(0, this.tour - 1);
            Sfx.click();
            return true;
         }

         if ("tour.close".equals(s)) {
            this.tour = -1;
            Sfx.click();
            return true;
         }

         if ("tour.nii".equals(s)) {
            this.openNiiDiscord();
            this.tourPass("tour.nii");
            return true;
         }

         if (s.startsWith("tour") && !"tour.prev".equals(s) && !"tour.close".equals(s)) {
            if (!this.inTourHole(i, j)) {
               return true;
            }
         } else if (!s.startsWith("tour") && !this.inTourHole(i, j)) {
            return true;
         }
      }

      if (this.pinDlg) {
         NavScreen.Hot navscreen$hot3 = this.pick(i, j);
         String s4 = navscreen$hot3 == null ? "" : navscreen$hot3.id;
         int j1 = navscreen$hot3 == null ? 0 : navscreen$hot3.data;
         if ("pin.ok".equals(s4)) {
            this.confirmPin();
            return true;
         }

         if ("pin.cancel".equals(s4)) {
            this.closePin();
            Sfx.click();
            return true;
         }

         if ("pin.here".equals(s4)) {
            this.pinSnapHere();
            Sfx.click();
            return true;
         }

         if ("pin.map".equals(s4)) {
            this.startPinPick();
            Sfx.click();
            return true;
         }

         if ("row".equals(s4)) {
            if (j1 >= 0 && j1 < this.rows.size()) {
               this.rows.get(j1).pick.run();
            }

            return true;
         } else {
            if ("pin.floor-".equals(s4)) {
               this.pinNudgeFloor(-1);
               Sfx.click();
               return true;
            }

            if ("pin.floor+".equals(s4)) {
               this.pinNudgeFloor(1);
               Sfx.click();
               return true;
            }

            if ("pin.field".equals(s4) || "pin.dlg".equals(s4) || this.pinName != null && this.pinName.isMouseOver(i, j)) {
               if (this.pinName != null) {
                  this.setFocused(this.pinName);
                  this.pinName.setFocused(true);
               }

               return super.mouseClicked(ev, doubled);
            } else {
               this.closePin();
               Sfx.click();
               return true;
            }
         }
      } else if (legend) {
         NavScreen.Hot navscreen$hot2 = this.pick(i, j);
         String s3 = navscreen$hot2 == null ? "" : navscreen$hot2.id;
         int i1 = navscreen$hot2 == null ? 0 : navscreen$hot2.data;
         if ("help.tour".equals(s3)) {
            this.startTour();
            Sfx.click();
            return true;
         }

         if ("help.topic".equals(s3)) {
            this.helpPage = i1;
            this.helpScroll = 0;
            Sfx.flip();
            return true;
         }

         if ("help.prev".equals(s3)) {
            this.helpPage = Math.max(0, this.helpPage - 1);
            this.helpScroll = 0;
            Sfx.flip();
            return true;
         }

         if ("help.next".equals(s3)) {
            this.helpPage = Math.min(this.book().length - 1, this.helpPage + 1);
            this.helpScroll = 0;
            Sfx.flip();
            return true;
         }

         if ("help.discord".equals(s3)) {
            this.openMapDiscord();
            return true;
         }

         if (!"help".equals(s3) && !"help.close".equals(s3) && !s3.startsWith("help")) {
            legend = false;
            Sfx.click();
            return true;
         }

         if ("help.close".equals(s3) || "btn.legend".equals(s3)) {
            legend = false;
            Sfx.click();
         }

         return true;
      } else {
         NavScreen.Hot navscreen$hot1 = this.pick(i, j, this.tour >= 0);
         String s2 = navscreen$hot1 == null ? "" : navscreen$hot1.id();
         int k = navscreen$hot1 == null ? 0 : navscreen$hot1.data();
         if (this.settings && !this.insideModal(i, j)) {
            this.closeSettings();
            return true;
         }

         if (this.open != null && !"palette".equals(s2) && !this.isPaletteChild(s2)) {
            this.open = null;
         }

         if (this.bans && !"btn.bans".equals(s2) && !s2.startsWith("ban.")) {
            this.bans = false;
         }

         if (this.lookDlg && !"btn.look".equals(s2) && !s2.startsWith("look.")) {
            this.lookDlg = false;
         }

         switch (s2) {
            case "btn.settings":
               Sfx.click();
               if (this.settings) {
                  this.closeSettings();
               } else {
                  this.openSettings();
               }

               return true;
            case "set.close":
               Sfx.click();
               this.closeSettings();
               return true;
            case "btn.legend":
               if (this.tour >= 0 && !this.tourNeeds("btn.legend")) {
                  return true;
               }

               legend = this.tour >= 0 || !legend;
               this.bans = false;
               this.lookDlg = false;
               this.helpPage = 0;
               this.helpScroll = 0;
               Sfx.click();
               this.tourPass("btn.legend");
               return true;
            case "btn.look":
               this.lookDlg = !this.lookDlg;
               this.bans = false;
               this.open = null;
               legend = false;
               Sfx.click();
               return true;
            case "look.row":
               this.pickLook(k);
               return true;
            case "look.clear":
               if (this.lookType != null) {
                  this.lookType = null;
                  NavApp.status = "точки калибровки стёрты";
               } else {
                  this.lookDlg = false;
               }

               Sfx.click();
               return true;
            case "look.mark":
               this.jumpLook(k);
               return true;
            case "look.panel":
               return true;
            case "btn.bans":
               this.bans = !this.bans;
               legend = false;
               this.lookDlg = false;
               if (this.bans) {
                  this.open = null;
               }

               Sfx.click();
               this.tourPass("btn.bans");
               return true;
            case "btn.ink":
               this.cycleInk();
               Sfx.toggle(routeInk > 0);
               return true;
            case "btn.follow":
               GridConfig.mapFollow = !GridConfig.mapFollow;
               GridConfig.save();
               if (GridConfig.mapFollow) {
                  this.followYou(true);
               }

               Sfx.toggle(GridConfig.mapFollow);
               return true;
            case "btn.ping":
               this.takeHere();
               this.pingYou();
               this.tourPass("from.set");
               return true;
            case "btn.clear":
               this.wipeRoute();
               return true;
            case "btn.guide":
               this.pressGuide();
               return true;
            case "btn.skipf":
               this.skipFloorAct();
               return true;
            case "btn.skipb":
               this.skipBlockAct();
               return true;
            case "ban.keep":
               this.banKeep = k != 0;
               Sfx.toggle(this.banKeep);
               return true;
            case "ban.floor":
               this.banAddFloor();
               return true;
            case "ban.block":
               this.banAddBlock();
               return true;
            case "ban.step":
               this.banAddStep();
               return true;
            case "ban.drop":
               NavApp.status = Detour.dropAt(k);
               Sfx.click();
               return true;
            case "ban.panel":
               return true;
            case "field.from":
               Sfx.focus();
               this.focusField(true);
               this.tourPass("field.from");
               return true;
            case "field.to":
               Sfx.focus();
               this.focusField(false);
               this.tourPass("field.to");
               return true;
            case "floor.from":
               if (!this.floorPickable(true)) {
                  Sfx.deny();
                  NavApp.status = "сначала укажи, где ты";
                  return true;
               }

               Sfx.click();
               this.openList("ff");
               return true;
            case "floor.to":
               if (!this.floorPickable(false)) {
                  Sfx.deny();
                  NavApp.status = "pin".equals(NavApp.destKind)
                     ? "этаж метки задан при установке"
                     : (NavApp.destKind.isEmpty() ? "сначала выбери цель" : "у места этаж свой");
                  return true;
               }

               Sfx.click();
               this.openList("tf");
               return true;
            case "floor.pick":
               this.floorSoundAt = System.currentTimeMillis();
               Sfx.floor(k - this.layer);
               this.layer = k;
               this.clampLayer();
               this.disableFollow();
               this.tourPass("ladder");
               return true;
            case "row":
               if (k >= 0 && k < this.rows.size()) {
                  String s5 = this.open;
                  this.rows.get(k).pick.run();
                  this.open = null;
                  Sfx.select();
                  this.tourAfterList(s5);
               }

               return true;
            case "place":
               List<String> list = Style.placeKeys();
               if (k >= 0 && k < list.size()) {
                  this.pickPlace(list.get(k));
                  this.open = null;
                  Sfx.select();
                  this.tourPass("dest.set");
               }

               return true;
            case "pin":
               if (ev.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                  if (PinStore.remove(k)) {
                     NavApp.status = "метка снята";
                     Sfx.deny();
                  }
               } else {
                  PinStore.Pin pinstore$pin1 = PinStore.get(k);
                  if (pinstore$pin1 != null && "pin".equals(NavApp.destKind) && pinstore$pin1.id.equals(NavApp.destType)) {
                     this.openPinEdit(pinstore$pin1);
                  } else {
                     this.pickPin(k);
                     this.tourPass("dest.set");
                  }
               }

               return true;
            case "pin.del":
               if (PinStore.remove(k)) {
                  NavApp.status = "метка снята";
                  Sfx.deny();
               }

               return true;
            case "pin.edit":
               this.openPinEdit(PinStore.get(k));
               return true;
            case "pin.add":
               this.openPin();
               return true;
            case "map.pin":
               if (ev.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                  this.openPinEdit(PinStore.get(k));
               } else {
                  this.pickPin(k);
               }

               return true;
            case "card.pin":
               this.openPin();
               return true;
            case "help.tour":
               this.startTour();
               return true;
            case "help.close":
               legend = false;
               Sfx.click();
               return true;
            case "pick.here":
               this.takeHere();
               this.open = null;
               Sfx.confirm();
               this.tourPass("from.set");
               return true;
            case "route.prev":
               this.stepBy(-1);
               Sfx.click();
               return true;
            case "route.next":
               this.stepBy(1);
               Sfx.click();
               return true;
            case "route.auto":
               stepAuto = !stepAuto;
               if (stepAuto) {
                  this.lastFocus = -1;
                  this.focusStep(this.liveStep(), false);
               }

               Sfx.toggle(stepAuto);
               return true;
            case "step":
               if (ev.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                  List<Pathfinder.Step> list2 = this.steps();
                  Pathfinder.Step pathfinder$step = list2 != null && k >= 0 && k < list2.size() ? list2.get(k) : null;
                  NavApp.status = Detour.skipPacked(pathfinder$step, this.shiftHeld());
                  Sfx.deny();
               } else {
                  this.focusStep(k);
                  Sfx.click();
               }

               return true;
            case "alt":
               NavApp.applyAlt(k);
               Pathfinder.Packed pathfinder$packed = NavApp.current;
               String s1 = pathfinder$packed != null && !pathfinder$packed.tag.isEmpty() ? " · " + pathfinder$packed.tag : "";
               NavApp.status = pathfinder$packed != null ? "путь " + (k + 1) + " · " + pathfinder$packed.flights + " эт." + s1 : "путь " + (k + 1);
               Sfx.confirm();
               return true;
            case "card.floor-":
               this.nudgeInspectFloor(-1);
               return true;
            case "card.floor+":
               this.nudgeInspectFloor(1);
               return true;
            case "card.from":
               this.applyInspectAsFrom();
               this.tourPass("from.set");
               return true;
            case "card.dest":
               this.applyInspectAsDest();
               this.tourPass("card.dest");
               this.tourPass("dest.set");
               return true;
            case "card.skipf":
               this.skipFloorAct();
               return true;
            case "card.skipb":
               this.skipBlockAct();
               return true;
            case "card":
               return true;
            case "detour":
               List<Detour.Item> list1 = Detour.items();
               if (k < list1.size()) {
                  NavApp.status = Detour.drop(list1.get(k));
                  Sfx.click();
               }

               return true;
            case "detour.clear":
               Detour.clear();
               NavApp.recompute();
               NavApp.status = "обходы этого маршрута сняты";
               Sfx.confirm();
               return true;
            case "avoid":
               NavApp.cycleAvoid(k);
               NavApp.recompute();
               Sfx.toggle(NavApp.avoid[k] != 0);
               return true;
            case "elev":
               NavApp.cycleElev();
               NavApp.recompute();
               Sfx.toggle(NavApp.elevMode != 0);
               return true;
            case "slime":
               NavApp.toggleSlime();
               NavApp.recompute();
               Sfx.toggle(GridConfig.slimeAvoid);
               return true;
            case "set.sfx":
               GridConfig.toggleSfx();
               Sfx.toggle(GridConfig.sfxOn);
               return true;
            case "set.sfxvol":
               GridConfig.cycleSfxVol();
               Sfx.click();
               return true;
            case "set.tts":
               GridConfig.toggleTts();
               Sfx.toggle(GridConfig.ttsOn);
               if (GridConfig.ttsOn) {
                  if (FishAlice.hasKey()) {
                     AliceNav.say(Voice.get().listen());
                  } else {
                     NavApp.status = "голос включён, но без ключа молчит — вставь ключ в «озвучка»";
                  }
               } else {
                  AliceTts.stop();
               }

               return true;
            case "set.fishsite":
               this.openFishSite();
               return true;
            case "set.fishtest":
               this.testVoice();
               return true;
            case "set.fishkey":
               if (this.fishKeyBox != null) {
                  this.setFocused(this.fishKeyBox);
                  this.fishKeyBox.setFocused(true);
               }

               return true;
            case "set.map":
               GridConfig.cycleMap();
               Sfx.click();
               return true;
            case "set.mapwin":
               GridConfig.cycleMapWin();
               Sfx.click();
               return true;
            case "set.crt":
               GridConfig.toggleCrt();
               Sfx.toggle(GridConfig.crtOn);
               return true;
            case "set.grid":
               this.applyGrid();
               Sfx.confirm();
               return true;
            case "set.anchors":
               CalibStore.clear();
               NavApp.status = "привязка карты сброшена";
               Sfx.deny();
               return true;
            case "ladder":
            case "timeline":
            case "palette":
            case "modal":
            case "legend":
               return true;
            default:
               if (this.settings) {
                  return super.mouseClicked(ev, doubled);
               } else {
                  MapData.Block mapdata$block = this.inspectId >= 0 ? MapData.byId(this.inspectId) : null;
                  if (mapdata$block != null) {
                     BlockCard.Place blockcard$place = this.cardPlace(mapdata$block, this.inspectSlot, true);
                     if (BlockCard.hit(blockcard$place, i, j)) {
                        return true;
                     }
                  }

                  MapData.Block mapdata$block1 = this.hitBlock(i, j);
                  if (this.pinPick && mapdata$block1 != null) {
                     int k1 = Math.min(mapdata$block1.maxSlot(), Math.max(mapdata$block1.minSlot(), this.layer - mapdata$block1.layer));
                     this.pinBlock = mapdata$block1.id;
                     this.pinFloor = k1;
                     this.pinWhere = mapdata$block1.name + " · эт. " + mapdata$block1.displayFloor(k1);
                     this.confirmPin();
                     return true;
                  } else if (mapdata$block1 != null) {
                     int l = Math.min(mapdata$block1.maxSlot(), Math.max(mapdata$block1.minSlot(), this.layer - mapdata$block1.layer));
                     if (ev.button() == InputConstants.MOUSE_BUTTON_LEFT && this.pickingTo()) {
                        PinStore.Pin pinstore$pin = this.pinAt(mapdata$block1, l);
                        if (pinstore$pin != null) {
                           this.pickPin(pinstore$pin);
                           return true;
                        }
                     }

                     this.inspectId = mapdata$block1.id;
                     this.inspectSlot = l;
                     this.pickFlashUntil = System.currentTimeMillis() + 800L;
                     this.tourPass("card.open");
                     if (this.shiftHeld()) {
                        NavApp.status = ev.button() == InputConstants.MOUSE_BUTTON_RIGHT ? Detour.banFloor(mapdata$block1.id, l) : Detour.banBlock(mapdata$block1.id);
                        Sfx.deny();
                        return true;
                     } else {
                        if (ev.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                           NavApp.setDestBlock(mapdata$block1, l);
                           this.setTo(mapdata$block1.name);
                           Sfx.confirm();
                           this.tourPass("dest.set");
                        } else if (ev.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                           Sfx.click();
                        }

                        return true;
                     }
                  } else if (this.inspectId >= 0) {
                     this.inspectId = -1;
                     return true;
                  } else if (ev.button() == InputConstants.MOUSE_BUTTON_LEFT && this.inMap(i, j)) {
                     this.dragging = true;
                     this.disableFollow();
                     this.lastMx = ev.x();
                     this.lastMy = ev.y();
                     return true;
                  } else {
                     return super.mouseClicked(ev, doubled);
                  }
               }
         }
      }
   }

   private boolean isPaletteChild(String id) {
      return switch (id) {
         case "row", "place", "pin", "pin.add", "pin.del", "pin.edit", "map.pin", "pick.here", "field.from", "field.to", "floor.from", "floor.to", "help", "help.tour", "help.close", "help.topic", "help.prev", "help.next", "help.discord", "look.row", "look.mark", "look.clear", "look.panel", "btn.look" -> true;
         default -> false;
      };
   }

   private boolean insideModal(int mx, int my) {
      int[] aint = this.modalRect();
      return Ui.hit(mx, my, aint[0], aint[1], aint[2], aint[3]);
   }

   private void rebuild() {
      this.clearWidgets();
      this.init();
   }

   private void openSettings() {
      this.settings = true;
      this.open = null;
      this.bans = false;
      this.lookDlg = false;
      this.rebuild();
   }

   private void closeSettings() {
      this.commitFishKey();
      this.applyGridQuiet();
      this.settings = false;
      this.rebuild();
   }

   private int[] fishKeyRect() {
      int[] aint = this.modalRect();
      int i = Ui.inner();
      int j = 52;
      int k = 64;
      int l = aint[2] - i * 2 - j - k - 8;
      return new int[]{aint[0] + i, this.setsLay()[SET_KEY], Math.max(72, l), 16};
   }

   private void commitFishKey() {
      if (this.fishKeyBox != null) {
         String s = this.fishKeyBox.getValue().trim();
         if (!s.equals(GridConfig.fishKey == null ? "" : GridConfig.fishKey)) {
            GridConfig.fishKey = s;
            GridConfig.save();
            AliceTts.clearWarn();
         }
      }
   }

   private void openMapDiscord() {
      try {
         Blaze3D.openUri(URI.create("https://discord.gg/9SMG9gSaW8"));
         NavApp.status = "чат картографов открыт";
         Sfx.click();
      } catch (Exception exception) {
         NavApp.status = "https://discord.gg/9SMG9gSaW8";
         Sfx.deny();
      }
   }

   private void openNiiDiscord() {
      try {
         Blaze3D.openUri(URI.create("https://discord.gg/Cwsaut4YT9"));
         NavApp.status = "НИИ картографии";
         Sfx.click();
      } catch (Exception exception) {
         NavApp.status = "https://discord.gg/Cwsaut4YT9";
         Sfx.deny();
      }
   }

   private void openFishSite() {
      try {
         Blaze3D.openUri(URI.create("https://fish.audio/app/api-keys"));
         NavApp.status = "в браузере создай ключ, скопируй его и вставь сюда";
         Sfx.click();
      } catch (Exception exception) {
         NavApp.status = "браузер не открылся: зайди на fish.audio/app/api-keys сам";
         Sfx.deny();
      }
   }

   private void testVoice() {
      this.commitFishKey();
      if (!FishAlice.hasKey()) {
         NavApp.status = "сначала вставь ключ: его выдаёт «сайт»";
         Sfx.deny();
      } else {
         GridConfig.ttsOn = true;
         GridConfig.save();
         AliceTts.clearWarn();
         AliceNav.say(Voice.get().hello);
         NavApp.status = "проверка · " + Voice.get().label();
         Sfx.confirm();
      }
   }

   private void focusField(boolean from) {
      EditBox editbox = from ? this.fromBox : this.toBox;
      if (editbox != null) {
         this.setFocused(editbox);
         editbox.setFocused(true);
         EditBox editbox1 = from ? this.toBox : this.fromBox;
         if (editbox1 != null) {
            editbox1.setFocused(false);
         }

         this.openList(from ? "from" : "to");
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent ev) {
      this.dragging = false;
      return super.mouseReleased(ev);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
      if (this.dragging) {
         this.mapX = this.mapX + (ev.x() - this.lastMx);
         this.mapY = this.mapY + (ev.y() - this.lastMy);
         this.lastMx = ev.x();
         this.lastMy = ev.y();
         return true;
      } else {
         return super.mouseDragged(ev, dx, dy);
      }
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      int i = (int)Math.signum(sy);
      if (i == 0) {
         return true;
      }

      if (legend) {
         if (this.helpOver > 0) {
            int l = Math.max(0, Math.min(this.helpOver, this.helpScroll - i * 24));
            if (l != this.helpScroll) {
               this.helpScroll = l;
               Sfx.scroll(i);
            }
         }

         return true;
      } else if (this.pinDlg) {
         if (!this.rows.isEmpty()) {
            this.listScroll = Math.max(0, Math.min(Math.max(0, this.rows.size() - this.listVis), this.listScroll - i));
            Sfx.scroll(i);
         }

         return true;
      } else {
         if (this.tour >= 0 && !this.inTourHole((int)mx, (int)my)) {
            return true;
         }

         NavScreen.Hot navscreen$hot = this.pick((int)mx, (int)my, this.tour >= 0);
         String s = navscreen$hot == null ? "" : navscreen$hot.id();
         if (this.settings && !this.insideModal((int)mx, (int)my)) {
            return true;
         }

         if ("look.panel".equals(s) || "look.row".equals(s)) {
            List<String> list1 = this.lookKeys();
            int i1 = Math.max(1, Math.min(list1.size(), Math.max(8, (this.viewB() - this.viewT() - 56) / 16)));
            this.lookScroll = Math.max(0, Math.min(Math.max(0, list1.size() - i1), this.lookScroll - i));
            Sfx.scroll(i);
            return true;
         }

         if (s.startsWith("ban.")) {
            this.banScroll = Math.max(0, Math.min(this.banOver, this.banScroll - i));
            Sfx.scroll(i);
            return true;
         }

         if (this.placesOpen() && ("palette".equals(s) || "place".equals(s) || "pin".equals(s) || s.startsWith("pin."))) {
            int j1 = Math.max(0, Math.min(this.tileOver, this.tileScroll - i * 24));
            if (j1 != this.tileScroll) {
               this.tileScroll = j1;
               Sfx.scroll(i);
            }

            return true;
         }

         if ("palette".equals(s) || "row".equals(s)) {
            this.listScroll = Math.max(0, Math.min(Math.max(0, this.rows.size() - this.listVis), this.listScroll - i));
            Sfx.scroll(i);
            return true;
         }

         if ("ladder".equals(s) || "floor.pick".equals(s)) {
            this.layer += i;
            this.clampLayer();
            this.disableFollow();
            Sfx.scroll(i);
            this.tourPass("ladder");
            return true;
         }

         if (!"timeline".equals(s) && !"step".equals(s)) {
            if (s.startsWith("card") || this.inspectOver((int)mx, (int)my)) {
               this.nudgeInspectFloor(i);
               return true;
            }

            if (this.settings) {
               return true;
            }

            double d0 = this.zoom;
            this.zoom = Math.max(14.0, Math.min(84.0, this.zoom + i * 2));
            if (this.zoom != d0) {
               this.mapX = mx - (mx - this.mapX) * (this.zoom / d0);
               this.mapY = my - (my - this.mapY) * (this.zoom / d0);
               if (GridConfig.mapFollow) {
                  this.followYou(true);
               }

               this.tourPass("map.zoom");
            }

            return true;
         } else {
            List<Pathfinder.Step> list = this.steps();
            int j = list == null ? 0 : list.size();
            if (j > this.routeVis) {
               int k = Math.max(0, Math.min(j - this.routeVis, this.routeScroll - i));
               if (k != this.routeScroll) {
                  this.routeScroll = k;
                  Sfx.scroll(i);
               }
            }

            return true;
         }
      }
   }

   @Override
   public boolean keyPressed(KeyEvent ev) {
      int i = ev.key();
      if (i == InputConstants.KEY_ESCAPE) {
         if (legend) {
            legend = false;
            return true;
         }

         if (this.tour >= 0) {
            this.tour = -1;
            return true;
         }

         if (this.lookDlg) {
            this.lookDlg = false;
            return true;
         }

         if (this.pinDlg || this.pinPick) {
            this.closePin();
            return true;
         }

         if (this.open != null) {
            this.open = null;
            Sfx.click();
            return true;
         }

         if (this.settings) {
            this.closeSettings();
            Sfx.click();
            return true;
         }
      }

      if (i == InputConstants.KEY_RETURN || i == InputConstants.KEY_NUMPADENTER) {
         if (this.gridFocused()) {
            this.applyGrid();
            return true;
         }

         if (this.fishKeyBox != null && this.fishKeyBox.isFocused()) {
            this.testVoice();
            return true;
         }

         if (this.pinDlg) {
            this.confirmPin();
            return true;
         }

         if (this.open != null && !this.rows.isEmpty()) {
            String s = this.open;
            this.rows.get(Math.max(0, Math.min(this.rows.size() - 1, this.listScroll))).pick.run();
            this.open = null;
            Sfx.confirm();
            this.tourAfterList(s);
            return true;
         }
      }

      if (i == InputConstants.KEY_UP && this.open != null) {
         this.listScroll = Math.max(0, this.listScroll - 1);
         Sfx.scroll(1);
         return true;
      }

      if (i == InputConstants.KEY_DOWN && this.open != null) {
         this.listScroll = Math.min(Math.max(0, this.rows.size() - 1), this.listScroll + 1);
         Sfx.scroll(-1);
         return true;
      }

      if (!this.typing()) {
         if (i == InputConstants.KEY_UP) {
            this.layer++;
            this.clampLayer();
            this.disableFollow();
            Sfx.scroll(1);
            this.tourPass("ladder");
            return true;
         }

         if (i == InputConstants.KEY_DOWN) {
            this.layer--;
            this.clampLayer();
            this.disableFollow();
            Sfx.scroll(-1);
            this.tourPass("ladder");
            return true;
         }

         if (i == InputConstants.KEY_H) {
            this.toggleInk();
            Sfx.toggle(routeInk > 0);
            return true;
         }

         if (i == InputConstants.KEY_RIGHT && this.hasRoute()) {
            this.stepBy(1);
            Sfx.click();
            return true;
         }

         if (i == InputConstants.KEY_LEFT && this.hasRoute()) {
            this.stepBy(-1);
            Sfx.click();
            return true;
         }

         if (i == InputConstants.KEY_F) {
            this.centerMap();
            Sfx.click();
            return true;
         }

         if (i == InputConstants.KEY_DELETE || i == InputConstants.KEY_BACKSLASH) {
            this.wipeRoute();
            return true;
         }

         if (i == InputConstants.KEY_LBRACKET) {
            this.skipFloorAct();
            return true;
         }

         if (i == InputConstants.KEY_RBRACKET) {
            this.skipBlockAct();
            return true;
         }

         if (i == InputConstants.KEY_SEMICOLON) {
            this.skipStepAct();
            return true;
         }

         if (i == InputConstants.KEY_G) {
            this.pressGuide();
            return true;
         }

         if (SamosborNavClient.open.matches(ev)) {
            this.onClose();
            return true;
         }
      }

      return super.keyPressed(ev);
   }

   private List<Pathfinder.Step> steps() {
      Pathfinder.Packed pathfinder$packed = NavApp.current;
      return pathfinder$packed != null && !pathfinder$packed.steps.isEmpty() ? pathfinder$packed.steps : null;
   }

   private int liveStep() {
      List<Pathfinder.Step> list = this.steps();
      if (list == null) {
         return -1;
      }

      int i = Math.min(RouteState.size(), list.size());
      return i <= 0 ? -1 : Math.min(Math.max(0, RouteState.index()), i - 1);
   }

   private int viewStep() {
      List<Pathfinder.Step> list = this.steps();
      if (list == null) {
         return -1;
      } else {
         return this.viewStep >= 0 && this.viewStep < list.size() ? this.viewStep : this.liveStep();
      }
   }

   private void stepBy(int d) {
      List<Pathfinder.Step> list = this.steps();
      if (list != null) {
         this.focusStep(Math.max(0, Math.min(list.size() - 1, this.viewStep() + d)));
      }
   }

   private void focusStep(int i) {
      this.focusStep(i, true);
   }

   private void focusStep(int i, boolean manual) {
      List<Pathfinder.Step> list = this.steps();
      if (list != null && i >= 0 && i < list.size()) {
         Pathfinder.Step pathfinder$step = list.get(i);
         this.viewStep = i;
         this.routeSnap = true;
         this.layer = pathfinder$step.layer;
         if (manual) {
            stepAuto = false;
            this.disableFollow();
         } else if (GridConfig.mapFollow) {
            return;
         }

         List<MapData.Block> list1 = new ArrayList<>();
         add(list1, pathfinder$step.fromId);
         add(list1, pathfinder$step.toId);
         if ("start".equals(pathfinder$step.kind) && i + 1 < list.size()) {
            Pathfinder.Step pathfinder$step1 = list.get(i + 1);
            add(list1, pathfinder$step1.fromId);
            add(list1, pathfinder$step1.toId);
         }

         this.frame(list1);
      }
   }

   private static void add(List<MapData.Block> bs, int id) {
      MapData.Block mapdata$block = MapData.byId(id);
      if (mapdata$block != null && !bs.contains(mapdata$block)) {
         bs.add(mapdata$block);
      }
   }

   private void frame(List<MapData.Block> bs) {
      if (!bs.isEmpty()) {
         double d0 = Double.MAX_VALUE;
         double d1 = -Double.MAX_VALUE;
         double d2 = Double.MAX_VALUE;
         double d3 = -Double.MAX_VALUE;

         for (MapData.Block mapdata$block : bs) {
            boolean flag = mapdata$block.vertical();
            d0 = Math.min(d0, mapdata$block.positionX);
            d1 = Math.max(d1, mapdata$block.positionX + (flag ? 1 : 2));
            d2 = Math.min(d2, -mapdata$block.positionY);
            d3 = Math.max(d3, -mapdata$block.positionY + (flag ? 2 : 1));
         }

         int i = Math.max(80, this.viewR() - this.viewL());
         int j = Math.max(80, this.viewB() - this.viewT());
         double d4 = Math.min(i / (d1 - d0 + 2.0), j / (d3 - d2 + 2.0));
         this.zoom = Math.max(20.0, Math.min(58.0, d4));
         this.mapX = this.viewL() + i / 2.0 - (d0 + d1) / 2.0 * this.zoom;
         this.mapY = this.viewT() + j / 2.0 - (d2 + d3) / 2.0 * this.zoom;
      }
   }

   private void centerMap() {
      if (!MapData.BLOCKS.isEmpty()) {
         double d0 = 0.0;
         double d1 = 0.0;

         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            d0 += mapdata$block.positionX;
            d1 -= mapdata$block.positionY;
         }

         d0 /= MapData.BLOCKS.size();
         d1 /= MapData.BLOCKS.size();
         this.mapX = (this.viewL() + this.viewR()) / 2.0 - d0 * this.zoom;
         this.mapY = (this.viewT() + this.viewB()) / 2.0 - d1 * this.zoom;
      }
   }

   private void followYou() {
      this.followYou(true);
   }

   private void followYou(boolean snap) {
      MapData.Block mapdata$block = this.youBlock();
      if (mapdata$block != null) {
         if (this.minecraft != null && this.minecraft.player != null) {
            int i = WorldGuess.worldLayer(this.minecraft.player.getY());
            if (i != this.layer) {
               this.layer = i;
            }
         }

         double[] adouble = this.youZoomed(mapdata$block);
         double d0 = (this.viewL() + this.viewR()) / 2.0 - adouble[0];
         double d1 = (this.viewT() + this.viewB()) / 2.0 - adouble[1];
         if (snap) {
            this.mapX = d0;
            this.mapY = d1;
         } else {
            double d2 = d0 - this.mapX;
            double d3 = d1 - this.mapY;
            if (!(d2 * d2 + d3 * d3 < 36.0)) {
               double d4 = 1.0 - Math.pow(0.82, this.frameDt);
               this.mapX += d2 * d4;
               this.mapY += d3 * d4;
            }
         }
      }
   }

   private double[] youZoomed(MapData.Block b) {
      boolean flag = b.vertical();
      double d0 = flag ? 0.5 : 1.0;
      double d1 = flag ? 1.0 : 0.5;
      if (this.minecraft != null && this.minecraft.player != null) {
         d0 = (this.minecraft.player.getX() - WorldGuess.xMinD(b)) / Math.max(1.0, WorldGuess.xSpanD(b));
         d1 = (this.minecraft.player.getZ() - WorldGuess.zMinD(b)) / Math.max(1.0, WorldGuess.zSpanD(b));
         d0 = Math.min(1.0, Math.max(0.0, d0));
         d1 = Math.min(1.0, Math.max(0.0, d1));
      }

      double d2 = flag ? 1.0 : 2.0;
      double d3 = flag ? 2.0 : 1.0;
      return new double[]{(b.positionX + d0 * d2) * this.zoom, (-b.positionY + d1 * d3) * this.zoom};
   }

   private MapData.Block youBlock() {
      if (this.minecraft != null && this.minecraft.player != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
         if (worldguess$hit != null) {
            return worldguess$hit.block;
         }
      }

      return MapData.byId(NavApp.fromId);
   }

   private void pingYou() {
      MapData.Block mapdata$block = this.youBlock();
      if (mapdata$block == null) {
         NavApp.status = "не вижу, в каком ты корпусе";
         Sfx.deny();
      } else {
         this.pingId = mapdata$block.id;
         this.pingUntil = System.currentTimeMillis() + 4500L;
         this.glitchUntil = this.pingUntil - 4200L;
         this.inspectId = mapdata$block.id;
         if (this.minecraft != null && this.minecraft.player != null) {
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
            this.inspectSlot = worldguess$hit != null && worldguess$hit.block.id == mapdata$block.id
               ? worldguess$hit.localFloor
               : Math.min(mapdata$block.maxSlot(), Math.max(mapdata$block.minSlot(), this.layer - mapdata$block.layer));
         } else {
            this.inspectSlot = Math.min(mapdata$block.maxSlot(), Math.max(mapdata$block.minSlot(), this.layer - mapdata$block.layer));
         }

         this.followYou(true);
         NavApp.status = mapdata$block.name;
         Sfx.ping();
      }
   }

   private boolean overChrome(int mx, int my) {
      if (my < this.topH() || my > this.height - 44) {
         return true;
      }

      if (!this.settings && !legend) {
         if (Ui.hit(mx, my, 8, this.viewT() - 2, 40, this.viewB() - this.viewT() + 4)) {
            return true;
         }

         if (this.hasRoute() && mx >= this.timelineX() - 4) {
            return true;
         }

         if (this.inspectId >= 0) {
            MapData.Block mapdata$block = MapData.byId(this.inspectId);
            if (mapdata$block != null) {
               BlockCard.Place blockcard$place = this.cardPlace(mapdata$block, this.inspectSlot, true);
               if (Ui.hit(mx, my, blockcard$place.x(), blockcard$place.y(), blockcard$place.w(), blockcard$place.h())) {
                  return true;
               }
            }
         }

         if (this.open != null) {
            int[] aint = this.paletteRect();
            return Ui.hit(mx, my, aint[0], aint[1], aint[2], aint[3]);
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   private MapData.Block hitBlock(int mx, int my) {
      if (this.inMap(mx, my) && !this.overChrome(mx, my)) {
         MapData.Block mapdata$block = null;

         for (MapData.Block mapdata$block1 : MapData.BLOCKS) {
            if (mapdata$block1.visibleOn(this.layer)) {
               int[] aint = this.blockRect(mapdata$block1);
               if (mx >= aint[0] && mx < aint[2] && my >= aint[1] && my < aint[3]) {
                  mapdata$block = mapdata$block1;
               }
            }
         }

         return mapdata$block;
      } else {
         return null;
      }
   }

   private Pathfinder.Packed previewRoute() {
      if (this.altHover >= 0 && this.altHover < NavApp.alts.size()) {
         return NavApp.alts.get(this.altHover);
      } else if (NavApp.current != null) {
         return NavApp.current;
      } else if (!NavApp.alts.isEmpty()) {
         int i = Math.min(Math.max(0, NavApp.altIndex), NavApp.alts.size() - 1);
         return NavApp.alts.get(i);
      } else {
         return null;
      }
   }

   private int youLayer() {
      return this.minecraft != null && this.minecraft.player != null ? WorldGuess.worldLayer(this.minecraft.player.getY()) : Integer.MIN_VALUE;
   }

   private int[] layerRange() {
      if (this.railLo == Integer.MIN_VALUE) {
         int i = Integer.MAX_VALUE;
         int j = Integer.MIN_VALUE;

         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            i = Math.min(i, mapdata$block.layer + mapdata$block.minSlot());
            j = Math.max(j, mapdata$block.layer + mapdata$block.maxSlot());
         }

         if (i > j) {
            return null;
         }

         this.railLo = i;
         this.railHi = j;
      }

      return new int[]{this.railLo, this.railHi};
   }

   private void clampLayer() {
      int[] aint = this.layerRange();
      if (aint != null) {
         this.layer = Math.max(aint[0], Math.min(aint[1], this.layer));
      }
   }

   private void disableFollow() {
      if (GridConfig.mapFollow) {
         GridConfig.mapFollow = false;
         GridConfig.save();
      }
   }

   private void wipeRoute() {
      NavApp.clearRoute();
      this.setTo("");
      NavApp.status = "маршрут сброшен";
      Sfx.deny();
   }

   private void toggleGuide() {
      RouteFollow.enabled = !RouteFollow.enabled;
      GridConfig.save();
      if (RouteFollow.enabled) {
         this.takeHere();
      }

      NavApp.status = Words.guideStatus(RouteFollow.enabled);
      Sfx.toggle(RouteFollow.enabled);
   }

   private void skipFloorAct() {
      if (this.inspectId >= 0 && Detour.kept(this.inspectId, this.inspectSlot)) {
         this.bans = true;
         this.banKeep = true;
         NavApp.status = Words.keepHint();
         Sfx.deny();
      } else if (this.inspectId >= 0) {
         if (this.destIs(this.inspectId, this.inspectSlot)) {
            NavApp.status = Words.goalBanned();
            Sfx.deny();
         } else {
            NavApp.status = Detour.banFloor(this.inspectId, this.inspectSlot);
            Sfx.deny();
         }
      } else {
         NavApp.status = this.shiftHeld() ? Detour.undoLast() : Detour.skipFloor();
         Sfx.deny();
      }
   }

   private void skipBlockAct() {
      if (this.inspectId >= 0 && Detour.keptBlock(this.inspectId)) {
         this.bans = true;
         this.banKeep = true;
         NavApp.status = Words.keepHint();
         Sfx.deny();
      } else if (this.inspectId >= 0) {
         if ("block".equals(NavApp.destKind) && NavApp.destId == this.inspectId) {
            NavApp.status = Words.goalBanned();
            Sfx.deny();
         } else {
            NavApp.status = Detour.banBlock(this.inspectId);
            Sfx.deny();
         }
      } else {
         NavApp.status = this.shiftHeld() ? Detour.undoLast() : Detour.skipBlock();
         Sfx.deny();
      }
   }

   private void banAddFloor() {
      if (this.inspectId >= 0 && this.destIs(this.inspectId, this.inspectSlot)) {
         NavApp.status = Words.goalBanned();
         Sfx.deny();
      } else if (this.banKeep) {
         NavApp.status = this.inspectId >= 0 ? Detour.keepFloor(this.inspectId, this.inspectSlot) : Detour.keepFloorHere();
         Sfx.deny();
      } else {
         this.skipFloorAct();
      }
   }

   private void skipStepAct() {
      NavApp.status = this.shiftHeld() ? Detour.undoLast() : Detour.skipStep();
      Sfx.deny();
   }

   private void banAddStep() {
      if (this.banKeep) {
         NavApp.status = Detour.keepStep();
         Sfx.deny();
      } else {
         this.skipStepAct();
      }
   }

   private void banAddBlock() {
      if (this.inspectId >= 0 && "block".equals(NavApp.destKind) && NavApp.destId == this.inspectId) {
         NavApp.status = Words.goalBanned();
         Sfx.deny();
      } else if (this.banKeep) {
         NavApp.status = this.inspectId >= 0 ? Detour.keepBlock(this.inspectId) : Detour.keepBlockHere();
         Sfx.deny();
      } else {
         this.skipBlockAct();
      }
   }

   private boolean destIs(int id, int slot) {
      return "block".equals(NavApp.destKind) && NavApp.destId == id ? NavApp.destFloor != null && NavApp.destFloor == slot : false;
   }

   private void nudgeInspectFloor(int dir) {
      MapData.Block mapdata$block = MapData.byId(this.inspectId);
      if (mapdata$block != null) {
         int i = this.inspectSlot + dir;
         if (i >= mapdata$block.minSlot() && i <= mapdata$block.maxSlot()) {
            this.inspectSlot = i;
            this.applyInspectFloor();
            Sfx.scroll(dir);
         } else {
            Sfx.deny();
         }
      }
   }

   private void applyInspectFloor() {
      MapData.Block mapdata$block = MapData.byId(this.inspectId);
      if (mapdata$block != null) {
         if (NavApp.fromId == this.inspectId) {
            NavApp.setFrom(mapdata$block, this.inspectSlot, true);
            this.setFrom(mapdata$block.name);
         }

         if ("block".equals(NavApp.destKind) && NavApp.destId == this.inspectId) {
            NavApp.setDestBlock(mapdata$block, this.inspectSlot);
            this.setTo(mapdata$block.name);
         }
      }
   }

   private void applyInspectAsFrom() {
      MapData.Block mapdata$block = MapData.byId(this.inspectId);
      if (mapdata$block != null) {
         this.stopAutoFrom();
         NavApp.setFrom(mapdata$block, this.inspectSlot, true);
         this.setFrom(mapdata$block.name);
         Sfx.confirm();
      }
   }

   private void applyInspectAsDest() {
      MapData.Block mapdata$block = MapData.byId(this.inspectId);
      if (mapdata$block != null) {
         NavApp.setDestBlock(mapdata$block, this.inspectSlot);
         this.setTo(mapdata$block.name);
         Sfx.confirm();
      }
   }

   private boolean inspectOver(int mx, int my) {
      if (this.inspectId < 0) {
         return false;
      } else {
         MapData.Block mapdata$block = MapData.byId(this.inspectId);
         if (mapdata$block != null && mapdata$block.visibleOn(this.layer)) {
            int[] aint = this.blockRect(mapdata$block);
            return mx >= aint[0] && mx < aint[2] && my >= aint[1] && my < aint[3];
         } else {
            return false;
         }
      }
   }

   private void syncFromBox() {
      if (this.fromBox != null && !this.fromBox.isFocused() && !"from".equals(this.open) && !"ff".equals(this.open)) {
         MapData.Block mapdata$block = MapData.byId(NavApp.fromId);
         String s = mapdata$block == null ? "" : mapdata$block.name;
         if (!s.equals(this.fromBox.getValue())) {
            this.setFrom(s);
         }
      }
   }

   private void cycleInk() {
      routeInk = (routeInk + 2) % 3;
      if (routeInk > 0) {
         routeInkPrev = routeInk;
      }
   }

   private void toggleInk() {
      if (routeInk == 0) {
         routeInk = Math.max(1, routeInkPrev);
      } else {
         routeInkPrev = routeInk;
         routeInk = 0;
      }
   }

   private static String stepSub(Pathfinder.Step s) {
      MapData.Block mapdata$block = MapData.byId(s.fromId);
      MapData.Block mapdata$block1 = MapData.byId(s.toId);
      if ("transition".equals(s.kind)) {
         return "эт. "
            + (mapdata$block != null ? mapdata$block.displayFloor(s.fromFloor) : s.fromFloor)
            + " → эт. "
            + (mapdata$block1 != null ? mapdata$block1.displayFloor(s.toFloor) : s.toFloor);
      }

      if (!"flight".equals(s.kind)) {
         return mapdata$block1 != null ? mapdata$block1.name + " · эт. " + mapdata$block1.displayFloor(s.toFloor) : s.sub;
      }

      String sx = s.via != null && !s.via.isEmpty() ? s.via : "лестница";
      return sx
         + " · "
         + (mapdata$block != null ? mapdata$block.displayFloor(s.fromFloor) : s.fromFloor)
         + " → "
         + (mapdata$block != null ? mapdata$block.displayFloor(s.toFloor) : s.toFloor);
   }

   private void openList(String which) {
      this.open = which;
      this.listScroll = 0;
      this.tileScroll = 0;
      this.typedSince = false;
      this.rebuildRows(which);
   }

   private void rebuildRows(String which) {
      this.rows.clear();
      if ("ff".equals(which) && NavApp.fromId >= 0) {
         MapData.Block mapdata$block1 = MapData.byId(NavApp.fromId);
         if (mapdata$block1 != null) {
            for (int j = mapdata$block1.maxSlot(); j >= mapdata$block1.minSlot(); j--) {
               int l = j;
               this.rows.add(new NavScreen.Row("эт. " + mapdata$block1.displayFloor(j), "", Style.cell(mapdata$block1), () -> {
                  this.stopAutoFrom();
                  NavApp.setFrom(mapdata$block1, l);
               }));
            }
         }
      } else if ("tf".equals(which) && "block".equals(NavApp.destKind) && NavApp.destId >= 0) {
         MapData.Block mapdata$block = MapData.byId(NavApp.destId);
         if (mapdata$block != null) {
            this.rows.add(new NavScreen.Row("любой этаж", "", Style.cell(mapdata$block), () -> NavApp.setDestBlock(mapdata$block, null)));

            for (int i = mapdata$block.maxSlot(); i >= mapdata$block.minSlot(); i--) {
               int k = i;
               this.rows
                  .add(new NavScreen.Row("эт. " + mapdata$block.displayFloor(i), "", Style.cell(mapdata$block), () -> NavApp.setDestBlock(mapdata$block, k)));
            }
         }
      } else {
         EditBox editbox = "from".equals(which) ? this.fromBox : this.toBox;
         String s = MapData.norm(this.typedSince && editbox != null ? editbox.getValue() : "");
         if (!"from".equals(which)) {
            for (PinStore.Pin pinstore$pin : PinStore.all()) {
               if (PinStore.matches(pinstore$pin, s)) {
                  String s1 = PinStore.title(pinstore$pin);
                  String s2 = PinStore.where(pinstore$pin);
                  String s3 = MapData.norm(s1).contains(MapData.norm(s2)) ? "метка" : s2;
                  this.rows.add(new NavScreen.Row(s1, s3, -9790904, () -> this.pickPin(pinstore$pin)));
               }
            }
         }

         if (!"from".equals(which) && s.length() >= 2) {
            for (Entry<String, String> entry : Style.PLACE_RU.entrySet()) {
               if (MapData.norm(entry.getValue()).contains(s) || entry.getKey().contains(s)) {
                  this.rows.add(new NavScreen.Row(entry.getValue(), "место", -2057678, () -> {
                     NavApp.setDestPlace(entry.getKey());
                     this.setTo(entry.getValue());
                  }));
               }
            }

            for (ShopList.Item item : ShopBook.search(s)) {
               this.rows.add(new NavScreen.Row(item.name(), ShopBook.hint(item), SHOP_COL, () -> {
                  NavApp.setDestPlace(ShopBook.type(item));
                  this.setTo(item.name());
               }));
            }

            for (String s4 : List.of("residential", "destroyed", "infected", "frozen", "mushroom")) {
               String s5 = "любой " + Style.TYPE_RU.get(s4);
               if (MapData.norm(s5).contains(s) || MapData.norm(Style.TYPE_RU.get(s4)).contains(s)) {
                  this.rows.add(new NavScreen.Row(s5, "тип", Style.TYPE_COL.get(s4), () -> {
                     NavApp.setDestType(s4);
                     this.setTo(s5);
                  }));
               }
            }
         }

         if (s.isEmpty()) {
            if ("from".equals(which)) {
               this.rows.add(new NavScreen.Row("здесь", "корпус, где стоишь", -9790904, () -> {
                  this.takeHere();
                  this.pingYou();
                  this.open = null;
                  this.tourPass("from.set");
               }));
            }
         } else {
            for (MapData.Block mapdata$block2 : MapData.BLOCKS) {
               if (MapData.norm(mapdata$block2.name).contains(s)) {
                  this.rows
                     .add(
                        new NavScreen.Row(
                           mapdata$block2.name, Style.TYPE_RU.getOrDefault(mapdata$block2.type, mapdata$block2.type), Style.cell(mapdata$block2), () -> {
                              if ("from".equals(which)) {
                                 this.stopAutoFrom();
                                 NavApp.setFrom(mapdata$block2, Math.min(mapdata$block2.maxSlot(), Math.max(mapdata$block2.minSlot(), 0)));
                                 this.setFrom(mapdata$block2.name);
                              } else {
                                 NavApp.setDestBlock(mapdata$block2, null);
                                 this.setTo(mapdata$block2.name);
                              }
                           }
                        )
                     );
               }
            }

            if (this.rows.size() > 40) {
               this.rows.subList(40, this.rows.size()).clear();
            }
         }
      }
   }

   private void setFrom(String s) {
      if (this.fromBox != null) {
         this.mute = true;
         this.fromBox.setValue(s);
         this.mute = false;
      }
   }

   private void setTo(String s) {
      if (this.toBox != null) {
         this.mute = true;
         this.toBox.setValue(s);
         this.toBox.moveCursorToStart(false);
         this.mute = false;
      }
   }

   private void pickPlace(String type) {
      NavApp.setDestPlace(type);
      this.setTo(Style.PLACE_RU.getOrDefault(type, type));
   }

   private boolean pickingTo() {
      return "to".equals(this.open) || this.toBox != null && this.toBox.isFocused();
   }

   private PinStore.Pin pinAt(MapData.Block b, int slot) {
      List<PinStore.Pin> list = PinStore.onBlock(b.id);
      if (list.isEmpty()) {
         return null;
      }

      PinStore.Pin pinstore$pin = null;
      int i = 0;

      for (PinStore.Pin pinstore$pin1 : list) {
         if (pinstore$pin1.floor == slot) {
            pinstore$pin = pinstore$pin1;
            i++;
         }
      }

      if (i == 1) {
         return pinstore$pin;
      } else {
         return list.size() == 1 ? list.get(0) : null;
      }
   }

   private void pickPin(int i) {
      this.pickPin(PinStore.get(i));
   }

   private void pickPin(PinStore.Pin pin) {
      if (pin != null) {
         NavApp.setDestPin(pin);
         this.setTo(PinStore.title(pin));
         this.open = null;
         Sfx.confirm();
      }
   }

   private void addPin() {
      this.openPin();
   }

   private void openPin() {
      this.pinEditId = null;
      if (PinStore.all().size() >= 16) {
         NavApp.status = "меток уже 16, сначала удали лишнюю";
         Sfx.deny();
      } else {
         MapData.Block mapdata$block = null;
         int i = 0;
         String s = "напиши корпус или укажи его на схеме";
         if (this.inspectId >= 0) {
            mapdata$block = MapData.byId(this.inspectId);
            if (mapdata$block != null) {
               i = this.inspectSlot;
               s = "с карты · " + mapdata$block.name + " эт." + mapdata$block.displayFloor(i);
            }
         }

         if (mapdata$block == null && this.minecraft != null && this.minecraft.player != null) {
            WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
            if (worldguess$hit != null) {
               mapdata$block = worldguess$hit.block;
               i = worldguess$hit.localFloor;
               s = "здесь · " + mapdata$block.name + " эт." + mapdata$block.displayFloor(i);
            }
         }

         if (mapdata$block == null) {
            mapdata$block = MapData.byId(NavApp.fromId);
            if (mapdata$block != null) {
               i = NavApp.fromFloor;
               s = "откуда · " + mapdata$block.name + " эт." + mapdata$block.displayFloor(i);
            }
         }

         this.pinBlock = mapdata$block == null ? -1 : mapdata$block.id;
         this.pinFloor = i;
         this.pinWhere = s;
         String s1 = this.toBox == null ? "" : this.toBox.getValue().trim();
         this.pinDraft = s1.length() >= 2 && !s1.contains("·") ? s1 : "";
         this.pinDlg = true;
         this.pinPick = false;
         this.open = null;
         this.bans = false;
         this.lookDlg = false;
         legend = false;
         this.rebuild();
      }
   }

   private void startPinPick() {
      if (this.pinName != null) {
         this.pinDraft = this.pinName.getValue().trim();
      }

      this.pinDlg = false;
      this.pinPick = true;
      this.pinName = null;
      this.rebuild();
      NavApp.status = "кликни корпус на схеме";
   }

   private void rebuildPinRows() {
      this.rows.clear();
      String s = MapData.norm(this.pinName != null ? this.pinName.getValue() : this.pinDraft);
      this.rows.add(new NavScreen.Row("здесь", "корпус, где стоишь", -9790904, this::pinSnapHere));
      if (!s.isEmpty()) {
         for (MapData.Block mapdata$block : MapData.BLOCKS) {
            if (MapData.norm(mapdata$block.name).contains(s)) {
               this.rows
                  .add(
                     new NavScreen.Row(
                        mapdata$block.name,
                        Style.TYPE_RU.getOrDefault(mapdata$block.type, mapdata$block.type),
                        Style.cell(mapdata$block),
                        () -> this.pinUseBlock(mapdata$block)
                     )
                  );
               if (this.rows.size() >= 40) {
                  break;
               }
            }
         }
      }
   }

   private void pinUseBlock(MapData.Block b) {
      if (b != null) {
         this.pinBlock = b.id;
         this.pinFloor = Math.min(b.maxSlot(), Math.max(b.minSlot(), this.layer - b.layer));
         this.pinWhere = b.name + " · эт. " + b.displayFloor(this.pinFloor);
         Sfx.click();
      }
   }

   private void confirmPin() {
      MapData.Block mapdata$block = MapData.byId(this.pinBlock);
      if (mapdata$block == null) {
         this.closePin();
         Sfx.deny();
      } else {
         String s = this.pinName != null ? this.pinName.getValue().trim() : this.pinDraft;
         PinStore.Pin pinstore$pin = this.pinEditId != null
            ? PinStore.rename(this.pinEditId, s, mapdata$block.id, this.pinFloor)
            : PinStore.add(s, mapdata$block.id, this.pinFloor);
         if (pinstore$pin == null) {
            NavApp.status = this.pinEditId != null ? "такой метки нет" : "меток уже 16, сначала удали лишнюю";
            Sfx.deny();
            this.closePin();
         } else {
            NavApp.setDestPin(pinstore$pin);
            this.setTo(PinStore.title(pinstore$pin));
            NavApp.status = "метка " + PinStore.title(pinstore$pin);
            Sfx.pin();
            this.closePin();
         }
      }
   }

   private void closePin() {
      this.pinDlg = false;
      this.pinPick = false;
      this.pinName = null;
      this.pinEditId = null;
      this.rebuild();
   }

   private void openPinEdit(PinStore.Pin pin) {
      if (pin != null) {
         this.pinEditId = pin.id;
         this.pinBlock = pin.blockId;
         this.pinFloor = pin.floor;
         this.pinWhere = PinStore.where(pin);
         this.pinDraft = PinStore.customName(pin);
         this.pinDlg = true;
         this.pinPick = false;
         this.open = null;
         this.bans = false;
         legend = false;
         this.rebuild();
         Sfx.click();
      }
   }

   private void startTour() {
      legend = false;
      this.pinDlg = false;
      this.bans = false;
      this.open = null;
      if (this.settings) {
         this.closeSettings();
      }

      this.tour = 0;
      this.setFocused(null);
      if (this.fromBox != null) {
         this.fromBox.setFocused(false);
      }

      if (this.toBox != null) {
         this.toBox.setFocused(false);
      }
   }

   private boolean tourNeeds(String ev) {
      if (this.tour < 0) {
         return false;
      }

      Help.Step[] ahelp$step = Help.walk();
      return this.tour < ahelp$step.length && ahelp$step[this.tour].need().equals(ev);
   }

   private void tourAfterList(String was) {
      if (!"from".equals(was) && !"ff".equals(was)) {
         this.tourPass("dest.set");
      } else {
         this.tourPass("from.set");
      }
   }

   private void pressGuide() {
      if (this.tourNeeds("btn.guide")) {
         if (!RouteFollow.enabled) {
            this.toggleGuide();
         } else {
            NavApp.status = Words.guideStatus(true);
            Sfx.toggle(true);
         }

         this.tourPass("btn.guide");
      } else {
         this.toggleGuide();
      }
   }

   private void tourPass(String ev) {
      if (this.tour >= 0 && ev != null && !ev.isEmpty()) {
         Help.Step[] ahelp$step = Help.walk();
         if (this.tour >= ahelp$step.length) {
            this.tour = -1;
         } else if (ahelp$step[this.tour].need().equals(ev)) {
            this.tour++;
            Sfx.confirm();
            if (this.tour >= ahelp$step.length) {
               this.tour = -1;
               NavApp.status = "обучение пройдено";
            }
         }
      }
   }

   private void pinNudgeFloor(int dir) {
      MapData.Block mapdata$block = MapData.byId(this.pinBlock);
      if (mapdata$block != null) {
         int i = this.pinFloor + dir;
         if (i >= mapdata$block.minSlot() && i <= mapdata$block.maxSlot()) {
            this.pinFloor = i;
            this.pinWhere = mapdata$block.name + " · эт. " + mapdata$block.displayFloor(this.pinFloor);
         }
      }
   }

   private void pinSnapHere() {
      if (this.minecraft != null && this.minecraft.player != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
         if (worldguess$hit != null) {
            this.pinBlock = worldguess$hit.block.id;
            this.pinFloor = worldguess$hit.localFloor;
            this.pinWhere = "здесь · " + worldguess$hit.block.name + " эт." + worldguess$hit.block.displayFloor(worldguess$hit.localFloor);
            return;
         }
      }

      Sfx.deny();
      NavApp.status = "не вижу, в каком ты корпусе";
   }

   private void initPinBox() {
      int[] aint = this.pinRect();
      int i = Ui.inner();
      this.pinName = new EditBox(this.font, xName(aint, i), yName(aint, i), Math.max(40, aint[2] - i * 2 - 8), 12, Component.empty());
      this.pinName.setBordered(false);
      this.pinName.setMaxLength(32);
      this.pinName.setHint(Component.literal("например: склад"));
      this.pinName.setTextColor(-1647420);
      this.pinName.setTextColorUneditable(-7699600);
      this.pinName.setValue(this.pinDraft);
      this.pinName.setResponder(s -> {
         this.pinDraft = s;
         this.rebuildPinRows();
      });
      this.addRenderableWidget(this.pinName);
      this.setInitialFocus(this.pinName);
      this.rebuildPinRows();
   }

   @Override
   protected void setInitialFocus() {
      if (this.pinDlg && this.pinName != null) {
         this.setInitialFocus(this.pinName);
      } else {
         super.setInitialFocus();
      }
   }

   private static int xName(int[] r, int in) {
      return r[0] + in + 4;
   }

   private static int yName(int[] r, int in) {
      return r[1] + in + 42;
   }

   private static String strip(String s) {
      int i = s.indexOf(" ·");
      return i > 0 ? s.substring(0, i) : s;
   }

   private void stopAutoFrom() {
      boolean flag = false;
      if (GridConfig.startFollow) {
         GridConfig.startFollow = false;
         flag = true;
      }

      if (RouteFollow.enabled) {
         RouteFollow.enabled = false;
         flag = true;
      }

      if (flag) {
         GridConfig.save();
      }
   }

   private void takeHere() {
      if (this.minecraft != null && this.minecraft.player != null) {
         WorldGuess.Hit worldguess$hit = WorldGuess.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ());
         if (worldguess$hit != null) {
            NavApp.setFrom(worldguess$hit.block, worldguess$hit.localFloor);
            this.setFrom(worldguess$hit.block.name);
            return;
         }
      }

      if (ServerLoc.block != null) {
         MapData.Block mapdata$block1 = MapData.byName(ServerLoc.block);
         if (mapdata$block1 != null) {
            int i = ServerLoc.floor != null
               ? mapdata$block1.placeSlot(ServerLoc.floor)
               : Math.min(mapdata$block1.maxSlot(), Math.max(mapdata$block1.minSlot(), 0));
            NavApp.setFrom(mapdata$block1, i);
            this.setFrom(mapdata$block1.name);
            return;
         }
      }

      CalibStore.Guess calibstore$guess = this.minecraft != null && this.minecraft.player != null
         ? CalibStore.guess(this.minecraft.player.getX(), this.minecraft.player.getY(), this.minecraft.player.getZ())
         : null;
      if (calibstore$guess != null) {
         MapData.Block mapdata$block = MapData.byName(calibstore$guess.point.block);
         if (mapdata$block != null) {
            NavApp.setFrom(mapdata$block, mapdata$block.placeSlot(calibstore$guess.point.floor));
            this.setFrom(mapdata$block.name);
         }
      }
   }

   private void snapHere() {
      if ((this.fromBox == null || !this.fromBox.isFocused()) && !"from".equals(this.open) && !"ff".equals(this.open)) {
         this.takeHere();
      }
   }

   private boolean typing() {
      return this.fromBox != null && this.fromBox.isFocused()
         || this.toBox != null && this.toBox.isFocused()
         || this.pinName != null && this.pinName.isFocused()
         || this.fishKeyBox != null && this.fishKeyBox.isFocused()
         || this.gridFocused();
   }

   private boolean gridFocused() {
      return this.x0Box != null && (this.x0Box.isFocused() || this.z0Box.isFocused() || this.cellBox.isFocused() || this.cellZBox.isFocused());
   }

   private void applyGrid() {
      this.applyGrid(true);
   }

   private void applyGrid(boolean loud) {
      if (this.x0Box != null) {
         Double d0 = parseNum(this.x0Box.getValue());
         Double d1 = parseNum(this.z0Box.getValue());
         Double d2 = parseNum(this.cellBox.getValue());
         Double d3 = parseNum(this.cellZBox.getValue());
         if (d0 != null || d1 != null || d2 != null || d3 != null) {
            boolean flag = (d0 == null || d0 == GridConfig.x0)
               && (d1 == null || d1 == GridConfig.z0)
               && (d2 == null || d2 == GridConfig.cell)
               && (d3 == null || d3 == GridConfig.cellZ);
            if (!flag || loud) {
               String s = ZoneEditor.applyNums(d0, d1, d2, d3);
               if (loud) {
                  NavApp.status = s;
               }
            }

            this.x0Box.setValue(prettyNum(GridConfig.x0));
            this.z0Box.setValue(prettyNum(GridConfig.z0));
            this.cellBox.setValue(prettyNum(GridConfig.cell));
            this.cellZBox.setValue(prettyNum(GridConfig.cellZ));
         } else if (loud) {
            NavApp.status = "здесь нужно число";
         }
      }
   }

   private void applyGridQuiet() {
      if (this.x0Box != null) {
         this.applyGrid(false);
      }
   }

   private static Double parseNum(String s) {
      if (s == null) {
         return null;
      }

      s = s.replace('−', '-').replace(',', '.').trim();
      if (s.isEmpty()) {
         return null;
      }

      try {
         return Double.parseDouble(s);
      } catch (NumberFormatException numberformatexception) {
         return null;
      }
   }

   private static String prettyNum(double v) {
      return Math.abs(v - Math.round(v)) < 1.0E-6 ? String.valueOf((int)Math.round(v)) : String.format("%.2f", v);
   }

   private boolean shiftHeld() {
      if (this.minecraft == null) {
         return false;
      }

      return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
   }

   @Environment(EnvType.CLIENT)
   private record Hot(String id, int x, int y, int w, int h, int data) {
   }

   @Environment(EnvType.CLIENT)
   private record LookAt(MapData.Block b, MapData.Place p, int slot) {
   }

   @Environment(EnvType.CLIENT)
   private record Row(String label, String sub, int color, Runnable pick) {
   }
}
