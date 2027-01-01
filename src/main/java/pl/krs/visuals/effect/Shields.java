package pl.krs.visuals.effect;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3fc;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.function.Consumer;

/** Shields with another look. Only the picture: when a shield stops a blow is up to the server. */
public class Shields extends Module {
    private final ModeSetting kind = add(new ModeSetting("Kind", "Minecraft", "Minecraft", "Laser"));
    private final ModeSetting model = add(new ModeSetting("Shield model", "Royal shield", ShieldModels.MODELS).when(() -> kind.is("Minecraft")));
    private final ModeSetting laser = add(new ModeSetting("Laser shield", "Neon shield", ShieldModels.LASERS).when(() -> kind.is("Laser")));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.7, 1.2, 0.05));
    private final BoolSetting banners = add(new BoolSetting("Also with a banner", true));
    private final BoolSetting others = add(new BoolSetting("Shields of others", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF3FA9FF, false));

    public static String[] models() { return ShieldModels.MODELS; }
    public static String[] lasers() { return ShieldModels.LASERS; }

    public Shields() { super("Shields", "Your shield as a carved model or made of light.", Category.COMBAT); }

    /** All that changes the look, because the game keeps the picture of an icon for as long as nothing in it changes. */
    public record Worn(boolean laser, String design, int a, int b, float size, boolean raised) {}

    /** The look of a shield in the hands, windows and on the ground; null leaves the one of the game. */
    public static Worn worn(ItemStack stack, LivingEntity holder, ItemDisplayContext where) {
        Shields s = ModuleManager.get(Shields.class);
        if (s == null || !s.isEnabled() || holder != null && holder != mc.player && !s.others.isOn()) return null;
        if (!s.banners.isOn() && (stack.get(DataComponentTypes.BASE_COLOR) != null || !stack.getOrDefault(DataComponentTypes.BANNER_PATTERNS, BannerPatternsComponent.DEFAULT).layers().isEmpty())) return null;
        int a = (s.useTheme.isOn() ? Bridges.STYLE.still() : s.color.getRaw()) | 0xFF000000;
        boolean laser = s.kind.is("Laser"), raised = laser && where != ItemDisplayContext.GUI && holder != null && holder.isUsingItem() && holder.getActiveItem().isOf(Items.SHIELD);
        return new Worn(laser, laser ? s.laser.get() : s.model.get(), a, ColorUtil.lerp(a, 0xFFFFFFFF, .45f), s.size.getFloat(), raised);
    }

    /** The shine goes over what is already there. */
    static boolean glinting(net.minecraft.client.render.RenderLayer l) { return l == net.minecraft.client.render.RenderLayers.entityGlint() || l == pl.krs.visuals.render.Render3D.GLINT_LIGHT; }

    public static final SpecialModelRenderer<Worn> ITEM = new SpecialModelRenderer<>() {
        @Override
        public void render(Worn w, ItemDisplayContext where, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outline) {
            if (w == null) return;
            m.push();
            // the shield of the game looks towards positive z, models the other way
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
            m.scale(w.size, w.size, w.size);
            ShieldModels.draw(w.laser, w.design, m, (layer, part) -> queue.getBatchingQueue(glinting(layer) ? 1 : 0).submitCustom(m, layer, part), light, w.a, w.b, ShieldColour.tint(where), where == ItemDisplayContext.GUI, w.raised, glint);
            m.pop();
        }

        @Override public void collectVertices(Consumer<Vector3fc> to) {}
        @Override public Worn getData(ItemStack stack) { return null; }
    };
}
