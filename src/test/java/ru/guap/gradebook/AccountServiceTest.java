package ru.guap.gradebook;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.repository.FileAccountRepository;
import ru.guap.gradebook.service.DefaultAccountService;
import static org.junit.jupiter.api.Assertions.*;

class AccountServiceTest {
    @TempDir Path directory;

    @Test
    void passwordIsHashedAndSurvivesRestart() {
        var encoder = new BCryptPasswordEncoder();
        var repository = new FileAccountRepository(directory.toString());
        var accounts = new DefaultAccountService(repository, encoder);
        accounts.register("anna", "Анна", "secret123", Account.Role.STUDENT);
        var reloaded = new DefaultAccountService(new FileAccountRepository(directory.toString()), encoder);
        String hash = reloaded.find("anna").passwordHash();
        assertNotEquals("secret123", hash);
        assertTrue(encoder.matches("secret123", hash));
        assertFalse(encoder.matches("wrong", hash));
    }

    @Test
    void duplicateLoginIsRejected() {
        var accounts = new DefaultAccountService(new FileAccountRepository(directory.toString()),
                new BCryptPasswordEncoder());
        accounts.register("anna", "Анна", "secret123", Account.Role.STUDENT);
        assertThrows(IllegalArgumentException.class,
                () -> accounts.register("Anna", "Другое имя", "secret123", Account.Role.TEACHER));
    }
}
