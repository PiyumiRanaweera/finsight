package com.piyumi.finsight_backend.service;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Pattern;

/** Delivers messages to the browsers' push services. */
@Component
public class PushClient {

    // Subscriptions come from the client. Without this list, anyone could make the server call any address.
    private static final Pattern PUSH_SERVICES = Pattern.compile(
            "(fcm\\.googleapis\\.com|jmt17\\.google\\.com"
                    + "|([a-z0-9-]+\\.)+(push\\.services\\.mozilla\\.com|notify\\.windows\\.com|push\\.apple\\.com))");

    // Never follows redirects, which could lead away from the list
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public static boolean isPushService(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            return "https".equals(uri.getScheme()) && uri.getPort() == -1 && uri.getRawUserInfo() == null
                    && uri.getHost() != null && PUSH_SERVICES.matcher(uri.getHost()).matches();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Returns the HTTP status. */
    public int send(String endpoint, String authorization, byte[] encrypted) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", authorization)
                .header("Content-Encoding", "aes128gcm")
                .header("Content-Type", "application/octet-stream")
                .header("TTL", "86400") // a phone that is off gets it within a day, or not at all
                .POST(HttpRequest.BodyPublishers.ofByteArray(encrypted))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
