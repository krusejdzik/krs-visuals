package pl.krs.visuals.gui;

/** One part of the ring of the wheel as a small picture: only the rectangle it fills out of the square around the whole ring. */
record EmoteWedge(int x, int y, int w, int h, byte[] alpha) {
    /** Part n of so many in a ring with the outer radius r, in pixels. */
    static EmoteWedge of(int r, int n, int slots) {
        double in = r * 0.44, gap = r * 0.012, round = r * 0.055, half = Math.PI / slots, mid = (r + in) / 2, wide = (r - in) / 2 - 1, turn = n * 2 * half;
        // the ends of the part and the places where it touches the top, a side or the bottom of the ring
        double x0 = 9e9, y0 = 9e9, x1 = -9e9, y1 = -9e9;
        for (int i = 0; i < 6; i++) {
            double a = i < 2 ? turn + (i == 0 ? -1 : 1) * half * 1.05 : (i - 2) * Math.PI / 2, off = a - turn;
            if (i > 1 && Math.abs(off - Math.rint(off / (2 * Math.PI)) * 2 * Math.PI) > half * 1.05) continue;
            for (double d : new double[]{in - 1, r}) {
                double px = r + Math.sin(a) * d, py = r - Math.cos(a) * d;
                x0 = Math.min(x0, px); x1 = Math.max(x1, px); y0 = Math.min(y0, py); y1 = Math.max(y1, py);
            }
        }
        int left = Math.max(0, (int) Math.floor(x0) - 1), top = Math.max(0, (int) Math.floor(y0) - 1), w = Math.min(2 * r, (int) Math.ceil(x1) + 1) - left, h = Math.min(2 * r, (int) Math.ceil(y1) + 1) - top;
        byte[] out = new byte[w * h];
        double near = (in - 1) * (in - 1) - 1, far = (double) r * r + 1;
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                double dx = left + col + 0.5 - r, dy = r - (top + row) - 0.5, dd = dx * dx + dy * dy;
                if (dd > far || dd < near) continue;
                double d = Math.sqrt(dd);
                if (d > r || d < in - 1) continue;
                double a = Math.atan2(dx, dy) - turn;
                a = Math.abs(a - Math.rint(a / (2 * Math.PI)) * 2 * Math.PI);
                if (a > half * 1.05) continue;
                double qx = gap - d * Math.sin(half - a) + round, qy = Math.abs(d - mid) - wide + round;
                double ox = Math.max(qx, 0), oy = Math.max(qy, 0), sd = Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - round;
                out[row * w + col] = (byte) Math.round(255 * Math.max(0, Math.min(1, 0.5 - sd)));
            }
        }
        return new EmoteWedge(left, top, w, h, out);
    }
}
