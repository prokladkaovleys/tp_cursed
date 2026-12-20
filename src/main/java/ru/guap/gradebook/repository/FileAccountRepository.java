package ru.guap.gradebook.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import ru.guap.gradebook.model.Account;

@Repository
public class FileAccountRepository extends JsonFile<Account> implements AccountRepository {
    public FileAccountRepository(@Value("${gradebook.directory}") String directory) {
        super(directory, "users.json", Account.class);
    }
}
