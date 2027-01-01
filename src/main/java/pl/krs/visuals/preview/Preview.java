package pl.krs.visuals.preview;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.render.SubmittableBatch;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.dimension.DimensionType;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.effect.*;
import pl.krs.visuals.mixin.ClientParticlesAccessor;
import pl.krs.visuals.mixin.GameRendererAccessor;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.music.MusicPulse;
import pl.krs.visuals.music.SongText;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Creatures;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.screen.LowFire;
import pl.krs.visuals.screen.MotionBlur;
import pl.krs.visuals.screen.Zoom;
import pl.krs.visuals.world.Ambience;
import pl.krs.visuals.world.BlockOutline;
import pl.krs.visuals.world.Fog;
import pl.krs.visuals.world.Fullbright;
import pl.krs.visuals.world.GlowMotes;
import pl.krs.visuals.world.GreyWorld;
import pl.krs.visuals.world.LivingGrass;
import pl.krs.visuals.world.LivingLight;
import pl.krs.visuals.world.LivingSky;
import pl.krs.visuals.world.PlaceAnimation;
import pl.krs.visuals.world.Rain;
import pl.krs.visuals.world.Snow;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The stage behind the settings panel: the player's own figure on a piece of ground under our sky, showing the opened effect with its present settings.
 * It runs, hits or stands still, whatever the effect needs. Works with and without a world; the real player, world and effects take no part in it,
 * because the stage has its own copies of them, put in place only for the moment of moving or drawing.
 */
public final class Preview {
    /** What the figure does. */
    private enum Act { REST, RUN, SHOW, FIGHT, KILL, BUILD, LOOK, HAND, CRYSTAL, TOTEM, SHIELD, GUARD }

    /** yaw is the side the camera looks from: 0 from behind, 90 from the figure's left, 180 from the front; high is the point it looks at. */
    private record Scene(Act act, double yaw, double pitch, double far, double high) {}

    private static final Scene REST = new Scene(Act.SHOW, 152, 9, 4.6, 1.0);
    private static final Map<Class<? extends Module>, Scene> SCENES = new LinkedHashMap<>();
    /** These change the world itself, so inside a world they are better seen there; outside one some of them have nothing to show. */
    private static final Map<Class<? extends Module>, Boolean> WORLDLY = new LinkedHashMap<>();
    private static final Map<Class<? extends Module>, Supplier<Module>> PARTS = new LinkedHashMap<>();

