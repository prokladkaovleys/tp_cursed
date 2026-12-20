package ru.guap.gradebook.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

abstract class JsonFile<T> {
    private final Path path;
    private final Class<T> type;
    private final ObjectMapper mapper = new ObjectMapper();

    JsonFile(String directory, String file, Class<T> type) {
        this.path = Path.of(directory, file);
        this.type = type;
    }

    public List<T> read() {
        if (Files.notExists(path)) {
            return new ArrayList<>();
        }
        try {
            return mapper.readValue(path.toFile(),
                    mapper.getTypeFactory().constructCollectionType(ArrayList.class, type));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void write(List<T> values) {
        try {
            Files.createDirectories(path.getParent());
            Path temp = Files.createTempFile(path.getParent(), "update-", ".tmp");
            try {
                mapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), values);
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
