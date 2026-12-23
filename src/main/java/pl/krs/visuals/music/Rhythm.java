package pl.krs.visuals.music;

/**
 * The beat of the music, from the loudness of the bass, the treble and the whole, which music.ps1 measures fifty times a second.
 * No sound is kept anywhere. Besides single hits it finds the tempo (a clock that runs through quiet moments), how lively the song is now, and drops.
 */
public final class Rhythm {
    private static volatile long wanted;
    // the clock of the computer may start anywhere, even below zero, so "long ago" is counted from now
    private static long sound, heard, hitAt = System.nanoTime() - 60_000_000_000L, clockAt, dropAt = hitAt, snareAt = hitAt;
    private static double energy, strength, usual, before, highBefore, highUsual, snare;
    private static double before2, riseMean, riseSpread;
    private static int hits, drops;
    // averages over half a second and over a few seconds
    private static double bassShort, bassLong, allShort, allLong;
    /** How long there was no beat before the last one. */
    private static double pause;
    /** Near 1 while there is a steady beat; a calm part without drums has none, however loud it is. */
    private static double pulse;
    private static final double[] GAPS = new double[12];
    private static int gaps;
    private static double period = 0.5, clock, debt;
    private static double demo, demoLively, demoClub = 1, demoPitch;

    private Rhythm() {}

    /** Called every tick while an effect follows the beat. */
    public static void want() { wanted = System.nanoTime(); NowPlaying.want(); }
    static boolean wanted() { return wanted != 0 && System.nanoTime() - wanted < 2_000_000_000L; }

    /** All numbers are 0-1, compared with the loudest moments of the last half a minute. */
    static synchronized void feed(double bass, double all, double high, double note, double pitch, double clear, double sad) {
        // every reading is 20 ms of sound; when the computer stutters several come at once, so the sound has its own clock
        long real = System.nanoTime(), now = Math.min(real, Math.max(real - 400_000_000L, sound + 20_000_000L));
        now += (real - now) / 50;
        sound = now;
        heard = real;
        double dt = 0.02;
        energy += (all - energy) * 0.12;
        double s = 1 - Math.exp(-dt / 0.4), l = 1 - Math.exp(-dt / 5);
        bassShort += (bass - bassShort) * s; allShort += (all - allShort) * s;
        bassLong += (bass - bassLong) * l; allLong += (all - allLong) * l;
        // under a bass that never stops, only a sudden rise tells a hit: one that is rare for this song
        double rise = Math.max(0, bass - Math.min(before, before2)), odd = rise - riseMean;
        boolean over = bass > usual * 1.3 + 0.08 && bass > before + 0.06, under = now - hitAt > 360_000_000L && rise > 0.06 && odd > 2.8 * Math.sqrt(riseSpread);
        riseMean += odd * 0.015;
        riseSpread += (odd * odd - riseSpread) * 0.015;
        if (bass > 0.15 && (over || under) && now - hitAt > 170_000_000L) {
            hit(now, Math.min(1, 0.35 + bass * 0.65));
            pulse += (1 - pulse) * 0.22;
        }
        // a drop: the bass comes back after a pause, or the whole song suddenly gets much louder. The first reading of a hit is often only half of it
        if (bass > 0.5 && now - hitAt < 130_000_000L && hits > 8 && now - dropAt > 6_000_000_000L && (pause > Math.max(1.4, period * 2.6) && pause < 30 || allShort > allLong * 1.55 && allLong > 0.02)) { drops++; dropAt = now; pause = 0; }
        pulse *= Math.exp(-dt / 5);
        hear(now, rise, Math.max(0, high - highBefore), note, pitch, clear, sad);
        before2 = before;
        before = bass;
        usual += (bass - usual) * 0.07;
        if (high > 0.2 && high > highUsual * 1.5 + 0.08 && high > highBefore + 0.08 && now - snareAt > 120_000_000L) { snareAt = now; snare = Math.min(1, high); }
        highBefore = high;
        highUsual += (high - highUsual) * 0.08;
    }

