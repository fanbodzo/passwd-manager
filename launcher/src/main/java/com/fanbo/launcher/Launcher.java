package com.fanbo.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/**
 * Stawia cale srodowisko po kolei: Docker -> kontenery (Postgres, RabbitMQ, MailDev) -> 4 mikroserwisy.
 * Nie wie nic o Swingu - postep zglasza przez Listener, a okno tylko go wyswietla.
 */
public class Launcher {

    public enum State { WAITING, STARTING, RUNNING, FAILED }

    public interface Listener {
        void onStep(String step, State state, String detail);
    }

    public record Service(String name, int port) {}

    // wywolywanie komend (docker ...) wydzielone, zeby w testach podmienic Dockera na atrape
    interface CommandRunner {
        Result run(Duration timeout, String... command);
    }

    public static final String STEP_DOCKER = "docker";
    public static final String STEP_CONTAINERS = "containers";

    // kolejnosc = kolejnosc wierszy w oknie, startuja i tak rownolegle
    public static final List<Service> SERVICES = List.of(
            new Service("mail-service", 8082),
            new Service("user-service", 8081),
            new Service("vault-service", 8083),
            new Service("api-gateway", 9000));

    public static final String APP_URL = "http://localhost:9000";
    public static final String MAILDEV_URL = "http://localhost:1080";

