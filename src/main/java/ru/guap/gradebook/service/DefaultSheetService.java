package ru.guap.gradebook.service;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.model.Sheet;
import ru.guap.gradebook.repository.SheetRepository;

@Service
public class DefaultSheetService implements SheetService {
    private final SheetRepository repository;
    private final AccountService accounts;

    public DefaultSheetService(SheetRepository repository, AccountService accounts) {
        this.repository = repository;
        this.accounts = accounts;
    }

    private boolean visible(Account actor, Sheet sheet) {
        if (actor.isTeacher()) {
            return actor.login().equals(sheet.owner) || sheet.editors.contains(actor.login());
        }
        return sheet.includes(actor.login());
    }

    public List<Sheet> list(Account actor) {
        return repository.read().stream().filter(s -> visible(actor, s)).toList();
    }

    private Sheet accessible(List<Sheet> sheets, Account actor, String id) {
        Sheet sheet = sheets.stream().filter(s -> s.id.equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!visible(actor, sheet)) {
            throw new AccessDeniedException("Нет доступа");
        }
        return sheet;
    }

    public Sheet open(Account actor, String id) {
        return accessible(repository.read(), actor, id);
    }

    private void requireTeacher(Account actor) {
        if (!actor.isTeacher()) {
            throw new AccessDeniedException("Только для преподавателей");
        }
    }

    private String checked(String value, int limit) {
        if (value == null || value.isBlank() || value.strip().length() > limit) {
            throw new IllegalArgumentException("Проверьте заполнение полей. Допустимо от 1 до " + limit + " символов.");
        }
        return value.strip();
    }

    private void requireOwner(Account actor, Sheet sheet) {
        if (!actor.login().equals(sheet.owner)) {
            throw new AccessDeniedException("Только владелец может изменить доступ или удалить ведомость");
        }
    }

    private String normalize(String value) {
        return value.replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
    }

    private void setDetails(List<Sheet> sheets, Sheet sheet, String subject, String group, List<String> editors) {
        String title = checked(subject, 100);
        String number = checked(group, 24);
        // Старые совпадающие ведомости разрешаем открыть для совместного доступа.
        boolean changed = sheet.subject == null || !normalize(title).equals(normalize(sheet.subject))
                || !normalize(number).equals(normalize(sheet.group));
        if (changed && sheets.stream().anyMatch(other -> !other.id.equals(sheet.id)
                && normalize(other.subject).equals(normalize(title))
                && normalize(other.group).equals(normalize(number)))) {
            throw new IllegalArgumentException("Такая ведомость для этой группы уже есть. Попросите владельца открыть вам доступ.");
        }
        List<String> allowed = accounts.teachers().stream().map(Account::login).toList();
        if (editors.contains(sheet.owner) || !allowed.containsAll(editors)) {
            throw new IllegalArgumentException("Выберите других зарегистрированных преподавателей.");
        }
        sheet.subject = title;
        sheet.group = number;
        sheet.editors = new ArrayList<>(new LinkedHashSet<>(editors));
    }

    public synchronized String create(Account actor, String subject, String group, List<String> editors) {
        requireTeacher(actor);
        List<Sheet> sheets = repository.read();
        Sheet sheet = new Sheet();
        sheet.owner = actor.login();
        setDetails(sheets, sheet, subject, group, editors);
        sheets.addFirst(sheet);
        repository.write(sheets);
        return sheet.id;
    }

    private void checkVersion(Sheet sheet, long version) {
        if (version != sheet.version) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    public synchronized void edit(Account actor, String id, long version, String subject,
                                  String group, List<String> editors) {
        requireTeacher(actor);
        List<Sheet> sheets = repository.read();
        Sheet sheet = accessible(sheets, actor, id);
        requireOwner(actor, sheet);
        checkVersion(sheet, version);
        setDetails(sheets, sheet, subject, group, editors);
        sheet.version++;
        repository.write(sheets);
    }

    // Чтение, проверка версии и запись выполняются под одной блокировкой.
    public synchronized void update(Account actor, String id, long version, int page, Map<String, String> fields) {
        requireTeacher(actor);
        List<Sheet> sheets = repository.read();
        Sheet sheet = accessible(sheets, actor, id);
        checkVersion(sheet, version);
        String action = fields.getOrDefault("action", "save");
        switch (action) {
            case "delete" -> {
                requireOwner(actor, sheet);
                sheets.remove(sheet);
            }
            default -> {
                savePage(sheet, page, fields);
                changeStructure(sheet, action, fields);
            }
        }
        sheet.version++;
        repository.write(sheets);
    }

    private void savePage(Sheet sheet, int page, Map<String, String> fields) {
        if (page < 1 || page > Math.max(1, Math.ceilDiv(sheet.rows.size(), PAGE_SIZE))) {
            throw new IllegalArgumentException("Страница не найдена.");
        }
        for (int c = 0; c < sheet.columns.size(); c++) {
            if (fields.containsKey("col" + c)) {
                sheet.columns.set(c, checked(fields.get("col" + c), 40));
            }
        }
        int start = (page - 1) * PAGE_SIZE;
        for (int i = start; i < Math.min(start + PAGE_SIZE, sheet.rows.size()); i++) {
            Sheet.Row row = sheet.rows.get(i);
            if (fields.containsKey("name" + i)) {
                row.name = checked(fields.get("name" + i), 80);
            }
            for (int c = 0; c < sheet.columns.size(); c++) {
                String grade = fields.get("g" + i + "_" + c);
                if (grade != null) {
                    if (grade.length() > 24) {
                        throw new IllegalArgumentException("Оценка длиннее 24 символов.");
                    }
                    row.grades.set(c, grade.strip());
                }
            }
        }
    }

    private void changeStructure(Sheet sheet, String action, Map<String, String> fields) {
        switch (action) {
            case "save" -> { }
            case "column" -> {
                sheet.columns.add(checked(fields.get("title"), 40));
                sheet.rows.forEach(row -> row.grades.add(""));
            }
            case "row" -> {
                String login = fields.get("student");
                Account student = accounts.students().stream().filter(a -> a.login().equals(login))
                        .findFirst().orElseThrow(() -> new IllegalArgumentException("Выберите студента."));
                if (sheet.includes(login)) {
                    throw new IllegalArgumentException("Студент уже в ведомости.");
                }
                Sheet.Row row = new Sheet.Row();
                row.name = student.name();
                row.login = login;
                row.grades.addAll(Collections.nCopies(sheet.columns.size(), ""));
                sheet.rows.add(row);
            }
            default -> {
                if (!action.matches("(dropRow|dropCol):[0-9]{1,9}")) {
                    throw new IllegalArgumentException("Неизвестная операция.");
                }
                int index = Integer.parseInt(action.split(":")[1]);
                if (action.startsWith("dropRow") && index < sheet.rows.size()) {
                    sheet.rows.remove(index);
                } else if (action.startsWith("dropCol") && index < sheet.columns.size()) {
                    sheet.columns.remove(index);
                    sheet.rows.forEach(row -> row.grades.remove(index));
                } else {
                    throw new IllegalArgumentException("Неверный номер строки или столбца.");
                }
            }
        }
    }
}