    private static void hit(long now, double how) {
        double gap = (now - hitAt) / 1e9;
        strength = how; hitAt = now; hits++; pause = gap;
        // the tempo found in the whole sound is better than the gaps between drums
        if (sure > SURE) return;
        if (gap > 0.17 && gap < 2.2) {
            // half and double beats count as the same tempo
            while (gap < 0.36) gap *= 2;
            while (gap >= 0.72) gap /= 2;
            GAPS[gaps++ % GAPS.length] = gap;
            period += (tempo() - period) * (gaps < 6 ? 0.6 : 0.2);
        }
        step(System.nanoTime());
        // the beat belongs to the moment it sounded
        double late = (System.nanoTime() - now) / 1e9 / period, off = clock + debt - late - Math.rint(clock + debt - late);
        debt -= off * (Math.abs(off) < 0.22 ? 0.45 : 0.12);
    }

    // ------------------------------------------------------------------ melody, tempo and mood

    private static final double SURE = 0.10;
    private static final int KEPT = 512;
    /** How much began in each 20 ms: drums and notes together, and the bass alone. */
    private static final double[] NEWS = new double[KEPT], LOW = new double[KEPT];
    private static int count, notes, strange;
    private static double sure, club, tune, lowest = 20, highest = 30, sadness, clearness, noteBefore, candidate;
    private static final long[] NOTE = {hitAt, hitAt};
    private static final double[] LOUD = {0, 0};

    private static void hear(long now, double rise, double highRise, double note, double pitch, double clear, double sad) {
        NEWS[count % KEPT] = Math.min(1, rise * 1.6) + 0.8 * Math.max(0, note - 0.2) + 0.4 * highRise;
        LOW[count % KEPT] = rise;
        count++;
        if (note > 0.38 && note > noteBefore && now - Math.max(NOTE[0], NOTE[1]) > 95_000_000L) {
            NOTE[notes & 1] = now;
            LOUD[notes++ & 1] = Math.min(1, 0.35 + note * 0.65);
        }
        noteBefore = note;
        clearness += (clear - clearness) * 0.004;
        sadness += (sad - sadness) * 0.002;
        if (clear > 0.12) {
            // high and low are meant within what this song has played lately
            lowest += pitch < lowest ? (pitch - lowest) * 0.05 : (pitch - lowest) * 0.002;
            highest += pitch > highest ? (pitch - highest) * 0.05 : (pitch - highest) * 0.002;
            double half = Math.max(4, (highest - lowest) / 2), to = Math.max(-1, Math.min(1, (pitch - (highest + lowest) / 2) / half));
            tune += (to - tune) * 0.10;
        } else tune *= 0.985;
        if (count >= 250 && count % 25 == 0) analyse(now);
    }

    private static double at(double[] of, double i) {
        int a = (int) Math.floor(i);
        double f = i - a;
        return of[Math.floorMod(a, KEPT)] * (1 - f) + of[Math.floorMod(a + 1, KEPT)] * f;
    }

