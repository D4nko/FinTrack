# FinTrack: opis implementacji

## Cel i zakres

FinTrack symuluje przelewy wewnętrzne między kontami w walutach PLN, EUR, USD, GBP i CHF. Backend udostępnia rejestrację, logowanie, tworzenie i odczyt własnych kont, przelewy, historię oraz dziennik obciążeń i uznań. Nie łączy się z bankiem. Środki demonstracyjne pochodzą z danych startowych profilu demo; konta otwarte przez użytkownika startują od zera.

## Architektura

Monolit Java 17 / Spring Boot z trzema warstwami: kontroler REST, serwis transakcyjny i repozytorium Spring Data JPA. Kontroler przyjmuje dane żądania i zwraca DTO. Serwis sprawdza reguły biznesowe i dostęp do kont, a repozytorium komunikuje się z bazą. Spring Security weryfikuje podpis JWT (HS256), termin ważności, wystawcę i odbiorcę tokenu w każdym chronionym żądaniu. Hasła przechowujemy jako skróty BCrypt. Tokeny są ważne 15 minut, nie zawierają hasła i nie wymagają sesji serwera. Konta i historię filtruje serwer na podstawie uwierzytelnionego użytkownika.

```mermaid
erDiagram
    USERS ||--o{ ACCOUNT : owns
    USERS ||--o{ TRANSFER : initiates
    ACCOUNT ||--o{ TRANSFER : sends
    ACCOUNT ||--o{ TRANSFER : receives
    NBP_RATE_TABLE o|--o{ TRANSFER : prices
    TRANSFER ||--o{ LEDGER_ENTRY : records
    ACCOUNT ||--o{ LEDGER_ENTRY : records
```

W schemacie SQL encja TRANSFER to tabela `transfers`. Każdy zapisany przelew ma dokładnie jeden wpis DEBIT i jeden CREDIT, tworzone w serwisowym przebiegu operacji. Ograniczenie unikalności w bazie pilnuje, by dany kierunek nie wystąpił w przelewie dwa razy. Kwoty zapisujemy jako `NUMERIC(19,2)` i liczymy przez `BigDecimal`. Kwoty wejściowe z ułamkami mniejszymi niż grosz są odrzucane. Przy przewalutowaniu zaokrągla się jedynie uznanie konta odbiorcy, do dwóch miejsc metodą HALF_EVEN.

## Panel React

Panel jest oddzielną aplikacją React uruchamianą lokalnie przez Vite. Przekazuje
`/api/v1` przez lokalne proxy do Spring Boota. Umożliwia logowanie, rejestrację,
tworzenie i wybór konta, wysłanie przelewu, odczyt historii oraz dziennika.
JWT pozostaje w pamięci karty. Po odświeżeniu trzeba się ponownie zalogować.
Klient nie wylicza sald: pokazuje dane z serwera, zachowując tekstową precyzję
kwot z odpowiedzi JSON. Po niepewnym wyniku ponawia to samo żądanie z tym samym
kluczem, dopóki użytkownik nie zmieni danych w formularzu.

Docker Compose uruchamia PostgreSQL, backend i frontend w oddzielnych
kontenerach. Kontenery komunikują się po nazwach usług. Nginx przekazuje
`/api/v1` do Spring Boota i jako jedyny publikuje port na komputerze.
Nazwany wolumen przechowuje dane PostgreSQL poza cyklem życia kontenerów.
Profil pozostaje lokalnym demo; nie jest to konfiguracja produkcyjna.

## Przebieg przelewu

1. Zweryfikuj kwotę i własność konta nadawcy, znajdź identyfikator odbiorcy.
2. Zablokuj oba wiersze kont w kolejności rosnących identyfikatorów. Odczyt salda następuje dopiero po uzyskaniu blokady.
3. Jeżeli podano klucz ponowienia, sprawdź zapisany przelew w zakresie konta nadawcy. Zgodne dane zwracają istniejący wynik, zmienione dane powodują konflikt.
4. Sprawdź saldo, obciąż nadawcę, uznaj odbiorcę, zapisz przelew i dwa wpisy dziennika w tej samej transakcji bazodanowej.
5. Przy błędzie baza nie zatwierdza żadnej części operacji.

## Kursy i księgowanie wielowalutowe

Tabela A NBP dostarcza kurs PLN za jednostkę EUR, USD, GBP i CHF. PLN ma kurs bazowy 1.
Kwotę uznania liczymy jako `kwota nadawcy × kurs waluty źródłowej ÷ kurs waluty docelowej`.
Przelew EUR → USD nie tworzy pośredniego zapisu w PLN. Zapis przelewu zawiera
obie kwoty i waluty, oba dokładne kursy bazowe, identyfikator tabeli i datę.
Dziennik używa waluty i kwoty konkretnego konta (DEBIT albo CREDIT).

Aktualizacja NBP działa obok przebiegu przelewu. Podgląd nie dokonuje zapisów,
a podczas księgowania serwer potwierdza numer tabeli zatwierdzonej przez użytkownika.
Odczyt zapisanego przelewu z klucza idempotencji poprzedza ponowną wycenę,
więc aktualizacja kursu nie zmienia wcześniejszego wyniku.

## Profile i ograniczenia

- `demo`: oddzielna baza PostgreSQL z dwoma kontami PLN o początkowych saldach 1000 i 200 oraz czterema pustymi kontami odbiorcy w EUR, USD, GBP i CHF.
- `postgres`: trwała baza PostgreSQL bez danych demo. Skrypt inicjalizacyjny nie kasuje danych. Kolejna wersja schematu powinna dostać osobną migrację.
- Testy integracyjne uruchamiają izolowane bazy na natywnym PostgreSQL, bez Dockera.
- Nie wykonano integracji z bankiem, doładowań ani anulowania. Dane startowe nie są wpisami DEBIT/CREDIT.
- Nie jest to system produkcyjny. Dostęp jest lokalny; wdrożenie sieciowe wymaga m.in. TLS, zarządzania sekretami i osobnych testów na docelowej bazie.

### Rozszerzenie starszej bazy o GBP i CHF

Skrypt `postgres-fx-more-currencies.sql` dopuszcza nowe kody w kontach, przelewach i dzienniku. Nie przelicza istniejących sald ani przelewów. Do czasu pobrania kompletnej tabeli nowe pary mogą zwracać HTTP 503; istniejące pary nadal mogą korzystać ze świeżych danych. Import uzupełnia brakujące kursy GBP i CHF w zapisanej tabeli tylko wtedy, gdy zgadzają się numer, data oraz dotychczasowe kursy EUR i USD. Zapisane wartości nie są nadpisywane.
