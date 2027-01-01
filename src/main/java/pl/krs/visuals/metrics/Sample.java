package pl.krs.visuals.metrics;

import java.util.regex.Pattern;

/** Only public release numbers and small, closed buckets may cross the transport boundary. */
record Sample(String release, boolean limited, Group group, int tier, int fps, int p99) {
    private static final Pattern RELEASE = Pattern.compile("[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}(-classic)?");
    private static final String[] FPS = {"<30", "30–44", "45–59", "60–89", "90–119", "120–179", "180+"};
    private static final String[] P99 = {"<8", "8–11", "12–16", "17–24", "25–33", "34–49", "50+"};

    enum Group {
        THREADS("threads", 3), PIXELS("pixels", 3), VIEW("view", 3), WATER("water", 2);

        final String key;
        final int tiers;
        Group(String key, int tiers) { this.key = key; this.tiers = tiers; }

        static int threads(int count) { return count <= 4 ? 0 : count <= 8 ? 1 : 2; }
        static int pixels(int width, int height) {
            long area = (long) width * height;
            return area <= 1_000_000 ? 0 : area <= 2_100_000 ? 1 : 2;
        }
        static int view(int chunks) { return chunks <= 8 ? 0 : chunks <= 16 ? 1 : 2; }
    }

    Sample {
        if (!validRelease(release) || group == null || tier < 0 || tier >= group.tiers
                || fps < 0 || fps >= FPS.length || p99 < 0 || p99 >= P99.length) {
            throw new IllegalArgumentException("Invalid performance bucket");
        }
    }

    static boolean validRelease(String release) {
        return release != null && RELEASE.matcher(release).matches();
    }

    String fpsRange() { return FPS[fps]; }
    String p99Range() { return P99[p99]; }

    /** Canonical shape shared with api/metrics.php. No serializer can pick up unrelated fields. */
    String json() {
        return "{\"v\":1,\"release\":\"" + release + "\",\"limited\":" + (limited ? 1 : 0)
                + ",\"group\":\"" + group.key + "\",\"tier\":" + tier + ",\"fps\":" + fps + ",\"p99\":" + p99 + "}";
    }
}