    /** Finds the step at which the sound repeats itself, drums or not, and where in it the beats are. */
    private static void analyse(long now) {
        int n = Math.min(count, 460), from = count - n;
        double mean = 0;
        for (int i = from; i < count; i++) mean += NEWS[Math.floorMod(i, KEPT)] / n;
        double[] same = new double[150];
        for (int lag = 0; lag < same.length; lag++) {
            if (lag > 0 && lag < 17) continue;
            double sum = 0;
            for (int i = from + lag; i < count; i++) sum += (NEWS[Math.floorMod(i, KEPT)] - mean) * (NEWS[Math.floorMod(i - lag, KEPT)] - mean);
            same[lag] = sum / (n - lag);
        }
        double best = 0, step = period * 50;
        if (same[0] > 1e-5) for (double p = 18; p <= 36; p += 0.1) {
            double v = 0;
            for (int k = 1; k <= 4; k++) { int a = (int) (p * k); double f = p * k - a; v += (same[a] * (1 - f) + same[a + 1] * f) / same[0] / 4; }
            // the usual pace is likelier, and so is the one it had
            v *= Math.exp(-Math.pow(Math.log(p / 25), 2) * 0.5) * (Math.abs(p / 50 / period - 1) < 0.03 ? 1.12 : 1);
            if (v > best) { best = v; step = p; }
        }
        sure += (best - sure) * 0.5;
        if (sure <= SURE) return;
        double found = step / 50;
        if (Math.abs(found / period - 1) < 0.05) { period += (found - period) * 0.4; strange = 0; }
        else if (Math.abs(found - candidate) < 0.02) { if (++strange >= 2) { period = found; strange = 0; } }
        else strange = 0;
        candidate = found;
        step = period * 50;
        double most = -1, where = 0;
        for (double off = 0; off < step; off += 0.5) {
            double v = 0, w = 1;
            for (int k = 0; off + k * step < Math.min(n - 2, 400); k++, w *= 0.95) { double i = count - 2 - off - k * step; v += w * (at(NEWS, i) + 0.6 * at(LOW, i)); }
            if (v > most) { most = v; where = off; }
        }
        step(System.nanoTime());
        double beats = ((where + 1) * 0.02 + (System.nanoTime() - now) / 1e9) / period, off = clock + debt - beats, miss = off - Math.rint(off);
        debt -= miss * 0.5;
        // a drum on every single beat is dance music; trap, rap and ballads leave most of them empty
        int full = 0, slots = 0;
        double on = 0, between = 0;
        for (double i = count - 2 - where; i > count - Math.min(n - 3, 400); i -= step) {
            slots++;
            double v = 0;
            for (int k = -2; k <= Math.min(2, count - 2 - i); k++) v = Math.max(v, at(LOW, i + k));
            if (v > 0.22) full++;
            on += v;
            double u = 0;
            for (int k = -2; k <= 2; k++) u = Math.max(u, at(LOW, i - step / 2 + k));
            between += u;
        }
        double drive = Math.max(0, Math.min(1, ((slots == 0 ? 0 : full / (double) slots) - 0.55) / 0.3));
        // a bass that rumbles all the time is not a dance drum
        drive *= Math.max(0, Math.min(1, (on / Math.max(0.01, between) - 1.2) / 0.6));
        club += (drive - club) * 0.08;
    }

    /** A note of the melody: 1 when it begins, then falling. Side 0 and 1 take turns. */
    public static synchronized double note(int side) {
        pretend();
        double t = (System.nanoTime() - NOTE[side]) / 1e9;
        return t > 3 ? 0 : LOUD[side] * (1 - Math.exp(-t * 22)) * Math.exp(-t * 3.2);
    }
    /** Grows by one with every note. */
    public static synchronized int notes() { pretend(); return notes; }
    /** How high the melody is now, -1 to 1. */
    public static synchronized double tune() { pretend(); return tune; }
    /** 1 for music with a drum on every beat, made for dancing; 0 for trap, rap and ballads. */
    public static synchronized double club() { return club; }
    /** How much the melody leads: 1 for sad, floating songs, 0 for hard drums or dance music. */
    public static synchronized double feel() { return Math.max(0, Math.min(1, 0.45 + 0.9 * (clearness - 0.3) + 0.15 * sadness - 1.2 * club)); }

    /** The gap with the most others close to it, so one odd hit does not matter. */
    private static double tempo() {
        int n = Math.min(gaps, GAPS.length), most = 0;
        double best = period;
        for (int i = 0; i < n; i++) {
            int near = 0;
            double sum = 0;
            for (int k = 0; k < n; k++) if (Math.abs(GAPS[k] - GAPS[i]) < 0.035) { near++; sum += GAPS[k]; }
            if (near > most) { most = near; best = sum / near; }
        }
        return best;
    }

    private static void step(long now) {
        double dt = clockAt == 0 ? 0 : Math.min(0.25, (now - clockAt) / 1e9);
        clockAt = now;
        if (dt <= 0) return;
        double fix = debt * (1 - Math.exp(-dt * 6)), go = dt / (sounds(now) ? period : 0.9);
        // it may slow down but never runs back
        fix = Math.max(fix, -go * 0.8);
        clock += go + fix;
        debt -= fix;
    }

