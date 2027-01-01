package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3fc;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.gui.TotemScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.TextSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Totems of undying with another look, other particles and an effect on the player they have saved. Only the picture: when a totem works is up to the server. */
public class Totems extends Module {
    private static final String GAME = "From the game";
    private final ModeSetting kind = add(new ModeSetting("Kind", "Skin", "Skin", "Minecraft", "Laser", GAME));
    private final ActionSetting choose = add(new ActionSetting("Skin on the totem", "Choose", () -> mc.setScreen(new TotemScreen(new SettingsScreen()))));
    private final ModeSetting model = add(new ModeSetting("Totem model", "Golden idol", TotemModels.MODELS).when(() -> kind.is("Minecraft")));
    private final ModeSetting laser = add(new ModeSetting("Laser totem", "Neon totem", TotemModels.LASERS).when(() -> kind.is("Laser")));
    private final ModeSetting others = add(new ModeSetting("Totems of others", "Same as mine", "Same as mine", "With their own skin", GAME).when(() -> !kind.is(GAME)));
    private final ModeSetting dust = add(new ModeSetting("Totem particles", "In your colours", "In your colours", "Small totems", "Hearts", "Stars", "Sparks", GAME, "None"));
    private final NumberSetting amount = add(new NumberSetting("Particle amount", 1, 0.2, 2, 0.1).when(() -> !dust.is(GAME) && !dust.is("None")));
    private final ModeSetting after = add(new ModeSetting("Effect after use", "Leaving soul", "Leaving soul", "Golden shell", "Rising totem", "Ring of totems", "Rings of light", "Pillar of light", "Dome of light", "Phoenix", "None"));
    private final NumberSetting afterSize = add(new NumberSetting("Effect size", 1, 0.5, 1.6, 0.05).when(() -> !after.is("None")));
    private final BoolSetting onOthers = add(new BoolSetting("Also on others", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFFFD447, false));
    private final TextSetting file = add(new TextSetting("Totem skin", "", 200));

    private static final class Pop { Entity who; Vec3d at; double height; long start = System.nanoTime(), seed = ThreadLocalRandom.current().nextLong(); String what, dust; Figure soul; TotemModels.Look look; boolean own; int spat, step; }

    private net.minecraft.world.World world;
    private final List<Pop> pops = new ArrayList<>();
    private final GlowParticles glow = new GlowParticles();
    private final Debris debris = new Debris();

    @Override public void leaveWorld() { super.leaveWorld(); world = null; onDisable(); }

    public Totems() { super("Totems", "A totem with any skin, its own particles and an effect after use.", Category.COMBAT); }

    @Override protected void onEnable() { Skins.refresh(); }
    @Override protected void onDisable() { pops.clear(); glow.clear(); debris.clear(); }

    public static Totems get() { return ModuleManager.get(Totems.class); }
    public String chosen() { return file.get(); }
    /** An empty name means the player's own skin. */
    public void choose(String name) {
        file.set(name);
        kind.set("Skin");
        setEnabled(true);
    }

