# FinTrack

Projekt pracy inżynierskiej: symulowane przelewy między kontami w Spring Boot.

## Uruchomienie z Docker Compose

Uruchom Docker Desktop w trybie kontenerów Linux. W katalogu głównym projektu:
```powershell
docker compose up --build -d --wait
docker compose ps
```

Otwórz **http://127.0.0.1:8088**. Przycisk **Demo nadawca** wypełnia
dane logowania. React i API są dostępne pod tym samym adresem; w Postmanie
ustaw `baseUrl` na `http://127.0.0.1:8088`. Przy pierwszym uruchomieniu
Docker musi pobrać obrazy i zależności.

- `FINTRACK_WEB_PORT` pozwala zmienić port 8088. Aplikacja jest wystawiona tylko lokalnie.
- PostgreSQL nie publikuje portu na hoście. Używa osobnego wolumenu i nie
  łączy się z bazą uruchomioną poza Compose.
- `docker compose down` zatrzymuje zestaw, **nie usuwając danych**. Aby
  zachować salda, nie dodawaj opcji `--volumes`.
- Domyślne hasło bazy i konta użytkowników to dane demo. Nie udostępniaj
  tej konfiguracji w internecie. Po restarcie backendu trzeba zalogować
  się ponownie, jeśli nie ustawiono stałego `FINTRACK_JWT_SECRET`.
  Jeśli zmieniasz hasło bazy, pamiętaj, że zmienne obrazu PostgreSQL inicjalizują
  hasło tylko przy tworzeniu nowego wolumenu.

## Uruchomienie lokalnego demo w IntelliJ IDEA

1. Otwórz `pom.xml` jako projekt Maven (Java 17) i przygotuj bazę PostgreSQL według kroków poniżej.
2. Uruchom klasę `pl.engineering.Main` z argumentem programu `--spring.profiles.active=demo`.
3. API jest dostępne lokalnie pod `http://127.0.0.1:8080`. Profil `demo` tworzy dane przykładowe w oddzielnej bazie, bez zerowania sald przy restarcie.

| Metoda | Ścieżka |
| --- | --- |
| POST | `/api/v1/auth/register` |
| POST | `/api/v1/auth/login` |
| POST | `/api/v1/accounts` |
| GET | `/api/v1/accounts` |
| GET | `/api/v1/accounts/DEMO-001` |
| GET | `/api/v1/accounts/DEMO-001/ledger` |
| POST | `/api/v1/transactions/quote` |
| POST | `/api/v1/transactions` |
| GET | `/api/v1/transactions/history` |

Demo ma dwa fikcyjne loginy:
`sender@fintrack.test` i `recipient@fintrack.test`. Hasło obu to `FinTrackDemo123!`.
Każdy widzi tylko swoje konta i przelewy, w których uczestniczy. Odczyt cudzego
konta albo próba przelewu z niego zwraca 404.

Wyślij `email` i `password` jako JSON do `POST /api/v1/auth/login`. Używaj zwróconego
`accessToken` w nagłówku `Authorization: Bearer <token>`. Token wygasa po 15 minutach.
Rejestracja i logowanie to jedyne publiczne endpointy API.

Nowego użytkownika zarejestrujesz przez `POST /api/v1/auth/register` z polami
`name`, `surname`, `email` i `password` (minimum 12 znaków). Następnie możesz
utworzyć jego konto z saldem 0 przez `POST /api/v1/accounts` (np. JSON: `{"currency":"USD"}`).
Dostępne waluty to PLN, EUR, USD, GBP i CHF. Bez pola `currency` nowe konto ma walutę PLN.

Przykładowy JSON do przelewu jako `sender@fintrack.test` (`Content-Type: application/json`):

```json
{
  "senderAccountNumber": "DEMO-001",
  "recipientAccountNumber": "DEMO-002",
  "amount": 250.00
}
```

Po przelewie 250 początkowe salda 1000 i 200 zmienią się na 750 i 450.
Dziennik pokaże zapis `DEBIT` u nadawcy i `CREDIT` u odbiorcy, oba po 250 i z tym samym ID przelewu.
Nieprawidłowa kwota lub to samo konto: 400. Brak konta: 404. Brak środków: 409.

Na ekranie logowania i w panelu jest ustawienie **Motyw**: systemowy, jasny albo ciemny. Wybór jest zapisywany w danej przeglądarce.

## Przewalutowanie i kursy NBP

W profilu demo `DEMO-001` to konto nadawcy w PLN; odbiorca ma m.in.
`DEMO-EUR`, `DEMO-USD`, `DEMO-GBP` i `DEMO-CHF`. W React wybierz **Podgląd przelewu**,
aby zobaczyć kwotę uznania, numer tabeli i datę kursu. Następnie zatwierdź.
Między kontami w tej samej walucie kurs nie jest potrzebny.

W API wywołaj `POST /api/v1/transactions/quote` z numerami kont i kwotą.
Przy przelewie między różnymi walutami przekaż zwrócone `rateTableNumber`
w `POST /api/v1/transactions`. Jeżeli od podglądu zapisano nowszy kurs, API
zwróci 409 i poprosi o nowy podgląd. Ponowienie już wykonanego żądania
z tym samym kluczem zwraca oryginalny przelew i kurs. Gdy przeglądarka
nie może potwierdzić wyniku, użyj **Ponów ten sam przelew**. FinTrack w tej
karcie zachowa dane dyspozycji i klucz. Po zamknięciu lub odświeżeniu
karty najpierw sprawdź historię, zanim ponownie zlecisz operację.
Kod `EXCHANGE_RATE_UNAVAILABLE` oznacza odmowę wyceny lub zapisu z powodu
braku kursu. Jeśli wcześniej nie było niepotwierdzonego zapisu, formularz
odblokuje pola i poprosi o nowy podgląd. Przelew w tej samej walucie
nie wymaga kursu NBP.

