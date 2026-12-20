package ru.guap.gradebook.service;

import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.repository.AccountRepository;

@Service
public class DefaultAccountService implements AccountService {
    private final AccountRepository repository;
    private final PasswordEncoder encoder;

    public DefaultAccountService(AccountRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    public Account find(String login) {
        return repository.read().stream().filter(a -> a.login().equals(login))
                .findFirst().orElseThrow(() -> new UsernameNotFoundException("Логин не найден"));
    }

    public List<Account> students() {
        return repository.read().stream().filter(a -> !a.isTeacher()).toList();
    }

    public List<Account> teachers() {
        return repository.read().stream().filter(Account::isTeacher).toList();
    }

    public UserDetails loadUserByUsername(String login) {
        Account account = find(login);
        return User.withUsername(login).password(account.passwordHash())
                .roles(account.role().name()).build();
    }

    public synchronized void register(String login, String name, String password, Account.Role role) {
        if (!login.matches("[a-zA-Z0-9._-]{3,32}")) {
            throw new IllegalArgumentException("Логин от 3 до 32 символов. Используйте латиницу, цифры, точку, дефис или подчёркивание.");
        }
        if (name.isBlank() || name.length() > 80 || password.isBlank() || password.length() < 6
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Укажите имя до 80 символов и пароль от 6 символов до 72 байт.");
        }
        List<Account> users = repository.read();
        if (users.stream().anyMatch(a -> a.login().equalsIgnoreCase(login))) {
            throw new IllegalArgumentException("Этот логин уже занят.");
        }
        users.add(new Account(login, name.strip(), encoder.encode(password), role));
        repository.write(users);
    }
}