    private int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), (float) alpha); }

    // ------------------------------------------------------------------ the item

    private static TotemModels.Look by(SkinTextures s) { return new TotemModels.Look("Skin", "", s.body().texturePath(), s.model() == PlayerSkinType.SLIM); }

    /** What a totem held by somebody looks like, or null for the one of the game. */
    private TotemModels.Look look(LivingEntity holder) {
        if (kind.is(GAME)) return null;
        boolean foreign = holder != null && holder != mc.player;
        if (foreign && others.is(GAME)) return null;
        if (foreign && others.is("With their own skin")) return holder instanceof ClientPlayerLikeEntity p ? by(p.getSkin()) : null;
        if (!kind.is("Skin")) return new TotemModels.Look(kind.get(), kind.is("Laser") ? laser.get() : model.get(), null, false);
        Skins.Skin s = file.get().isEmpty() ? null : Skins.named(file.get());
        if (s != null) return new TotemModels.Look("Skin", "", s.id(), s.slim());
        return mc.player instanceof AbstractClientPlayerEntity p ? by(p.getSkin()) : null;
    }

    /** colour goes into the key, because the game keeps the picture of an icon for as long as nothing in it changes. */
    public record Worn(Object look, int a, int b) {}

    /** The look of a totem in the hands, windows and on the ground; null leaves the one of the game. */
    public static Worn worn(LivingEntity holder) {
        Totems t = get();
        TotemModels.Look l = t == null || !t.isEnabled() ? null : t.look(holder);
        if (l == null) return null;
        int a = (t.useTheme.isOn() ? Bridges.STYLE.still() : t.color.getRaw()) | 0xFF000000;
        return new Worn(l, a, ColorUtil.lerp(a, 0xFFFFFFFF, .45f));
    }

    public static final SpecialModelRenderer<Worn> ITEM = new SpecialModelRenderer<>() {
        @Override
        public void render(Worn w, ItemDisplayContext where, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outline) {
            if (w == null) return;
            boolean icon = where == ItemDisplayContext.GUI, eyes = where.isFirstPerson();
            m.push();
            m.translate(0.5f, 0.5f, 0.5f);
            boolean fist = where == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || where == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            // the game holds things pointing forward; a figure stands upright before the fist
            if (fist) {
                m.translate(0, 0.22f, 0.1f);
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
            } else
            // models look towards negative z, items of the game the other way
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(icon ? 204 : HeldArm.inFist ? where.isLeftHand() ? 58 : 130 : eyes ? where.isLeftHand() ? 138 : 222 : 180));
            if (eyes) m.scale(0.8f, 0.8f, 0.8f);
            if (icon) m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10));
            TotemModels.draw((TotemModels.Look) w.look, m, (layer, part) -> queue.getBatchingQueue(Shields.glinting(layer) ? 1 : 0).submitCustom(m, layer, part), light, w.a, w.b, icon, glint);
            m.pop();
        }

        @Override public void collectVertices(Consumer<Vector3fc> to) {}
        @Override public Worn getData(ItemStack stack) { return null; }
    };

    // ------------------------------------------------------------------ a totem has worked

    /** True when the particles of the game are not wanted. */
    public static boolean pop(Entity e) {
        if (e == mc.player) TotemCount.used();
        Totems t = get();
        if (t == null || !t.isEnabled() || e.isInvisible()) return false;
        boolean own = e == mc.player;
        if (!own && !t.onOthers.isOn()) return false;
        t.start(e, own);
        return !t.dust.is(GAME);
    }

    /** For the preview. */
    public static void onStage(Entity e) {
        Totems t = get();
        if (t != null && t.isEnabled()) t.start(e, true);
    }

    private void start(Entity e, boolean own) {
        Pop p = new Pop();
        p.who = e; p.at = e.getEntityPos(); p.height = e.getHeight(); p.own = own; p.what = after.get(); p.dust = dust.get();
        p.look = look(e instanceof LivingEntity l ? l : null);
        if (p.what.equals("Leaving soul")) {
            if (!(e instanceof LivingEntity l) || !Figure.fits(l)) p.what = "Rings of light";
            else p.soul = new Figure(l);
        }
        if (pops.size() >= 8) pops.remove(0);
        pops.add(p);
        if (p.what.equals("Golden shell") && !eyes(p)) {
            Random r = new Random(p.seed);
            double k = afterSize.get();
            for (int i = 0; i < 70; i++) {
                double a = r.nextDouble() * Math.PI * 2, y = r.nextDouble() * p.height;
                Vec3d side = new Vec3d(Math.cos(a), 0, Math.sin(a));
                Debris.Piece q = debris.add(p.at.add(side.multiply(.36)).add(0, y, 0), side.multiply((1.6 + r.nextDouble() * 3.2) * k).add(0, 1 + r.nextDouble() * 3, 0), .07 + r.nextDouble() * .11, .8 + r.nextDouble() * .7);
                q.rgb = HatModel.shade(HatModel.mix(0xB97A1E, 0xFFE27A, r.nextDouble()), 1);
                q.glowing = i % 3 == 0;
            }
        }
    }

    /** The player looks out of the middle of the effect. */
    private boolean eyes(Pop p) { return p.who == mc.player && mc.options.getPerspective().isFirstPerson(); }

    @Override
    public void onTick() {
        if (world != mc.world) { world = mc.world; onDisable(); }
        long now = System.nanoTime();
        for (Pop p : pops) {
            if (p.dust.equals(GAME) || p.dust.equals("None") || p.spat >= 16) continue;
            p.spat++;
            Random r = ThreadLocalRandom.current();
            Vec3d at = place(p, 1);
            boolean eyes = eyes(p);
            int n = (int) Math.floor((amount.get() * (eyes ? 3 : 5) / Math.max(1, pops.size() - 1) + .25) * ClearView.totemShare() + r.nextDouble());
            for (int i = 0; i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2, up = r.nextDouble() * p.height, far = eyes ? 0.9 : 0.35;
                Vec3d from = at.add(Math.cos(a) * far, up, Math.sin(a) * far), fly = new Vec3d(Math.cos(a) * (1.4 + r.nextDouble() * 2.4), 2 + r.nextDouble() * 3.6, Math.sin(a) * (1.4 + r.nextDouble() * 2.4));
                if (p.dust.equals("Sparks") || p.dust.equals("In your colours") && i % 2 == 0) { glow.spawn(from, fly.multiply(.8), 1.1f, .07f, r.nextFloat()); continue; }
                Debris.Piece q = debris.add(from, fly, .02, .9 + r.nextDouble() * .7);
                q.gravity = 7;
                q.drag = .3f;
                q.glowing = true;
                switch (p.dust) {
                    case "Small totems" -> { q.model = TotemModels.TINY; q.size = .038f; }
                    case "Hearts" -> { q.model = Shapes.HEART; q.size = .026f; }
                    case "Stars" -> { q.model = Shapes.STAR; q.size = .026f; }
                    default -> { q.size = (float) (.05 + r.nextDouble() * .07); q.rgb = ColorUtil.lerp(col(r.nextDouble(), 1), 0xFFFFFFFF, r.nextFloat() * .5f) | 0xFF000000; }
                }
            }
        }
        pops.removeIf(p -> now - p.start > 2_000_000_000L);
    }

    /** The effect goes with the player for as long as the player is there. */
    private Vec3d place(Pop p, float td) {
        if (p.who != null && !p.who.isRemoved() && p.who.getEntityWorld() == mc.world) p.at = p.who.getLerpedPos(td);
        return p.at;
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        debris.render(c);
        glow.render(c, 3, .2, this::col);
        long now = System.nanoTime();
        for (Pop p : pops) draw(c, p, (now - p.start) / 1e9);
    }

    private void draw(Render3D.Ctx c, Pop p, double t) {
        Vec3d at = place(p, c.tickDelta);
        boolean eyes = eyes(p);
        double k = afterSize.get(), bright = eyes ? .45 : 1, wide = eyes ? 1.5 : 1;
        if (p.what.equals("None")) return;
        if (!eyes && t < .3) Render3D.glowDot(c, at.x, at.y + p.height * .55, at.z, 1.6 * k * (.5 + t * 2), col(.1, .5 * Math.pow(1 - t / .3, 2)));
        switch (p.what) {
            case "Leaving soul" -> {
                double u = t / 1.5;
                if (u >= 1) return;
                Fx.shockwave(c, at.add(0, .03, 0), 2.4 * k, u * 1.8, .35, i -> col(i / 1000.0, bright));
                if (eyes) return;
                Figure f = p.soul;
                f.tint = ColorUtil.lerp(0xFFFFFFFF, col(0, 1), .55f) & 0xFFFFFF;
                f.alpha = (int) (200 * Math.min(1, (1 - u) * 2.2));
                f.tiltZ[Figure.RIGHT_ARM] = (float) (24 + 66 * Fx.out(u * 1.6));
                f.tiltZ[Figure.LEFT_ARM] = -f.tiltZ[Figure.RIGHT_ARM];
                f.tiltX[Figure.HEAD] = (float) (-16 * Fx.out(u * 2));
                double gone = Fx.part(u, .35, 1);
                // it comes apart from the feet up
                f.draw(c, at.add(0, .15 + 2.1 * k * Fx.out(u), 0), 1 + .12 * u, Fx.FULL, (q, m) -> {
                    double here = Fx.clamp((gone * 1.7 - q.y / 32 - q.rnd * .25) * 2.6);
                    m.k = (float) (1 - here);
                    m.y = (float) (here * 7);
                    m.x = (float) ((q.rnd - .5) * here * 9);
                });
            }
            case "Golden shell" -> Fx.shockwave(c, at.add(0, .03, 0), 2.6 * k, t / .6, .5, i -> ColorUtil.withAlpha(0xFFFFD75A, (int) (220 * bright)));
            case "Rising totem" -> {
                double u = t / 1.45;
                if (u >= 1) return;
                Fx.shockwave(c, at.add(0, .03, 0), 2.2 * k, u * 2, .35, i -> col(i / 1000.0, bright));
                if (eyes) return;
                double out = Fx.part(u, .78, 1), s = 1.15 * k * Fx.pop(u / .3) * (1 - Fx.in(out));
                Vec3d up = at.add(0, p.height * .5 + (p.height * .5 + .95 * k) * Fx.out(u / .45), 0);
                Render3D.glowDot(c, up.x, up.y, up.z, 1.3 * k, col(.2, .35 * (1 - out)));
                if (out > 0) Render3D.glowRingFacing(c, up.x, up.y, up.z, 1.5 * k * Fx.out(out), .04 * (1 - out), .3, col(.4, 1 - out));
                totem(c, p.look, up, (float) (u * 13 * (1 - u * .45)), s);
            }
            case "Ring of totems" -> {
                double u = t / 1.5;
                if (u >= 1) return;
                double r = (.55 + 1.15 * Fx.out(u * 1.4)) * k * wide, s = .42 * k * Fx.pop(u / .2) * (1 - Fx.in(Fx.part(u, .7, 1)));
                Fx.shockwave(c, at.add(0, .03, 0), 2.4 * k, u * 2, .3, i -> col(i / 1000.0, bright));
                for (int i = 0; i < 7; i++) {
                    double a = i * Math.PI * 2 / 7 + u * 5.5;
                    Vec3d here = at.add(Math.cos(a) * r, .3 + (p.height - .1) * Fx.out(u) * (eyes ? .35 : 1), Math.sin(a) * r);
                    Render3D.glowDot(c, here.x, here.y, here.z, .32 * k, col(i / 7.0, .4 * (1 - u) * bright));
                    totem(c, p.look, here, (float) (-a + Math.PI / 2 + u * 6), s);
                }
            }
            case "Pillar of light" -> {
                double u = t / 1.2;
                if (u >= 1) return;
                double f = bright * (1 - Fx.in(u)), grow = Fx.out(u * 3), r = (eyes ? 1.3 : .62) * k * (1 + .35 * u);
                Render3D.glowWall(c, at.x, at.y, at.y + 5.5 * k * grow, at.z, r, (float) (.55 * f), 0, 36, i -> col(i / 1000.0, 1));
                Render3D.glowWall(c, at.x, at.y, at.y + 7.5 * k * grow, at.z, r * .55, (float) (eyes ? 0 : .5 * f), 0, 28, i -> col(i / 1000.0 + .4, 1));
                Fx.shockwave(c, at.add(0, .03, 0), 3.4 * k, u * 1.5, .5, i -> col(i / 1000.0, bright));
                if (p.step++ == 0) glow.burst(at.add(0, 1, 0), 34, 3.4, 1.1f, .08f);
            }
            case "Dome of light" -> {
                double u = t / 1.25;
                if (u >= 1) return;
                double r = 1.75 * k * Fx.out(u * 1.7), f = bright * (1 - Fx.in(u));
                LaserPen pen = LaserPen.of(c);
                for (int i = 0; i < 6; i++) {
                    pen.at.translation((float) (at.x - c.camera.x), (float) (at.y - c.camera.y), (float) (at.z - c.camera.z)).rotateY((float) (i * Math.PI / 6 + u * 1.4)).rotateX(-1.5707964f);
                    pen.arc((float) r, 0, .5f, 22, .011f, .07f, col(i / 6.0, f), col(i / 6.0 + .3, f), false);
                }
                for (int i = 0; i < 4; i++) {
                    double y = (i + .02) / 4.2, w = Math.sqrt(1 - y * y);
                    pen.at.translation((float) (at.x - c.camera.x), (float) (at.y + r * y - c.camera.y), (float) (at.z - c.camera.z));
                    pen.arc((float) (r * w), 0, 1, 40, .011f, .07f, col(i / 4.0, f), col(i / 4.0 + .3, f), false);
                }
            }
            case "Phoenix" -> {
                double u = t / 1.35;
                if (u >= 1) return;
                double f = bright * (1 - Fx.in(Fx.part(u, .45, 1)));
                Fx.shockwave(c, at.add(0, .03, 0), 2.6 * k, u * 1.8, .4, i -> col(i / 1000.0, bright));
                if (p.step++ == 0) glow.burst(at.add(0, 1.2, 0), 26, 3, 1, .08f);
                if (eyes) return;
                float s = (float) (.23 * k * Fx.pop(u / .3)), flap = (float) (1 - .22 * Math.sin(u * 15) * (1 - u));
                LaserPen pen = LaserPen.of(c);
                pen.at.translation((float) (at.x - c.camera.x), (float) (at.y + 1.75 + .75 * k * Fx.out(u) - c.camera.y), (float) (at.z - c.camera.z))
                        .rotateY((float) Math.atan2(c.camera.x - at.x, c.camera.z - at.z)).scale(s * flap, s, s);
                TotemModels.light(pen, "Phoenix", .016f, .085f, t, col(0, f), col(.45, f));
            }
            default -> {
                for (int i = 0; i < 4; i++) {
                    double u = (t - i * .11) / .85;
                    if (u <= 0 || u >= 1) continue;
                    double f = bright * (1 - u) * Math.min(1, u * 6), shift = i * .22, r = (.62 + .55 * Fx.out(u)) * k * wide;
                    Render3D.glowRing(c, at.x, at.y + (p.height + .35) * Fx.out(u) * (eyes ? .4 : 1), at.z, r, .03, .22, 40, j -> col(j / 1000.0 + shift, f));
                }
                Fx.shockwave(c, at.add(0, .03, 0), 2.8 * k, t / .8, .4, i -> col(i / 1000.0, bright));
            }
        }
    }

    /** A totem in the world; without a look of its own the golden one stands in for the one of the game. */
    private void totem(Render3D.Ctx c, TotemModels.Look l, Vec3d at, float turn, double size) {
        if (size < .01) return;
        c.matrices.push();
        c.matrices.translate(at.x - c.camera.x, at.y - c.camera.y, at.z - c.camera.z);
        c.matrices.multiply(new Quaternionf().rotationY(turn));
        c.matrices.scale((float) size, (float) size, (float) size);
        TotemModels.draw(l == null ? new TotemModels.Look("Minecraft", "Golden idol", null, false) : l, c.matrices, (layer, part) -> part.render(c.matrices.peek(), c.buffer(layer)), Fx.FULL, col(0, 1) | 0xFF000000, col(.4, 1) | 0xFF000000, false);
        c.matrices.pop();
    }
}
