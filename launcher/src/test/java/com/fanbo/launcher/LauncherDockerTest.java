package com.fanbo.launcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

//kolejnosc krokow launchera z atrapa Dockera zamiast prawdziwych komend
class LauncherDockerTest {

    @TempDir
    Path appHome;

    private final List<String> executed = new CopyOnWriteArrayList<>();
    private final List<String> events = new CopyOnWriteArrayList<>();
    // komenda (bez sciezki do docker.exe) -> kolejne odpowiedzi; ostatnia zostaje na stale
    private final Map<String, Deque<Launcher.Result>> responses = new HashMap<>();

    private Launcher launcher;

    @BeforeEach
    void setUp() {
        launcher = new Launcher(appHome, appHome, (step, state, detail) -> events.add(step + ":" + state), this::fakeDocker);
    }

    //DOCKER

    @Test
    void startDocker_shouldNotStartDockerDesktop_whenEngineIsRunning() throws Exception {
        respond("info", ok(""));

        launcher.startDocker();

        assertThat(executed).doesNotContain("desktop start");
        assertThat(events).last().isEqualTo("docker:RUNNING");
    }

    @Test
    void startDocker_shouldStartDockerDesktop_whenEngineIsStopped() throws Exception {
        respond("info", fail("Cannot connect to the Docker daemon"), ok(""));
        respond("desktop start", ok(""));

        launcher.startDocker();

        assertThat(executed).containsSubsequence("info", "desktop start", "info");
        assertThat(events).last().isEqualTo("docker:RUNNING");
    }

    //KONTENERY

    @Test
    void startContainers_shouldFail_whenComposeFileIsMissing() {
        assertThatThrownBy(() -> launcher.startContainers())
                .isInstanceOf(LauncherException.class)
                .hasMessageContaining("docker-compose.yml");
        assertThat(events).containsExactly("containers:FAILED");
    }

    @Test
    void startContainers_shouldShowLastLineOfComposeError() throws Exception {
        createComposeFile();
        respond("inspect", ok("false"));
        respond("compose up", fail("Pulling postgres...\nError: port 5433 is already allocated"));

        assertThatThrownBy(() -> launcher.startContainers())
                .isInstanceOf(LauncherException.class)
                .hasMessageContaining("port 5433 is already allocated");
    }

    @Test
    void startContainers_shouldWaitForPostgresAndRabbit_thenStopContainersOnExit() throws Exception {
        createComposeFile();
        respond("inspect", ok("false"));
        respond("compose up", ok(""));
        respond("exec pg_isready", ok("accepting connections"));
        respond("exec rabbitmq-diagnostics", ok(""));
        respond("compose stop", ok(""));

        launcher.startContainers();
        launcher.stop();

        assertThat(executed).containsSubsequence("compose up", "exec pg_isready", "exec rabbitmq-diagnostics", "compose stop");
        assertThat(events).last().isEqualTo("containers:RUNNING");
    }

    @Test
    void stop_shouldLeaveContainersRunning_whenTheyWereStartedBeforeLauncher() throws Exception {
        //np. kontenery postawione recznie do pracy z IntelliJ - zamkniecie launchera ich nie rusza
        createComposeFile();
        respond("inspect", ok("true\n"));
        respond("compose up", ok(""));
        respond("exec pg_isready", ok(""));
        respond("exec rabbitmq-diagnostics", ok(""));

        launcher.startContainers();
        launcher.stop();

        assertThat(executed).doesNotContain("compose stop");
    }

    //POMOCNICZE

    private void createComposeFile() throws Exception {
        Files.createDirectories(appHome.resolve("docker"));
        Files.writeString(appHome.resolve("docker").resolve("docker-compose.yml"), "services: {}");
    }

    private void respond(String command, Launcher.Result... results) {
        responses.put(command, new ArrayDeque<>(List.of(results)));
    }

    // "docker compose -f x.yml -p passwd-manager up -d" -> klucz "compose up" itd.
    private Launcher.Result fakeDocker(Duration timeout, String... command) {
        List<String> args = List.of(command).subList(1, command.length);
        String key = switch (args.getFirst()) {
            case "compose" -> "compose " + (args.contains("up") ? "up" : args.getLast());
            case "exec" -> "exec " + args.get(2);
            case "desktop" -> "desktop " + args.get(1);
            default -> args.getFirst();
        };
        executed.add(key);
        Deque<Launcher.Result> queue = responses.get(key);
        if (queue == null) {
            return fail("nieoczekiwana komenda: " + key);
        }
        return queue.size() > 1 ? queue.poll() : queue.peek();
    }

    private static Launcher.Result ok(String output) {
        return new Launcher.Result(0, output);
    }

    private static Launcher.Result fail(String output) {
        return new Launcher.Result(1, output);
    }
}
