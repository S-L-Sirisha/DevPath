package com.devpath.student;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="students")
public class Student {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String fullName;
    @Column(nullable=false, unique=true) private String email;
    @Column(nullable=false) private String passwordHash;
    private String preferredLanguage;
    private String phone;
    private String college;
    private String department;
    private String gradYear;
    private Instant createdAt = Instant.now();

    protected Student() {}

    public Student(String name, String email, String hash, String language) {
        this.fullName = name;
        this.email = email;
        this.passwordHash = hash;
        this.preferredLanguage = language;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public String getPhone() { return phone; }
    public String getCollege() { return college; }
    public String getDepartment() { return department; }
    public String getGradYear() { return gradYear; }
    public Instant getCreatedAt() { return createdAt; }

    public void update(String name, String language, String phone, String college, String department, String gradYear) {
        this.fullName = name;
        this.preferredLanguage = language;
        this.phone = phone;
        this.college = college;
        this.department = department;
        this.gradYear = gradYear;
    }
}
