package com.devpath.execution;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("/api/code")
public class CodeExecutionController {
    public record ExecutionRequest(@NotNull @Min(1) @Max(15) Long problemId, @NotBlank String language, @NotBlank @Size(max = 100_000) String source) {}
    private final CodeExecutionService execution;
    private final ConcurrentHashMap<String, Window> limits = new ConcurrentHashMap<>();
    private record Window(long startedAt, AtomicInteger requests) {}

    public CodeExecutionController(CodeExecutionService execution) {
        this.execution = execution;
    }

    @PostMapping("/run")
    public CodeExecutionService.RunResult run(@Valid @RequestBody ExecutionRequest body, HttpSession session, HttpServletRequest request) {
        authenticated(session);
        throttle(request);
        return execution.run(body.language(), body.source(), DsaProblemCatalog.testsFor(body.problemId()).getFirst().input());
    }

    @PostMapping("/submit")
    public CodeExecutionService.SubmissionResult submit(@Valid @RequestBody ExecutionRequest body, HttpSession session, HttpServletRequest request) {
        authenticated(session);
        throttle(request);
        return execution.submit(body.problemId(), body.language(), body.source());
    }

    private static void authenticated(HttpSession session) {
        if (session.getAttribute("studentId") == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to run code.");
        }
    }

    private void throttle(HttpServletRequest request) {
        String address = request.getRemoteAddr();
        long now = System.currentTimeMillis();
        if (limits.size() > 1000) {
            limits.entrySet().removeIf(entry -> now - entry.getValue().startedAt > 60_000);
        }
        Window current = limits.compute(address, (key, window) -> window == null || now - window.startedAt > 60_000 ? new Window(now, new AtomicInteger()) : window);
        if (current.requests.incrementAndGet() > 20) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Execution limit reached. Please wait one minute.");
        }
    }
}
