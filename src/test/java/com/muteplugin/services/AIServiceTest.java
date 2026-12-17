package com.muteplugin.services;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class AIServiceTest {

    private final Logger logger = Logger.getLogger("test");
    private final AtomicInteger requests = new AtomicInteger();
    private volatile int status = 200;
    private volatile String verdict = "TEMIZ";
    private volatile JsonObject lastRequest;
    private YamlConfiguration config;
    private HttpServer server;

    @BeforeEach
    void setUp() throws Exception {
        config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                AIServiceTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            lastRequest = new JsonParser().parse(read(exchange.getRequestBody())).getAsJsonObject();
            JsonObject text = new JsonObject();
            text.addProperty("type", "text");
            text.addProperty("text", verdict);
            byte[] body = ("{\"content\":[{\"type\":\"thinking\",\"thinking\":\"\"}," + text + "]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) out.write(b);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private AIService service(boolean ai) {
        config.set("ai.enabled", ai);
        config.set("ai.api-key", "test");
        return new AIService(config, logger, "http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }

    @Test
    void localFilterCatchesStandaloneWords() {
        AIService service = service(false);
        String[] banned = {"am", "AM", "am...", "am!", "sen bir piç misin", "PİÇ", "pi\u0307ç", "SİK", "göt,", "BOK"};
        for (String message : banned) assertNotNull(service.analyze(message, true), message);

        BannedWord word = service.analyze("orospu", true);
        assertEquals(86400, word.getDurationSeconds());
        assertEquals("Ailevi Küfür", word.getReason());
    }

    @Test
    void localFilterIgnoresInnocentText() {
        AIService service = service(false);
        String[] innocent = {"arabam nerede", "sık sık geliyorum", "SIK DİŞİNİ", "ama", "götür beni", "boksör",
                "klasik", "amâ", "am2", "", "merhaba"};
        for (String message : innocent) assertNull(service.analyze(message, true), message);
    }

    @Test
    void invalidConfigEntriesDoNotBreakTheFilter() throws Exception {
        config.loadFromString("auto-mute:\n  words:\n    - word: ''\n    - duration: 1d\n    - word: 123\n"
                + "    - word: test\n      duration: yanlis\n");
        AIService service = service(false);
        assertEquals("Küfür", service.analyze("123", true).getReason());
        assertEquals(3600, service.analyze("TEST", true).getDurationSeconds());
    }

    @Test
    void aiIsAskedOnlyWhenNeeded() {
        AIService service = service(true);
        assertNotNull(service.analyze("sik", true));
        assertNull(service.analyze("s1k", false)); // ana thread: ağ beklemesi yasak
        assertEquals(0, requests.get());

        assertNull(service.analyze("selam \"dostum\" \\ \u0001 100%", true));
        assertEquals(1, requests.get());
        assertEquals("claude-haiku-5-5", lastRequest.get("model").getAsString());
        assertEquals("<mesaj>selam \"dostum\" \\ \u0001 100%</mesaj>", lastRequest.getAsJsonArray("messages")
                .get(0).getAsJsonObject().get("content").getAsString());
    }

    @Test
    void aiVerdictIsMappedToTheConfiguredWord() {
        AIService service = service(true);
        verdict = "TESPIT:piç";
        assertEquals("Hakaret", service.analyze("p1ç", true).getReason());
        verdict = "TESPIT: \"orospu\"\n";
        assertEquals("Ailevi Küfür", service.analyze("0r0spu", true).getReason());
        verdict = "TESPIT:listede-yok";
        assertNull(service.analyze("merhaba", true));
    }

    @Test
    void failingApiIsNotAskedForEveryMessage() {
        AIService service = service(true);
        status = 500;
        assertNull(service.analyze("bir", true));
        assertNull(service.analyze("iki", true));
        assertEquals(1, requests.get());
        assertNotNull(service.analyze("sik", true)); // yerel filtre çalışmaya devam eder
    }
}
