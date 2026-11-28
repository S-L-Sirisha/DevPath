package com.devpath.student;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/students")
@CrossOrigin(origins = "*")
public class ProfileController {
    private final StudentRepository students;

    public ProfileController(StudentRepository students) {
        this.students = students;
    }

    public record ProfileUpdate(
        @NotBlank String fullName,
        @NotBlank String preferredLanguage,
        String phone,
        String college,
        String department,
        String gradYear
    ) {}

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @Valid @RequestBody ProfileUpdate body, HttpSession session) {
        if (!id.equals(session.getAttribute("studentId"))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please log in again."));
        }
        var found = students.findById(id);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Student s = found.get();
        s.update(
            body.fullName().trim(),
            body.preferredLanguage(),
            clean(body.phone()),
            clean(body.college()),
            clean(body.department()),
            clean(body.gradYear())
        );
        students.save(s);
        return ResponseEntity.ok(AuthController.view(s));
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
