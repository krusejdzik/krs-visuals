package pl.krs.visuals.metrics;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MetricsSessionTest {
    private static final SharingNotice TEST = new SharingNotice("Local test", "test@example.invalid", "Test PL", "Test EN");
    private final AtomicInteger calls = new AtomicInteger();
    private final CompletableFuture<Boolean> pending = new CompletableFuture<>();

    private MetricsSession create(SharingNotice notice) {
        return new MetricsSession(notice, sample -> {
            calls.incrementAndGet();
            return pending;
        });
    }

    private static Sample finish(MetricsSession session) {
        session.startLocal("1.0.5");
        assertEquals(MetricsSession.State.MEASURING, session.state());
        session.window().context(0, false, 0);
        for (int n = 0; n <= 6500; n++) session.frame(n * 10_000_000L);
        assertEquals(MetricsSession.State.READY, session.state());
        assertNull(session.window());
        return session.result();
    }

    @Test void disabledMeansNoHistoryAndNoSubmission() {
        MetricsSession session = create(TEST);
        assertEquals(MetricsSession.State.OFF, session.state());
        session.startLocal("1.0.5-local-build-user");
        for (int i = 0; i < 5000; i++) session.frame(i * 16_000_000L);
        session.confirm(null, true);
        assertNull(session.result());
        assertNull(session.window());
        session.startLocal("1.0.5-classic");
        session.disable();
        assertNull(session.window());
        assertEquals(0, calls.get());
    }

    @Test void anUnconfiguredBuildCannotSubmitEvenWithAnExplicitClick() {
        for (SharingNotice notice : new SharingNotice[]{SharingNotice.LOCAL,
                new SharingNotice("", "test", "pl", "en"), new SharingNotice("test", " ", "pl", "en"),
                new SharingNotice("test", "contact", "", "en"), new SharingNotice("test", "contact", "pl", "")}) {
            MetricsSession session = create(notice);
            Sample sample = finish(session);
            assertFalse(session.canShare());
            session.confirm(sample, true);
            assertEquals(0, calls.get());
        }
    }

    @Test void sharingRequiresPublishedOperatorDetailsOrAClosedTransport() throws java.io.IOException {
        SharingNotice active = SharingNotice.CURRENT;
        if (active.available()) {
            for (String file : new String[]{"PRIVACY.md", "PRIVACY.en.md"}) {
                var policy = java.nio.file.Files.readString(java.nio.file.Path.of(file));
                assertTrue(policy.contains(active.controller()) && policy.contains(active.contact()));
            }
        } else {
            assertEquals(SharingNotice.LOCAL, active);
            assertFalse(MetricsUpload.send(finish(create(active))).resultNow());
        }
    }

    @Test void consentCoversOnlyThePreviewAndCanBeWithdrawn() {
        MetricsSession session = create(TEST);
        Sample old = finish(session);
        assertTrue(session.canShare());
        session.confirm(old, false);
        assertEquals(0, calls.get());
        session.disable();
        assertNull(session.result());
        Sample current = finish(session);
        session.confirm(old, true);
        assertEquals(0, calls.get());
        session.confirm(current, true);
        session.confirm(current, true);
        assertEquals(1, calls.get());
        assertEquals(MetricsSession.State.SENDING, session.state());
        session.disable();
        assertTrue(pending.isCancelled());
        assertEquals(MetricsSession.State.OFF, session.state());
        assertNull(session.result());
        session.confirm(finish(session), true);
        assertEquals(1, calls.get());
    }

    @Test void failureDoesNotRetryOrRecordAnAcknowledgement() {
        MetricsSession session = create(TEST);
        Sample sample = finish(session);
        session.confirm(sample, true);
        pending.completeExceptionally(new IllegalStateException());
        assertEquals(MetricsSession.State.FAILED, session.state());
        assertFalse(session.canShare());
        session.confirm(sample, true);
        assertEquals(1, calls.get());
    }

    @Test void aSuccessfulReportCannotBeSentAgain() {
        MetricsSession session = create(TEST);
        Sample sample = finish(session);
        session.confirm(sample, true);
        pending.complete(true);
        assertEquals(MetricsSession.State.SENT, session.state());
        assertFalse(session.canShare());
        session.startLocal("1.0.5");
        assertSame(sample, session.result());
        session.disable();
        assertEquals(1, calls.get());
    }

    @Test void exactProtocolHasOnlyCoarseFieldsAndAConstantDestination() {
        Sample sample = new Sample("1.0.5", false, Sample.Group.THREADS, 1, 4, 2);
        assertEquals("{\"v\":1,\"release\":\"1.0.5\",\"limited\":0,\"group\":\"threads\",\"tier\":1,\"fps\":4,\"p99\":2}", sample.json());
        var request = MetricsUpload.request(sample);
        assertEquals("https://api.krusejd.pl/v1/performance", request.uri().toString());
        assertEquals("POST", request.method());
        assertEquals(Duration.ofSeconds(6), request.timeout().orElseThrow());
        assertEquals(2, request.headers().map().size());
        assertEquals("KRS-Visuals", request.headers().firstValue("User-Agent").orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(sample.json().length(), request.bodyPublisher().orElseThrow().contentLength());
        assertTrue(sample.json().length() <= 128);
        assertThrows(IllegalArgumentException.class, () -> new Sample("1.0.5-local", true, Sample.Group.VIEW, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Sample("1.0.5", true, Sample.Group.WATER, 2, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Sample("1.0.5", true, Sample.Group.WATER, 1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Sample("1.0.5", true, Sample.Group.WATER, 1, 1, 7));
    }
}
