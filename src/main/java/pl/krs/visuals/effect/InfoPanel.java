package pl.krs.visuals.effect;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Small HUD panel with toggleable rows: FPS, ping, clock and your own coordinates. */
public class InfoPanel extends HudWidget {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final int STACK_GAP = 4;
    private static final int PAD_X = 8;
    private static final int PAD_Y = 6;
    private static final int ROW_GAP = 3;
    private static final int RADIUS = 6;

    private final ModeSetting position = add(new ModeSetting("Position", "Top left",
            "Top left", "Top right", "Bottom left", "Bottom right"));
    private final BoolSetting showFps = add(new BoolSetting("FPS", true));
    private final BoolSetting showPing = add(new BoolSetting("Ping", true));
    private final BoolSetting showClock = add(new BoolSetting("Clock", true));
    private final BoolSetting showCoords = add(new BoolSetting("Coordinates", false));
    private final BoolSetting showSpeed = add(new BoolSetting("Movement speed", false));

    private double speed;

    public InfoPanel() {
        super("InfoPanel", "FPS, ping, godzina i Twoja pozycja.");
    }

    @Override
    public void onTick() {
        double dx = mc.player.getX() - mc.player.lastX, dz = mc.player.getZ() - mc.player.lastZ;
        speed += (Math.sqrt(dx * dx + dz * dz) * 20 - speed) * 0.35;
    }

    private List<Row> rows = List.of();
    private long second = -1;
    private String clock = "";

    private String clock() {
        long now = System.currentTimeMillis() / 1000;
        if (now != second) { second = now; clock = LocalTime.now().format(CLOCK); }
        return clock;
    }

    private List<Row> rows() {
        TextRenderer tr = mc.textRenderer;
        List<Row> rows = new ArrayList<>(4);
        if (showFps.isOn()) rows.add(row(tr, "FPS", String.valueOf(mc.getCurrentFps())));
        if (showPing.isOn()) rows.add(row(tr, "Ping", ping()));
        if (showClock.isOn()) rows.add(row(tr, Lang.t("Godzina", "Clock"), clock()));
        if (showCoords.isOn() && !LiveMode.hidesPlace()) {
            var bp = mc.player == null ? net.minecraft.util.math.BlockPos.ORIGIN : mc.player.getBlockPos();
            rows.add(row(tr, Lang.t("Pozycja", "Coordinates"), bp.getX() + " / " + bp.getY() + " / " + bp.getZ()));
        }
        if (showSpeed.isOn()) rows.add(row(tr, Lang.t("Prędkość", "Speed"), Lang.number(speed, 1) + Lang.t(" bl/s", " b/s")));
        return rows;
    }

    @Override
    protected int[] measure() {
        rows = rows();
        if (rows.isEmpty()) return null;
        int labelW = 0, valueW = 0;
        for (Row r : rows) {
            labelW = Math.max(labelW, r.labelW());
            valueW = Math.max(valueW, r.valueW());
        }
        return new int[]{PAD_X + labelW + 10 + valueW + PAD_X,
                PAD_Y * 2 + rows.size() * mc.textRenderer.fontHeight + (rows.size() - 1) * ROW_GAP};
    }

    @Override
    protected int[] home(int sw, int sh, int w, int h) {
        int extra = stackOffset();
        String p = position.get();
        return new int[]{p.contains("right") ? sw - MARGIN - w : MARGIN, p.contains("Bottom") ? sh - MARGIN - h - extra : MARGIN + extra};
    }

    @Override
    protected void draw(DrawContext context, int w, int h) {
        TextRenderer tr = mc.textRenderer;
        HudDraw.tile(context, 0, 0, w, h, RADIUS, TILE);
        int rowY = PAD_Y;
        for (Row r : rows) {
            context.drawText(tr, r.label(), PAD_X, rowY, LABEL, false);
            context.drawText(tr, r.value(), w - PAD_X - r.valueW(), rowY, VALUE, false);
            rowY += tr.fontHeight + ROW_GAP;
        }
    }

    /** Pushes this panel away from the corner when Keystrokes sits in the same one. */
    private int stackOffset() {
        Keystrokes ks = ModuleManager.get(Keystrokes.class);
        if (ks == null || !ks.inCorner(position.get())) return 0;
        return ks.widgetHeight() + STACK_GAP;
    }

    private String ping() {
        if (mc.isInSingleplayer()) return "—";
        if (mc.player == null || mc.getNetworkHandler() == null) return "—";
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        if (entry == null) return "—";
        return entry.getLatency() + " ms";
    }

    private static Row row(TextRenderer tr, String label, String value) {
        Text l = Fonts.medium(label);
        Text v = Fonts.semibold(value);
        return new Row(l, v, tr.getWidth(l), tr.getWidth(v));
    }

    private record Row(Text label, Text value, int labelW, int valueW) {}
}
