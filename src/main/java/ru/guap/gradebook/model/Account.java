package ru.guap.gradebook.model;

public record Account(String login, String name, String passwordHash, Role role) {
    public enum Role { STUDENT, TEACHER }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isTeacher() {
        return role == Role.TEACHER;
    }
}