    private static final String COMPOSE_PROJECT = "passwd-manager";
    private static final Path PROGRAM_FILES = Path.of(System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files"));
    private static final Path DOCKER_DESKTOP = PROGRAM_FILES.resolve("Docker\\Docker\\Docker Desktop.exe");
    private static final Path DOCKER_CLI = PROGRAM_FILES.resolve("Docker\\Docker\\resources\\bin\\docker.exe");

    private final Path appHome;
    private final Path dataDir;
    private final Listener listener;
    private final CommandRunner commands;
    private final String docker;
    private final List<Process> processes = new CopyOnWriteArrayList<>();

    private volatile boolean stopping;
    // jesli kontenery chodzily juz przed startem (np. dev z IntelliJ), to przy zamknieciu ich nie ruszamy
    private volatile boolean stopContainersOnExit;

    public Launcher(Path appHome, Path dataDir, Listener listener) {
        this(appHome, dataDir, listener, Launcher::execute);
    }

    Launcher(Path appHome, Path dataDir, Listener listener, CommandRunner commands) {
        this.appHome = appHome;
        this.dataDir = dataDir;
        this.listener = listener;
        this.commands = commands;
        // Docker Desktop nie zawsze jest w PATH zaraz po instalacji
        this.docker = Files.isRegularFile(DOCKER_CLI) ? DOCKER_CLI.toString() : "docker";
    }

    public Path logsDir() {
        return dataDir.resolve("logs");
    }

    public void start() throws LauncherException {
        ensureSecrets();
        startDocker();
        startContainers();
        startServices();
    }

    public void stop() {
        stopping = true;
        for (Process process : processes) {
            process.destroy();
        }
        for (Process process : processes) {
            try {
                if (!process.waitFor(10, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        processes.clear();

        if (stopContainersOnExit) {
            commands.run(Duration.ofMinutes(1), docker, "compose", "-f", composeFile().toString(), "-p", COMPOSE_PROJECT, "stop");
        }
    }

    // ---------- sekrety ----------

    // jwt.secret i klucz AES nie siedza w repo - generujemy je raz i trzymamy w katalogu domowym,
    // serwisy wczytuja ten plik przez spring.config.import
    void ensureSecrets() throws LauncherException {
        Path file = dataDir.resolve("secrets.properties");
        try {
            Files.createDirectories(logsDir());
            if (Files.exists(file)) {
                return;
            }
            SecureRandom random = new SecureRandom();
            byte[] jwtSecret = new byte[48];
            byte[] aesKey = new byte[32];
            random.nextBytes(jwtSecret);
            random.nextBytes(aesKey);

            Files.writeString(file, """
                    # wygenerowane automatycznie przy pierwszym uruchomieniu - nie commitowac
                    # zmiana vault.encryption.key = brak mozliwosci odszyfrowania zapisanych hasel
                    jwt.secret=%s
                    vault.encryption.key=%s
                    """.formatted(Base64.getEncoder().encodeToString(jwtSecret),
                    Base64.getEncoder().encodeToString(aesKey)));

            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            }
        } catch (IOException e) {
            throw new LauncherException("Nie udało się zapisać " + file + ": " + e.getMessage());
        }
    }

    // ---------- docker ----------

    void startDocker() throws LauncherException {
        listener.onStep(STEP_DOCKER, State.STARTING, "Sprawdzanie…");
        if (dockerRunning()) {
            listener.onStep(STEP_DOCKER, State.RUNNING, "Działa");
            return;
        }
        listener.onStep(STEP_DOCKER, State.STARTING, "Uruchamianie Docker Desktop…");
        // nowsze wersje maja "docker desktop start" (dziala tez gdy okno Dockera jest otwarte, a silnik zatrzymany),
        // starsze trzeba odpalic przez exe
        if (!commands.run(Duration.ofMinutes(3), docker, "desktop", "start").ok()) {
            if (!Files.isRegularFile(DOCKER_DESKTOP)) {
                throw fail(STEP_DOCKER, "Docker nie działa, a nie znaleziono Docker Desktop. Zainstaluj go z docker.com i spróbuj ponownie.");
            }
            try {
                new ProcessBuilder(DOCKER_DESKTOP.toString()).start();
            } catch (IOException e) {
                throw fail(STEP_DOCKER, "Nie udało się uruchomić Docker Desktop: " + e.getMessage());
            }
        }
        if (!waitUntil(Duration.ofMinutes(3), this::dockerRunning)) {
            //znany problem Docker Desktop na Windowsie: po wylaczeniu komputera z dzialajacym Dockerem zostaja
            //zablokowane pliki gniazd i Docker nie wstaje; "Zamknij" przy szybkim uruchamianiu tego nie czysci
            throw fail(STEP_DOCKER, "Docker nie wystartował w ciągu 3 minut. Jeśli Docker Desktop pokazuje błąd, "
                    + "zamknij go i wybierz w Windowsie „Uruchom ponownie” (nie „Zamknij”).");
        }
        listener.onStep(STEP_DOCKER, State.RUNNING, "Działa");
    }

    private boolean dockerRunning() {
        return commands.run(Duration.ofSeconds(20), docker, "info").ok();
    }

    private Path composeFile() {
        return appHome.resolve("docker").resolve("docker-compose.yml");
    }

    void startContainers() throws LauncherException {
        Path compose = composeFile();
        if (!Files.isRegularFile(compose)) {
            throw fail(STEP_CONTAINERS, "Brak pliku " + compose);
        }

        Result running = commands.run(Duration.ofSeconds(20), docker, "inspect", "-f", "{{.State.Running}}", "passwd-postgres");
        stopContainersOnExit = !(running.ok() && running.output().trim().equals("true"));

        listener.onStep(STEP_CONTAINERS, State.STARTING, "docker compose up (za pierwszym razem pobiera obrazy)…");
        Result up = commands.run(Duration.ofMinutes(15), docker, "compose", "-f", compose.toString(), "-p", COMPOSE_PROJECT, "up", "-d");
        if (!up.ok()) {
            throw fail(STEP_CONTAINERS, "docker compose up nie powiódł się: " + lastLine(up.output()));
        }

        listener.onStep(STEP_CONTAINERS, State.STARTING, "Czekam na PostgreSQL…");
        // pg_isready po TCP, bo w trakcie inicjalizacji bazy Postgres slucha tylko na sockecie unixowym
        if (!waitUntil(Duration.ofMinutes(2), () -> commands.run(Duration.ofSeconds(10), docker, "exec", "passwd-postgres",
                "pg_isready", "-h", "127.0.0.1", "-U", "fanbo").ok())) {
            throw fail(STEP_CONTAINERS, "PostgreSQL nie odpowiada.");
        }

        listener.onStep(STEP_CONTAINERS, State.STARTING, "Czekam na RabbitMQ…");
        if (!waitUntil(Duration.ofMinutes(2), () -> commands.run(Duration.ofSeconds(20), docker, "exec", "passwd-rabbitmq",
                "rabbitmq-diagnostics", "-q", "ping").ok())) {
            throw fail(STEP_CONTAINERS, "RabbitMQ nie odpowiada.");
        }
        listener.onStep(STEP_CONTAINERS, State.RUNNING, "PostgreSQL, RabbitMQ, MailDev");
    }

    // ---------- mikroserwisy ----------

    private void startServices() throws LauncherException {
        ExecutorService pool = Executors.newFixedThreadPool(SERVICES.size());
        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (Service service : SERVICES) {
                futures.add(pool.submit(() -> {
                    startService(service);
                    return null;
                }));
            }
            for (Future<Void> future : futures) {
                future.get();
            }
        } catch (ExecutionException e) {
            if (e.getCause() instanceof LauncherException launcherException) {
                throw launcherException;
            }
            throw new LauncherException(e.getCause().getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LauncherException("Przerwano uruchamianie.");
        } finally {
            pool.shutdownNow();
        }
    }

    private void startService(Service service) throws LauncherException, IOException, InterruptedException {
        String name = service.name();
        if (portOpen(service.port())) {
            listener.onStep(name, State.RUNNING, "Działał już wcześniej (port " + service.port() + ")");
            return;
        }

        Path jar = appHome.resolve("services").resolve(name + ".jar");
        if (!Files.isRegularFile(jar)) {
            throw fail(name, "Brak pliku " + jar);
        }

        listener.onStep(name, State.STARTING, "Uruchamianie…");
        Path log = logsDir().resolve(name + ".log");
        Process process = new ProcessBuilder(javaExecutable(), "-Xmx384m", "-XX:TieredStopAtLevel=1", "-jar", jar.toString())
                .directory(dataDir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        processes.add(process);
        if (stopping) {
            process.destroy();
            return;
        }

        long deadline = System.nanoTime() + Duration.ofMinutes(3).toNanos();
        while (!portOpen(service.port())) {
            if (!process.isAlive()) {
                throw fail(name, "Serwis się wyłączył — szczegóły w logs\\" + name + ".log");
            }
            if (System.nanoTime() > deadline) {
                throw fail(name, "Nie wystartował w ciągu 3 minut — zobacz logs\\" + name + ".log");
            }
            Thread.sleep(500);
        }
        listener.onStep(name, State.RUNNING, "Działa (port " + service.port() + ")");
    }

    // serwisy odpalamy na tym samym JRE, ktore jpackage dolaczyl do launchera
    private static String javaExecutable() {
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        for (String candidate : List.of("javaw.exe", "java.exe", "java")) {
            if (Files.isRegularFile(bin.resolve(candidate))) {
                return bin.resolve(candidate).toString();
            }
        }
        return "java";
    }

    // ---------- pomocnicze ----------

    private LauncherException fail(String step, String message) {
        listener.onStep(step, State.FAILED, message);
        return new LauncherException(message);
    }

    private boolean waitUntil(Duration timeout, BooleanSupplier condition) throws LauncherException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (stopping) {
                throw new LauncherException("Przerwano uruchamianie.");
            }
            if (condition.getAsBoolean()) {
                return true;
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LauncherException("Przerwano uruchamianie.");
            }
        }
        return false;
    }

    static boolean portOpen(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", port), 300);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    record Result(int exitCode, String output) {
        boolean ok() {
            return exitCode == 0;
        }
    }

    private static Result execute(Duration timeout, String... command) {
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            // wyjscie czytane w tle, inaczej pelny bufor potrafi zablokowac proces
            CompletableFuture<String> output = CompletableFuture.supplyAsync(() -> {
                try (InputStream in = process.getInputStream()) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    return "";
                }
            });
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                return new Result(-1, "timeout");
            }
            return new Result(process.exitValue(), output.get(5, TimeUnit.SECONDS));
        } catch (IOException | ExecutionException | TimeoutException e) {
            return new Result(-1, String.valueOf(e.getMessage()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-1, "interrupted");
        }
    }

    private static String lastLine(String text) {
        String[] lines = text.strip().split("\\R");
        return lines.length == 0 ? "" : lines[lines.length - 1];
    }
}
