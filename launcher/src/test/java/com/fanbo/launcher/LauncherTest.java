package com.fanbo.launcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Reader;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class LauncherTest {

    @TempDir
    Path dataDir;

    private Launcher launcher() {
        return new Launcher(dataDir, dataDir, (step, state, detail) -> { });
    }

    @Test
    void ensureSecrets_shouldGenerateJwtSecretAndAes256Key() throws Exception {
        launcher().ensureSecrets();

        Properties secrets = readSecrets();
        //HS256/HS384 w jjwt wymaga min. 32 bajtow, dajemy 48
        assertThat(Base64.getDecoder().decode(secrets.getProperty("jwt.secret"))).hasSize(48);
        //AES-256 = klucz 32 bajty
        assertThat(Base64.getDecoder().decode(secrets.getProperty("vault.encryption.key"))).hasSize(32);
        assertThat(Files.isDirectory(dataDir.resolve("logs"))).isTrue();
    }

    @Test
    void ensureSecrets_shouldNotOverwriteExistingFile() throws Exception {
        //nadpisanie klucza AES = utrata dostepu do wszystkich zapisanych hasel
        launcher().ensureSecrets();
        String first = Files.readString(dataDir.resolve("secrets.properties"));

        launcher().ensureSecrets();

        assertThat(Files.readString(dataDir.resolve("secrets.properties"))).isEqualTo(first);
    }

    @Test
    void ensureSecrets_shouldGenerateDifferentKeysForDifferentInstallations(@TempDir Path otherDir) throws Exception {
        launcher().ensureSecrets();
        new Launcher(otherDir, otherDir, (step, state, detail) -> { }).ensureSecrets();

        assertThat(Files.readString(otherDir.resolve("secrets.properties")))
                .isNotEqualTo(Files.readString(dataDir.resolve("secrets.properties")));
    }

    @Test
    void portOpen_shouldDetectListeningPort() throws IOException {
        int port;
        try (ServerSocket server = new ServerSocket(0)) {
            port = server.getLocalPort();
            assertThat(Launcher.portOpen(port)).isTrue();
        }
        assertThat(Launcher.portOpen(port)).isFalse();
    }

    @Test
    void services_shouldHaveUniquePorts_matchingGatewayRoutes() {
        assertThat(Launcher.SERVICES).extracting(Launcher.Service::port).doesNotHaveDuplicates()
                .containsExactlyInAnyOrder(8081, 8082, 8083, 9000);
    }

    private Properties readSecrets() throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(dataDir.resolve("secrets.properties"))) {
            properties.load(reader);
        }
        return properties;
    }
}
