package pl.krs.visuals.music;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Title, artist, cover and length written in an MP3 file (ID3). Other files go by their name. */
final class Tags {
    /** Old programs wrote Polish letters in this one and called it Latin. */
    private static final Charset OLD = Charset.forName("windows-1250");
    private static final int[] RATES = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320}, LOW_RATES = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};

    String title = "", artist = "";
    byte[] cover;
    double length;

    private Tags() {}

    /** Empty fields for what is not known; a broken file is no reason to fail. */
    static Tags read(Path file, boolean picture) {
        Tags t = new Tags();
        if (file.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".mp3")) {
            try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
                long sound = t.second(f, picture);
                if (t.title.isEmpty()) t.first(f);
                t.length = length(f, sound);
            } catch (IOException | RuntimeException e) {
                // what was read so far is kept
            }
        }
        if (t.title.isEmpty()) {
            String name = file.getFileName().toString().replaceFirst("\\.[^.]+$", "").replace('_', ' ').strip();
            String[] p = name.replaceFirst("^\\d{1,3}[.)]?\\s+(?=\\S)", "").split("\\s+[-–—]\\s+", 2);
            t.title = p.length == 2 ? p[1].strip() : name;
            if (t.artist.isEmpty() && p.length == 2) t.artist = p[0].strip();
        }
        return t;
    }

    /** The tag at the beginning of the file. Returns where the sound starts. */
    private long second(RandomAccessFile f, boolean picture) throws IOException {
        byte[] h = new byte[10];
        if (f.length() < 10) return 0;
        f.readFully(h);
        if (h[0] != 'I' || h[1] != 'D' || h[2] != '3') return 0;
        int version = h[3], size = safe(h, 6);
        long end = 10L + size;
        if (size <= 0 || size > 24_000_000 || end > f.length()) return 0;
        if (version < 2 || version > 4) return end;
        // Ordinary scans only need frame headers and two short text fields. Do not copy the artwork
        // of every file in a large collection into the heap. Older unsynchronised tags must be joined first.
        boolean extended = (h[5] & 0x40) != 0 && version > 2, unsync = (h[5] & 0x80) != 0;
        byte[] joined = null;
        if (unsync && version < 4) {
            byte[] raw = new byte[size];
            f.readFully(raw);
            joined = joined(raw);
            size = joined.length;
        }
        int at = 0, head = version == 2 ? 6 : 10, name = version == 2 ? 3 : 4;
        if (extended) {
            if (size < 4) return end;
            readAt(f, joined, 0, h, 4);
            at = version == 4 ? safe(h, 0) : plain(h, 0, 4) + 4;
            if (at < 4) return end;
        }
        for (int frames = 0; frames < 1024 && at <= size - head; frames++) {
            readAt(f, joined, at, h, head);
            if (h[0] == 0) break;
            String id = new String(h, 0, name, StandardCharsets.ISO_8859_1);
            int length = version == 2 ? plain(h, 3, 3) : version == 4 ? safe(h, 4) : plain(h, 4, 4);
            int flags = version == 2 ? 0 : h[9];
            int from = at + head;
            if (length <= 0 || length > size - from) break;
            at = from + length;
            boolean text = id.equals("TIT2") || id.equals("TT2") || id.equals("TPE1") || id.equals("TP1");
            boolean art = picture && cover == null && (id.equals("APIC") || id.equals("PIC"));
            if (!(text && length <= 8192 || art && length <= 12 << 20)) continue;
            if ((flags & (version == 4 ? 0x0C : 0xC0)) != 0) continue;
            byte[] v = new byte[length];
            readAt(f, joined, from, v, length);
            if (version == 4) {
                if ((flags & 1) != 0 && v.length > 4) v = java.util.Arrays.copyOfRange(v, 4, v.length);
                if (unsync || (flags & 2) != 0) v = joined(v);
            }
            switch (id) {
                case "TIT2", "TT2" -> title = text(v, 1, v.length, v[0]);
                case "TPE1", "TP1" -> artist = text(v, 1, v.length, v[0]).replace('\0', ',').replace("/", ", ");
                case "APIC", "PIC" -> { if (picture && cover == null) cover = picture(v, version == 2); }
                default -> {}
            }
        }
        return end;
    }

    private static void readAt(RandomAccessFile file, byte[] joined, int at, byte[] to, int length) throws IOException {
        if (joined != null) System.arraycopy(joined, at, to, 0, length);
        else {
            file.seek(10L + at);
            file.readFully(to, 0, length);
        }
    }

    private static byte[] picture(byte[] v, boolean old) {
        int at = 1;
        if (old) at += 3; else { while (at < v.length && v[at] != 0) at++; at++; }
        at++; // what is on the picture
        boolean wide = v[0] == 1 || v[0] == 2;
        while (at + 1 < v.length && (v[at] != 0 || wide && v[at + 1] != 0)) at += wide ? 2 : 1;
        at += wide ? 2 : 1;
        return at >= v.length ? null : small(java.util.Arrays.copyOfRange(v, at, v.length));
    }

    /** The middle of the picture as a small PNG. */
    private static byte[] small(byte[] any) {
        try (var source = new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(any))) {
            var readers = ImageIO.getImageReaders(source);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            BufferedImage in;
            try {
                reader.setInput(source, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 8192 || height > 8192 || (long) width * height > 16_777_216L) return null;
                int by = Math.max(1, Math.min(width, height) / 512);
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(by, by, 0, 0);
                in = reader.read(0, params);
            } finally { reader.dispose(); }
            int side = Math.min(in.getWidth(), in.getHeight()), x = (in.getWidth() - side) / 2, y = (in.getHeight() - side) / 2;
            BufferedImage now = in.getSubimage(x, y, side, side);
            // halved step by step, or a large picture turns into dots
            while (true) {
                int to = Math.max(96, now.getWidth() / 2);
                BufferedImage out = new BufferedImage(to, to, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(now, 0, 0, to, to, null);
                g.dispose();
                now = out;
                if (to == 96) break;
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(now, "png", png);
            return png.toByteArray();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** The old tag at the end of the file. */
    private void first(RandomAccessFile f) throws IOException {
        if (f.length() < 128) return;
        byte[] d = new byte[128];
        f.seek(f.length() - 128);
        f.readFully(d);
        if (d[0] != 'T' || d[1] != 'A' || d[2] != 'G') return;
        title = text(d, 3, 33, 0);
        if (artist.isEmpty()) artist = text(d, 33, 63, 0);
    }

    private static String text(byte[] v, int from, int to, int kind) {
        if (to <= from) return "";
        Charset c = kind == 1 ? StandardCharsets.UTF_16 : kind == 2 ? StandardCharsets.UTF_16BE : kind == 3 ? StandardCharsets.UTF_8 : OLD;
        return new String(v, from, to - from, c).replaceAll("\0+$", "").replace("\uFEFF", "").replaceAll("\0.*", "").strip();
    }

    private static int plain(byte[] d, int at, int n) { int v = 0; for (int i = 0; i < n; i++) v = v << 8 | d[at + i] & 255; return v; }
    private static int safe(byte[] d, int at) { return (d[at] & 127) << 21 | (d[at + 1] & 127) << 14 | (d[at + 2] & 127) << 7 | d[at + 3] & 127; }

    /** Takes out the zeros put in after every FF. */
    private static byte[] joined(byte[] d) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(d.length);
        for (int i = 0; i < d.length; i++) { out.write(d[i]); if (d[i] == (byte) 0xFF && i + 1 < d.length && d[i + 1] == 0) i++; }
        return out.toByteArray();
    }

    /** From the first frame: the number of frames when it is written there, otherwise the size and the bit rate. */
    private static double length(RandomAccessFile f, long from) throws IOException {
        byte[] d = new byte[(int) Math.min(16384, f.length() - from)];
        f.seek(from);
        f.readFully(d);
        for (int i = 0; i + 200 < d.length; i++) {
            if (d[i] != (byte) 0xFF || (d[i + 1] & 0xE0) != 0xE0 || (d[i + 1] & 6) != 2) continue;
            int version = d[i + 1] >> 3 & 3, rate = d[i + 2] >> 4 & 15, pace = d[i + 2] >> 2 & 3;
            if (version == 1 || rate == 0 || rate == 15 || pace == 3) continue;
            double hz = new int[]{44100, 48000, 32000}[pace] / (version == 3 ? 1.0 : version == 2 ? 2 : 4), one = (version == 3 ? 1152 : 576) / hz;
            int tag = i + 4 + (version == 3 ? (d[i + 3] >> 6 & 3) == 3 ? 17 : 32 : (d[i + 3] >> 6 & 3) == 3 ? 9 : 17);
            String word = new String(d, tag, 4, StandardCharsets.ISO_8859_1);
            if ((word.equals("Xing") || word.equals("Info")) && (d[tag + 7] & 1) != 0) return plain(d, tag + 8, 4) * one;
            return (f.length() - from - i) * 8.0 / ((version == 3 ? RATES : LOW_RATES)[rate] * 1000);
        }
        return 0;
    }
}
