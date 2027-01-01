package pl.krs.visuals.metrics;

import pl.krs.visuals.util.SmallResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/** One user-confirmed POST. No shared cookies, credentials, redirects, disk queue or scheduled retry. */
final class MetricsUpload {
    private MetricsUpload() {}

    static HttpRequest request(Sample sample) {
        return HttpRequest.newBuilder(URI.create("https://api.krusejd.pl/v1/performance"))
                .timeout(Duration.ofSeconds(6))
                .header("Content-Type", "application/json")
                .header("User-Agent", "KRS-Visuals")
                .POST(HttpRequest.BodyPublishers.ofString(sample.json()))
                .build();
    }

    static Future<Boolean> send(Sample sample) {
        if (!SharingNotice.CURRENT.available()) return CompletableFuture.completedFuture(false);
        var task = new FutureTask<>(() -> {
            try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                    .followRedirects(HttpClient.Redirect.NEVER).build()) {
                if (Thread.currentThread().isInterrupted()) return false;
                var response = SmallResponse.get(http, request(sample), 256);
                return response.statusCode() == 204 && response.body().length == 0;
            }
        });
        Thread.startVirtualThread(task);
        return task;
    }
}
