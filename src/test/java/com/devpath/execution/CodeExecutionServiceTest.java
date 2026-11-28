package com.devpath.execution;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CodeExecutionServiceTest {
    private static HttpServer runner;
    private static final AtomicInteger calls = new AtomicInteger();
    private final ObjectMapper json = new ObjectMapper();

    @BeforeAll static void startRunner() throws Exception {
        runner = HttpServer.create(new InetSocketAddress(0), 0);
        runner.createContext("/submissions", exchange -> {
            JsonNode request = new ObjectMapper().readTree(exchange.getRequestBody());
            String source = request.path("source_code").asText("");
            String stdin = request.path("stdin").asText("");
            String body;
            if (source.contains("COMPILE_ERR")) {
                body = "{\"status\":{\"id\":6,\"description\":\"Compilation Error\"},\"stdout\":null,\"stderr\":null,\"compile_output\":\"Main.java:1: error: ';' expected\",\"time\":null,\"memory\":null}";
            } else if (source.contains("RUNTIME_ERR")) {
                body = "{\"status\":{\"id\":11,\"description\":\"Runtime Error (NZEC)\"},\"stdout\":null,\"stderr\":\"Exception in thread main\",\"compile_output\":null,\"time\":\"0.010\",\"memory\":2048}";
            } else if (source.contains("WRONG_OUT")) {
                body = "{\"status\":{\"id\":3,\"description\":\"Accepted\"},\"stdout\":\"[9, 9]\\n\",\"stderr\":null,\"compile_output\":null,\"time\":\"0.005\",\"memory\":1024}";
            } else {
                String stdout = stdin.contains("3 2 4") ? "[1, 2]\n" : "[0, 1]\n";
                body = "{\"status\":{\"id\":3,\"description\":\"Accepted\"},\"stdout\":\"" + stdout.replace("\n", "\\n") + "\",\"stderr\":null,\"compile_output\":null,\"time\":\"0.004\",\"memory\":1024}";
            }
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(201, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
            calls.incrementAndGet();
        });
        runner.start();
    }

    @AfterAll static void stopRunner() {
        if (runner != null) runner.stop(0);
    }

    private CodeExecutionService service() {
        return new CodeExecutionService(json, "http://localhost:" + runner.getAddress().getPort(), "runner-token", 2, 4, 2, 5, 128000);
    }

    @Test void runsAndSubmitsThroughTheRemoteRunner() {
        var run = service().run("Java", "public class Main {}", "4\n2 7 11 15\n9\n");
        assertEquals("SUCCESS", run.status());
        assertEquals("[0, 1]\n", run.stdout());
        assertEquals("", run.stderr());
        assertEquals(4, run.timeMs());

        var submission = service().submit(1L, "Java", "public class Main {}");
        assertTrue(submission.accepted());
        assertEquals(3, submission.passed());
        assertEquals(3, submission.total());
        assertTrue(calls.get() >= 4);
    }

    @Test void handlesCompilationRuntimeAndWrongAnswerCorrectly() {
        var compile = service().submit(1L, "Java", "COMPILE_ERR");
        assertFalse(compile.accepted());
        assertEquals("COMPILATION_ERROR", compile.execution().status());
        assertTrue(compile.execution().compileOutput().contains("error: ';' expected"));

        var runtime = service().run("Java", "RUNTIME_ERR", "");
        assertEquals("RUNTIME_ERROR", runtime.status());
        assertTrue(runtime.stderr().contains("Exception"));

        var wrong = service().submit(1L, "Java", "WRONG_OUT");
        assertFalse(wrong.accepted());
        assertEquals("WRONG_ANSWER", wrong.execution().status());
        assertEquals(0, wrong.passed());
    }
}
