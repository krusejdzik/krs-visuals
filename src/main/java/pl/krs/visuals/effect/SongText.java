package pl.krs.visuals.effect;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.music.Lyrics;
import pl.krs.visuals.music.NowPlaying;
import pl.krs.visuals.music.Rhythm;
import pl.krs.visuals.music.Syllables;
import pl.krs.visuals.music.Timing;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Lang;

import java.util.ArrayList;
import java.util.List;

/**
 * The text of the song that is playing, as letters of small cubes in the world, in step with the music.
 * Everything follows from the time of the song, so jumping to another place in it needs no care.
 */
public class SongText extends Module {
    private static final double DISTANCE = 7, PIXEL = 0.070, ENTER = 0.40, LEAVE = 0.50;
    private static final int ROW = 13, WIDE = 140;

    private final ModeSetting motion = add(new ModeSetting("Text motion", "Kinetic", "Kinetic", "Calm"));
    private final NumberSetting punch = add(new NumberSetting("Punch", 1.0, 0.3, 2.0, 0.1).when(() -> motion.is("Kinetic")));
    private final BoolSetting onBeat = add(new BoolSetting("Words on the beat", true).when(() -> motion.is("Kinetic")));
    private final ModeSetting enter = add(new ModeSetting("Entrance", "Assemble", "Assemble", "Drop", "Rise", "Spin in").when(() -> motion.is("Calm")));
    private final ModeSetting leave = add(new ModeSetting("Exit", "Shatter", "Shatter", "Fly away", "Shrink").when(() -> motion.is("Calm")));
    private final ModeSetting timing = add(new ModeSetting("Timing", "Word by word", "Word by word", "Whole line").when(() -> motion.is("Calm")));
    private final ModeSetting place = add(new ModeSetting("Text place", "Smart", "Smart", "On walls", "In the sky", "Straight ahead", "Stays in place", "At the side"));
    private final ModeSetting corner = add(new ModeSetting("Text side", "On the left", "On the left", "High on the left", "On the right", "High on the right").when(() -> place.is("At the side")));
    private final ModeSetting style = add(new ModeSetting("Letter style", "Colour", "Colour", "Gold", "Frost", "Magma", "Rainbow"));
    private final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 2.0, 0.05));
    private final NumberSetting height = add(new NumberSetting("Height", 13, -20, 35, 1).when(() -> !place.is("In the sky") && !place.is("At the side")));
    private final NumberSetting offset = add(new NumberSetting("Offset", 0, -3, 3, 0.1));
    private final BoolSetting title = add(new BoolSetting("Song title", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> style.is("Colour")));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(() -> style.is("Colour")));

    /** A bit of a letter: up to two pixels wide. Middle in pixels of the text, and when its word is sung (0-1 of the line). */
    private record Bit(float x, float y, int w, float word, float letter, int seed, int row, boolean left, boolean right, boolean up, boolean up2, boolean down, boolean down2, int nth, Word of) {}

    /** Kinetic: a syllable or a spelled letter of the block. Its middle in pixels, its size, which hit it is, and how it comes in. */
    private record Word(double x, double y, double k, int nth, int kind, boolean accent, boolean spelled, int letter) {}

    /** Where a line hangs: its middle, the directions of its width and height, and its size. */
    private record Spot(Vec3d at, Vec3d right, Vec3d up, Vec3d out, double scale) {}

    /** Degrees to the right of and above the middle of the view, and the size compared to the usual one. */
    private record Slot(double side, double lift, double shrink) {}

    private enum Way { FREE, PINNED, SMART, WALL, SKY, SIDE }

    private static final class Text {
        final List<Bit> bits = new ArrayList<>();
        /** Only in the kinetic text, where every word moves on its own. */
        List<Word> words;
        int seed;
        int tall, letters, broad;
        double[] beats = {};
        /** Kinetic: seconds from the start of the block to each syllable. */
        double[] hits = {};
        Spot spot;
        Way way = Way.FREE;
        /** Smart: where in the view, where it is gliding to, how far away and for how long it has been cramped. */
        Slot slot, goal;
        double far, cramped, checked;
        boolean jump;
        /** At the side: kept out of the middle of the picture. When it was moved to another surface. */
        boolean aside;
        double born = -9;
        /** In the sky: the direction, fixed for the line. */
        Vec3d toSky;
    }

    private List<Lyrics.Line> source, lines;
    /** For each line, the seconds from its start to each of its words. */
    private List<Timing.Part> parts = List.of();
    private NowPlaying.Song song;
    private Text[] texts = {};
    private float yaw, pitch;
    private double distance = DISTANCE, step, speed;
    private Slot before;
    private BlockHitResult beforeWall;
    private String shape = "";
    private long last;

    public SongText() {
        super("SongText", "Words of the song from YouTube Music or Spotify, as 3D letters in step with the music. The title and artist are sent to YouTube Music and lrclib.net to find the words.", Category.WORLD);
    }

    @Override
    protected void onDisable() { source = lines = null; song = null; texts = new Text[0]; }

    @Override
    public void onTick() {
        if (kinetic() && onBeat.isOn()) Rhythm.want(); else NowPlaying.want();
        double dx = mc.player.getX() - mc.player.lastX, dy = mc.player.getY() - mc.player.lastY, dz = mc.player.getZ() - mc.player.lastZ;
        speed += (Math.min(40, Math.sqrt(dx * dx + dy * dy + dz * dz) * 20) - speed) * 0.15;
        NowPlaying.Song playing = NowPlaying.song();
        List<Lyrics.Line> now = Lyrics.of(playing);
        String wish = motion.get() + place.get() + corner.get() + size.get() + height.get();
        boolean same = now == source && java.util.Objects.equals(playing, song);
        if (same && wish.equals(shape)) return;
        shape = wish;
        before = null;
        beforeWall = null;
        if (same && now != null) {
            // another setting: shown at once, not from the next line
            lines = cut(now);
            texts = new Text[lines.size()];
            return;
        }
        source = now;
        song = playing;
        lines = now == null ? null : new ArrayList<>(now);
        if (now != null) {
            double t = NowPlaying.time() + offset.get() + 0.6;
            // the title first, when there is time for it before the singing
            boolean quiet = now.stream().noneMatch(l -> !l.text().isEmpty() && l.time() > t - 6 && l.time() < t + 3.5);
            if (title.isOn() && quiet) {
                lines.add(new Lyrics.Line(t, playing.title()));
                lines.sort(java.util.Comparator.comparingDouble(Lyrics.Line::time));
            }
            if (now.isEmpty()) mc.inGameHud.setOverlayMessage(net.minecraft.text.Text.literal(Lang.t("Nie znaleziono tekstu: ", "No lyrics found: ") + playing.title()), false);
        }
        if (lines != null) lines = cut(lines);
        texts = new Text[lines == null ? 0 : lines.size()];
    }

    private boolean kinetic() { return motion.is("Kinetic"); }

    /** Finds the time of every word. Kinetic: a line becomes a run of short blocks, so fast singing changes them fast. */
    private List<Lyrics.Line> cut(List<Lyrics.Line> all) {
        parts = Timing.split(all, kinetic());
        return parts.stream().map(Timing.Part::line).toList();
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        delta = c.tickDelta;
        look();
        if (lines == null || lines.isEmpty() || !NowPlaying.isPlaying()) return;
        double t = NowPlaying.time() + offset.get();
        if (moved) for (Text x : texts) if (x != null) x.jump = true;
        moved = false;
        for (int i = 0; i < lines.size(); i++) {
            double from = lines.get(i).time();
            if (from - (kinetic() ? 0.11 : ENTER) > t) break;
            double to = end(i);
            if (t > to + (kinetic() ? 0.16 : LEAVE) || lines.get(i).text().isEmpty()) continue;
            if (texts[i] == null && t >= to) continue; // jumped right to its end
            Text x = texts[i] == null ? texts[i] = timed(start(parts.get(i), to - from), i, t, to) : texts[i];
            // a line that is leaving stays where it was
            if (t < to) {
                boolean behind = !x.aside && (x.way == Way.WALL || x.way == Way.SKY) && to - t > 0.5 && !seen(x.spot.at);
                if (behind && step > 0) {
                    double[] hits = x.hits;
                    x = texts[i] = timed(start(parts.get(i), to - t), i, t, to);
                    x.hits = hits;
                }
                follow(x, t);
            }
            double full = 1;
            if (x.aside) {
                full = away(x);
                if (x.way == Way.WALL && full < 0.7 && to - t > 0.3 && t - x.checked > 0.2 && step > 0) {
                    // out of the picture, or too near its middle: the same words go to another surface at the side
                    double[] hits = x.hits;
                    x = texts[i] = timed(start(parts.get(i), to - t), i, t, to);
                    x.hits = hits;
                    x.born = x.checked = t;
                    full = away(x);
                }
                if (x.way == Way.SIDE && to - t > 0.4 && t - x.checked > 0.5 && step > 0) {
                    // in the air only as long as there is nothing to write on
                    x.checked = t;
                    Text other = start(parts.get(i), to - t);
                    if (other.way == Way.WALL) {
                        other = timed(other, i, t, to);
                        other.hits = x.hits;
                        other.born = other.checked = t;
                        x = texts[i] = other;
                        full = away(x);
                    }
                }
                if (x.way == Way.SIDE) x.spot = beside(x);
                full *= Fx.out(Fx.part(t, x.born, x.born + 0.15));
                if (full < 0.03) continue;
            }
            Spot s = x.spot;
            if (full < 1) x.spot = new Spot(s.at, s.right, s.up, s.out, s.scale * full);
            draw(c, x, t, from, to);
            x.spot = s;
        }
        for (int i = 0; i < texts.length; i++) if (texts[i] != null && (t > end(i) + 1 || t < lines.get(i).time() - 1)) texts[i] = null;
    }

    /** A line stays until the next one, or shorter when a long pause follows. */
    private double end(int i) {
        if (kinetic()) {
            double start = lines.get(i).time(), longest = start + Math.max(1.5, lines.get(i).text().length() * 0.14);
            return i + 1 < lines.size() ? Math.max(start + 0.12, Math.min(longest, lines.get(i + 1).time() - 0.10)) : longest;
        }
        double from = lines.get(i).time(), most = from + Math.max(4, lines.get(i).text().length() * 0.18);
        return i + 1 < lines.size() ? Math.max(from + 0.3, Math.min(most, lines.get(i + 1).time() - 0.30)) : most;
    }

    // ------------------------------------------------------------------ time

    private Text timed(Text x, int i, double t, double to) {
        Timing.Part p = parts.get(i);
        x.beats = p.beats();
        if (x.words != null) x.hits = onBeat.isOn() && Rhythm.steady() ? rhythmic(p, t, to) : p.words().stream().flatMapToDouble(w -> java.util.Arrays.stream(w.hits())).toArray();
        return x;
    }

    /**
     * Moves the syllables to the beat that is heard right now: spelled letters get even steps (pa, pa, pa, pa), others are drawn to the nearest sixteenth.
     * Words with measured times move only a little.
     */
    private static double[] rhythmic(Timing.Part p, double t, double to) {
        double from = p.line().time(), period = Rhythm.period(), grid = period < 0.42 ? 0.5 : 0.25, zero = Rhythm.beatIn(from - t), before = -1, taken = -1e9;
        int count = p.words().stream().mapToInt(w -> w.hits().length).sum(), n = 0;
        double[] out = new double[count];
        for (Timing.Word w : p.words()) {
            double[] h = w.hits();
            if (w.spelled()) {
                double gap = (w.end() - w.at()) / h.length / period, room = Math.min(w.end() + 0.1, to - from) / period;
                double first = Math.max(Math.ceil(taken / grid + 0.5) * grid, Math.rint((zero + h[0] / period) / grid) * grid), step = grid / 2;
                for (double s : new double[]{0.25, 1 / 3.0, 0.5, 1}) if (s <= gap * 1.25 && first - zero + s * (h.length - 0.6) <= room) step = Math.max(step, s);
                for (double ignored : h) { before = out[n++] = (first - zero) * period; taken = first; first += step; }
                continue;
            }
            for (double one : h) {
                double b = zero + one / period, slot = Math.rint(b / grid) * grid;
                double at = slot > taken + 0.01 ? one + (slot - b) * period * (p.exact() ? 0.35 : 0.8) : one;
                taken = Math.max(taken, slot);
                before = out[n++] = Math.max(before + 0.05, at);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ place

    /** The camera jumped elsewhere: the text follows at once. */
    static void cut() {
        SongText m = pl.krs.visuals.module.ModuleManager.get(SongText.class);
        if (m == null) return;
        m.last = 0;
        m.moved = true;
    }

    private boolean moved;

    /** Half of the height of the view in degrees, without the film bars. */
    private double half() { return LiveEdit.half(mc.options.getFov().getValue() / 2.0); }

    /** Seen from outside, the player stands in front of the text: {left, right, bottom, top} in degrees from the middle of the view. */
    private double[] body() {
        if (mc.options.getPerspective().isFirstPerson()) return null;
        Vec3d d = mc.player.getBoundingBox().getHorizontalCenter().subtract(eye());
        double flat = Math.max(0.3, Math.hypot(d.x, d.z)), side = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(-d.x, d.z)) - yaw), wide = Math.toDegrees(Math.atan(0.5 / flat)), up = LiveEdit.lifted();
        return new double[]{side - wide, side + wide, Math.toDegrees(Math.atan2(d.y + up, flat)) + pitch, Math.toDegrees(Math.atan2(d.y + up + 2, flat)) + pitch};
    }

    /** The direction trails behind the view, which shows the letters from the side for a moment. */
    private void look() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        boolean fresh = now - last > 500_000_000L;
        last = now;
        step = fresh ? 0 : dt;
        var cam = mc.gameRenderer.getCamera();
        float k = fresh || place.is("At the side") ? 1 : (float) (1 - Math.exp(-dt * 7));
        yaw += MathHelper.wrapDegrees(cam.getYaw() - yaw) * k;
        pitch += (cam.getPitch() - pitch) * k;
        Vec3d eye = cam.getCameraPos(), way = Vec3d.fromPolar(clampPitch(), yaw);
        HitResult hit = mc.world.raycast(new RaycastContext(eye, eye.add(way.multiply(DISTANCE + 0.6)), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        double free = hit.getType() == HitResult.Type.MISS ? DISTANCE : Math.max(1.2, Math.min(DISTANCE, hit.getPos().distanceTo(eye) - 0.6));
        distance = fresh || free < distance ? free : distance + (free - distance) * (1 - Math.exp(-dt * 4));
    }

    private float clampPitch() { return MathHelper.clamp(pitch - height.getFloat(), -75, 70); }

    /** In front of the camera; closer and smaller when a wall is near, so it looks the same size. */
    private Spot spot(double side, double lift, double far, double scale) {
        float p = MathHelper.clamp((float) (pitch - lift), -75, 70), y = (float) (yaw + side);
        Vec3d way = Vec3d.fromPolar(p, y), right = Vec3d.fromPolar(0, y + 90);
        // leaning back a little uncovers the lower edge of the letters
        Vec3d out = Vec3d.fromPolar(p - 15, y).negate();
        return new Spot(eye().add(way.multiply(far)), right, out.crossProduct(right).normalize(), out, PIXEL * size.get() * scale * far / DISTANCE);
    }

    /**
     * For playing and streaming, when there is no wall or ground at the side to write on: small, in the air at the edge of the picture and turned
     * towards the player. It comes closer (looking the same) rather than going into a block.
     */
    private Spot beside(Text x) {
        var cam = mc.gameRenderer.getCamera();
        double tall = tall(), aspect = aspect(), px = modest(x);
        boolean left = left(), high = high();
        double turn = Math.toRadians(left ? 28 : -28), half = x.broad * 0.55 * px;
        // turned, its outer end is nearer and so looks longer; that end keeps a gap from the edge
        double side = ((aspect - 0.09) * (1 - half * tall * Math.sin(Math.abs(turn))) - half * Math.cos(turn)) * (left ? -1 : 1), lift = high ? 0.86 - x.tall * 0.5 * px - 0.1 : 0.16;
        Vec3d ahead = Vec3d.fromPolar(cam.getPitch(), cam.getYaw()), right = Vec3d.fromPolar(0, cam.getYaw() + 90), up = right.crossProduct(ahead).normalize();
        Vec3d wide = right.multiply(Math.cos(turn)).add(ahead.multiply(Math.sin(turn))), out = ahead.multiply(-Math.cos(turn)).add(right.multiply(Math.sin(turn)));
        Vec3d way = ahead.add(right.multiply(side * tall)).add(up.multiply(lift * tall));
        double far = room(x, new Spot(eye().add(way), wide, up, out, px * tall), 4);
        return new Spot(eye().add(way.multiply(far)), wide, up, out, px * tall * far);
    }

    private float delta;

    private boolean left() { return corner.get().endsWith("left"); }
    private boolean high() { return corner.get().startsWith("High"); }
    private static double aspect() { return (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight()); }
    /** Half of the height of the picture at the distance 1, as it is drawn now. */
    private double tall() { return Math.tan(Math.toRadians(((pl.krs.visuals.mixin.GameRendererAccessor) mc.gameRenderer).krs$fov(mc.gameRenderer.getCamera(), delta, true) / 2)); }
    /** Size of a pixel of the text at the side, in halves of the height of the picture: the block never gets near the middle. */
    private double modest(Text x) { return Math.min(0.0105 * size.get(), Math.min(Math.min(0.85, aspect() * 0.42) / x.broad, 0.55 / x.tall)); }

    /** Where a point is in the picture: to the right and up from the middle in halves of its height, and how deep. */
    private Vec3d shown(Vec3d q, double tall) {
        var cam = mc.gameRenderer.getCamera();
        Vec3d d = q.subtract(eye()), ahead = Vec3d.fromPolar(cam.getPitch(), cam.getYaw()), right = Vec3d.fromPolar(0, cam.getYaw() + 90), up = right.crossProduct(ahead).normalize();
        double z = d.dotProduct(ahead), k = 1 / (Math.max(0.05, z) * tall);
        return new Vec3d(d.dotProduct(right) * k, d.dotProduct(up) * k, z);
    }

    /** 1 at the side of the picture, 0 near its middle and outside. */
    private double away(Text x) {
        if (x.way != Way.WALL) return 1;
        Vec3d half = x.spot.right.multiply(x.broad / 2.0 * x.spot.scale);
        double tall = tall(), wide = aspect() * (left() ? -1 : 1);
        Vec3d p = shown(x.spot.at, tall), a = shown(x.spot.at.subtract(half), tall), b = shown(x.spot.at.add(half), tall);
        double in = Math.min(a.x / wide, b.x / wide), out = Math.max(a.x / wide, b.x / wide);
        return Math.min(a.z, b.z) < 0.4 ? 0 : Math.min(Fx.part(in, 0.04, 0.22), 1 - Math.max(Fx.part(out, 1, 1.3), Fx.part(Math.abs(p.y), 0.9, 1.15)));
    }

    /** At the side, but in the world: along a wall there, or rising from the ground and turned to the player. */
    private Text aside(Timing.Part s, double lasts) {
        record Try(BlockHitResult hit, Vec3d way, double facing, double value) {}
        var cam = mc.gameRenderer.getCamera();
        double tall = tall(), wide = aspect(), sign = left() ? -1 : 1;
        Vec3d ahead = Vec3d.fromPolar(cam.getPitch(), cam.getYaw()), right0 = Vec3d.fromPolar(0, cam.getYaw() + 90), up0 = right0.crossProduct(ahead).normalize(), eye = eye();
        // on the move it is put further ahead, so that it is still in the picture when its last word is sung
        Vec3d ahead1 = new Vec3d(mc.player.getX() - mc.player.lastX, 0, mc.player.getZ() - mc.player.lastZ).multiply(20 * Math.min(lasts, 1.1));
        double hurry = Math.min(1, ahead1.length() / 5), best = 0.70 - 0.22 * hurry;
        List<Try> tries = new ArrayList<>();
        for (double y = high() ? 0.1 : -0.7; y <= (high() ? 0.8 : 0.5); y += 0.12) for (double x = 0.46 - 0.14 * hurry; x < 0.95; x += 0.07) {
            Vec3d way = ahead.add(right0.multiply(sign * x * wide * tall)).add(up0.multiply(y * tall)).normalize();
            BlockHitResult hit = ray(way, 15 + 7 * hurry);
            if (hit.getType() == HitResult.Type.MISS || hit.getSide() == net.minecraft.util.math.Direction.DOWN) continue;
            boolean ground = hit.getSide() == net.minecraft.util.math.Direction.UP;
            double far = hit.getPos().distanceTo(eye), facing = -way.dotProduct(Vec3d.of(hit.getSide().getVector()));
            if (facing < (ground ? 0.08 : 0.25) || far < 1) continue;
            double v = (ground ? 0.6 : facing * 2) - Math.abs(x - best) * 4 - Math.abs(y - (high() ? 0.6 : ground ? -0.25 + 0.12 * hurry : 0.12)) * 1.6 - Math.max(0, far - 6 - 7 * hurry) * 0.15;
            if (beforeWall != null && beforeWall.getSide() == hit.getSide() && beforeWall.getPos().distanceTo(hit.getPos()) < 2.5) v += 0.7;
            tries.add(new Try(hit, way, facing, v));
        }
        tries.sort(java.util.Comparator.comparingDouble(a -> -a.value));
        Text[] kinds = {compose(s, 92), compose(s, 62)};
        for (int round = 0; round < 4; round++) for (double shrink : new double[]{1, 0.72, 0.5}) for (Text x : kinds) for (Try a : tries) for (double above : new double[]{0, 0.9}) {
            boolean ground = a.hit.getSide() == net.minecraft.util.math.Direction.UP;
            // the first round looks where it will be at the end, the next ones settle for less
            if (!ground && above > 0 || round > 0 && hurry < 0.1) continue;
            Vec3d later = ahead1.multiply(1 - round / 3.0);
            Vec3d at = a.hit.getPos(), out = Vec3d.of(a.hit.getSide().getVector()), up = new Vec3d(0, 1, 0), right = up.crossProduct(out);
            // seen at a slant it would look narrow, so it is a little larger there
            double px = modest(x) * tall * at.subtract(eye).dotProduct(ahead) * shrink * (ground ? 1.15 : MathHelper.clamp(1 / Math.sqrt(a.facing), 1, 1.5));
            double hw = (x.broad / 2.0 + 3) * px, hh = (x.tall / 2.0 + 2) * px;
            if (ground) {
                float to = (float) Math.toDegrees(Math.atan2(-a.way.x, a.way.z));
                right = Vec3d.fromPolar(0, to + 90);
                up = Vec3d.fromPolar(-38, to);
                out = up.crossProduct(right).negate();
                at = at.add(0, hh * 0.62 + 0.12 + above, 0);
            }
            boolean inside = true;
            for (int i = -1; i <= 1 && inside; i += 2) for (int j = -1; j <= 1; j += 2) {
                Vec3d p = shown(at.add(right.multiply(i * hw)).add(up.multiply(j * hh)), tall);
                if (p.z < 0.4 || p.x * sign < (0.30 - 0.12 * hurry) * wide || p.x * sign > wide - 0.05 || p.y < -0.85 || p.y > 0.93) { inside = false; break; }
                Vec3d q = shown(at.add(right.multiply(i * hw)).add(up.multiply(j * hh)).subtract(later), tall);
                if (q.z < 0.4 || q.x * sign > wide * 1.02) { inside = false; break; }
            }
            if (!inside || !fits(at, a.hit.getSide(), right, up, out, hw, hh, ground)) continue;
            x.way = Way.WALL;
            x.spot = new Spot(at.add(out.multiply(ground ? 0 : 1.8 * px + 0.02)), right, up, out, px);
            beforeWall = a.hit;
            return x;
        }
        Text x = kinds[0];
        x.way = Way.SIDE;
        x.spot = beside(x);
        return x;
    }

    private Vec3d eye() { return mc.gameRenderer.getCamera().getCameraPos(); }

    /** How far one can see in a direction (a unit vector), at most `most`. Only what is visible anyway is used. */
    private BlockHitResult ray(Vec3d way, double most) {
        Vec3d eye = eye();
        return mc.world.raycast(new RaycastContext(eye, eye.add(way.multiply(most)), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
    }

    private double open(Vec3d way, double most) {
        BlockHitResult hit = ray(way, most);
        return hit.getType() == HitResult.Type.MISS ? most : hit.getPos().distanceTo(eye());
    }

    /** Like {@link #open}, but grass, flowers and torches count too; not the ones right at the eyes, or there would be no room in tall grass. */
    private double free(Vec3d way, double most) {
        double solid = open(way, most);
        if (solid <= 1) return solid;
        Vec3d from = eye().add(way);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(from, eye().add(way.multiply(solid)), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.isInsideBlock() ? solid : Math.min(solid, hit.getPos().distanceTo(eye()));
    }

    /** The place of a new line. Walls and the sky are used when there are any in view, otherwise the line looks for free space. */
    private Text start(Timing.Part s, double lasts) {
        Text x = null;
        switch (place.get()) {
            case "On walls" -> x = onSurface(s);
            case "In the sky" -> x = inSky(s);
            case "At the side" -> { x = aside(s, lasts); x.aside = true; }
            case "Straight ahead" -> { x = compose(s, WIDE); x.spot = spot(0, height.get(), distance, 1); }
            case "Stays in place" -> {
                x = compose(s, WIDE);
                x.way = Way.PINNED;
                // the player would run into it, so in a hurry it waits further away
                double lead = distance < DISTANCE || speed < 2 ? distance : free(Vec3d.fromPolar(clampPitch(), yaw), Math.min(120, DISTANCE + speed * lasts * 1.2) + 0.6) - 0.6;
                x.spot = spot(0, height.get(), lead, 1);
            }
            default -> {}
        }
        if (x != null) return x;
        Slot slot = null;
        double[][] map = map();
        double best = -1e9;
        for (int wide : new int[]{WIDE, 92, 62}) {
            Text one = compose(s, wide);
            if (x != null && one.broad >= x.broad && one.tall >= x.tall) continue;
            for (double shrink : new double[]{1, 0.72}) {
                for (Slot at : slots(shrink)) {
                    double v = value(map, one, at);
                    if (v > best) { best = v; x = one; slot = at; }
                }
            }
        }
        before = slot;
        x.way = Way.SMART;
        x.slot = x.goal = slot;
        x.spot = null;
        return x;
    }

    private List<Slot> slots(double shrink) {
        List<Slot> all = new ArrayList<>();
        for (double lift : new double[]{0, 9, -8, -27}) for (double side : new double[]{0, 10, -10, 20, -20, 30, -30}) all.add(new Slot(side, height.get() + lift, shrink));
        return all;
    }

    // a map of the view: how far it is free in each direction, one ray for a few degrees
    private static final int CELL = 4, SIDE = 13, DOWN = -24, UP = 40;

    private double reach() { return DISTANCE + Math.min(9, Math.max(0, speed - 3) * 0.6); }

    private double[][] map() {
        double most = reach() + 1;
        double[][] map = new double[(UP - DOWN) / CELL + 1][SIDE * 2 + 1];
        for (int r = 0; r < map.length; r++) for (int c = 0; c <= SIDE * 2; c++)
            map[r][c] = free(Vec3d.fromPolar(MathHelper.clamp(pitch - (DOWN + r * CELL), -89, 89), yaw + (c - SIDE) * CELL), most);
        return map;
    }

    private double halfWide(Text x, double shrink) { return Math.toDegrees(Math.atan(x.broad / 2.0 * PIXEL * size.get() * shrink / DISTANCE)); }

    private double halfTall(Text x, double shrink) { return Math.toDegrees(Math.atan(x.tall / 2.0 * PIXEL * size.get() * shrink / DISTANCE)); }

    /** How good a place is: the whole text in view, in free space, off the crosshair, near the usual place and the one before. */
    private double value(double[][] map, Text x, Slot at) {
        double hw = halfWide(x, at.shrink), hh = halfTall(x, at.shrink);
        double vh = half();
        double hv = Math.toDegrees(Math.atan(Math.tan(Math.toRadians(vh)) * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight())));
        double v = -0.05 * Math.abs(at.side) - 0.06 * Math.abs(at.lift - height.get()) - 0.35 * (x.tall / ROW - 1) - (1 - at.shrink) * 4;
        v -= 0.6 * Math.max(0, Math.abs(at.side) + hw + 2 - hv) + 0.6 * Math.max(0, Math.abs(at.lift) + hh + 3 - vh);
        // the middle of the view belongs to the crosshair, or to the player seen from outside
        double[] b = body();
        if (b == null) { if (Math.abs(at.side) < hw + 3 && Math.abs(at.lift) < hh + 3) v -= 4; }
        else {
            double over = Math.min(at.side + hw, b[1]) - Math.max(at.side - hw, b[0]), high = Math.min(at.lift + hh, b[3]) - Math.max(at.lift - hh, b[2]);
            if (over > 0 && high > 0) v -= 3 + 3 * Math.min(1, over / hw) * Math.min(1, high / hh);
        }
        if (before != null && Math.abs(before.side - at.side) < 1) v += 0.5;
        double lean = Math.max(0.3, Math.cos(Math.toRadians(pitch - at.lift))), far = reach();
        for (int r = 0; r < map.length; r++) {
            double dy = DOWN + r * CELL - at.lift;
            if (Math.abs(dy) > hh + 3) continue;
            for (int c = 0; c <= SIDE * 2; c++) {
                double dx = ((c - SIDE) * CELL - at.side) * lean;
                if (Math.abs(dx) < hw + 3) far = Math.min(far, map[r][c] * Math.cos(Math.toRadians(Math.hypot(dx, dy))) - 0.5);
            }
        }
        v -= (Math.min(DISTANCE, reach()) - Math.min(DISTANCE, far)) * 0.45;
        return far < 1.6 ? v - 6 + far : v;
    }

    /** Moves a line with the player; it comes closer at once when something gets in the way and goes back slowly. */
    private void follow(Text x, double t) {
        switch (x.way) {
            case FREE -> x.spot = spot(0, height.get(), distance, 1);
            case SKY -> { Spot s = x.spot; x.spot = new Spot(eye().add(x.toSky), s.right, s.up, s.out, s.scale); }
            case SMART -> {
                double k = 1 - Math.exp(-step * 5), want = room(x);
                x.slot = new Slot(x.slot.side + (x.goal.side - x.slot.side) * k, x.slot.lift + (x.goal.lift - x.slot.lift) * k, x.slot.shrink + (x.goal.shrink - x.slot.shrink) * k);
                x.far = x.spot == null || want < x.far ? want : x.far + (want - x.far) * (1 - Math.exp(-step * 3));
                x.cramped = want < 1.8 ? x.cramped + step : 0;
                if (x.jump || x.cramped > 0.2 && t - x.checked > 0.8) {
                    // no room here any more, or the film cut to another shot: the same rows look for another place
                    x.checked = t;
                    double[][] map = map();
                    double best = value(map, x, x.goal) + 0.5;
                    for (double shrink : new double[]{1, 0.72, 0.5}) for (Slot at : slots(shrink)) {
                        double v = value(map, x, at);
                        if (v > best) { best = v; x.goal = before = at; }
                    }
                    if (x.jump) { x.slot = x.goal; x.jump = false; x.far = room(x); }
                }
                x.spot = spot(x.slot.side, x.slot.lift, x.far, x.slot.shrink);
            }
            default -> {}
        }
    }

    /** How far the whole text can be without touching anything. */
    private double room(Text x) { return room(x, spot(x.slot.side, x.slot.lift, 1, x.slot.shrink), reach()); }

    /** The same for a place given at the distance 1. */
    private double room(Text x, Spot s, double most) {
        Vec3d eye = eye(), mid = s.at.subtract(eye);
        double hw = (x.broad / 2.0 + 4) * s.scale, hh = (x.tall / 2.0 + 3) * s.scale, far = most;
        int nx = Math.max(2, (int) Math.ceil(hw * 2 / 0.11)), ny = Math.max(2, (int) Math.ceil(hh * 2 / 0.11));
        for (int i = 0; i <= nx; i++) for (int j = 0; j <= ny; j++) {
            Vec3d way = mid.add(s.right.multiply((i * 2.0 / nx - 1) * hw)).add(s.up.multiply((j * 2.0 / ny - 1) * hh));
            double long1 = way.length();
            far = Math.min(far, clear(free(way.multiply(1 / long1), (far + 0.4) * long1) / long1));
        }
        return Math.max(0.14, far);
    }

    /** A gap between the letters and what is behind them, smaller with the nose at a wall. */
    private static double clear(double free) { return free - Math.min(0.4, free * 0.35); }

    /** Written on a wall in view, or tilted up from the ground when there is none. */
    private Text onSurface(Timing.Part s) {
        record Try(BlockHitResult hit, double far, double value) {}
        List<Try> walls = new ArrayList<>(), grounds = new ArrayList<>();
        for (int lift = -24; lift <= 28; lift += 5) for (int side = -42; side <= 42; side += 6) {
            Vec3d way = Vec3d.fromPolar(MathHelper.clamp(pitch - lift, -85, 85), yaw + side);
            BlockHitResult hit = ray(way, 22);
            if (hit.getType() == HitResult.Type.MISS || hit.getSide() == net.minecraft.util.math.Direction.DOWN) continue;
            boolean ground = hit.getSide() == net.minecraft.util.math.Direction.UP;
            double far = hit.getPos().distanceTo(eye()), facing = -way.dotProduct(Vec3d.of(hit.getSide().getVector()));
            if (facing < (ground ? 0.12 : 0.3) || far < 1.6) continue;
            double v = facing * 4 - Math.abs(side) * 0.05 - Math.abs(lift - (ground ? -8 : 8)) * 0.06 - Math.abs(far - 6) * 0.15;
            // the next words stay near the ones before
            if (beforeWall != null && beforeWall.getSide() == hit.getSide() && beforeWall.getPos().distanceTo(hit.getPos()) < 2.5) v += 2;
            (ground ? grounds : walls).add(new Try(hit, far, v));
        }
        Text[] kinds = {compose(s, WIDE), compose(s, 92), compose(s, 62)};
        walls.sort(java.util.Comparator.comparingDouble(a -> -a.value));
        grounds.sort(java.util.Comparator.comparingDouble(a -> -a.value));
        for (int round = 0; round < 4; round++) {
            boolean ground = round % 2 == 1;
            List<Try> tries = ground ? grounds : walls;
            for (double shrink : round < 2 ? new double[]{1, 0.7} : new double[]{0.45}) for (Text x : kinds) for (double above : ground ? new double[]{0, 0.9} : new double[]{0}) for (Try a : tries) {
                Vec3d at = a.hit.getPos(), out = Vec3d.of(a.hit.getSide().getVector()), up = new Vec3d(0, 1, 0), right = up.crossProduct(out);
                double px = PIXEL * size.get() * shrink * MathHelper.clamp(a.far / DISTANCE, 0.45, 3);
                double hw = (x.broad / 2.0 + 3) * px, hh = (x.tall / 2.0 + 2) * px;
                if (ground) {
                    right = Vec3d.fromPolar(0, yaw + 90);
                    up = Vec3d.fromPolar(-32, yaw);
                    out = up.crossProduct(right).negate();
                    at = at.add(0, hh * 0.53 + 0.12 + above, 0); // the second try stands over grass and flowers
                }
                if (!fits(at, a.hit.getSide(), right, up, out, hw, hh, ground)) continue;
                x.way = Way.WALL;
                x.spot = new Spot(at.add(out.multiply(ground ? 0 : 1.8 * px + 0.02)), right, up, out, px);
                beforeWall = a.hit;
                return x;
            }
        }
        return null;
    }

    /** On the screen, not counting what stands in front. */
    private boolean seen(Vec3d q) {
        Vec3d d = q.subtract(eye()), ahead = Vec3d.fromPolar(pitch, yaw), right = Vec3d.fromPolar(0, yaw + 90), up = right.crossProduct(ahead).normalize();
        double z = d.dotProduct(ahead), tall = Math.tan(Math.toRadians(half())) * 0.94 * z;
        double wide = tall * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
        return z > 0.3 && Math.abs(d.dotProduct(up)) < tall && Math.abs(d.dotProduct(right)) < wide;
    }

    /** The whole place must be visible; a wall also has to stand behind nearly all of it. */
    private boolean fits(Vec3d at, net.minecraft.util.math.Direction side, Vec3d right, Vec3d up, Vec3d out, double hw, double hh, boolean ground) {
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) if (!seen(at.add(right.multiply(i * hw)).add(up.multiply(j * hh)))) return false;
        int nx = Math.max(2, (int) Math.ceil(hw * 2 / 0.7)), ny = Math.max(1, (int) Math.ceil(hh * 2 / 0.7)), bare = 0, all = (nx + 1) * (ny + 1);
        Vec3d eye = eye();
        // seen from outside, the player must not stand in front of the words
        var body = mc.options.getPerspective().isFirstPerson() ? null : mc.player.getBoundingBox().expand(0.35, 0.3, 0.35);
        for (int n = 0; n < all; n++) {
            int k = (int) ((long) n * 7919 % all), i = k / (ny + 1), j = k % (ny + 1); // scattered, so a bad place fails early
            Vec3d q = at.add(right.multiply((i * 2.0 / nx - 1) * hw)).add(up.multiply((j * 2.0 / ny - 1) * hh));
            if (!ground) {
                BlockPos behind = BlockPos.ofFloored(q.subtract(out.multiply(0.3)));
                if (!mc.world.getBlockState(behind).isSideSolidFullSquare(mc.world, behind, side) && ++bare > all * 0.15) return false;
            }
            if (body != null && body.raycast(eye, q).isPresent()) return false;
            Vec3d way = q.add(out.multiply(0.12)).subtract(eye);
            double len = way.length();
            if (free(way.multiply(1 / len), len) < len - 0.01) return false;
        }
        return true;
    }

    /** Large letters above the horizon: as big as they can be while staying in view over hills and trees. With no open sky on the screen the line looks for another place. */
    private Text inSky(Timing.Part s) {
        double far = 64, vh = half();
        Text x = compose(s, kinetic() ? 200 : WIDE);
        for (double grow : new double[]{1.9, 1.5, 1.2, 0.9, 0.7, 0.5}) {
            double hh = halfTall(x, grow), high = vh - 2 - hh - pitch;
            for (double lift = Math.min(28, high); lift >= hh + 3; lift -= 3) for (double side : new double[]{0, 10, -10, 20, -20, 30, -30})
                if (sky(x, lift, side, grow, far)) return x;
        }
        return null;
    }

    private boolean sky(Text x, double lift, double side, double grow, double far) {
        Vec3d way = Vec3d.fromPolar((float) -lift, (float) (yaw + side)), right = Vec3d.fromPolar(0, (float) (yaw + side + 90)), out = way.negate(), up = out.crossProduct(right).normalize();
        double px = PIXEL * size.get() * grow * far / DISTANCE;
        for (int i = -3; i <= 3; i++) for (int j = -1; j <= 1; j++) {
            Vec3d q = way.multiply(far).add(right.multiply(i / 3.0 * x.broad / 2 * px)).add(up.multiply(j * x.tall / 2.0 * px));
            if (open(q.normalize(), far) < far) return false;
        }
        x.way = Way.SKY;
        x.toSky = way.multiply(far);
        x.spot = new Spot(eye().add(x.toSky), right, up, out, px);
        return true;
    }

    // ------------------------------------------------------------------ letters

    private static int width(String s) { return s.codePoints().map(ch -> BlockFont.get(ch).w() + 1).sum(); }

    private Text compose(Timing.Part s, int wide) { return kinetic() ? poster(s, wide) : build(s.line().text(), wide); }

    /** Kinetic: a block of rows stretched to the same width, so short words become big. */
    private static Text poster(Timing.Part part, int wide) {
        String s = part.line().text();
        Text out = new Text();
        out.words = new ArrayList<>();
        out.seed = s.hashCode() & 0xFFFF;
        List<Timing.Word> words = part.words();
        double goal = wide > 150 ? 150 : wide > 100 ? 84 : wide > 80 ? 66 : 48;
        List<List<Integer>> rows = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) rows.add(new ArrayList<>(List.of(i)));
        // short neighbours share a row; three rows at most
        while (rows.size() > 1) {
            int best = -1;
            double least = 1e9;
            for (int i = 0; i + 1 < rows.size(); i++) {
                double w = wideRow(rows.get(i), words) + 4 + wideRow(rows.get(i + 1), words);
                if (w < least) { least = w; best = i; }
            }
            if (least > (wide > 150 ? goal : goal / 1.3) && (rows.size() <= 3 || least > goal * 1.4)) break;
            rows.get(best).addAll(rows.remove(best + 1));
        }
        double[] ks = new double[rows.size()];
        double tall = 0;
        for (int i = 0; i < ks.length; i++) {
            ks[i] = MathHelper.clamp(goal / wideRow(rows.get(i), words), 0.8, 1.9);
            tall += ks[i] * 11;
            out.broad = Math.max(out.broad, (int) Math.ceil(wideRow(rows.get(i), words) * ks[i] * 1.06));
        }
        out.tall = (int) Math.ceil(tall);
        out.letters = Math.max(1, s.length());
        int loud = 0;
        int[] first = new int[words.size()];
        for (int i = 1; i < words.size(); i++) {
            first[i] = first[i - 1] + words.get(i - 1).pieces().size();
            if (words.get(i).text().length() >= words.get(loud).text().length()) loud = i;
        }
        double y = tall / 2;
        int seed = 0;
        for (int i = 0; i < ks.length; i++) {
            double k = ks[i], x = -wideRow(rows.get(i), words) * k / 2;
            for (int n : rows.get(i)) {
                Timing.Word one = words.get(n);
                for (int q = 0; q < one.pieces().size(); q++) {
                    String piece = one.pieces().get(q);
                    double w = width(piece) * k;
                    // a burst (p, t, k) slams in, a soft sound slides; what follows in the same word stays behind its beginning
                    boolean abrupt = Syllables.abrupt(piece);
                    int h = (out.seed + n * 5) % 3, kind = one.spelled() ? 6 : q > 0 ? abrupt ? 7 : 8 : abrupt ? new int[]{0, 3, 4}[h] : new int[]{1, 2, 5}[h];
                    Word word = new Word(x + w / 2, y - 5.5 * k, k, first[n] + q, kind, n == loud || one.spelled(), one.spelled(), one.spelled() ? Character.toUpperCase(piece.charAt(0)) : 0);
                    out.words.add(word);
                    float at = -width(piece) / 2f;
                    for (int code : piece.codePoints().toArray()) {
                        BlockFont.Glyph g = BlockFont.get(code);
                        for (int py = 0; py < g.h(); py++) for (int px = 0; px < g.w(); px++) {
                            if (!g.at(px, py)) continue;
                            int b = g.at(px + 1, py) ? 2 : 1;
                            out.bits.add(new Bit(at + px + b / 2f, g.top() - py - 4f, b, 0, 0, seed++, g.top() - py,
                                    g.at(px - 1, py), g.at(px + b, py), g.at(px, py - 1), b == 1 || g.at(px + 1, py - 1), g.at(px, py + 1), b == 1 || g.at(px + 1, py + 1), n, word));
                            px += b - 1;
                        }
                        at += g.w() + 1;
                    }
                    x += w + gap(one) * k;
                }
                x += (4 - gap(one)) * k;
            }
            y -= k * 11;
        }
        return out;
    }

    /** Pixels between the pieces of a word. */
    private static int gap(Timing.Word w) { return w.spelled() ? 4 : 1; }

    private static double wideRow(List<Integer> row, List<Timing.Word> words) {
        double w = -4;
        for (int i : row) {
            for (String p : words.get(i).pieces()) w += width(p);
            w += gap(words.get(i)) * (words.get(i).pieces().size() - 1) + 4;
        }
        return w;
    }

    private static Text build(String s, int wide) {
        Text out = new Text();
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        // rows of similar length look better than a long one and a single word
        int goal = Math.max(wide < 80 ? 46 : 60, width(s) / (width(s) / wide + 1) + (wide < 80 ? 8 : 16));
        for (String w : s.split(" ")) {
            if (!row.isEmpty() && width(row + " " + w) > goal) { rows.add(row.toString()); row.setLength(0); }
            if (!row.isEmpty()) row.append(' ');
            row.append(w);
        }
        rows.add(row.toString());
        out.tall = rows.size() * ROW;
        for (String w : rows) out.broad = Math.max(out.broad, width(w));
        int total = Math.max(1, s.codePointCount(0, s.length())), done = 0, seed = 0, nth = 0;
        for (int r = 0; r < rows.size(); r++) {
            float x = -width(rows.get(r)) / 2f, base = out.tall / 2f - r * ROW - 10;
            int word = done;
            if (r > 0) nth++;
            for (int code : rows.get(r).codePoints().toArray()) {
                BlockFont.Glyph g = BlockFont.get(code);
                if (Character.isWhitespace(code)) { word = done + 1; nth++; }
                for (int py = 0; py < g.h(); py++) for (int px = 0; px < g.w(); px++) {
                    if (!g.at(px, py)) continue;
                    int w = g.at(px + 1, py) ? 2 : 1;
                    out.bits.add(new Bit(x + px + w / 2f, base + g.top() - py - 0.5f, w, word / (float) total, (done - word) / (float) total, seed++, g.top() - py,
                            g.at(px - 1, py), g.at(px + w, py), g.at(px, py - 1), w == 1 || g.at(px + 1, py - 1), g.at(px, py + 1), w == 1 || g.at(px + 1, py + 1), nth, null));
                    px += w - 1;
                }
                x += g.w() + 1;
                done++;
            }
            done++; // the space between two rows
        }
        out.letters = total;
        return out;
    }

    private static double beat(Text x, int nth) { return x.beats.length == 0 ? 0 : x.beats[Math.min(nth, x.beats.length - 1)]; }

    private static double rnd(int seed, int k) { return HatModel.noise(seed, k, 17) * 2 - 1; }

    /** Every word flies in a moment before it is sung, overshoots and settles; the whole block is hit by each of them. */
    private void drawKinetic(Render3D.Ctx c, Text x, double t, double from, double to) {
        Spot s = x.spot;
        VertexConsumer vc = c.buffer(Fx.solid());
        MatrixStack.Entry m = c.matrices.peek();
        int light = style.is("Gold") ? Math.max(Fx.light(s.at) & 0xFFFF, 0xD0) | Fx.light(s.at) & 0xFFFF0000 : Fx.FULL;
        boolean wall = x.way == Way.WALL;
        double power = punch.get() * (x.aside ? 0.45 : 1), px = s.scale, life = Fx.part(t, from, to);
        double gone = Fx.part(t, to, to + 0.16), quick = MathHelper.clamp((to - from) / 1.2, 0.55, 1);
        int leaves = x.seed / 7 % 4;
        double hit = 0;
        for (Word w : x.words) {
            double age = t - (from + x.hits[w.nth]);
            if (age > 0) hit += Math.exp(-age * 11) * (w.spelled ? 0.18 : w.accent ? 0.11 : 0.07);
        }
        double zoom = 1 + 0.07 * life * power + hit * power;
        double roll = Math.toRadians((x.seed % 2 == 0 ? 1 : -1) * (2.2 + x.seed % 5 * 0.6) * (1 - 0.8 * life)) * power * (wall ? 0.5 : 1);
        double swing = wall ? 0 : 0.10 * power * Math.sin(t * 2.1 + x.seed);
        double lift = 0, flat = 1, broad = 1, deep = wall ? 0 : -24 * gone;
        if (gone > 0) switch (leaves) {
            case 0 -> { lift = 46 * Fx.in(gone); zoom *= 1 - 0.75 * gone; }
            case 1 -> { flat = 1 - gone; broad = 1 + 0.7 * gone; }
            case 2 -> zoom *= 1 + 0.9 * gone;
            default -> {}
        }
        Vec3d right = s.right.multiply(Math.cos(roll)).add(s.up.multiply(Math.sin(roll))), up = s.up.multiply(Math.cos(roll)).subtract(s.right.multiply(Math.sin(roll)));
        Vec3d r0 = right;
        right = r0.multiply(Math.cos(swing)).add(s.out.multiply(Math.sin(swing)));
        Vec3d front = s.out.multiply(Math.cos(swing)).subtract(r0.multiply(Math.sin(swing)));
        right = right.multiply(broad);
        up = up.multiply(flat);
        Vec3d middle = s.at.add(up.multiply(lift * px)).add(front.multiply(deep * px)).subtract(c.camera);
        Word now = null;
        Vec3d at = middle, u = right, v = up, n = front;
        double p = 0, age = 0, k = 0;
        for (Bit b : x.bits) {
            Word w = b.of;
            if (w != now) {
                now = w;
                double start = from + x.hits[w.nth];
                age = t - start;
                p = Fx.part(t, start - 0.11 * quick, start + 0.09 * quick);
                if (p <= 0) continue;
                double left = 1 - p, ox = 0, oy = 0, oz = 0, turn = 0, spin = 0, wide = 1;
                k = 1;
                switch (w.kind) {
                    case 0 -> { k = 1 + 1.5 * left * left * power; oz = 26 * left * power; }
                    case 1 -> { ox = -70 * power * (1 - Fx.pop(p)); wide = 1 + 0.9 * left; }
                    case 2 -> { ox = 70 * power * (1 - Fx.pop(p)); wide = 1 + 0.9 * left; }
                    case 3 -> { oy = 46 * power * (1 - Fx.pop(p)); turn = 0.5 * left; }
                    case 4 -> { spin = (1 - Fx.out(p)) * 2.4; k = Math.max(0.05, Fx.pop(p)); }
                    case 5 -> k = Math.min(1, p * 3);
                    // a spelled letter: from close to the eyes, hard
                    case 6 -> { k = 1 + 2.4 * left * left * power; oz = 44 * left * power; turn = (w.nth % 2 == 0 ? 0.35 : -0.35) * left; }
                    case 7 -> { k = 1 + 1.1 * left * left * power; oz = 22 * left * power; }
                    default -> { k = Math.max(0.05, Fx.pop(p)); oy = -9 * left * power; }
                }
                if (w.spelled && age > 0) k *= 1 + 0.35 * power * Math.exp(-age * 9);
                // it trembles for a moment after landing
                if (age > 0) turn += 0.09 * power * Math.exp(-age * 8) * Math.sin(age * 42) * (w.accent ? 1.5 : 1);
                if (w.accent) k *= 1.06 + 0.03 * Math.sin(t * 7);
                u = right.multiply(Math.cos(turn)).add(up.multiply(Math.sin(turn)));
                v = up.multiply(Math.cos(turn)).subtract(right.multiply(Math.sin(turn)));
                n = front;
                if (spin != 0) { Vec3d q = u; u = q.multiply(Math.cos(spin)).add(n.multiply(Math.sin(spin))); n = n.multiply(Math.cos(spin)).subtract(q.multiply(Math.sin(spin))); }
                at = middle.add(right.multiply((w.x * zoom + ox) * px)).add(up.multiply((w.y * zoom + oy) * px)).add(front.multiply((oz + (w.accent ? 2 : 0)) * px));
                k *= w.k * zoom;
                // words standing in the world make way for a player who runs into them
                if (wall) k *= Fx.part(at.length(), 0.8, 2.4);
                u = u.multiply(wide);
            }
            if (p <= 0) continue;
            double bx = b.x, by = b.y, bz = 0, small = 1;
            boolean loose = p < 1 || gone > 0;
            if (w.kind == 5 && p < 1) {
                double left = 1 - Fx.out(p);
                bx += rnd(b.seed, 1) * 22 * left;
                by += rnd(b.seed, 2) * 16 * left;
                bz = (rnd(b.seed, 3) + 1) * 14 * left;
            }
            if (gone > 0) {
                if (leaves == 3) { bx += rnd(b.seed, 6) * 18 * gone; by += (rnd(b.seed, 8) * 12 + 4) * gone - 16 * gone * gone; bz += (rnd(b.seed, 7) + 1) * 14 * gone; }
                small = leaves == 1 ? 1 : 1 - gone * gone;
            }
            if (small <= 0.03) continue;
            double e = px * k;
            int col = ink(b, t);
            if (!w.accent) col = ColorUtil.lerp(col, 0xFFFFFFFF, 0.55f);
            if (age < 0.16) col = ColorUtil.lerp(col, 0xFFFFFFFF, (float) Math.min(0.85, 1 - Math.max(0, age) / 0.16));
            box(vc, m, at.add(u.multiply(bx * e)).add(v.multiply(by * e)).add(n.multiply(bz * e)), u.multiply(b.w * 0.5 * e * small), v.multiply(0.5 * e * small), n.multiply(1.5 * px * Math.min(k, 1.6) * small), col, light, b, loose, x.way == Way.PINNED);
        }
    }

    private void draw(Render3D.Ctx c, Text x, double t, double from, double to) {
        if (x.words != null) { drawKinetic(c, x, t, from, to); return; }
        Spot s = x.spot;
        VertexConsumer vc = c.buffer(Fx.solid());
        MatrixStack.Entry m = c.matrices.peek();
        boolean words = timing.is("Word by word"), still = x.way == Way.PINNED, glowing = !style.is("Gold");
        int light = glowing ? Fx.FULL : Math.max(Fx.light(s.at) & 0xFFFF, 0xD0) | Fx.light(s.at) & 0xFFFF0000;
        double gone = Fx.part(t, to, to + LEAVE), px = s.scale;
        String in = enter.get(), away = leave.get();
        for (Bit b : x.bits) {
            double word = from + beat(x, b.nth);
            double begin = words ? word - ENTER * 0.6 + b.letter * 0.25 : from - ENTER * 0.6 + (b.word + b.letter) * 0.35;
            double p = Fx.part(t, begin, begin + ENTER);
            if (p <= 0) continue;
            double ox = 0, oy = 0, oz = 0, k = 1, a = 0, b2 = 0;
            boolean loose = p < 1 || gone > 0;
            if (p < 1) {
                double left = 1 - Fx.out(p);
                switch (in) {
                    case "Drop" -> { double fall = p < 0.6 ? 1 - p * p / 0.36 : 0.12 * Math.sin((p - 0.6) / 0.4 * Math.PI); oy = 34 * fall; k = Math.min(1, p * 4); }
                    case "Rise" -> { oy = -18 * left; k = 1 - left; }
                    case "Spin in" -> { a = left * 4; k = Fx.pop(p); }
                    default -> { ox = rnd(b.seed, 1) * 34 * left; oy = rnd(b.seed, 2) * 22 * left; oz = (rnd(b.seed, 3) + 0.6) * 40 * left; a = rnd(b.seed, 4) * 5 * left; b2 = rnd(b.seed, 5) * 5 * left; k = Math.min(1, p * 2.5); }
                }
            }
            if (gone > 0) {
                double q = gone * LEAVE;
                switch (away) {
                    case "Fly away" -> { double d = Math.max(0, gone - 0.35 * (b.seed % 7) / 7.0); oy += 60 * d * d; ox += rnd(b.seed, 6) * 12 * d; k *= 1 - gone; }
                    case "Shrink" -> k *= 1 - Fx.in(gone);
                    default -> {
                        ox += rnd(b.seed, 6) * 60 * q; oz += (rnd(b.seed, 7) + 0.5) * 60 * q; oy += (rnd(b.seed, 8) * 35 + 25) * q - 170 * q * q;
                        a += rnd(b.seed, 4) * 9 * q; b2 += rnd(b.seed, 5) * 9 * q; k *= 1 - gone * gone;
                    }
                }
            }
            if (k <= 0.02) continue;
            // a word jumps up a little and flashes when it is sung
            double beat = Fx.part(t, word, word + 0.35), hop = t < word || gone > 0 ? 0 : Math.sin(Math.PI * beat) * (1 - beat);
            oy += hop * 2.4;
            Vec3d u = s.right, v = s.up, n = s.out;
            if (a != 0) { Vec3d r = u; u = r.multiply(Math.cos(a)).add(n.multiply(Math.sin(a))); n = n.multiply(Math.cos(a)).subtract(r.multiply(Math.sin(a))); }
            if (b2 != 0) { Vec3d r = v; v = r.multiply(Math.cos(b2)).add(n.multiply(Math.sin(b2))); n = n.multiply(Math.cos(b2)).subtract(r.multiply(Math.sin(b2))); }
            Vec3d mid = s.at.add(s.right.multiply((b.x + ox) * px)).add(s.up.multiply((b.y + oy) * px)).add(s.out.multiply(oz * px)).subtract(c.camera);
            int col = ink(b, t);
            if (!words && t < word) col = shade(col, 0.55);
            if (hop > 0) col = ColorUtil.lerp(col, 0xFFFFFFFF, (float) Math.min(0.75, hop * 1.3));
            box(vc, m, mid, u.multiply(b.w * 0.5 * px * k), v.multiply(0.5 * px * k), n.multiply(1.8 * px * k), col, light, b, loose, still);
        }
    }

    private static int shade(int c, double k) { return HatModel.shade(c & 0xFFFFFF, (float) k); }

    private int ink(Bit b, double t) {
        double up = MathHelper.clamp((b.row + 1) / 9.0, 0, 1);
        return switch (style.get()) {
            case "Gold" -> shade(ColorUtil.lerp(0xFFC77A12, 0xFFFFE27A, (float) up), (Math.abs((b.x - b.y - t * 60) % 190) < 7 ? 1.5 : 1) * (0.95 + 0.08 * HatModel.noise(b.seed, 1, 2)));
            case "Frost" -> shade(ColorUtil.lerp(0xFF58A6EE, 0xFFF2FCFF, (float) up), 0.96 + 0.08 * HatModel.noise(b.seed, 1, 2));
            case "Magma" -> ColorUtil.lerp(0xFFD8330E, 0xFFFFD24A, (float) MathHelper.clamp(1 - up + 0.3 * Math.sin(t * 4 + b.x * 0.2 + HatModel.noise(b.seed, 1, 2) * 4), 0, 1));
            case "Rainbow" -> ColorUtil.hsb((float) (((b.x * 0.005 - t * 0.12) % 1 + 1) % 1), 0.55f, 1, 255);
            default -> ColorUtil.lerp(VisualUtil.color(useTheme.isOn(), color, b.x * 0.003f, 1) | 0xFF000000, 0xFFFFFFFF, (float) (0.05 + 0.28 * up));
        };
    }

    /** Half axes of the box; sides covered by the next bit of the letter are left out while the letter is whole. */
    private static void box(VertexConsumer vc, MatrixStack.Entry m, Vec3d o, Vec3d u, Vec3d v, Vec3d n, int col, int light, Bit b, boolean loose, boolean back) {
        int side = shade(col, 0.50), low = shade(col, 0.36), top = shade(col, 0.78);
        quad(vc, m, o.add(n), u, v, col, light);
        if (loose || back) quad(vc, m, o.subtract(n), u.negate(), v, side, light);
        if (loose || !b.left) quad(vc, m, o.subtract(u), n, v, side, light);
        if (loose || !b.right) quad(vc, m, o.add(u), n.negate(), v, side, light);
        if (loose || !(b.up && b.up2)) quad(vc, m, o.add(v), u, n.negate(), top, light);
        if (loose || !(b.down && b.down2)) quad(vc, m, o.subtract(v), u, n, low, light);
    }

    private static void quad(VertexConsumer vc, MatrixStack.Entry m, Vec3d o, Vec3d a, Vec3d b, int col, int light) {
        // a right, b up: counter-clockwise from the outside. All faces count as lit from above, the shades are in the colours
        point(vc, m, o.x - a.x - b.x, o.y - a.y - b.y, o.z - a.z - b.z, col, light);
        point(vc, m, o.x + a.x - b.x, o.y + a.y - b.y, o.z + a.z - b.z, col, light);
        point(vc, m, o.x + a.x + b.x, o.y + a.y + b.y, o.z + a.z + b.z, col, light);
        point(vc, m, o.x - a.x + b.x, o.y - a.y + b.y, o.z - a.z + b.z, col, light);
    }

    private static void point(VertexConsumer vc, MatrixStack.Entry m, double x, double y, double z, int col, int light) {
        pl.krs.visuals.render.Vtx.put(vc, m, (float) x, (float) y, (float) z, col, light, 0, 1, 0);
    }
}
