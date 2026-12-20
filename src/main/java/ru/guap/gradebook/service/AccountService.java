package ru.guap.gradebook.service;

import org.springframework.security.core.userdetails.UserDetailsService;
import ru.guap.gradebook.model.Account;
import java.util.List;

public interface AccountService extends UserDetailsService {
    Account find(String login);
    List<Account> students();
    List<Account> teachers();
    void register(String login, String name, String password, Account.Role role);
}