    static {
        SCENES.put(Trails.class, new Scene(Act.RUN, 62, 15, 6.4, 0.9));
        SCENES.put(JumpCircles.class, new Scene(Act.RUN, 70, 24, 6.2, 0.5));
        SCENES.put(Footprints.class, new Scene(Act.RUN, 30, 32, 5.2, 0.2));
        SCENES.put(Companion.class, new Scene(Act.SHOW, 205, 12, 4.8, 1.1));
        SCENES.put(ConeHat.class, new Scene(Act.SHOW, 158, 12, 3.1, 1.6));
        SCENES.put(Halo.class, new Scene(Act.SHOW, 155, 13, 3.1, 1.6));
        SCENES.put(Wings.class, new Scene(Act.SHOW, 24, 8, 4.6, 1.2));
        SCENES.put(Cape.class, new Scene(Act.SHOW, 24, 6, 3.9, 1.0));
        SCENES.put(Aura.class, new Scene(Act.SHOW, 150, 12, 4.4, 1.0));
        SCENES.put(CustomSkin.class, new Scene(Act.SHOW, 160, 5, 4.0, 1.0));
        SCENES.put(Emotes.class, new Scene(Act.REST, 164, 8, 4.4, 1.0));
        SCENES.put(EnchantGlint.class, new Scene(Act.SHOW, 152, 8, 3.7, 1.0));
        SCENES.put(TargetMarker.class, new Scene(Act.FIGHT, 62, 14, 6.0, 1.0));
        SCENES.put(HitEffect.class, new Scene(Act.FIGHT, 66, 10, 5.7, 1.1));
        SCENES.put(HitColor.class, new Scene(Act.FIGHT, 46, 8, 5.4, 1.0));
        SCENES.put(Totems.class, new Scene(Act.TOTEM, 150, 6, 6.2, 1.9));
        SCENES.put(Shields.class, new Scene(Act.GUARD, 222, 6, 4.0, 1.1));
        SCENES.put(ShieldColour.class, new Scene(Act.SHIELD, 158, 6, 4.2, 1.1));
        SCENES.put(Crystals.class, new Scene(Act.CRYSTAL, 62, 14, 6.4, 1.1));
        SCENES.put(SwordTrail.class, new Scene(Act.FIGHT, 112, 10, 5.7, 1.3));
        SCENES.put(DefeatEffect.class, new Scene(Act.KILL, 52, 12, 6.4, 1.1));
        SCENES.put(Fatality.class, new Scene(Act.KILL, 62, 12, 6.8, 1.2));
        SCENES.put(GlowMotes.class, new Scene(Act.SHOW, 150, 6, 6.0, 1.5));
        SCENES.put(PlaceAnimation.class, new Scene(Act.BUILD, 60, 22, 6.2, 0.7));
        SCENES.put(BlockOutline.class, new Scene(Act.LOOK, 48, 22, 6.2, 0.7));
        SCENES.put(MotionBlur.class, new Scene(Act.RUN, 20, 12, 5.2, 1.0));
        SCENES.put(LivingLight.class, new Scene(Act.LOOK, 40, 24, 7.0, 0.8));
        SCENES.put(GreyWorld.class, new Scene(Act.RUN, 40, 18, 8.5, 0.8));
        SCENES.put(SwingAnimation.class, new Scene(Act.HAND, 0, 8, 0, 1.62));
        if (Knives.READY) SCENES.put(Knives.class, new Scene(Act.HAND, 0, 8, 0, 1.62));
        SCENES.put(LowFire.class, new Scene(Act.HAND, 0, 8, 0, 1.62));
        SCENES.put(Rain.class, new Scene(Act.SHOW, 140, 16, 7.5, 1.2));
        SCENES.put(Snow.class, new Scene(Act.SHOW, 140, 14, 7.0, 1.2));
        SCENES.put(Fog.class, new Scene(Act.SHOW, 140, 12, 7.5, 1.2));
        SCENES.put(Zoom.class, new Scene(Act.FIGHT, 62, 10, 11, 1.1));
        SCENES.put(HeldArm.class, new Scene(Act.HAND, 0, 8, 0, 1.62));
        SCENES.put(ViewModel.class, new Scene(Act.HAND, 0, 8, 0, 1.62));

        PARTS.put(JumpCircles.class, JumpCircles::new);
        SCENES.put(Ride.class, new Scene(Act.RUN, 118, 14, 6.4, 0.8));
        PARTS.put(Ride.class, Ride::new);
        PARTS.put(Trails.class, Trails::new);
        PARTS.put(Emotes.class, Emotes::new);
        PARTS.put(EnchantGlint.class, EnchantGlint::new);
        PARTS.put(TargetMarker.class, TargetMarker::new);
        PARTS.put(ConeHat.class, ConeHat::new);
        PARTS.put(Wings.class, Wings::new);
        PARTS.put(Halo.class, Halo::new);
        PARTS.put(Aura.class, Aura::new);
        PARTS.put(HitEffect.class, HitEffect::new);
        PARTS.put(HitColor.class, HitColor::new);
        PARTS.put(HeldArm.class, HeldArm::new);
        PARTS.put(SwingAnimation.class, SwingAnimation::new);
        if (Knives.READY) PARTS.put(Knives.class, Knives::new);
        PARTS.put(GlowMotes.class, GlowMotes::new);
        PARTS.put(BlockOutline.class, BlockOutline::new);
        PARTS.put(PlaceAnimation.class, PlaceAnimation::new);
        PARTS.put(MotionBlur.class, MotionBlur::new);
        PARTS.put(LivingLight.class, LivingLight::new);
        PARTS.put(GreyWorld.class, GreyWorld::new);
        PARTS.put(Rain.class, Rain::new);
        PARTS.put(Snow.class, Snow::new);
        PARTS.put(Fog.class, Fog::new);
        PARTS.put(MusicPulse.class, MusicPulse::new);
        PARTS.put(DefeatEffect.class, DefeatEffect::new);
        PARTS.put(Fatality.class, Fatality::new);
        PARTS.put(Crystals.class, Crystals::new);
        PARTS.put(Totems.class, Totems::new);
        PARTS.put(Shields.class, Shields::new);
        PARTS.put(ShieldColour.class, ShieldColour::new);
        PARTS.put(SwordTrail.class, SwordTrail::new);
        PARTS.put(Companion.class, Companion::new);
        PARTS.put(Footprints.class, Footprints::new);

        Module water = ModuleManager.getByName("LivingWater");
        if (water != null) WORLDLY.put(water.getClass(), true);
        for (var c : java.util.List.of(Fullbright.class, Ambience.class, LivingGrass.class, SongText.class, LiveEdit.class, OwnBody.class)) WORLDLY.put(c, true);
        for (var c : java.util.List.of(LivingLight.class, GreyWorld.class, MotionBlur.class, LivingSky.class, Rain.class, Snow.class, Fog.class, Zoom.class, LowFire.class)) WORLDLY.put(c, false);
    }

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static CompletableFuture<StageWorld.Files> files;
    private static boolean broken;
    private static Stage stage;
    private static long seen;

