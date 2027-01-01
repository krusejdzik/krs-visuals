package pl.krs.visuals.metrics;

import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/** Game-thread state. Neither consent nor a sample can be saved or imported. */
final class MetricsSession {
    enum State { OFF, MEASURING, READY, SENDING, SENT, FAILED }

    private final SharingNotice notice;
    private final Function<Sample, Future<Boolean>> submit;
    private Future<Boolean> transfer;
    private boolean attempted;
    private FrameWindow window;
    private Sample result;

    MetricsSession(SharingNotice notice, Function<Sample, Future<Boolean>> submit) {
        this.notice = notice;
        this.submit = submit;
    }

    FrameWindow window() { return window; }
    Sample result() { return result; }

    State state() {
        if (window != null) return State.MEASURING;
        if (result == null) return State.OFF;
        if (transfer == null) return State.READY;
        return switch (transfer.state()) {
            case RUNNING -> State.SENDING;
            case SUCCESS -> Boolean.TRUE.equals(transfer.resultNow()) ? State.SENT : State.FAILED;
            case CANCELLED, FAILED -> State.FAILED;
        };
    }

    void startLocal(String release) {
        if (state() != State.OFF || !Sample.validRelease(release)) return;
        var groups = Sample.Group.values();
        window = new FrameWindow(release, groups[ThreadLocalRandom.current().nextInt(groups.length)]);
    }

    void frame(long now) {
        if (window == null) return;
        result = window.frame(now);
        if (result != null) window = null;
    }

    boolean canShare() { return !attempted && notice.available() && state() == State.READY; }

    /** A confirmation refers to the exact preview. A late click cannot submit a replacement. */
    void confirm(Sample preview, boolean adultConsent) {
        if (!adultConsent || !canShare() || result != preview) return;
        attempted = true;
        transfer = submit.apply(preview);
    }

    void disable() {
        window = null;
        result = null;
        if (transfer != null) transfer.cancel(true);
        transfer = null;
    }
}
