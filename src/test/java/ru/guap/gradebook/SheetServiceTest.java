package ru.guap.gradebook;

import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.repository.*;
import ru.guap.gradebook.service.*;
import static org.junit.jupiter.api.Assertions.*;

class SheetServiceTest {
    @TempDir Path directory;
    private SheetService service;
    private final Account teacher = new Account("owner", "Петров", "", Account.Role.TEACHER);
    private Account student;
    private Account second;
    private String id;

    @BeforeEach
    void setUp() {
        var accounts = new DefaultAccountService(new FileAccountRepository(directory.toString()),
                new BCryptPasswordEncoder(4));
        accounts.register("student", "Иванов", "secret123", Account.Role.STUDENT);
        accounts.register("second", "Смирнов", "secret123", Account.Role.TEACHER);
        second = accounts.find("second");
        student = accounts.find("student");
        service = new DefaultSheetService(new FileSheetRepository(directory.toString()), accounts);
        id = service.create(teacher, "Физика", "2451");
    }

    private void addStudent() {
        service.update(teacher, id, 0, 1, Map.of("action", "row", "student", "student"));
    }

    @Test
    void studentOnlySeesSheetsWithOwnRow() {
        assertTrue(service.list(student).isEmpty());
        assertThrows(AccessDeniedException.class, () -> service.open(student, id));
        addStudent();
        assertEquals(1, service.list(student).size());
        service.update(teacher, id, 1, 1, Map.of("action", "dropRow:0"));
        assertTrue(service.list(student).isEmpty());
    }

    @Test
    void studentCannotEditEvenWithCorrectVersion() {
        addStudent();
        assertThrows(AccessDeniedException.class,
                () -> service.update(student, id, 1, 1, Map.of("action", "delete")));
        assertEquals(1, service.list(teacher).size());
    }

    @Test
    void differentTeacherCannotOpenSheet() {
        Account other = new Account("other", "Другой", "", Account.Role.TEACHER);
        assertThrows(AccessDeniedException.class, () -> service.open(other, id));
    }

    @Test
    void staleSaveDoesNotOverwriteNewData() {
        service.update(teacher, id, 0, 1, Map.of("action", "column", "title", "ЛР 1"));
        var error = assertThrows(ResponseStatusException.class,
                () -> service.update(teacher, id, 0, 1, Map.of("action", "delete")));
        assertEquals(409, error.getStatusCode().value());
        assertEquals(List.of("ЛР 1"), service.open(teacher, id).columns);
    }

    @Test
    void deletingColumnKeepsOtherGradesAligned() {
        addStudent();
        service.update(teacher, id, 1, 1, Map.of("action", "column", "title", "ЛР 1"));
        service.update(teacher, id, 2, 1, Map.of("action", "column", "title", "ЛР 2"));
        service.update(teacher, id, 3, 1, Map.of("action", "dropCol:0", "g0_0", "4", "g0_1", "5"));
        assertEquals(List.of("ЛР 2"), service.open(student, id).columns);
        assertEquals(List.of("5"), service.open(student, id).rows.getFirst().grades);
    }

    @Test
    void failedChangeDoesNotPartiallyWrite() {
        addStudent();
        assertThrows(IllegalArgumentException.class,
                () -> service.update(teacher, id, 1, 1, Map.of("action", "column", "name0", "Новое имя")));
        assertEquals("Иванов", service.open(student, id).rows.getFirst().name);
    }

    @Test
    void twoTeachersCannotOverwriteTheSameVersion() {
        addStudent();
        service.edit(teacher, id, 1, "Физика", "2451", List.of(second.login()));
        service.update(teacher, id, 2, 1, Map.of("action", "column", "title", "ЛР 1"));
        long ownerVersion = service.open(teacher, id).version;
        long editorVersion = service.open(second, id).version;
        service.update(second, id, editorVersion, 1, Map.of("g0_0", "5"));
        var conflict = assertThrows(ResponseStatusException.class,
                () -> service.update(teacher, id, ownerVersion, 1, Map.of("g0_0", "3")));
        assertEquals(409, conflict.getStatusCode().value());
        assertEquals(1, service.list(student).size());
        assertEquals("5", service.open(student, id).rows.getFirst().grades.getFirst());
    }

    @Test
    void onlyOwnerCanManageAccessAndDelete() {
        service.edit(teacher, id, 0, "Физика", "2451", List.of(second.login()));
        assertThrows(AccessDeniedException.class,
                () -> service.update(second, id, 1, 1, Map.of("action", "delete")));
        assertThrows(AccessDeniedException.class,
                () -> service.edit(second, id, 1, "Физика", "2451", List.of()));
        service.edit(teacher, id, 1, "Физика", "2451", List.of());
        assertThrows(AccessDeniedException.class, () -> service.open(second, id));
        assertThrows(AccessDeniedException.class,
                () -> service.update(second, id, 1, 1, Map.of("action", "column", "title", "Тест")));
    }

    @Test
    void duplicateIsRejectedOnCreationAndRename() {
        assertThrows(IllegalArgumentException.class, () -> service.create(second, " фИЗИКА ", "2451"));
        String another = service.create(second, "Физика", "2452");
        assertThrows(IllegalArgumentException.class,
                () -> service.edit(second, another, 0, "Физика", "2451", List.of()));
    }

    @Test
    void studentCannotBeAddedAsTeacher() {
        assertThrows(IllegalArgumentException.class,
                () -> service.edit(teacher, id, 0, "Физика", "2451", List.of(student.login())));
    }

    @Test
    void oldJsonWithDuplicatesRemainsReadableAndCanBeShared() throws Exception {
        java.nio.file.Files.writeString(directory.resolve("gradebooks.json"), """
                [{"id":"a","owner":"owner","subject":"Физика","group":"2451"},
                 {"id":"b","owner":"second","subject":"Физика","group":"2451"}]
                """);
        service.edit(teacher, "a", 0, "Физика", "2451", List.of(second.login()));
        assertEquals(2, service.list(second).size());
        assertEquals("second", service.open(second, "b").owner);
    }
}
