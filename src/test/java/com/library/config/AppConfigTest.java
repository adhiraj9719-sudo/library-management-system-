package com.library.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.exception.LibraryException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AppConfigTest {

    @Test
    void aMissingFileExplainsHowToSetUpTheDatabase() {
        LibraryException e = assertThrows(LibraryException.class, () -> AppConfig.load(Path.of("no-such-file.properties")));
        assertTrue(e.getMessage().contains("db.properties.example"), e.getMessage());
        assertTrue(e.getMessage().contains("--demo"));
    }

    @Test
    void valuesAreReadFromTheFileWithSafeDefaults() throws Exception {
        Path file = Files.createTempFile("lib", ".properties");
        Files.writeString(file, "db.url=jdbc:mysql://localhost/library\ndb.user=root\ndb.password=secret\napp.loan-days=21\n");
        AppConfig c = AppConfig.load(file);
        assertEquals("jdbc:mysql://localhost/library", c.dbUrl);
        assertEquals(21, c.loanDays);
        assertEquals(5, c.maxActiveLoans);
        assertEquals(600_000, c.pbkdf2Iterations);
        assertEquals("127.0.0.1", c.webBindAddress, "the web portal listens on this machine only by default");
        assertFalse(c.demo);
        Files.delete(file);
    }

    @Test
    void aNonNumericSettingIsReportedByName() throws Exception {
        Path file = Files.createTempFile("lib", ".properties");
        Files.writeString(file, "db.url=jdbc:x\napp.loan-days=abc\n");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> AppConfig.load(file));
        assertTrue(e.getMessage().contains("app.loan-days"), e.getMessage());
        Files.delete(file);
    }

    @Test
    void demoAndTestConfigsUseAnInMemoryDatabase() {
        assertTrue(AppConfig.demo().dbUrl.startsWith("jdbc:h2:mem:"));
        assertTrue(AppConfig.demo().demo);
        assertEquals(1000, AppConfig.forTests("x").pbkdf2Iterations);
    }
}