Backend pobiera kursy EUR, USD, GBP i CHF z jednej [tabeli A NBP](https://api.nbp.pl/),
zapisuje tabelę w PostgreSQL i odświeża ją co godzinę. Nie odpytuje NBP
w trakcie księgowania. W razie problemu może użyć ostatniej tabeli nie starszej
niż 7 dni; bez niej lub gdy brakuje kursu jednej z walut, podgląd zwraca 503. Kurs jest średnim kursem
referencyjnym, nie ofertą banku. Symulator nie nalicza prowizji.

## Ponawianie żądania przelewu

Wyślij np. nagłówek `Idempotency-Key: demo-transfer-001`. Pierwszy zapis zwraca
201, a ponowienie z tym samym kluczem, kontami i kwotą zwraca 200 i ten sam ID
bez ponownej zmiany sald. Użycie klucza z innymi danymi przelewu zwraca 409.
Klucz jest opcjonalny dla zgodności z wcześniejszym API i jest unikalny w obrębie
konta nadawcy. Bez klucza każde żądanie zleca nowy przelew.

## PostgreSQL bez Dockera

Zainstaluj lokalny [PostgreSQL](https://www.postgresql.org/download/) i w
`psql` jako administrator utwórz użytkownika aplikacji i dwie osobne bazy:

```sql
CREATE ROLE fintrack LOGIN;
CREATE DATABASE fintrack OWNER fintrack;
CREATE DATABASE fintrack_demo OWNER fintrack;
```

Ustaw hasło interaktywnie poleceniem `\password fintrack`, a w konfiguracji
uruchomieniowej IntelliJ ustaw `FINTRACK_DB_PASSWORD`. Dla profilu `postgres`
ustaw też `FINTRACK_JWT_SECRET`: losowy klucz o co najmniej 32 bajtach w Base64.
Profil demo może sam wygenerować tymczasowy klucz, który wygasa przy restarcie.
Zmienne
`FINTRACK_DB_USER` i `FINTRACK_DB_URL` są potrzebne tylko wtedy, gdy zmieniasz
domyślnego użytkownika `fintrack` lub adres bazy. Nie zapisuj hasła w repozytorium.

Profil `postgres` używa bazy `fintrack` bez danych przykładowych, a profil
`demo` używa `fintrack_demo`. Z terminala uruchom np.
`mvn spring-boot:run "-Dspring-boot.run.profiles=demo"`. Schemat tworzy
`src/main/resources/db/postgres-schema.sql`; skrypt `postgres-fx.sql` dopisuje
pola walutowe bez usuwania danych. Dotychczasowe konta i wpisy zachowują kwoty w PLN.
Hibernate weryfikuje wynikowy schemat.

Jeśli chcesz tylko obejrzeć demo lub uruchomić Postmana, możesz uruchomić
tymczasowy lokalny PostgreSQL z testowym launcherem, bez instalowania serwera:

```powershell
mvn test-compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=pl.engineering.DemoServer" "-Dexec.classpathScope=test"
```

## Postman

Zaimportuj `postman/FinTrack-demo.postman_collection.json` do Postmana i uruchom
kolekcję od początku na nowej bazie demonstracyjnej (np. po ponownym uruchomieniu testowego launchera). Sprawdza ona salda,
utworzenie przelewu, jego ponowienie, konflikt klucza i historię.

Kolekcja `postman/FinTrack-waluty.postman_collection.json` sprawdza podgląd,
przelew PLN → EUR i ponowienie z tym samym kluczem. Wymaga dostępnej tabeli NBP.

Kolekcję v2.1 możesz również sprawdzić lokalnie przez Newman:
`npx --yes newman@6.2.3 run postman/FinTrack-demo.postman_collection.json`.

## Frontend React

Po uruchomieniu backendu na porcie 8080 otwórz drugi terminal:
```powershell
cd frontend
npm ci
npm run dev
```
Wejdź na `http://127.0.0.1:5173`. Vite przekazuje `/api` do lokalnego Spring Boota.
Dla innego portu backendu ustaw `FINTRACK_API_ORIGIN`, np. `http://127.0.0.1:8081`.
Frontend przechowuje token tylko w pamięci, więc odświeżenie strony wymaga
ponownego zalogowania. W profilu `demo` przyciski na ekranie logowania uzupełniają
dane testowe. Profil produkcyjny nie jest tu wdrażany.

`npm test` testuje format kwot, `npm run build` tworzy build w `frontend/dist`.
Test przeglądarkowy: uruchom świeżą bazę demo, wykonaj `npm run build`,
`npx playwright install chromium` i `npm run e2e`. Ustaw `FINTRACK_TEST_FX=true`,
aby dołączyć scenariusz walutowy. Wymaga on wczytanej tabeli NBP.

## Materiały do pracy inżynierskiej

- [Architektura i decyzje](docs/implementation.md)
- [Scenariusz demonstracji i kryteria akceptacji](docs/defense-demo.md)

## Testy

`mvn test` uruchamia tymczasowy natywny serwer PostgreSQL bez Dockera. Sprawdza poprawny przelew i historię, odrzucanie niepoprawnych żądań,
wycofanie zmian przy błędzie zapisu historii oraz jednoczesne przelewy z tego samego konta.

Demo używa fikcyjnych danych i jest dostępne wyłącznie lokalnie. Przesyłanie hasła lub JWT
przez zwykły HTTP służy wyłącznie do lokalnego demo; w sieci wymagane jest TLS. Nie używaj
wersji demonstracyjnej do prawdziwych rozliczeń.
