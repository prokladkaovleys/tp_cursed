package ru.guap.gradebook.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import ru.guap.gradebook.model.Sheet;

@Repository
public class FileSheetRepository extends JsonFile<Sheet> implements SheetRepository {
    public FileSheetRepository(@Value("${gradebook.directory}") String directory) {
        super(directory, "gradebooks.json", Sheet.class);
    }
}
