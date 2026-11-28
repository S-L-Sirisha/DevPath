package com.devpath.student;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {
    private final StudentRepository students;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(StudentRepository students) {
        this.students = students;
    }

    public record Register(@NotBlank String fullName, @Email @NotBlank String email, @NotBlank @Size(min = 8) String password, @NotBlank String preferredLanguage) {}
    public record Login(@Email @NotBlank String email, @NotBlank String password) {}
    public record UserView(Long id, String fullName, String email, String preferredLanguage, String phone, String college, String department, String gradYear) {}

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody Register body, HttpSession session) {
        String email = body.email().trim().toLowerCase();
        if (students.existsByEmail(email)) {
            return ResponseEntity.status(409).body(Map.of("message", "An account already exists for this email."));
        }
        Student s = students.save(new Student(body.fullName().trim(), email, encoder.encode(body.password()), body.preferredLanguage()));
        session.setAttribute("studentId", s.getId());
        return ResponseEntity.status(201).body(Map.of("user", view(s)));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Login body, HttpSession session) {
        return students.findByEmail(body.email().trim().toLowerCase())
            .filter(s -> encoder.matches(body.password(), s.getPasswordHash()))
            .<ResponseEntity<?>>map(s -> {
                session.setAttribute("studentId", s.getId());
                return ResponseEntity.ok(Map.of("user", view(s)));
            })
            .orElseGet(() -> ResponseEntity.status(401).body(Map.of("message", "Email or password is incorrect.")));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpSession session) {
        Object idObj = session.getAttribute("studentId");
        if (!(idObj instanceof Long id)) {
            return ResponseEntity.status(401).body(Map.of("message", "Not logged in."));
        }
        return students.findById(id)
            .<ResponseEntity<?>>map(s -> ResponseEntity.ok(Map.of("user", view(s))))
            .orElseGet(() -> {
                session.invalidate();
                return ResponseEntity.status(401).body(Map.of("message", "Session expired."));
            });
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.noContent().build();
    }

    static UserView view(Student s) {
        return new UserView(
            s.getId(),
            s.getFullName(),
            s.getEmail(),
            s.getPreferredLanguage(),
            s.getPhone() == null ? "" : s.getPhone(),
            s.getCollege() == null ? "" : s.getCollege(),
            s.getDepartment() == null ? "" : s.getDepartment(),
            s.getGradYear() == null ? "" : s.getGradYear()
        );
    }
}
