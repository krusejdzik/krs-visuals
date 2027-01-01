package pl.krs.visuals.util;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

/** Bounds both the bytes and the time to finish a response, even after the headers arrived. */
public final class SmallResponse implements HttpResponse.BodySubscriber<byte[]> {
    private final HttpResponse.BodySubscriber<byte[]> bytes = HttpResponse.BodySubscribers.ofByteArray();
    private Flow.Subscription source;
    private int remaining;
    private boolean done;

    private SmallResponse(int limit) { remaining = limit; }

    public static CompletableFuture<HttpResponse<byte[]>> async(HttpClient http, HttpRequest request, int limit) {
        long ms = request.timeout().orElse(Duration.ofSeconds(15)).toMillis();
        var transfer = http.sendAsync(request, info -> new SmallResponse(limit));
        // A timeout on the copy must also cancel the underlying request and its body subscriber.
        var answer = transfer.copy().orTimeout(ms, TimeUnit.MILLISECONDS);
        answer.whenComplete((response, failure) -> { if (failure != null) transfer.cancel(true); });
        return answer;
    }

    public static HttpResponse<byte[]> get(HttpClient http, HttpRequest request, int limit) throws IOException, InterruptedException {
        var answer = async(http, request, limit);
        try {
            return answer.get();
        } catch (ExecutionException e) {
            throw new IOException("request failed", e.getCause());
        } catch (InterruptedException e) {
            answer.cancel(true);
            throw e;
        }
    }

    @Override public CompletionStage<byte[]> getBody() { return bytes.getBody(); }

    @Override public void onSubscribe(Flow.Subscription subscription) {
        source = subscription;
        bytes.onSubscribe(subscription);
    }

    @Override public void onNext(List<ByteBuffer> buffers) {
        if (done) return;
        for (ByteBuffer b : buffers) {
            if (b.remaining() > remaining) {
                done = true;
                source.cancel();
                bytes.onError(new IOException("response too large"));
                return;
            }
            remaining -= b.remaining();
        }
        bytes.onNext(buffers);
    }

    @Override public void onError(Throwable error) {
        if (!done) { done = true; bytes.onError(error); }
    }

    @Override public void onComplete() {
        if (!done) { done = true; bytes.onComplete(); }
    }
}
