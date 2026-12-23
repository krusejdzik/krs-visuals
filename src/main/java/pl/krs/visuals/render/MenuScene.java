package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.effect.LivingSky;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.util.ColorUtil;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** The sky of the module "Living sky" behind the menus, drawn by the same shader. */
public final class MenuScene {
    private static final RenderPipeline SKY = pipeline("menu_sky", "menu_sky", "living_sky", false, "Noise"), SHOW = pipeline("menu_show", "screen", "menu_show", false, "Scene"), OPEN = pipeline("menu_open", "screen", "menu_show", true, "Scene"),
            DAY = over("menu_day", "day_sky"), DUSK = over("menu_dusk", "living_sky");
    private static Framebuffer small;
    private static GpuBuffer triangle;
    private static long last = System.nanoTime(), drawnAt;
    private static double time = 40, shown, mouseX, mouseY, change = 1;
    private static int mode = -1;
    // where the view goes on this screen, how fast it flies, and how it gets there
    private static double turn, nod, near, turnTo, nodTo, nearTo, flight, flightTo, way;

    /** Every menu looks at another part of the sky, so going from one to another is a short move of the view. Degrees; near makes everything closer. */
    public static void look(double turn, double nod, double near) { turnTo = turn; nodTo = nod; nearTo = near; }
    /** 0 stands still, 1 is the full flight through the stars while a game is being joined. */
    public static void fly(double how) { flightTo = how; }
    public static double flight() { return flight; }

    // a short burst of speed when one menu leads to another
    private static double kicked = 1;
    public static void kick() { kicked = 0; }

    // the light over the whole sky, e.g. in the colour of the chosen server; asked for in every frame
    private static int tint, tintTo;
    private static double tinted;
    private static long tintAt;
    public static void tint(int color) { tintTo = color; tintAt = System.nanoTime(); }

    /** Set while the module "Living sky" itself is being shown. */
    public static boolean own;

    // the module shows its day and its night in turns; a sky just chosen comes at once
    private static double daylight, turnAt;
    private static int dayMode = -1, nightMode = -1;
    private static boolean day;

    private MenuScene() {}

