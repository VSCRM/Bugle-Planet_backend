package net.bugleplanet.backend.storage;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// The client against a tiny HTTP server in the JDK that plays Cloudinary: it recomputes the signature from what it received
class CloudinaryClientTest {
    private static final String SECRET = "shh-secret";
    private final List<String> paths = new ArrayList<>();
    private final List<String> contentTypes = new ArrayList<>();
    private final List<String> bodies = new ArrayList<>();
    private final AtomicInteger status = new AtomicInteger(200);
    private HttpServer server;
    private CloudinaryClient client;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            paths.add(exchange.getRequestURI().getPath());
            contentTypes.add(exchange.getRequestHeaders().getFirst("Content-Type"));
            // ISO_8859_1 keeps every byte of the picture, so the body can be searched as text
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            byte[] answer = (status.get() == 200 ? "{\"result\":\"ok\"}": "{\"error\":{\"message\":\"Invalid Signature\"}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
        Clock clock = Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC);
        client = new CloudinaryClient("http://127.0.0.1:" + server.getAddress().getPort(), "democloud", "key123", SECRET, clock);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void anUploadIsAMultipartRequestWithTheFileAndAValidSignature() {
        byte[] picture = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2, 3};

        client.upload("bugle-planet/42", picture, "image/jpeg");

        assertThat(paths).containsExactly("/v1_1/democloud/image/upload");
        assertThat(contentTypes.get(0)).startsWith("multipart/form-data; boundary=");
        String body = bodies.get(0);
        assertThat(body).contains("name=\"public_id\"\r\n\r\nbugle-planet/42\r\n");
        assertThat(body).contains("name=\"api_key\"\r\n\r\nkey123\r\n");
        assertThat(body).contains("name=\"timestamp\"\r\n\r\n1700000000\r\n");
        assertThat(body).contains("Content-Type: image/jpeg\r\n\r\n" + new String(picture, StandardCharsets.ISO_8859_1) + "\r\n");

        TreeMap<String, String> signed = new TreeMap<>();
        signed.put("public_id", "bugle-planet/42");
        signed.put("timestamp", "1700000000");
        assertThat(body).contains("name=\"signature\"\r\n\r\n" + CloudinarySigner.signature(signed, SECRET) + "\r\n");
    }

    @Test
    void aDestroyIsAFormRequestThatInvalidatesTheCdn() {
        client.destroy("bugle-planet/42");

        assertThat(paths).containsExactly("/v1_1/democloud/image/destroy");
        assertThat(contentTypes.get(0)).isEqualTo("application/x-www-form-urlencoded");
        TreeMap<String, String> form = new TreeMap<>();
        for (String pair : bodies.get(0).split("&")) {
            String[] kv = pair.split("=", 2);
            form.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        assertThat(form).containsEntry("public_id", "bugle-planet/42").containsEntry("invalidate", "true")
                .containsEntry("api_key", "key123");
        String received = form.remove("signature");
        form.remove("api_key");
        assertThat(received).isEqualTo(CloudinarySigner.signature(form, SECRET));
    }

    @Test
    void anAnswerThatIsNotSuccessIsAStorageException() {
        status.set(401);

        assertThatThrownBy(() -> client.upload("bugle-planet/1", new byte[]{1}, "image/png"))
                .isInstanceOf(StorageException.class).hasMessageContaining("401").hasMessageContaining("Invalid Signature");
        assertThatThrownBy(() -> client.destroy("bugle-planet/1")).isInstanceOf(StorageException.class);
    }

    @Test
    void anUnreachableServerIsAStorageException() {
        CloudinaryClient unreachable = new CloudinaryClient("http://127.0.0.1:1", "democloud", "key123", SECRET, Clock.systemUTC());

        assertThatThrownBy(() -> unreachable.destroy("bugle-planet/1")).isInstanceOf(StorageException.class);
    }
}
