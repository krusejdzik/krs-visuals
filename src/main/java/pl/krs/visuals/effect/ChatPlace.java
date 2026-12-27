package pl.krs.visuals.effect;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

/** Moves the game's own chat. The messages stay the game's; only the place where it starts to draw them, and to look for the mouse, is another. */
public class ChatPlace extends HudWidget {
    /** The game keeps this much free under the chat. */
    private static final int BELOW = 40;

    public ChatPlace() { super("ChatPlace", "Move the chat: turn this on, then drag it in the screen layout."); }

    /** The open chat with its full height, as set in the game's options. */
    @Override
    protected int[] measure() {
        var o = mc.options;
        int w = ChatHud.getWidth(o.getChatWidth().getValue()) + MathHelper.ceil(12 * o.getChatScale().getValue()), h = ChatHud.getHeight(o.getChatHeightFocused().getValue());
        return new int[]{Math.min(w, mc.getWindow().getScaledWidth()), Math.min(h, Math.max(40, mc.getWindow().getScaledHeight() - BELOW))};
    }

    @Override
    protected boolean makesRoom() { return false; }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{0, Math.max(0, sh - BELOW - h)}; }

    /** Only the editor shows something of ours; in the game the chat draws itself. */
    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        if (!editing) return;
        HudDraw.tile(ctx, 0, 0, w, h, 6, 0xF0181A1F);
        String[] lines = {Lang.t("Tutaj pojawi się czat", "The chat will be here"), Lang.t("Nowe wiadomości są na dole", "New messages are at the bottom")};
        for (int i = 0; i < 2; i++) ctx.drawText(mc.textRenderer, Fonts.medium(lines[i]), 8, h - 28 + i * 13, i == 0 ? VALUE : LABEL, false);
    }

    /** Called with the matrix the chat is about to use, for drawing and for the mouse alike. */
    public static void move(Matrix3x2f pose) {
        ChatPlace m = ModuleManager.get(ChatPlace.class);
        if (m == null || !m.isEnabled() || ModuleManager.onStage()) return;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        int[] b = m.bounds(sw, sh);
        float s = m.scale.getFloat();
        // closed, the chat is lower than its box; the further up the box is, the nearer to its upper edge the messages stay
        float spare = mc.inGameHud.getChatHud().isChatFocused() ? 0 : Math.max(0, b[3] - ChatHud.getHeight(mc.options.getChatHeightUnfocused().getValue()) * s);
        int usual = Math.max(1, m.home(sw, sh, b[2], b[3])[1]);
        // the lower left corner of the box is where the game puts it
        pose.translate(b[0], b[1] + b[3] - spare * (1 - Math.min(1, b[1] / (float) usual))).scale(s, s).translate(0, BELOW - sh);
    }
}
