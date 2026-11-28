package com.devpath.execution;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CodeExecutionService {
    public record RunResult(String status, String stdout, String stderr, String compileOutput, String message, Integer timeMs, Integer memoryKb) {}
    public record SubmissionResult(RunResult execution, int passed, int total, boolean accepted) {}

    private final ObjectMapper json;
    private final HttpClient client;
    private final String baseUrl, authToken, rapidApiHost;
    private final int requestTimeout, cpuSeconds, wallSeconds, memoryKb;

    public CodeExecutionService(ObjectMapper json,
            String baseUrl,
            String authToken,
            int connectTimeout,
            int requestTimeout,
            int cpuSeconds,
            int wallSeconds,
            int memoryKb) {
        this(json, baseUrl, authToken, "", connectTimeout, requestTimeout, cpuSeconds, wallSeconds, memoryKb);
    }

    @Autowired
    public CodeExecutionService(ObjectMapper json,
            @Value("${devpath.runner.base-url:https://ce.judge0.com}") String baseUrl,
            @Value("${devpath.runner.auth-token:}") String authToken,
            @Value("${devpath.runner.rapidapi-host:}") String rapidApiHost,
            @Value("${devpath.runner.connect-timeout-seconds:5}") int connectTimeout,
            @Value("${devpath.runner.request-timeout-seconds:15}") int requestTimeout,
            @Value("${devpath.runner.cpu-time-limit-seconds:2}") int cpuSeconds,
            @Value("${devpath.runner.wall-time-limit-seconds:5}") int wallSeconds,
            @Value("${devpath.runner.memory-limit-kb:128000}") int memoryKb) {
        this.json = json;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.authToken = authToken == null ? "" : authToken.trim();
        this.rapidApiHost = rapidApiHost == null ? "" : rapidApiHost.trim();
        this.requestTimeout = Math.max(requestTimeout, wallSeconds + 5);
        this.cpuSeconds = cpuSeconds;
        this.wallSeconds = wallSeconds;
        this.memoryKb = memoryKb;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(connectTimeout)).build();
    }

    public RunResult run(String language, String source, String input) {
        return remoteRun(language, source, input);
    }

    public SubmissionResult submit(long problemId, String language, String source) {
        List<DsaProblemCatalog.TestCase> tests = DsaProblemCatalog.testsFor(problemId);
        int passed = 0;
        RunResult latest = null;
        for (DsaProblemCatalog.TestCase test : tests) {
            latest = remoteRun(language, source, test.input());
            if (!"SUCCESS".equals(latest.status())) {
                return new SubmissionResult(latest, passed, tests.size(), false);
            }
            if (!normalise(latest.stdout()).equals(normalise(test.expectedOutput()))) {
                RunResult wrong = new RunResult(
                    "WRONG_ANSWER",
                    latest.stdout(),
                    latest.stderr(),
                    latest.compileOutput(),
                    "Output did not match expected result on test case " + (passed + 1) + ".",
                    latest.timeMs(),
                    latest.memoryKb()
                );
                return new SubmissionResult(wrong, passed, tests.size(), false);
            }
            passed++;
        }
        return new SubmissionResult(latest, passed, tests.size(), true);
    }

    private RunResult remoteRun(String language, String source, String input) {
        if (baseUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Code execution is unavailable. Configure JUDGE0_BASE_URL on the server.");
        }
        if (source == null || source.isBlank() || source.length() > 100_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source code must contain 1 to 100,000 characters.");
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("source_code", source);
            payload.put("language_id", languageId(language));
            payload.put("stdin", input == null ? "" : input);
            payload.put("cpu_time_limit", cpuSeconds);
            payload.put("wall_time_limit", wallSeconds);
            payload.put("memory_limit", memoryKb);
            payload.put("enable_network", false);

            URI endpoint = URI.create(baseUrl + "/submissions?base64_encoded=false&wait=true");
            HttpRequest.Builder request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(requestTimeout))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));

            if (!authToken.isBlank()) {
                if (endpoint.getHost() != null && endpoint.getHost().contains("rapidapi.com")) {
                    request.header("X-RapidAPI-Key", authToken);
                    request.header("X-RapidAPI-Host", rapidApiHost.isBlank() ? endpoint.getHost() : rapidApiHost);
                } else {
                    request.header("X-Auth-Token", authToken);
                }
            }

            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Remote code runner authentication failed. Check JUDGE0_AUTH_TOKEN.");
            }
            if (response.statusCode() == 429) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Remote code runner rate limit reached. Please retry in a moment.");
            }
            if (response.statusCode() >= 400) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The remote code runner rejected this request (" + response.statusCode() + ").");
            }
            return map(json.readTree(response.body()));
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The remote code runner could not be reached.");
        }
    }

    private RunResult map(JsonNode node) {
        int id = node.path("status").path("id").asInt(-1);
        String description = textOrEmpty(node.path("status"), "description");
        String status = switch (id) {
            case 3 -> "SUCCESS";
            case 4 -> "WRONG_ANSWER";
            case 5 -> "TIME_LIMIT";
            case 6 -> "COMPILATION_ERROR";
            case 7, 8, 9, 10, 11, 12 -> "RUNTIME_ERROR";
            default -> "EXECUTION_ERROR";
        };
        String message = textOrEmpty(node, "message");
        if (message.isBlank() && !"SUCCESS".equals(status) && !description.isBlank()) {
            message = description;
        }
        return new RunResult(
            status,
            textOrEmpty(node, "stdout"),
            textOrEmpty(node, "stderr"),
            textOrEmpty(node, "compile_output"),
            message,
            millis(textOrEmpty(node, "time")),
            node.hasNonNull("memory") && node.get("memory").isNumber() ? node.get("memory").asInt() : null
        );
    }

    private static String textOrEmpty(JsonNode parent, String field) {
        return parent != null && parent.hasNonNull(field) ? parent.get(field).asText("") : "";
    }

    private static Integer millis(String seconds) {
        try {
            return seconds.isBlank() ? null : (int) Math.round(Double.parseDouble(seconds) * 1000);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String normalise(String output) {
        if (output == null) return "";
        String collapsed = output.trim().replaceAll("\\s+", " ");
        if (collapsed.startsWith("[") && collapsed.endsWith("]")) {
            collapsed = collapsed.replaceAll(",\\s*", ",").replaceAll("\\s*\\[\\s*", "[").replaceAll("\\s*\\]\\s*", "]");
        }
        return collapsed;
    }

    private static int languageId(String language) {
        return switch (language) {
            case "C" -> 50;
            case "C++" -> 54;
            case "Java" -> 62;
            case "Python" -> 71;
            case "JavaScript" -> 63;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported programming language.");
        };
    }
}
