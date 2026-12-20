package ru.guap.gradebook.repository;

import ru.guap.gradebook.model.Sheet;
import java.util.List;

public interface SheetRepository {
    List<Sheet> read();
    void write(List<Sheet> values);
}
