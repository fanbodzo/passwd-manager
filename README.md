# passwd-manager

Menedżer haseł w architekturze mikroserwisów (Spring Boot 4, Spring Cloud Gateway, RabbitMQ, PostgreSQL). Frontend to prosty interfejs w React do obsługi API.

| Moduł | Port | Rola |
|---|---|---|
| `api-gateway` | 9000 | jedyny punkt wejścia; serwuje też zbudowany frontend |
| `user-service` | 8081 | rejestracja, logowanie, JWT |
| `mail-service` | 8082 | kody OTP (RabbitMQ → e-mail przez MailDev) |
| `vault-service` | 8083 | sejf: hasła szyfrowane AES-256-GCM, tagi |
| `launcher` | — | okno desktopowe, które stawia całość jednym kliknięciem |

Infrastruktura z `docker-compose.yml`: PostgreSQL (port hosta **5433**, żeby nie kolidować z lokalnie zainstalowanym Postgresem), RabbitMQ (5672), MailDev (SMTP 1025, skrzynka http://localhost:1080).

## Uruchamianie jako .exe

Wymagany jest tylko **Docker Desktop**. Java i Node nie są potrzebne, bo JRE jest dołączone do aplikacji.

1. Uruchom `dist\PasswdManager\PasswdManager.exe`.
2. Launcher sam uruchomi Dockera, kontenery i 4 serwisy, a potem otworzy http://localhost:9000.
3. Kod OTP do logowania znajdziesz pod przyciskiem **Skrzynka OTP** (MailDev).
4. Zamknięcie okna launchera zatrzymuje serwisy i kontenery. Dane zostają w wolumenie Dockera.

Logi serwisów zapisują się w `%USERPROFILE%\.passwd-manager\logs`.

Cały folder `dist\PasswdManager` można skopiować na inny komputer, np. na pendrive.

**Docker Desktop nie wstaje** (błąd typu `dockerInference: The file cannot be accessed by the system`): to znany problem Dockera na Windowsie. Pojawia się, gdy komputer zostanie wyłączony z działającym Dockerem. Wybierz w Windowsie **„Uruchom ponownie”**. Zwykłe „Zamknij” nie pomoże, bo przy szybkim uruchamianiu Windows nie czyści tego stanu. Przed obroną najlepiej zrobić restart i dopiero potem odpalić aplikację.

## Budowanie .exe

Wymagania: JDK 21+ (z `jpackage`) oraz Node.js.

```
powershell -ExecutionPolicy Bypass -File build-exe.ps1
```

Skrypt buduje frontend (`vite build` → `api-gateway/src/main/resources/static`), potem wszystkie jary przez `mvnw`, a na końcu pakuje je przez `jpackage` do `dist\PasswdManager`. Zbudowany frontend, podobnie jak `target/`, nie trafia do gita.

## Uruchamianie w trybie deweloperskim

```
docker compose -p passwd-manager up -d
```

Następnie odpal 4 aplikacje Spring Boot z IntelliJ, a frontend przez `npm run dev` w `frontend/` (port 3000, proxy `/api` → 9000).

## Testy i pokrycie kodu

JUnit 5, Mockito, MockMvc i raport JaCoCo. Uruchamianie z głównego folderu:

```
user-service\mvnw.cmd -f pom.xml verify
```

Można też w IntelliJ: panel Maven → `passwd-manager` → `verify`.

- Raport zbiorczy: `coverage/target/site/jacoco-aggregate/index.html`.
- Raporty modułów: `<moduł>/target/site/jacoco/index.html`.
- Domyślnie lecą testy jednostkowe, które nie potrzebują Dockera. Testy `contextLoads` stawiają cały kontekst Springa z bazą i RabbitMQ, więc uruchamiasz je osobno z `-Pintegration` (przy działającym `docker compose`).
- Z pokrycia wyłączone są klasy `main` (`*Application`), `KeyGen` i okno Swinga launchera, bo nie da się ich sensownie testować jednostkowo. Wyłączony jest też kod generowany przez Lomboka (`lombok.config`).

## Blokada sejfu

- Po 5 minutach bezczynności (licznik widać u góry) albo po kliknięciu „Zablokuj” sejf się blokuje. Odszyfrowane hasła są wtedy usuwane z pamięci przeglądarki.
- Odblokowanie wymaga samego hasła głównego, bez nowego kodu OTP. Sprawdza je backend: `POST /api/auth/unlock` z tokenem JWT.
- Skopiowane hasło znika ze schowka po 30 sekundach.

## Ochrona logowania

- Po 3 błędnych kodach OTP konto jest blokowane na 5 minut (HTTP 429). W tym czasie nie da się też poprosić o nowy kod, więc blokady nie da się obejść.
- Awaria mail-service nie liczy się jako błędna próba.

## Szyfrowanie haseł

AES-256-GCM, czyli szyfrowanie uwierzytelnione: losowe 12-bajtowe IV dla każdego hasła i 128-bitowy znacznik. Zmiana szyfrogramu w bazie albo zły klucz kończy się błędem, a nie przypadkowymi danymi. Wpisy zaszyfrowane wcześniej przez AES-CBC nie są obsługiwane, bo przy przejściu na GCM tabela `vault` została wyczyszczona.

## Sekrety

`jwt.secret` i klucz AES (`vault.encryption.key`) **nie są w repozytorium**. Launcher generuje je przy pierwszym uruchomieniu do `~/.passwd-manager/secrets.properties`, a serwisy wczytują ten plik przez `spring.config.import`. Przy uruchamianiu z IntelliJ korzystają z tego samego pliku.

Zmiana lub utrata `vault.encryption.key` oznacza, że zapisanych haseł nie da się już odszyfrować.
