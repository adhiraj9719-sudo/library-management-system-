package com.library.dao.jdbc;

import com.library.exception.LibraryException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/** Creates the tables on first start by running db/schema.sql from the classpath. */
public final class SchemaLoader {

    private SchemaLoader() {
    }

    public static void apply(Database db) throws LibraryException {
        String script;
        try (InputStream in = SchemaLoader.class.getResourceAsStream("/db/schema.sql")) {
            if (in == null) {
                throw new LibraryException("db/schema.sql is missing from the application.");
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                script = reader.lines().filter(line -> !line.trim().startsWith("--")).collect(Collectors.joining("\n"));
            }
        } catch (IOException e) {
            throw new LibraryException("Could not read db/schema.sql", e);
        }
        try (Connection c = db.get(); Statement st = c.createStatement()) {
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    st.execute(sql.trim());
                }
            }
        } catch (SQLException e) {
            throw Database.wrap(e);
        }
    }
}
