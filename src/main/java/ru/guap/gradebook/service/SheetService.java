package ru.guap.gradebook.service;

import java.util.List;
import java.util.Map;
import ru.guap.gradebook.model.Account;
import ru.guap.gradebook.model.Sheet;

public interface SheetService {
    int PAGE_SIZE = 5;
    List<Sheet> list(Account actor);
    Sheet open(Account actor, String id);
    default String create(Account actor, String subject, String group) {
        return create(actor, subject, group, List.of());
    }

    String create(Account actor, String subject, String group, List<String> editors);
    void edit(Account actor, String id, long version, String subject, String group, List<String> editors);
    void update(Account actor, String id, long version, int page, Map<String, String> fields);
}
