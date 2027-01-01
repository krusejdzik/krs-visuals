package pl.krs.visuals.effect;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.effect.ModelWings.Sheet;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Png;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.ModelWings.LIT;
import static pl.krs.visuals.effect.ModelWings.arm;
import static pl.krs.visuals.effect.ModelWings.bone;
import static pl.krs.visuals.effect.ModelWings.feathers;
import static pl.krs.visuals.effect.ModelWings.membrane;
import static pl.krs.visuals.effect.ModelWings.mix;

/**
 * More painted wings, with moving colours and things falling from them, and the player's own pictures.
 * A picture from config/krsvisuals-skrzydla/ shows one wing standing on its root: tip up, front edge to the right.
 */
public final class WingPack {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-skrzydla");
    private static final Identifier WHITE = Identifier.of("krsvisuals", "textures/white.png");
    private static final int MAX = 64;
    private static Map<String, Path> own;

    private WingPack() {}

    /** The built-in wings, then one entry per picture in the folder; the folder is read once, when the game starts. */
    public static String[] names() {
        if (own == null) {
            own = new LinkedHashMap<>();
            try {
                Files.createDirectories(DIR);
                try (Stream<Path> files = Files.list(DIR)) {
                    files.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png")).sorted().forEach(p -> {
                        String name = p.getFileName().toString();
                        name = name.substring(0, name.length() - 4);
                        if (!List.of(ModelWings.NAMES).contains(name)) own.put(name, p);
                    });
                }
            } catch (Exception e) {
                System.err.println("[KRS Visuals] wing pictures: " + e);
            }
        }
        List<String> all = new ArrayList<>(List.of(ModelWings.NAMES));
        all.addAll(own.keySet());
        return all.toArray(String[]::new);
    }

    static Sheet[] paint(String name) {
        return switch (name) {
            case "Shadow" -> shadow();
            case "Galaxy" -> galaxy();
            case "Sakura" -> sakura();
            case "Autumn" -> autumn();
            case "Frost" -> frost();
            case "Magma" -> magma();
            case "Peacock" -> peacock();
            case "Stained glass" -> stainedGlass();
            case "Demon" -> demon();
            case "Rainbow" -> rainbow();
            case "Sculk" -> sculk();
            case "Pages" -> pages();
            default -> picture(name);
        };
    }

    // ------------------------------------------------------------------ the player's own picture

    private static Sheet[] picture(String name) {
        Path file = own == null ? null : own.get(name);
        if (file == null) return new Sheet[0];
        try (NativeImage img = Png.wing(Bounded.read(file, 16 << 20))) {
            int iw = img.getWidth(), ih = img.getHeight(), n = Math.min(MAX, Math.max(iw, ih));
            double e = 1.72 / n, k = Math.max(iw, ih) / (double) n;
            int[][] a = new int[n][n]; // [along the wing][from the front edge]
            int first = n, last = -1;
            for (int u = 0; u < n; u++) for (int v = 0; v < n; v++) {
                int x = iw - 1 - (int) ((v + .5) * k), y = ih - 1 - (int) ((u + .5) * k);
                if (x < 0 || y < 0) continue;
                int col = img.getColorArgb(x, y);
                if (col >>> 24 < 128) continue;
                a[u][v] = col | 0xFF000000;
                if (u < n / 8) { first = Math.min(first, v); last = Math.max(last, v); }
            }
            // the middle of the root sits on the back
            double root = last < 0 ? n / 2.0 : (first + last + 1) / 2.0;
            Sheet s = new Sheet(0, n, n, e, root * e);
            for (int u = 0; u < n; u++) for (int v = 0; v < n; v++) s.put(u, v, a[u][v]);
            return new Sheet[]{s};
        } catch (Exception e) {
            System.err.println("[KRS Visuals] " + file + ": " + e);
            return new Sheet[0];
        }
    }

    // ------------------------------------------------------------------ pictures

    /** A finer and larger sheet, for pictures with small details. */
    private static Sheet fine(double lift) { return new Sheet(lift, 36, 44, .046, .92); }

    /** Ragged feathers with a black outline and a bright front edge, in the player's colour. */
    private static Sheet[] shadow() {
        Sheet s = new Sheet(0, 32, 27, .052, .76);
        for (int k = 0; k < 17; k++) {
            double f = k / 16.0;
            double[] b = arm(.02 + .98 * f);
            double len = (.40 + .30 * Math.sin(Math.PI * (.15 + .6 * f))) * (k % 2 == 0 ? 1 : .80);
            int own = k;
            s.strip(b[0] * 1.15, b[1], -108 + 84 * Math.pow(f, 1.3), len, q -> .062 * (q > .8 ? .5 : 1), (q, o, x, y) -> {
                float g = .78f - .42f * (float) q + .26f * (noise(x, y, own) - .5f);
                return HatModel.accent(Math.round(255 * Math.max(.26f, g)));
            });
        }
        for (int k = 0; k <= 40; k++) {
            double[] b = arm(k / 40.0);
            s.strip(b[0] * 1.15 - .03, b[1] + .03, 0, .06, q -> .03, (q, o, x, y) -> HatModel.accent(255));
        }
        int[] old = s.px.clone();
        for (int y = 0; y < s.H; y++) for (int x = 0; x < s.W; x++) {
            if (old[y * s.W + x] != 0) continue;
            boolean near = x > 0 && old[y * s.W + x - 1] != 0 || x < s.W - 1 && old[y * s.W + x + 1] != 0 || y > 0 && old[(y - 1) * s.W + x] != 0 || y < s.H - 1 && old[(y + 1) * s.W + x] != 0;
            if (near) s.put(x, y, 0xFF1B1B20);
        }
        return new Sheet[]{s};
    }

    /** Night feathers with a drifting nebula and stars that twinkle. */
    private static Sheet[] galaxy() {
        Sheet[] out = feathers(false, (row, f, s) -> mix(0x2A2350, 0x0E1030, s));
        for (int r = 0; r < out.length; r++) {
            int row = r;
            out[r].live = (x, y, col, t) -> {
                float star = noise(x, y, 31 + row);
                if (star > .945f) {
                    double b = .5 + .5 * Math.sin(t * (1.2 + 2.2 * noise(x, y, 5)) + star * 900);
                    if (b > .25) return mix(0x6A63C8, noise(x, y, 8) > .5f ? 0xFFF3D0 : 0xD8ECFF, b) & 0xFFFFFF | LIT;
                }
                double a = Math.sin(x * .34 + y * .21 + t * .35) + Math.sin(y * .42 - x * .17 - t * .27 + 2), b = Math.sin(x * .23 - y * .31 + t * .22 + 4);
                int c = mix(col, 0xA23BC4, Math.max(0, a * .42));
                return mix(c, 0x2F7FE0, Math.max(0, b * .48));
            };
        }
        return out;
    }

    private static final double[][][] TWIGS = {
            {{.03, .0}, {.28, .34}, {.62, .56}, {1.02, .62}, {1.36, .48}}, {{.28, .34}, {.66, .24}, {1.02, .18}, {1.30, .02}},
            {{.16, .18}, {.46, -.02}, {.74, -.16}, {1.0, -.34}}, {{.08, .06}, {.24, -.22}, {.42, -.46}}};

    /** Twigs hidden in pink blossom. */
    private static Sheet[] sakura() {
        Sheet cloud = fine(0), wood = fine(.036), bloom = fine(.072);
        int[] pink = {0xF7B6CF, 0xF29ABD, 0xFBD3E1, 0xE87FAA};
        int seed = 0;
        for (double[][] t : TWIGS) for (int i = 0; i < t.length - 1; i++) {
            bone(wood, t[i][0], t[i][1], t[i + 1][0], t[i + 1][1], i == 0 ? .045 : .034, 0x5A3A34);
            for (int k = 0; k < 3; k++) {
                double f = (k + .5) / 3, u = t[i][0] + (t[i + 1][0] - t[i][0]) * f, v = t[i][1] + (t[i + 1][1] - t[i][1]) * f;
                seed++;
                double ju = (noise(seed, 1, 3) - .5) * .16, jv = (noise(seed, 2, 3) - .5) * .18, r = (.11 + .05 * noise(seed, 3, 3)) * (u < .2 ? .55 : 1);
                int tone = seed;
                disc(cloud, u + ju, v + jv, r, (x, y, d) -> shade(pink[(int) (noise(x, y, tone) * 3.99f)], d > .8 ? .84f : .97f));
                if (seed % 3 != 1 && u > .22) blossom(bloom, u - ju, v - jv * .8);
            }
        }
        return new Sheet[]{cloud.rim(.86f), wood, bloom};
    }

    private static void blossom(Sheet s, double u, double v) {
        int x = (int) (u / s.E), y = (int) ((s.TOP - v) / s.E);
        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) s.put(x + d[0], y + d[1], d[1] == 1 ? 0xFFF8CADB : 0xFFFFE9F1);
        s.put(x, y, 0xFFF2B63C);
    }

    /** Two rows of leaves with their veins, from green-gold at the back to red at the tip. */
    private static Sheet[] autumn() {
        Sheet[] out = new Sheet[3];
        int[] hue = {0xD9B02B, 0xE8932A, 0xD9601E, 0xBE3520, 0x96261F};
        double[][] row = {{7, .88, .165}, {6, .60, .155}, {5, .36, .135}};
        for (int r = 0; r < 3; r++) {
            Sheet s = out[r] = fine(r * .036);
            int n = (int) row[r][0], which = r;
            for (int k = 0; k < n; k++) {
                double f = (k + .5 * (r % 2)) / (n - .5), half = row[r][2];
                double[] b = arm(.06 + .94 * f);
                int c = hue[Math.min(4, (int) (f * 3.0 + noise(k, which, 12) * 2.2))];
                // a pointed leaf with a toothed edge
                s.strip(b[0], b[1], -100 + 92 * Math.pow(f, 1.4), row[r][1] * (.66 + .34 * Math.sin(Math.PI * (.2 + .6 * f))),
                        q -> q < .16 ? .024 : half * Math.pow(Math.sin(Math.PI * Math.pow((q - .16) / .84, .75)), .9) * ((int) (q * 14) % 2 == 0 ? 1 : .78) + .012, (q, o, x, y) -> {
                            boolean vein = Math.abs(o) < .14 || Math.abs((q * 4 - Math.abs(o) * .7 + 2) % 1) < .18;
                            return q < .16 ? shade(0x6B4A2E, 1) : shade(c, (Math.abs(o) > .74 ? .66f : vein ? 1.30f : 1) * (.94f + .12f * noise(x, y, which)));
                        });
            }
        }
        twig(out[2], 0x5B4030);
        return out;
    }

    private static void twig(Sheet s, int col) {
        for (int i = 0; i < 8; i++) {
            double[] a = arm(i / 8.0), b = arm((i + 1) / 8.0);
            bone(s, a[0], a[1], b[0], b[1], .042, col);
        }
    }

    /** Icicles one can see through, hanging from a frozen arm. */
    private static Sheet[] frost() {
        Sheet back = fine(0), front = fine(.036), ice = fine(.072);
        back.alpha = 170;
        front.alpha = 205;
        for (int k = 0; k < 15; k++) {
            double f = k / 14.0;
            double[] b = arm(.04 + .96 * f);
            boolean big = k % 2 == 0;
            double len = (big ? .98 : .58) * (.50 + .50 * Math.sin(Math.PI * (.14 + .62 * f)));
            int own = k;
            (big ? back : front).strip(b[0], b[1], -96 + 92 * Math.pow(f, 1.5), len, q -> .088 * Math.pow(1 - q, .62) + .012, (q, o, x, y) ->
                    o > .25 ? mix(0xF4FDFF, 0xBFEBFF, q) : o < -.4 ? mix(0x6FB4E8, 0x4E8FD6, q) : shade(mix(0xB5E3FB, 0x86C6F2, q), .95f + .1f * noise(x, y, own)));
        }
        for (int i = 0; i < 12; i++) {
            double[] a = arm(i / 12.0), b = arm((i + 1) / 12.0);
            bone(ice, a[0], a[1], b[0], b[1], i % 3 == 0 ? .072 : .05, 0xD9F3FF);
        }
        for (int k = 2; k < 12; k += 3) {
            double[] a = arm(k / 12.0);
            ice.strip(a[0], a[1], 108 - 60 * k / 12.0, .19, q -> .05 * (1.1 - q), (q, o, x, y) -> mix(0xE9FAFF, 0x9AD4F7, q));
        }
        ice.live = (x, y, col, t) -> (x * 2 + y + (int) (t * 14)) % 46 == 0 ? 0xFFFFFF | LIT : col; // a gleam runs along the arm
        return new Sheet[]{back, front, ice};
    }

    /** Slabs of cooled rock; what is under them glows through the cracks. */
    private static Sheet[] magma() {
        Sheet glow = fine(0), rock = fine(.036);
        for (int k = 0; k < 9; k++) {
            double f = k / 8.0;
            double[] b = arm(.04 + .96 * f);
            double deg = -100 + 96 * Math.pow(f, 1.4), len = .95 * (.5 + .5 * Math.sin(Math.PI * (.15 + .62 * f)));
            ModelWings.Width w = q -> .105 * (q > .9 ? .35 : q > .78 ? .7 : 1);
            glow.strip(b[0], b[1], deg, len, w, (q, o, x, y) -> 0xFF6A14 | LIT);
            rock.strip(b[0], b[1], deg, len * .97, w, (q, o, x, y) -> shade(mix(0x3A3238, 0x1E1A20, q), (o > .4 ? 1.3f : o < -.5 ? .75f : 1) * (.86f + .28f * noise(x, y, 6))));
        }
        for (int i = 0; i < 8; i++) {
            double[] a = arm(i / 8.0), b = arm((i + 1) / 8.0);
            bone(rock, a[0], a[1], b[0], b[1], .062, 0x4A4046);
        }
        // the cracks: pixels as far from one centre as from another
        for (int y = 0; y < rock.H; y++) for (int x = 0; x < rock.W; x++) if (crack(x, y, 7, 21) < .95) rock.put(x, y, rock.get(x, y) == 0 ? 0 : 0xFF8A1F | LIT);
        ModelWings.Live heat = (x, y, col, t) -> {
            if ((col & 0xFF000000) != LIT) return col;
            double h = .5 + .5 * Math.sin(t * 1.9 - Math.hypot(x, y - 14) * .42 + noise(x, y, 3) * 1.6);
            return (h < .5 ? mix(0xB42A08, 0xFF7A14, h * 2) : mix(0xFF7A14, 0xFFE27A, h * 2 - 1)) & 0xFFFFFF | LIT;
        };
        glow.live = rock.live = heat;
        return new Sheet[]{glow, rock};
    }

    /** Distance to the border between two cells of an uneven grid. */
    private static double crack(int x, int y, int cell, int seed) {
        double a = 99, b = 99;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            int cx = Math.floorDiv(x, cell) + i, cy = Math.floorDiv(y, cell) + j;
            double d = Math.hypot((cx + noise(cx, cy, seed)) * cell - x, (cy + noise(cx, cy, seed + 1)) * cell - y);
            if (d < a) { b = a; a = d; } else if (d < b) b = d;
        }
        return b - a;
    }

    private static Sheet[] peacock() {
        Sheet far = new Sheet(0, 26, 38, .058, 1.22), near = new Sheet(.036, 26, 38, .058, 1.22), scales = new Sheet(.072, 26, 38, .058, 1.22);
        for (int k = 0; k < 11; k++) {
            double f = k / 10.0, deg = 66 - 128 * f, len = (k % 2 == 0 ? 1.26 : .92) * (1 - .26 * Math.abs(f - .42));
            Sheet s = k % 2 == 0 ? far : near;
            s.strip(.03, .02, deg, len, q -> .02 + .085 * q, (q, o, x, y) -> Math.abs(o) < .22 ? 0xFFD9C36A
                    : shade(mix(0x0E5E56, 0x3FA34D, q), ((x + y) % 3 == 0 ? .78f : 1.02f) * (.94f + .12f * noise(x, y, 3))));
            double u = .03 + Math.cos(Math.toRadians(deg)) * len, v = .02 + Math.sin(Math.toRadians(deg)) * len;
            disc(s, u, v, .165, (x, y, d) -> d > .82 ? shade(0x4E9A3C, .95f) : d > .62 ? 0xFFE0A93B : d > .38 ? 0xFF1FB5B0 : 0xFF1B2C86);
        }
        for (int k = 0; k < 9; k++) {
            double f = k / 8.0;
            scales.strip(.03, .02, 58 - 112 * f, .50 + .05 * (k % 2), q -> .012 + .10 * q, (q, o, x, y) ->
                    shade(mix(0x1B2C86, 0x18A0C4, q), (x + y * 2) % 4 == 0 ? 1.35f : .95f));
        }
        far.rim(.84f);
        near.rim(.84f);
        // the eyes and scales change their colour like oil on water
        ModelWings.Live sheen = (x, y, col, t) -> {
            int b = col & 255, g = col >> 8 & 255, r = col >> 16 & 255;
            return b > g && b > r || b > 150 ? mix(col, 0x7A4BE0, .28 + .28 * Math.sin(t * 1.6 + x * .35 - y * .28)) : col;
        };
        far.live = near.live = scales.live = sheen;
        return new Sheet[]{far, near, scales.rim(.8f)};
    }

    /** Pointed windows in lead frames. */
    private static Sheet[] stainedGlass() {
        Sheet glass = new Sheet(0, 34, 46, .046, 1.14), lead = new Sheet(.004, 34, 46, .046, 1.14);
        glass.alpha = 200;
        int[][] hues = {{0xE0405A, 0xF0A030}, {0xF0A030, 0xF4DE5A}, {0x38B06A, 0xA8DC5A}, {0x2E86D8, 0x6AD4E8}, {0x7A48D0, 0xC070E8}};
        for (int k = 4; k >= 0; k--) {
            double deg = 52 - 29 * k, len = new double[]{1.30, 1.34, 1.16, .94, .72}[k];
            int which = k;
            strip2(glass, lead, deg, len, q -> .03 + .20 * Math.pow(Math.sin(Math.PI * Math.min(1, .04 + .93 * Math.pow(q, 1.35))), .75), (q, o, x, y) -> {
                int pane = (int) (q * 6 + (o > 0 ? .5 : 0));
                boolean frame = Math.abs(o) > .80 || q > .95 || Math.abs((q * 6 + (o > 0 ? .5 : 0)) % 1) < .13 || Math.abs(o) < .10;
                return frame ? 0 : shade(hues[which][(pane + (o > 0 ? 1 : 0)) % 2], (pane % 3 == 2 ? 1.22f : .98f) * (.94f + .12f * noise(x, y, 2)));
            });
        }
        glass.live = (x, y, col, t) -> { // sunlight passes over the panes
            double d = (x + y * .6 - t * 9) % 60;
            if (d < 0) d += 60;
            return d < 5 ? mix(col, 0xFFFFFF, .55 - .1 * Math.abs(d - 2.5)) & 0xFFFFFF | LIT : col;
        };
        return new Sheet[]{glass, lead};
    }

    /** Paints glass, and lead wherever the ink is empty. */
    private static void strip2(Sheet glass, Sheet lead, double deg, double len, ModelWings.Width w, ModelWings.Ink ink) {
        Sheet g = new Sheet(0, glass.W, glass.H, glass.E, glass.TOP);
        g.strip(.02, .02, deg, len, w, (q, o, x, y) -> { int c = ink.at(q, o, x, y); return c == 0 ? 1 : c; });
        for (int y = 0; y < g.H; y++) for (int x = 0; x < g.W; x++) {
            int c = g.get(x, y);
            if (c == 0) continue;
            glass.put(x, y, c == 1 ? 0 : c);
            lead.put(x, y, c == 1 ? shade(0x34343C, .9f + .25f * noise(x, y, 4)) : 0);
        }
    }

    /** A torn membrane, still smouldering around the holes. */
    private static Sheet[] demon() {
        Sheet[] out = membrane(0x1C1518, 0xA01822, 0x3A0A12, 0xE8D9C0, true);
        Sheet skin = out[0];
        double[][] holes = {{.98, .20, .085}, {.86, -.16, .105}, {.60, -.30, .07}, {.36, -.28, .09}, {1.16, .12, .06}, {.70, .16, .05}, {1.08, -.06, .06}};
        for (double[] h : holes) disc(skin, h[0], h[1], h[2] + .06, (x, y, d) -> skin.get(x, y) == 0 ? 0 : noise(x, y, 9) > .35f ? 0xFF6A1E | LIT : skin.get(x, y));
        for (double[] h : holes) disc(skin, h[0], h[1], h[2], (x, y, d) -> 0);
        for (int y = 0; y < skin.H; y++) for (int x = 0; x < skin.W; x++) // and along the hem
            if (skin.get(x, y) != 0 && skin.get(x, y + 1) == 0 && noise(x, y, 14) > .45f) skin.put(x, y, 0xFF6A1E | LIT);
        skin.live = (x, y, col, t) -> (col & 0xFF000000) != LIT ? col : mix(0x8A1608, 0xFFB03A, .5 + .5 * Math.sin(t * 3.1 + noise(x, y, 2) * 6)) & 0xFFFFFF | LIT;
        return out;
    }

    private static Sheet[] rainbow() {
        Sheet[] out = feathers(false, (row, f, s) -> mix(0xFFFFFF, 0xD4D4D4, s));
        for (int r = 0; r < out.length; r++) {
            int row = r;
            out[r].live = (x, y, col, t) -> {
                double h = x * .030 + y * .012 + row * .07 - t * .10;
                return shade(ColorUtil.hsb((float) (h - Math.floor(h)), row == 2 ? .42f : .62f, 1, 255), (col & 255) / 255f);
            };
        }
        return out;
    }

    /** Deep dark skin; light runs through its spots from the back to the tips. */
    private static Sheet[] sculk() {
        Sheet[] out = membrane(0x1B5361, 0x12505F, 0x0A2E3B, 0xC9E6D8, false);
        for (Sheet s : out) {
            boolean skin = s == out[0];
            s.live = (x, y, col, t) -> {
                float n = noise(x, y, 41);
                if (n < (skin ? .80f : .90f)) return col;
                double wave = Math.sin(t * 2.6 - Math.hypot(x, y - 14) * .33), b = Math.max(0, wave) * .85 + .15;
                return mix(0x0E5262, n > .96f ? 0xB8FFF4 : 0x29DFEB, b) & 0xFFFFFF | LIT;
            };
        }
        return out;
    }

    /** Written pages in place of feathers, bound in leather and gold. */
    private static Sheet[] pages() {
        Sheet[] out = {fine(0), fine(.036), fine(.072)};
        for (int layer = 0; layer < 2; layer++) for (int k = 0; k < 7 - layer; k++) {
            double f = (k + .5 * layer) / 6.0, len = (layer == 0 ? .98 : .62) * (.55 + .45 * Math.sin(Math.PI * (.16 + .62 * f)));
            double[] b = arm(.08 + .90 * f);
            int own = k + layer * 9;
            float tone = .92f + .08f * noise(own, 1, 5);
            out[layer].strip(b[0], b[1], -98 + 92 * Math.pow(f, 1.35), len, q -> .135, (q, o, x, y) -> {
                double row = q * len / .046, left = (1 - q) * len / .046;
                if (Math.abs(o) > .78 || left < 1) return shade(0xB79A68, tone);
                if (row > 3 && row < 6 && o > .05 && o < .62) return 0xFFB23A3A; // the initial
                boolean line = Math.abs(o) < .56 && left > 2 && (int) row % 3 == 1 && noise(x, y, own) > .10f;
                return line ? shade(0x7C6650, tone) : shade(mix(0xFAF1D8, 0xEBDAB2, q), tone);
            });
        }
        twig(out[2], 0x7A3B2A);
        for (int k = 0; k <= 4; k++) {
            double[] a = arm(k / 4.0);
            out[2].strip(a[0] - .05, a[1], 0, .10, q -> .055, (q, o, x, y) -> shade(0xE0B04A, o > 0 ? 1.12f : .86f));
        }
        return out;
    }

    private interface Dot { int at(int x, int y, double d); }

    private static void disc(Sheet s, double u, double v, double r, Dot dot) {
        for (int y = 0; y < s.H; y++) for (int x = 0; x < s.W; x++) {
            double d = Math.hypot((x + .5) * s.E - u, s.TOP - (y + .5) * s.E - v) / r;
            if (d <= 1) s.put(x, y, dot.at(x, y, d));
        }
    }

    // ------------------------------------------------------------------ things in the air

    /** What falls from the wings or rises from them; moves with the wing, so it needs no memory. */
    static void dust(Render3D.Ctx c, ModelWings.Space w, String name, int light, double t) {
        switch (name) {
            case "Sakura" -> falling(c, w, light, t, 9, new int[]{0xFFF7B6CF, 0xFFFFE1EC, 0xFFEE8FB4}, .034);
            case "Autumn" -> falling(c, w, light, t, 7, new int[]{0xFFE08A1E, 0xFFC23A1C, 0xFFD9B02B}, .042);
            case "Magma" -> floating(c, w, t, 9, 0xFF8A2A, .55, .026);
            case "Demon" -> floating(c, w, t, 8, 0xFF5A20, .6, .024);
            case "Frost" -> floating(c, w, t, 9, 0xCFF2FF, -.45, .024);
            case "Galaxy" -> floating(c, w, t, 8, 0xC9B8FF, .18, .026);
            case "Sculk" -> floating(c, w, t, 6, 0x29DFEB, .35, .026);
            case "Pages" -> floating(c, w, t, 8, 0xC08BFF, .4, .028);
        }
    }

    private static void floating(Render3D.Ctx c, ModelWings.Space w, double t, int n, int rgb, double way, double size) {
        for (int k = 0; k < n; k++) {
            double life = (t * (.30 + .035 * k) + k * .37) % 1, f = k * .618 % 1;
            Vec3d p = w.at(.25 + 1.0 * f + .05 * Math.sin(t * 2.2 + k), .5 - .75 * (k * .382 % 1) + way * life, .09 + .10 * life);
            Render3D.glowDot(c, p.x, p.y, p.z, size, (int) (210 * Math.sin(Math.PI * life)) << 24 | rgb);
        }
    }

    /** Small turning squares, lit by the world. */
    private static void falling(Render3D.Ctx c, ModelWings.Space w, int light, double t, int n, int[] cols, double size) {
        VertexConsumer vc = c.buffer(RenderLayers.entityCutoutNoCull(WHITE));
        for (int k = 0; k < n; k++) {
            double life = (t * (.22 + .02 * k) + k * .37) % 1, f = k * .618 % 1, s = size * Math.min(1, Math.min(life * 8, (1 - life) * 5));
            Vec3d p = w.at(.2 + 1.05 * f + .10 * Math.sin(t * 1.7 + k * 2), .35 - 1.25 * life, .12 + .05 * Math.sin(t * 2.1 + k)).subtract(c.camera);
            double a = t * 2.4 + k * 1.9, b = t * 1.5 + k;
            Vec3d x = new Vec3d(Math.cos(a), Math.sin(b) * .5, Math.sin(a)).normalize(), y = x.crossProduct(new Vec3d(Math.sin(b), 0, Math.cos(b))).normalize();
            if (y.lengthSquared() < .5) continue;
            Vec3d u = x.multiply(s), v = y.multiply(s);
            ModelWings.quad(vc, c.matrices.peek(), p.subtract(u).subtract(v), p.add(u).subtract(v), p.add(u).add(v), p.subtract(u).add(v), cols[k % cols.length], light, x.crossProduct(y));
        }
    }
}
