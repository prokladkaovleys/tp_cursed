package ru.guap.gradebook.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Sheet {
    public String id = UUID.randomUUID().toString();
    public String owner;
    public List<String> editors = new ArrayList<>();
    public String subject;
    public String group;
    public long version;
    public List<String> columns = new ArrayList<>();
    public List<Row> rows = new ArrayList<>();

    public static class Row {
        public String login;
        public String name;
        public List<String> grades = new ArrayList<>();
    }

    public boolean includes(String login) {
        return rows.stream().anyMatch(row -> login.equals(row.login));
    }
}