    private static RenderPipeline over(String name, String fragment) {
        return RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms()).withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/menu_sky")).withFragmentShader(Identifier.of("krsvisuals", "core/" + fragment)).withSampler("Noise")
                .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    }

    private static void turnDay(double dt) {
        int d = LivingSky.dayMode(), n = LivingSky.mode();
        if (!own || d < 0) { day = false; dayMode = nightMode = -1; turnAt = 0; }
        else {
            turnAt += dt;
            boolean first = nightMode < 0;
            if (!first && d != dayMode) { day = true; turnAt = -4; }
            else if (!first && n != nightMode) { day = false; turnAt = -4; }
            else if (first) turnAt = 5;
            else if (turnAt > 9) { day = !day; turnAt = 0; }
            dayMode = d;
            nightMode = n;
        }
        daylight = Math.clamp(daylight + (day ? dt : -dt) / (own ? 3.0 : 0.8), 0, 1);
    }

    private static RenderPipeline pipeline(String name, String vertex, String fragment, boolean blend, String... samplers) {
        var b = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms()).withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/" + vertex)).withFragmentShader(Identifier.of("krsvisuals", "core/" + fragment));
        for (String s : samplers) b.withSampler(s);
        b = blend ? b.withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT) : b.withoutBlend();
        return b.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    }

    /** 0..1, how far the opening of the scene has got; the start screen brings its parts in with it. */
    public static double shown() { return Math.min(1, shown / 2.6); }

    /** left darkens the side where the start screen has its text, all darkens everything (other screens). */
    public static void draw(float left, float all) { draw(left, all, 0); }

    /** open is the radius of the hole through which the world is seen, in heights of the screen; 0 covers everything. */
    public static void draw(float left, float all, double open) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (now - drawnAt > 3_000_000_000L) shown = 0;
        drawnAt = now;
        if (mc.getOverlay() == null || shown > 0) shown += dt;
        GameMenu m = GameMenu.get();
        double calm = 1 - Math.exp(-dt * 2.6);
        turn += (turnTo - turn) * calm; nod += (nodTo - nod) * calm; near += (nearTo - near) * calm;
        flight += (flightTo - flight) * (1 - Math.exp(-dt * (flightTo > flight ? 1.7 : 3.5)));
        if (flight < 0.002 && flightTo == 0) flight = 0;
        kicked = Math.min(1, kicked + dt / 0.6);
        double pulse = 0.42 * Math.pow(Math.sin(Math.PI * Math.sqrt(kicked)), 2), speed = Math.max(flight, kicked < 1 ? pulse : 0);
        boolean asked = now - tintAt < 200_000_000L;
        if (asked) tint = tinted < 0.02 ? tintTo : ColorUtil.lerp(tint, tintTo, (float) (1 - Math.exp(-dt * 3.5)));
        tinted += ((asked ? 1 : 0) - tinted) * (1 - Math.exp(-dt * 3));
        way += dt * (0.25 + 1.5 * speed);
        time += dt * (m == null ? 1 : m.speed()) * (1 + 1.5 * flight);
        // another sky comes through a short darkness
        int wanted = own ? LivingSky.mode() : m.sky();
        if (mode < 0) mode = wanted;
        change = Math.clamp(change + (mode == wanted ? dt : -dt) / 0.35, 0, 1);
        if (change == 0) mode = wanted;

        turnDay(dt);

        var target = mc.getFramebuffer();
        int high = Math.min(target.textureHeight, m.detail()), wide = Math.max(1, (int) ((long) target.textureWidth * high / Math.max(1, target.textureHeight)));
        if (small == null) small = new SimpleFramebuffer("KRS menu", wide, high, false);
        else if (small.textureWidth != wide || small.textureHeight != high) small.resize(wide, high);

        // the mouse turns the head a little
        var window = mc.getWindow();
        double k = 1 - Math.exp(-dt * 3.5);
        mouseX += (Math.clamp(mc.mouse.getX() / Math.max(1, window.getWidth()) * 2 - 1, -1, 1) - mouseX) * k;
        mouseY += (Math.clamp(mc.mouse.getY() / Math.max(1, window.getHeight()) * 2 - 1, -1, 1) - mouseY) * k;
        // everything large in the skies stands to the south, a little over half way between the horizon and the top of the picture
        double in = 1 - Math.pow(1 - shown(), 3), slow = now / 1e9;
        double yaw = Math.toRadians(3.5 * Math.sin(slow * 0.05) - 3.5 * mouseX * (1 - flight) - 14 * (1 - in) + turn), pitch = Math.toRadians(34 + 1.2 * Math.sin(slow * 0.037) - 2 * mouseY * (1 - flight) + 12 * (1 - in) + nod);
        Vector3f forward = new Vector3f((float) (Math.sin(yaw) * Math.cos(pitch)), (float) Math.sin(pitch), (float) (Math.cos(yaw) * Math.cos(pitch)));
        Vector3f right = new Vector3f(0, 1, 0).cross(forward).normalize().negate(), up = new Vector3f(forward).cross(right).negate();
        float half = (float) Math.tan(Math.toRadians(58 - 10 * (1 - in) - near + 16 * speed) / 2);
        int[] colours = LivingSky.colours();
        Matrix4f view = new Matrix4f(), extra = new Matrix4f().zero();
        view.setColumn(0, new Vector4f(right.mul(half * wide / high), 0));
        view.setColumn(1, new Vector4f(up.mul(half), 0));
        view.setColumn(2, new Vector4f(forward, 0));
        extra.setColumn(0, vec(colours[1], (float) time));
        extra.setColumn(1, new Vector4f(0, LivingSky.light(), 0, 0));
        Noise.picture();
        Vector3f stars = new Vector3f(mode, LivingSky.amount(), LivingSky.falling() ? 1 : 0);
        if (daylight <= 0 || dayMode < 0) pass(small, SKY, view, vec(colours[0], 1), stars, extra, Noise::bind);
        else {
            double x = 1 - daylight;
            boolean north = dayMode == 3;
            Vector4f sun = new Vector4f(new Vector3f(0.30f, north ? 0.42f : 0.62f, north ? 0.85f : 0.72f).normalize(), (float) (x * x * (3 - 2 * x)));
            // the rainbow stands in the north, opposite the sun, so its day is looked at the other way round
            Matrix4f there = north ? new Matrix4f().scaling(1, 1, -1).mul(view) : view;
            int blue = ColorUtil.lerp(0xFF05060C, 0xFF78A7FF, (float) (1 - sun.w));
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(small.getColorAttachment(), blue);
            Matrix4f more = new Matrix4f(extra);
            more.setColumn(2, sun);
            more.setColumn(3, vec(blue, 1));
            if (sun.w < 1) pass(small, DAY, there, vec(colours[0], 1), new Vector3f(dayMode, LivingSky.clouds(), LivingSky.dayLight()), more, Noise::bind);
            if (north) more.setColumn(2, new Vector4f(sun.x, sun.y, -sun.z, sun.w));
            if (sun.w > 0) pass(small, DUSK, view, vec(colours[0], 1), stars, more, Noise::bind);
        }
        Vector4f tint4 = vec(ColorUtil.lerp(colours[0], colours[1], 0.4f), 0).mul(0.085f);
        if (tinted > 0.01) tint4.add(vec(tint, 0).mul((float) (0.20 * tinted)));
        Matrix4f fly = new Matrix4f().zero();
        fly.setColumn(0, new Vector4f((float) speed, (float) way, target.textureWidth / (float) Math.max(1, target.textureHeight), (float) open));
        fly.setColumn(1, vec(ColorUtil.lerp(colours[0], 0xFFFFFFFF, 0.15f), 0));
        pass(target, open > 0 ? OPEN : SHOW, new Matrix4f(), new Vector4f(left, 0.35f, all, (float) (Math.min(1, shown / 0.9) * change)), new Vector3f(tint4.x, tint4.y, tint4.z), fly,
                p -> p.bindTexture("Scene", small.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR)));
    }

    private static Vector4f vec(int c, float w) { return new Vector4f(ColorUtil.red(c) / 255f, ColorUtil.green(c) / 255f, ColorUtil.blue(c) / 255f, w); }

    private static void pass(Framebuffer to, RenderPipeline pipeline, Matrix4f view, Vector4f color, Vector3f offset, Matrix4f texture, java.util.function.Consumer<RenderPass> bind) {
        if (triangle == null) {
            var buf = BufferUtils.createByteBuffer(36);
            for (float v : new float[]{-1, -1, 0, 3, -1, 0, -1, 3, 0}) buf.putFloat(v);
            triangle = RenderSystem.getDevice().createBuffer(() -> "KRS menu", GpuBuffer.USAGE_VERTEX, buf.flip());
        }
        var uniforms = RenderSystem.getDynamicUniforms().write(view, color, offset, texture);
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS menu", to.getColorAttachmentView(), OptionalInt.empty(), to.getDepthAttachmentView(), OptionalDouble.empty())) {
            p.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(p);
            p.setUniform("DynamicTransforms", uniforms);
            bind.accept(p);
            p.setVertexBuffer(0, triangle);
            p.draw(0, 3);
        }
    }
}
