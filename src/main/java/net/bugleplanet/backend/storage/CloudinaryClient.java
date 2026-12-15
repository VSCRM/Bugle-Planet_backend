package net.bugleplanet.backend.storage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

// A minimal client of the Cloudinary Upload API: upload one picture under a public id, and destroy it.
// Only the JDK is used. Every request is signed with the API secret, so a secret never leaves the server.
public class CloudinaryClient {
    private static final String DEFAULT_API = "https://api.cloudinary.com";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String apiBase;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final Clock clock;

    public CloudinaryClient(String cloudName, String apiKey, String apiSecret) {
        this(DEFAULT_API, cloudName, apiKey, apiSecret, Clock.systemUTC());
    }

    CloudinaryClient(String apiBase, String cloudName, String apiKey, String apiSecret, Clock clock) {
        this.apiBase = apiBase;
        this.cloudName = cloudName;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.clock = clock;
    }

    public void upload(String publicId, byte[] data, String contentType) {
        TreeMap<String, String> params = signedParams(publicId);
        String boundary = "----bugle" + UUID.randomUUID().toString().replace("-", "");

        ByteArrayOutputStream body = new ByteArrayOutputStream(data.length + 1024);
        params.forEach((name, value) -> text(body, boundary, name, value));
        text(body, boundary, "api_key", apiKey);
        text(body, boundary, "signature", CloudinarySigner.signature(params, apiSecret));
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"picture\"\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n");
        body.writeBytes(data);
        write(body, "\r\n--" + boundary + "--\r\n");

        send(request("image/upload").header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())), "upload " + publicId);
    }

    // invalidate: the copies on the CDN are dropped too, so a deleted picture does not stay visible
    public void destroy(String publicId) {
        TreeMap<String, String> params = signedParams(publicId);
        params.put("invalidate", "true");

        TreeMap<String, String> form = new TreeMap<>(params);
        form.put("api_key", apiKey);
        form.put("signature", CloudinarySigner.signature(params, apiSecret));
        String body = form.entrySet().stream()
                .map(f -> URLEncoder.encode(f.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(f.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));

        send(request("image/destroy").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)), "destroy " + publicId);
    }

    private TreeMap<String, String> signedParams(String publicId) {
        TreeMap<String, String> params = new TreeMap<>();
        params.put("public_id", publicId);
        params.put("timestamp", String.valueOf(clock.instant().getEpochSecond()));
        return params;
    }

    private HttpRequest.Builder request(String action) {
        return HttpRequest.newBuilder(URI.create(apiBase + "/v1_1/" + cloudName + "/" + action))
                .timeout(Duration.ofSeconds(30));
    }

    private void send(HttpRequest.Builder request, String what) {
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() / 100 != 2) {
                String detail = response.body() == null ? "" : response.body();
                throw new StorageException(what + " answered " + response.statusCode() + ": "
                        + detail.substring(0, Math.min(detail.length(), 300)));
            }
        } catch (IOException e) {
            throw new StorageException(what + " failed: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StorageException(what + " was interrupted", e);
        }
    }

    private static void text(ByteArrayOutputStream body, String boundary, String name, String value) {
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
    }

    private static void write(ByteArrayOutputStream body, String text) {
        body.writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }
}
