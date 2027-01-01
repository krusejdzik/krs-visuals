package pl.krs.visuals.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.render.Render3D;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final List<Module> VIEW = Collections.unmodifiableList(MODULES);
    private static final List<Module> WORLD = new ArrayList<>(), HUD = new ArrayList<>(), TICK = new ArrayList<>();
    private static final Map<String, Module> BY_NAME = new HashMap<>();
    private static final Map<Class<? extends Module>, Module> BY_CLASS = new HashMap<>();
    private static final boolean[] keyWasDown = new boolean[GLFW.GLFW_KEY_LAST + 1];

    private static final boolean[] downNow = new boolean[keyWasDown.length];
    private static final boolean[] checked = new boolean[keyWasDown.length];

    private static final List<Consumer<Module>> TOGGLE_LISTENERS = new CopyOnWriteArrayList<>();

    /** Copies of the effects that play on the stage of the preview; they answer instead of the real ones while it is drawn. */
    private static Map<Class<? extends Module>, Module> stage;
    static Module forced;

    private ModuleManager() {}

    /** Until leaveStage every question about an effect is answered by its copy; forced counts as switched on. */
    public static void enterStage(Map<Class<? extends Module>, Module> copies, Module shown) { stage = copies; forced = shown; }
    public static boolean onStage() { return stage != null; }
    public static void leaveStage() { stage = null; forced = null; }

    /** Called after any module is toggled (used by GUI notifications). */
    public static void addToggleListener(Consumer<Module> listener) { TOGGLE_LISTENERS.add(listener); }

    static void fireToggle(Module m) { for (Consumer<Module> l : TOGGLE_LISTENERS) l.accept(m); }

    public static void leaveWorld() {
        for (Module m : MODULES) {
            try { m.leaveWorld(); }
            catch (RuntimeException error) { KrsVisuals.LOGGER.warn("Could not release {} on world change", m.getName(), error); }
        }
    }

    public static boolean hasWorldWork() {
        for (Module m : WORLD) if (m.isEnabled() && m.hasWorldWork()) return true;
        return false;
    }

    public static void worldRender(Render3D.Ctx ctx) {
        pl.krs.visuals.render.Vtx.look(MinecraftClient.getInstance().gameRenderer.getCamera().getHorizontalPlane());
        pl.krs.visuals.render.Vtx.world = true;
        try {
            for (Module m : WORLD) {
                if (!m.isEnabled() || !m.hasWorldWork()) continue;
                try {
                    m.onWorldRender(ctx);
                } catch (Throwable t) {
                    KrsVisuals.LOGGER.error("Module {} crashed in onWorldRender, disabling", m.getName(), t);
                    m.setEnabled(false);
                }
            }
        } finally {
            pl.krs.visuals.render.Vtx.world = false;
        }
    }

    static void register(Module module) {
        if (BY_NAME.putIfAbsent(module.getName().toLowerCase(Locale.ROOT), module) != null) {
            KrsVisuals.LOGGER.warn("Duplicate module name {}, skipping", module.getName());
            return;
        }
        BY_NAME.put(module.getName(), module);
        MODULES.add(module);
        BY_CLASS.put(module.getClass(), module);
        // Inspect only our own callbacks, once at registration. Include inherited HUD widget callbacks.
        Class<?> type = module.getClass();
        try {
            if (type.getMethod("onWorldRender", Render3D.Ctx.class).getDeclaringClass() != Module.class) WORLD.add(module);
            if (type.getMethod("onHudRender", DrawContext.class, float.class).getDeclaringClass() != Module.class) HUD.add(module);
            if (type.getMethod("onTick").getDeclaringClass() != Module.class) TICK.add(module);
        } catch (NoSuchMethodException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static List<Module> getModules() { return VIEW; }

    public static List<Module> getByCategory(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module m : MODULES) if (m.getCategory() == category) out.add(m);
        return out;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> clazz) { return (T) find(clazz); }

    private static Module find(Class<? extends Module> clazz) {
        Module copy = stage == null ? null : stage.get(clazz);
        return copy != null ? copy : BY_CLASS.get(clazz);
    }

    /** Cheap null-safe check used by mixins. */
    public static boolean isOn(Class<? extends Module> clazz) {
        Module m = find(clazz);
        return m != null && m.isEnabled();
    }

    public static Module getByName(String name) {
        Module hit = BY_NAME.get(name);
        return hit != null || name == null ? hit : BY_NAME.get(name.toLowerCase(Locale.ROOT));
    }

    public static void tick(MinecraftClient client) {
        pollKeybinds(client);
        if (client.player == null || client.world == null) return;
        for (Module m : TICK) {
            if (!m.isEnabled()) continue;
            try {
                m.onTick();
            } catch (Throwable t) {
                KrsVisuals.LOGGER.error("Module {} crashed in onTick, disabling", m.getName(), t);
                m.setEnabled(false);
            }
        }
    }

    public static void hudRender(DrawContext context, float tickDelta) {
        for (Module m : HUD) {
            if (!m.isEnabled()) continue;
            try {
                m.onHudRender(context, tickDelta);
            } catch (Throwable t) {
                KrsVisuals.LOGGER.error("Module {} crashed in onHudRender, disabling", m.getName(), t);
                m.setEnabled(false);
            }
        }
    }

    /** Edge-triggered keybinds, only active when no screen (chat, inventory, GUI) is open. */
    private static void pollKeybinds(MinecraftClient client) {
        if (client.getWindow() == null) return;
        long handle = client.getWindow().getHandle();
        boolean active = client.currentScreen == null;
        Arrays.fill(checked, false);
        Arrays.fill(downNow, false);
        // only query bound keys: GLFW key codes have gaps and querying an invalid code logs an error
        for (Module m : MODULES) {
            int key = m.getKey();
            if (key < GLFW.GLFW_KEY_SPACE || key > GLFW.GLFW_KEY_LAST) continue;
            if (checked[key]) continue;
            checked[key] = true;
            downNow[key] = GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
        }
        for (Module m : MODULES) {
            int key = m.getKey();
            if (key < GLFW.GLFW_KEY_SPACE || key > GLFW.GLFW_KEY_LAST) continue;
            if (m.isHoldKey()) m.setHeld(downNow[key] && active);
            else if (downNow[key] && !keyWasDown[key] && active) m.toggle();
        }
        System.arraycopy(downNow, 0, keyWasDown, 0, keyWasDown.length);
    }
}
