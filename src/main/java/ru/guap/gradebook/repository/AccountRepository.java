package ru.guap.gradebook.repository;

import ru.guap.gradebook.model.Account;
import java.util.List;

public interface AccountRepository {
    List<Account> read();
    void write(List<Account> values);
}