    private static boolean sounds(long now) { return heard != 0 && now - heard < 400_000_000L && (allShort > 0.03 || energy > 0.03); }

    private static void pretend() {
        if (demo <= 0) return;
        long now = System.nanoTime();
        heard = now;
        energy = allShort = 0.35 + 0.4 * demoLively;
        bassLong = demoLively; allLong = demoLively; pulse = 0.85;
        club = demoClub;
        clearness = demoClub > 0.5 ? 0.2 : 0.75;
        sure = 0;
        if (now - hitAt > demo * 1e9 * (demoClub > 0.5 ? 1 : 2)) hit(now, 1);
        // an invented tune: broken chords in half beats
        if (now - Math.max(NOTE[0], NOTE[1]) > demo * 0.5e9) {
            NOTE[notes & 1] = now;
            LOUD[notes & 1] = notes % 8 == 0 ? 1 : 0.7;
            demoPitch = new double[]{-0.9, 0.1, 0.5, -0.3, 0.6, 1, 0.3, -0.2}[notes++ % 8] * (notes % 32 < 16 ? 0.7 : 1);
            tune += (demoPitch - tune) * 0.6;
        }
    }

    /** 1 right after a beat, falling to 0 before the next one. */
    public static synchronized double kick() {
        pretend();
        double t = (System.nanoTime() - hitAt) / 1e9;
        return t > 1.2 ? 0 : strength * (1 - Math.exp(-t * 55)) * Math.exp(-t * 6.5);
    }

    /** The same for claps, snares and cymbals. */
    public static synchronized double snare() {
        double t = (System.nanoTime() - snareAt) / 1e9;
        return t > 1 ? 0 : snare * Math.exp(-t * 10);
    }

    /** How loud the music is now, changing slowly. */
    public static synchronized double energy() { pretend(); return System.nanoTime() - heard < 400_000_000L ? Math.max(0, Math.min(1, energy)) : 0; }

    /** Grows by one with every beat. */
    public static synchronized int hits() { pretend(); return hits; }

    /** A steady clock in the tempo of the song; whole numbers are the beats. It also runs, slowly, without music. */
    public static synchronized double beat() { pretend(); step(System.nanoTime()); return clock; }

    /** Whether there is a steady beat that something may be set to. */
    public static synchronized boolean steady() { pretend(); return (sure > SURE || pulse > 0.3 && gaps > 6) && sounds(System.nanoTime()); }

    /** The same clock some seconds from now. */
    public static synchronized double beatIn(double seconds) { return beat() + debt + seconds / period; }

    /** Seconds from one beat to the next. */
    public static synchronized double period() { return period; }

    public static synchronized boolean sounds() { pretend(); return sounds(System.nanoTime()); }

    /** Grows by one when the song bursts out after a quiet part. */
    public static synchronized int drops() { return drops; }

    /** How lively this part of the song is: 0 calm, about 0.5 normal, 1 wild. */
    public static synchronized double lively() {
        pretend();
        long now = System.nanoTime();
        if (!sounds(now)) return 0;
        double v = 0.45 * allLong / 0.6 + 0.55 * bassLong / 0.42, fresh = Math.max(0, 1 - (now - dropAt) / 12e9);
        // a loud average song ends up near 0.65
        return Math.max(0, Math.min(1, v * 0.65 * Math.min(1, 0.2 + pulse) + 0.25 * club * Math.min(1, allShort * 4) + fresh * 0.4 - Math.min(0.35, Math.max(0, (now - hitAt) / 1e9 - 1) * 0.15)));
    }

    /** A steady beat for the showcase, in seconds; 0 turns it off. */
    public static void demo(double every) { demo(every, 0.8, false); }
    /** 1 pretends to be dance music, 0 a slow sad song. */
    public static synchronized void demoClub(double club) { demoClub = club; }
    public static synchronized void demo(double every, double lively, boolean drop) {
        demo = every;
        demoLively = lively;
        if (every > 0) period = every;
        if (drop) { drops++; dropAt = System.nanoTime(); }
    }
}