    private Preview() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (stage != null && System.nanoTime() - seen < 400_000_000L) guard(stage::tick);
        });
    }

    /** True when the stage has something to say about this effect; otherwise the game itself is the better view. */
    public static boolean fits(Module m) { return mc.world == null || m == null || !WORLDLY.containsKey(m.getClass()); }

    /** True when the effect can be seen only in a world, and there is none. */
    public static boolean needsWorld(Module m) { return m != null && mc.world == null && WORLDLY.getOrDefault(m.getClass(), false); }

    /** It failed once, so the panel goes on without it. */
    public static boolean broken() { return broken; }

    /** The mouse dragged over the stage turns the camera, the wheel brings it closer. */
    public static void turn(double dx, double dy) { if (stage != null) stage.turn(dx, dy); }
    public static void zoom(double steps) { if (stage != null) stage.zoom = MathHelper.clamp(stage.zoom * Math.pow(0.9, steps), 0.45, 1.9); }
    /** Outside the panel the stage may stand lower than the screen, 0 = in its place, 1 = below the edge; the start screen lifts it. */
    public static float below;
    /** Set by the start screen: a small island with a tree, seen from one place, on which the figure lives. */
    public static boolean home;
    public static boolean ready() { return stage != null && !broken; }
    /** The figure jumps and waves its hand. */
    public static void cheer() { if (stage != null) stage.cheer = true; }
    public static void straighten() { if (stage != null) { stage.byYaw = stage.byPitch = 0; stage.zoom = 1; } }

    /** Draws under the panel. middle is the place of the figure across the screen, -1 left edge to 1 right edge; width the free part of it. */
    public static void draw(Module opened, float middle, float width) {
        if (broken) return;
        if (stage == null) {
            if (files == null) files = StageWorld.load();
            if (!files.isDone()) return;
            guard(() -> {
                StageWorld.Files f = files.join();
                // outside a world the game does not know yet which items are swords
                if (mc.world == null) f.tags().forEach(Registry.PendingTagLoad::apply);
                stage = new Stage(f);
            });
            if (broken) return;
        }
        seen = System.nanoTime();
        guard(() -> stage.draw(opened, middle, width));
    }

    /** Runs with the figure in the player's place, for screen elements that read the player. */
    public static void inside(Runnable r) {
        if (stage == null || broken) return;
        stage.enter();
        try { r.run(); } catch (Throwable t) {
            if (failed.add(String.valueOf(t))) KrsVisuals.LOGGER.error("A sample does not work", t);
        } finally { stage.leave(); }
    }
    private static final java.util.Set<String> failed = new java.util.HashSet<>();

    private static void guard(Runnable r) {
        try { r.run(); } catch (Throwable t) {
            broken = true;
            KrsVisuals.LOGGER.error("The preview of effects is off", t);
        }
    }

    private static final class View extends Camera {
        void place(Vec3d at, float yaw, float pitch) { setPos(at); setRotation(yaw, pitch); }
    }

    private static final class Stage {
        final StageWorld world;
        final Actors.Me me;
        final ParticleManager particles;
        final HeldItemRenderer hands = new HeldItemRenderer(mc, mc.getEntityRenderDispatcher(), mc.getItemModelManager());
        final Map<Class<? extends Module>, Module> parts = new LinkedHashMap<>();
        final RawProjectionMatrix projection = new RawProjectionMatrix("KRS preview");
        final View view = new View();
        Actors.Foe foe;
        Module opened;
        Scene scene = REST;

        // the figure
        double x, y, z, up, speed, push, pushSpeed;
        float heading;
        int t, age;
        boolean steps, cheer, worn;
        BlockPos origin = BlockPos.ORIGIN;
        // the camera, following softly
        double yaw = REST.yaw, pitch = REST.pitch, far = 9, high = 1, byYaw, byPitch, zoom = 1, zoomed = 1, ahead, side;
        long last = System.nanoTime();
        // the island of the start screen: its middle, the way to the viewer, the lap round the tree
        boolean homely;
        double hx, hz, lap, pace;
        long turnedAt;
        float front;

        // the game's own things while the stage is in their place
        private ClientPlayerEntity player;
        private ClientWorld real;
        private Entity aimed;
        private HitResult aim;
        private Camera camera;
        private ParticleManager dust;
        private Perspective perspective;

        Stage(StageWorld.Files f) {
            world = StageWorld.create(f);
            particles = new ParticleManager(world, ((ClientParticlesAccessor) mc).krs$sprites());
            enter();
            try {
                me = new Actors.Me(world);
                me.setOnGround(true);
                world.actors.add(me);
                PARTS.forEach((c, s) -> parts.put(c, s.get()));
            } finally { leave(); }
        }

        void enter() {
            player = mc.player; real = mc.world; aimed = mc.targetedEntity; aim = mc.crosshairTarget; camera = mc.gameRenderer.getCamera(); dust = mc.particleManager; perspective = mc.options.getPerspective();
            mc.player = me;
            mc.world = world;
            mc.targetedEntity = foe;
            mc.crosshairTarget = foe == null ? null : new EntityHitResult(foe, foe.getEntityPos().add(0, 1.15, 0));
            ((GameRendererAccessor) mc.gameRenderer).krs$camera(view);
            ((ClientParticlesAccessor) mc).krs$particles(particles);
            mc.options.setPerspective(scene.act == Act.HAND ? Perspective.FIRST_PERSON : Perspective.THIRD_PERSON_BACK);
            Rain.demo = opened instanceof Rain;
            Snow.demo = opened instanceof Snow;
            Zoom.demo = opened instanceof Zoom && age % 90 > 40;
            Dance.swap();
            ModuleManager.enterStage(parts, opened);
        }

        void leave() {
            ModuleManager.leaveStage();
            Dance.swap();
            Rain.demo = Snow.demo = Zoom.demo = false;
            Footprints.falling = null;
            mc.options.setPerspective(perspective);
            ((ClientParticlesAccessor) mc).krs$particles(dust);
            ((GameRendererAccessor) mc.gameRenderer).krs$camera(camera);
            mc.crosshairTarget = aim;
            mc.targetedEntity = aimed;
            mc.world = real;
            mc.player = player;
        }

        // ------------------------------------------------------------------ moving

        void tick() {
            enter();
            try {
                sync();
                age++;
                t++;
                move();
                view.getEnvironmentAttributeInterpolator().update(world, view.getCameraPos());
                each(Module::onTick);
                Cape cape = ModuleManager.get(Cape.class);
                if (cape.isEnabled()) cape.onTick();
                particles.tick();
                for (Iterator<Entity> it = world.extras.iterator(); it.hasNext(); ) {
                    Entity e = it.next();
                    // as the game does before each step; without it a thing is drawn between the middle of the stage and its place
                    e.resetPosition();
                    e.tick();
                    if (e.isRemoved() || e.age > 40 && !(e instanceof net.minecraft.entity.decoration.EndCrystalEntity)) it.remove();
                }
            } finally { leave(); }
        }

        /** The copies take the settings of the real effects, so a moved slider is seen at once. */
        private void sync() {
            for (var e : parts.entrySet()) {
                Module from = null, copy = e.getValue();
                for (Module m : ModuleManager.getModules()) if (m.getClass() == e.getKey()) { from = m; break; }
                if (from == null) continue;
                boolean shown = from == opened, on = shown || from.isEnabled() && also(from);
                if (on) for (int i = 0; i < copy.getSettings().size(); i++) copy.getSettings().get(i).fromJson(from.getSettings().get(i).toJson());
                copy.setOnStage(on);
            }
        }

        /** Whether an effect that is switched on takes part while another one is being shown. */
        private boolean also(Module m) {
            if (scene.act == Act.HAND) return false;
            // emotes are played only where they are being chosen, and there nothing else holds the figure
            if (m instanceof Emotes || m instanceof Ride && opened instanceof Emotes) return false;
            if (m instanceof Fatality || m instanceof DefeatEffect || m instanceof LivingLight || m instanceof GreyWorld || m instanceof Rain || m instanceof Snow || m instanceof Fog || m instanceof MotionBlur || m instanceof BlockOutline || m instanceof PlaceAnimation) return false;
            return m.getCategory() != Category.COMBAT || scene.act == Act.FIGHT || scene.act == Act.KILL;
        }

        private void choose(Module m) {
            if (m == opened && t > 0) return;
            opened = m;
            Scene next = m == null ? REST : SCENES.getOrDefault(m.getClass(), REST);
            boolean same = next.act == scene.act;
            scene = next;
            byYaw = byPitch = 0;
            zoom = 1;
            boolean fire = m instanceof LowFire || me.isOnFire(), wet = m instanceof Rain || m instanceof Snow || world.getRainGradient(1) > 0, ground = m instanceof Footprints || steps, shiny = m instanceof EnchantGlint || worn;
            steps = m instanceof Footprints;
            worn = m instanceof EnchantGlint;
            if (same && scene.act != Act.KILL && !fire && !wet && !ground && !shiny) return;
            t = 0;
            world.built.clear();
            world.extras.clear();
            if (foe != null) { world.actors.remove(foe); foe = null; }
            boolean armed = scene.act == Act.FIGHT || scene.act == Act.KILL || scene.act == Act.HAND;
            me.equipStack(EquipmentSlot.MAINHAND, armed ? new ItemStack(Items.DIAMOND_SWORD) : scene.act == Act.BUILD ? new ItemStack(Items.STONE_BRICKS) : scene.act == Act.CRYSTAL ? new ItemStack(Items.END_CRYSTAL) : scene.act == Act.TOTEM ? new ItemStack(Items.TOTEM_OF_UNDYING) : scene.act == Act.SHIELD || scene.act == Act.GUARD ? new ItemStack(Items.SHIELD) : ItemStack.EMPTY);
            wear();
            me.setOnFire(m instanceof LowFire);
            world.setRainGradient(m instanceof Rain || m instanceof Snow ? 1 : 0);
            // the layer of snow does not know the round edge of the stage, whole blocks of it sink like the grass
            BlockState under = (m instanceof Snow ? Blocks.SNOW_BLOCK : Blocks.GRASS_BLOCK).getDefaultState();
            world.ground = m instanceof Footprints ? Preview.Stage::patches : (a, b) -> under;
            origin = BlockPos.ofFloored(x, 0, z);
        }

        /** Enchanted things for the effect that colours their shine. */
        private void wear() {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            net.minecraft.item.Item[] items = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD};
            for (int i = 0; i < slots.length; i++) {
                if (!worn) { if (i < 4) me.equipStack(slots[i], ItemStack.EMPTY); continue; }
                ItemStack s = new ItemStack(items[i]);
                s.set(net.minecraft.component.DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                me.equipStack(slots[i], s);
            }
        }

        /** Every kind of ground takes other prints. */
        private static BlockState patches(int a, int b) {
            return (switch (Math.floorMod(Math.floorDiv(b, 9), 3)) { case 0 -> Blocks.GRASS_BLOCK; case 1 -> Blocks.SNOW_BLOCK; default -> Blocks.SAND; }).getDefaultState();
        }

        private void move() {
            if (homely) { live(); return; }
            boolean run = scene.act == Act.RUN || scene.act == Act.SHOW && t % 210 > 130, ground = y <= 0;
            speed += ((run ? 0.27 : 0) - speed) * 0.22;
            if (speed < 0.004) speed = 0;
            heading += (float) (Math.sin(age * 0.035) * 1.5 * speed / 0.27);
            double r = Math.toRadians(heading);
            x -= Math.sin(r) * speed;
            z += Math.cos(r) * speed;
            boolean jump = run && (scene.act == Act.RUN ? t % 34 == 12 : t % 210 == 160);
            if (scene.act == Act.FIGHT && t % 54 == 36) jump = true; // every third blow comes from a jump
            if (jump && ground) up = 0.42;
            if (!ground || up > 0) {
                y = Math.max(0, y + up);
                up = y <= 0 ? 0 : (up - 0.08) * 0.98;
            }
            if (cheer) { cheer = false; me.swing(); if (y <= 0) up = 0.42; }
            me.setOnGround(y <= 0);
            boolean still = speed < 0.02;
            float look = scene.act == Act.SHOW && still ? (float) (Math.sin(age * 0.045) * 22) : 0, nod = scene.act == Act.SHOW && still ? (float) (Math.sin(age * 0.031) * 7) : scene.act == Act.LOOK || scene.act == Act.BUILD ? 24 : 0;
            switch (scene.act) {
                case FIGHT -> { fight(); if (t % 18 == 0) me.swing(); if (t % 18 == 2 && t > 4) hit(t % 54 == 38); }
                case KILL -> kill();
                case BUILD -> build();
                case LOOK -> look();
                case CRYSTAL -> crystal();
                case SHIELD -> { if (t % 90 == 24) me.getItemCooldownManager().set(new ItemStack(Items.SHIELD), 40); me.getItemCooldownManager().update(); }
                // lowered for a while, then raised
                case GUARD -> { if (t % 110 == 40) me.setCurrentHand(net.minecraft.util.Hand.MAIN_HAND); if (t % 110 == 0) me.clearActiveItem(); }
                case TOTEM -> { if (t % 70 == 30) Totems.onStage(me); }
                case HAND -> { if (opened instanceof Knives) {
                    // first a look, then the three blows, then the other look
                    int step = t % 270;
                    if (step == 24 || step == 170) Knives.look();
                    if (step == 110 || step == 124 || step == 138) me.swing();
                } else if (t % 24 == 4) me.swing(); }
                default -> {}
            }
            me.step(new Vec3d(x, y, z), heading, heading + look, nod);
            if (scene.act == Act.HAND) { hold(); hands.updateHeldItems(); }
        }

        // ------------------------------------------------------------------ the island of the start screen

        private static final double AROUND = 2.5;

        /** Where the figure stands after a part of the lap, 0-1. */
        private Vec3d on(double part) {
            double a = Math.toRadians(front) + part * Math.PI * 2;
            return new Vec3d(hx - Math.sin(a) * AROUND, 0, hz + Math.cos(a) * AROUND);
        }

        private void settle() {
            homely = home;
            world.built.clear();
            if (!homely) return;
            t = 0;
            lap = pace = 0;
            // it goes on from where the figure stands, facing the viewer
            front = heading + 8;
            double a = Math.toRadians(front);
            hx = Math.floor(x + Math.sin(a) * AROUND) + 0.5;
            hz = Math.floor(z - Math.cos(a) * AROUND) + 0.5;
            // a small cherry tree a little to the side of the middle, a lantern and flowers
            int bx = MathHelper.floor(hx), bz = MathHelper.floor(hz);
            BlockState wood = Blocks.CHERRY_LOG.getDefaultState(), leaves = Blocks.CHERRY_LEAVES.getDefaultState();
            for (int i = 0; i < 4; i++) world.built.put(new BlockPos(bx, i, bz), wood);
            for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int h = 3; h <= 5; h++) {
                double r = Math.hypot(i, k) + (h == 5 ? 1.3 : h == 3 ? 0.5 : 0);
                if (r < 2.45 - 0.5 * odd(bx + i * 3 + h, bz + k * 5) && !(i == 0 && k == 0 && h == 3)) world.built.put(new BlockPos(bx + i, h, bz + k), leaves);
            }
            BlockState[] small = {Blocks.PINK_PETALS.getDefaultState(), Blocks.SHORT_GRASS.getDefaultState(), Blocks.PINK_TULIP.getDefaultState(), Blocks.PINK_PETALS.getDefaultState(), Blocks.SHORT_GRASS.getDefaultState(), Blocks.OXEYE_DAISY.getDefaultState()};
            for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) {
                double r = Math.hypot(i, k), o = odd(bx + i * 7, bz + k * 11);
                if (r < 0.5 || r > HOME - 1.7 || o > 0.42 || Math.abs(r - AROUND) < 0.75 && o > 0.16) continue;
                world.built.put(new BlockPos(bx + i, 0, bz + k), small[(int) (o * 97) % small.length]);
            }
            double side = Math.toRadians(front + 62);
            world.built.put(BlockPos.ofFloored(hx - Math.sin(side) * 1.45, 0, hz + Math.cos(side) * 1.45), Blocks.LANTERN.getDefaultState());
        }

        /** Most of the time the figure looks around; now and then it runs once round the tree, and does what the mouse asks for. */
        private void live() {
            if (lap == 0 && t % 640 == 260) lap = 0.0001;
            boolean moves = lap > 0;
            // it sets off softly and slows down before it is back in its place
            pace = moves ? Math.min(pace + 0.03, 0.05 + Math.min(0.2, (1 - lap) * 1.3)) : 0;
            if (moves && (lap += pace / (Math.PI * 2 * AROUND)) >= 1) { lap = 0; moves = false; }
            Vec3d to = on(lap);
            double dx = to.x - x, dz = to.z - z, far = Math.hypot(dx, dz), step = Math.min(far, 0.26);
            if (far > 1e-4) { x += dx / far * step; z += dz / far * step; }
            float want = moves && far > 0.02 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : front;
            heading += MathHelper.wrapDegrees(want - heading) * (moves ? 0.32f : 0.16f);
            boolean ground = y <= 0;
            if (cheer) { cheer = false; me.swing(); if (ground) up = 0.42; }
            if (moves && ground && (lap > 0.30 && lap < 0.32 || lap > 0.70 && lap < 0.72)) up = 0.42;
            if (!ground || up > 0) {
                y = Math.max(0, y + up);
                up = y <= 0 ? 0 : (up - 0.08) * 0.98;
            }
            me.setOnGround(y <= 0);
            float look = moves ? 0 : (float) (Math.sin(age * 0.045) * 24 + 7 * Math.sin(age * 0.11)), nod = moves ? 0 : (float) (Math.sin(age * 0.031) * 7);
            me.step(new Vec3d(x, y, z), heading, heading + look, nod);
            if (age % 5 == 0) particles.addParticle(net.minecraft.particle.ParticleTypes.CHERRY_LEAVES, hx + (Math.random() - 0.5) * 4, 3 + Math.random(), hz + (Math.random() - 0.5) * 4, 0, 0, 0);
        }

        private void hold() { me.getInventory().setSelectedSlot(0); }

        private Vec3d before(double far) {
            double r = Math.toRadians(heading);
            return new Vec3d(x - Math.sin(r) * far, 0, z + Math.cos(r) * far);
        }

        /** The opponent waits two steps away and goes back there after a blow. */
        private void fight() {
            if (foe == null) {
                foe = new Actors.Foe(world);
                foe.setOnGround(true);
                foe.setPosition(before(2.3));
                world.actors.add(foe);
                push = pushSpeed = 0;
            }
            pushSpeed = (pushSpeed - push * 0.10) * 0.72;
            push += pushSpeed;
            foe.step(before(2.3 + push), heading + 180);
        }

        private void hit(boolean hard) {
            if (foe == null || foe.isDead()) return;
            foe.hurtTime = foe.maxHurtTime = 10;
            pushSpeed = hard ? 0.34 : 0.22;
            CombatEffects.showAttack(foe, hard);
        }

        private void kill() {
            fight();
            if (t == 12 || t == 30) me.swing();
            if (t == 14) hit(false);
            if (t == 32) {
                hit(false);
                foe.setHealth(0);
                CombatEffects.showDefeat(foe);
            }
            int rest = opened instanceof Fatality ? 170 : 84;
            if (t < 32 + rest) return;
            world.actors.remove(foe);
            foe = null;
            t = 0;
        }

        private static final int[][] WALL = {{-1, 0}, {0, 0}, {1, 0}, {0, 1}, {-1, 1}, {1, 1}};

        private Vec3d stood = Vec3d.ZERO;
        private float faced;

        /** A place among the blocks in front of the figure. It is chosen with the first block and stays, also when the figure has not stopped yet. */
        private BlockPos spot(int right, int above) {
            if (world.built.isEmpty()) {
                stood = before(2.6 + speed * 3.5);
                faced = heading;
            }
            double r = Math.toRadians(faced);
            Vec3d at = stood;
            return BlockPos.ofFloored(at.x - Math.cos(r) * right, above, at.z - Math.sin(r) * right);
        }

        private void build() {
            int n = t / 16;
            if (t % 16 != 2) return;
            if (n % 8 == 7) { world.built.clear(); return; }
            if (n % 8 == 6) return;
            int[] w = WALL[n % 8];
            BlockPos p = spot(w[0], w[1]);
            BlockState s = (w[1] == 0 ? Blocks.STONE_BRICKS : Blocks.OAK_PLANKS).getDefaultState();
            world.built.put(p, s);
            me.swing();
            PlaceAnimation.onStage(p, s);
        }

        /** A crystal on obsidian: it turns for a while, then a blow sets it off. */
        private void crystal() {
            BlockPos p = spot(0, 0);
            if (world.built.isEmpty()) world.built.put(p, Blocks.OBSIDIAN.getDefaultState());
            int k = t % 100;
            if (k == 2 && world.extras.isEmpty()) {
                me.swing();
                var e = new net.minecraft.entity.decoration.EndCrystalEntity(world, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
                e.setShowBottom(false);
                e.resetPosition();
                world.extras.add(e);
            }
            if (k == 72) me.swing();
            if (k == 74 && !world.extras.isEmpty()) {
                Vec3d at = world.extras.getFirst().getEntityPos();
                world.extras.clear();
                Crystals.onStage(at);
            }
        }

        private void look() {
            if (world.built.isEmpty()) {
                world.built.put(spot(-1, 0), Blocks.OAK_LOG.getDefaultState());
                world.built.put(spot(0, 0), Blocks.BOOKSHELF.getDefaultState());
                world.built.put(spot(1, 0), Blocks.DIAMOND_ORE.getDefaultState());
                world.built.put(spot(1, 1), Blocks.OAK_SLAB.getDefaultState());
            }
        }

        // ------------------------------------------------------------------ drawing

        void turn(double dx, double dy) {
            byYaw += dx * 0.5;
            turnedAt = System.nanoTime();
            byPitch = MathHelper.clamp(byPitch + dy * 0.35, -scene.pitch - 12, 70 - scene.pitch);
        }

        void draw(Module m, float middle, float width) {
            choose(m);
            if (home != homely) settle();
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - last) / 1e9), k = 1 - Math.exp(-dt * 4.5), q = 1 - Math.exp(-dt * 12);
            last = now;
            float td = mc.getRenderTickCounter().getTickProgress(true);
            boolean hand = scene.act == Act.HAND, pair = scene.act == Act.FIGHT || scene.act == Act.KILL;
            yaw += homely ? MathHelper.wrapDegrees(HOME_VIEW.yaw + byYaw + 5 * Math.sin(now / 1e9 * 0.27) - yaw) * (byYaw != 0 ? q : k) : MathHelper.wrapDegrees(scene.yaw + byYaw + (hand ? 0 : 9 * Math.sin(now / 1e9 * 0.35)) - yaw) * (byYaw != 0 ? q : k);
            Scene scene = homely ? HOME_VIEW : this.scene;
            // left alone, the view goes back by itself
            if (homely && now - turnedAt > 2_500_000_000L) { double less = Math.exp(-dt * 1.6); byYaw = Math.abs(byYaw) < 0.3 ? 0 : MathHelper.wrapDegrees(byYaw) * less; byPitch *= less; zoom += (1 - zoom) * (1 - less); }
            pitch += (scene.pitch + byPitch - pitch) * (byPitch != 0 ? q : k);
            zoomed += (zoom - zoomed) * q;
            // a narrow place beside the panel needs a step back
            double room = MathHelper.clamp(1.15 / Math.max(0.3, width * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight())), 1, 2);
            far += (scene.far * room - far) * k;
            high += (scene.high - high) * k;
            ahead += ((pair ? 1.15 : scene.act == Act.BUILD || scene.act == Act.LOOK || scene.act == Act.CRYSTAL ? 1.4 : scene.act == Act.RUN ? -0.8 : 0) - ahead) * k;
            side += ((hand ? 0 : middle) - side) * k;

            Vec3d feet = hand ? me.getLerpedPos(td) : new Vec3d(MathHelper.lerp(td, me.lastX, x), 0, MathHelper.lerp(td, me.lastZ, z));
            float facing = homely ? front : MathHelper.lerpAngleDegrees(td, me.lastBodyYaw, me.bodyYaw);
            // on the island the view stays and the figure moves
            Vec3d middle3 = new Vec3d(hx, 0, hz);
            if (homely) feet = middle3.add(on(0).subtract(middle3).multiply(0.62));
            double r = Math.toRadians(facing);
            Vec3d at = feet.add(-Math.sin(r) * ahead, high, Math.cos(r) * ahead);
            float cy = (float) (facing + yaw), cp = (float) pitch;
            Vec3d eye = at.subtract(Vec3d.fromPolar(cp, cy).multiply(hand ? 0 : far * zoomed));
            if (eye.y < 0.25) eye = new Vec3d(eye.x, 0.25, eye.z);
            view.place(eye, cy, cp);

            float aspect = mc.getWindow().getFramebufferWidth() / (float) Math.max(1, mc.getWindow().getFramebufferHeight());
            Matrix4f lens = new Matrix4f().translation((float) side, -2.4f * below, 0).mul(new Matrix4f().perspective((float) Math.toRadians(hand ? 70 : opened instanceof Zoom ? 44 * Zoom.factor() : 44), aspect, 0.05f, 400));
            Matrix4f turned = new Matrix4f().rotation(new Quaternionf(view.getRotation()).conjugate());

            enter();
            RenderSystem.backupProjectionMatrix();
            var fog = RenderSystem.getShaderFog();
            var stack = RenderSystem.getModelViewStack();
            stack.pushMatrix();
            try {
                HitColor.onRenderFrame();
                var target = mc.getFramebuffer();
                RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthAttachment(), 1);
                RenderSystem.setProjectionMatrix(projection.set(lens), ProjectionType.PERSPECTIVE);
                RenderSystem.setShaderFog(((GameRendererAccessor) mc.gameRenderer).krs$fog().getFogBuffer(FogRenderer.FogType.NONE));
                if (real == null) mc.gameRenderer.getDiffuseLighting().updateLevelBuffer(DimensionType.CardinalLightType.DEFAULT);
                mc.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.LEVEL);
                stack.set(turned);
                VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
                ground(buffers, homely ? middle3 : feet, eye, now);
                buffers.draw();
                if (LivingLight.active()) Creatures.beginStage();
                if (!hand) actors(buffers, eye, td, lens, turned);
                if (scene.act == Act.LOOK && !world.built.isEmpty()) {
                    int[][] order = {{-1, 0}, {0, 0}, {1, 0}, {1, 1}};
                    int[] w = order[t / 28 % 4];
                    BlockPos p = spot(w[0], w[1]);
                    BlockState s = world.getBlockState(p);
                    if (!s.isAir()) BlockOutline.replace(s.getOutlineShape(world, p).getBoundingBox().offset(p));
                }
                if (opened instanceof Fog) Fog.color(view, new org.joml.Vector4f(0.50f, 0.54f, 0.66f, 1));
                Render3D.Ctx ctx = new Render3D.Ctx(new MatrixStack(), Render3D.buffers(), td, eye);
                Vec3d land = homely ? middle3 : feet;
                Footprints.falling = (bx, bz) -> falling(bx, bz, land, now / 1e9);
                each(p -> p.onWorldRender(ctx));
                Render3D.buffers().draw();
                ScreenPass.View seen = new ScreenPass.View(new Matrix4d(lens).mul(new Matrix4d(turned)), eye, now);
                ScreenPass.run(seen, v -> {
                    if (LivingLight.active()) LivingLight.draw(v);
                    GreyWorld.draw(v);
                    MotionBlur.draw(v);
                });
                if (hand) hand(buffers, td, (float) middle, Math.min(1, width * 1.15f), aspect);
            } finally {
                stack.popMatrix();
                RenderSystem.setShaderFog(fog);
                RenderSystem.restoreProjectionMatrix();
                leave();
                if (camera != null && real != null) mc.getEntityRenderDispatcher().configure(camera, player);
                HitColor.onRenderFrame();
            }
        }

        private void actors(VertexConsumerProvider.Immediate buffers, Vec3d eye, float td, Matrix4f lens, Matrix4f turned) {
            var manager = mc.getEntityRenderDispatcher();
            var dispatcher = mc.gameRenderer.getEntityRenderDispatcher();
            OrderedRenderCommandQueueImpl queue = dispatcher.getQueue();
            manager.configure(view, me);
            CameraRenderState cam = new CameraRenderState();
            cam.initialized = true;
            cam.pos = eye;
            cam.entityPos = me.getEntityPos();
            cam.blockPos = BlockPos.ofFloored(eye);
            cam.orientation = new Quaternionf(view.getRotation());
            SwordTrail.world(true);
            for (Entity e : world.actors) if (!Deaths.isHidden(e) && !(e instanceof Actors.Foe f && f.deathTime >= 20)) entity(e, cam, td, queue);
            for (Entity e : world.extras) entity(e, cam, td, queue);
            SwordTrail.world(false);
            SubmittableBatch batch = new SubmittableBatch();
            Frustum frustum = new Frustum(turned, lens);
            frustum.setPosition(eye.x, eye.y, eye.z);
            particles.addToBatch(batch, frustum, view, td);
            batch.submit(queue, cam);
            dispatcher.render();
            buffers.draw();
            dispatcher.endLayeredCustoms();
            batch.onFrameEnd();
        }

        private void entity(Entity e, CameraRenderState cam, float td, OrderedRenderCommandQueueImpl queue) {
            var state = mc.getEntityRenderDispatcher().getAndUpdateRenderState(e, td);
            state.displayName = null;
            mc.getEntityRenderDispatcher().render(state, cam, state.x - cam.pos.x, state.y - cam.pos.y, state.z - cam.pos.z, new MatrixStack(), queue);
        }

        private void hand(VertexConsumerProvider.Immediate buffers, float td, float middle, float size, float aspect) {
            // the hand has its own small picture inside the free part of the screen
            RenderSystem.setProjectionMatrix(projection.set(new Matrix4f().translation(middle, size - 1, 0).scale(size, size, 1).perspective((float) Math.toRadians(70), aspect, 0.05f, 100)), ProjectionType.PERSPECTIVE);
            RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(mc.getFramebuffer().getDepthAttachment(), 1);
            var dispatcher = mc.gameRenderer.getEntityRenderDispatcher();
            RenderSystem.getModelViewStack().identity();
            if (me.isOnFire()) new net.minecraft.client.gui.hud.InGameOverlayRenderer(mc, mc.getAtlasManager(), buffers).renderOverlays(false, td, dispatcher.getQueue());
            hands.renderItem(td, new MatrixStack(), dispatcher.getQueue(), me, 0xF000F0);
            dispatcher.render();
            buffers.draw();
        }

        private void each(java.util.function.Consumer<Module> what) {
            for (Module p : parts.values()) {
                if (!p.isEnabled()) continue;
                try { what.accept(p); } catch (Throwable e) {
                    KrsVisuals.LOGGER.error("{} does not work on the stage", p.getName(), e);
                    p.setOnStage(false);
                }
            }
        }

        // ------------------------------------------------------------------ ground

        private static final double HOME = 4.7;
        private static final Scene HOME_VIEW = new Scene(Act.SHOW, 170, 6, 9.6, 1.30);
        private double radius() { return homely ? HOME : 6.2; }

        /** A floating piece of land. While the figure runs, blocks rise in front of it and fall away behind. */
        private void ground(VertexConsumerProvider buffers, Vec3d feet, Vec3d eye, long now) {
            MatrixStack m = new MatrixStack();
            int cx = MathHelper.floor(feet.x), cz = MathHelper.floor(feet.z), n = (int) radius() + 1;
            double wave = now / 1e9, RADIUS = radius();
            for (int bx = cx - n; bx <= cx + n; bx++) for (int bz = cz - n; bz <= cz + n; bz++) {
                double d = Math.hypot(bx + 0.5 - feet.x, bz + 0.5 - feet.z), odd = odd(bx, bz);
                double[] f = falling(bx, bz, feet, wave);
                if (f[1] <= 0) continue;
                block(m, buffers, world.ground.at(bx, bz), bx, -1 + f[0], bz, (float) f[1], eye);
                if (homely) {
                    // a small rock that gets narrower towards its end
                    if (d < HOME * 0.80 - odd * 1.3) block(m, buffers, Blocks.DIRT.getDefaultState(), bx, -2, bz, 1, eye);
                    if (d < HOME * 0.62 - odd * 1.5) block(m, buffers, (odd > 0.7 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).getDefaultState(), bx, -3, bz, 1, eye);
                    if (d < HOME * 0.42 - odd * 1.3) block(m, buffers, Blocks.STONE.getDefaultState(), bx, -4, bz, 1, eye);
                    if (d < HOME * 0.24 - odd * 0.9) block(m, buffers, (odd > 0.5 ? Blocks.AMETHYST_BLOCK : Blocks.STONE).getDefaultState(), bx, -5, bz, 1, eye);
                    continue;
                }
                if (d < RADIUS - 2 - odd * 1.6) block(m, buffers, Blocks.DIRT.getDefaultState(), bx, -2, bz, 1, eye);
                if (d < RADIUS - 3.4 - odd * 2.4) block(m, buffers, Blocks.STONE.getDefaultState(), bx, -3, bz, 1, eye);
            }
            world.built.forEach((p, s) -> { if (!PlaceAnimation.draws(p)) block(m, buffers, s, p.getX(), p.getY(), p.getZ(), 1, eye); });
        }

        /** How far a block at the edge has dropped and how big it still is; what lies on it has to follow. */
        private double[] falling(int bx, int bz, Vec3d feet, double wave) {
            double in = MathHelper.clamp((radius() - odd(bx, bz) * 1.3 - Math.hypot(bx + 0.5 - feet.x, bz + 0.5 - feet.z)) / 1.4, 0, 1), out = 1 - in;
            if (in <= 0.01) return new double[]{0, 0};
            return new double[]{-out * out * 2.6 - (in < 1 ? 0.05 * Math.sin(wave * 1.3 + bx + bz * 1.7) * out : 0), Math.min(1, 0.25 + in * 0.95)};
        }

        private static double odd(int a, int b) {
            int n = a * 374761393 + b * 668265263;
            n = (n ^ n >>> 13) * 1274126177;
            return ((n ^ n >>> 16) & 255) / 255.0;
        }

        private static void block(MatrixStack m, VertexConsumerProvider buffers, BlockState s, double bx, double by, double bz, float size, Vec3d eye) {
            m.push();
            m.translate(bx - eye.x + 0.5, by - eye.y + 0.5, bz - eye.z + 0.5);
            if (size < 1) m.scale(size, size, size);
            m.translate(-0.5, -0.5, -0.5);
            mc.getBlockRenderManager().renderBlockAsEntity(s, m, buffers, s.isOf(Blocks.SNOW_BLOCK) ? 0x900090 : 0xF000F0, OverlayTexture.DEFAULT_UV);
            m.pop();
        }
    }
}
