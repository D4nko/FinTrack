# Scenariusz demonstracji FinTrack

Uruchom profil `demo`, zaimportuj kolekcję z katalogu `postman/` i otwórz jej wyniki. Każdy pełny przebieg zacznij na świeżej bazie demonstracyjnej. Testowy launcher z README uruchamia w tym celu nową bazę PostgreSQL.

Najprościej zacząć w React: zaloguj się jako demo nadawca, wykonaj przelew 250 na `DEMO-002`, pokaż saldo i obciążenie, a potem przełącz się na odbiorcę, aby pokazać uznanie. Kolekcję Postmana uruchom osobno na nowej bazie, żeby zachować jej salda początkowe.

| Scenariusz | Oczekiwany wynik |
| --- | --- |
| Przelew 250 z DEMO-001 na DEMO-002 | HTTP 201, salda 750 i 450, jeden przelew w historii |
| Ponów żądanie z tym samym kluczem | HTTP 200, ten sam identyfikator, niezmienione salda |
| Zmień kwotę, ale zostaw klucz | HTTP 409, bez dodatkowego przelewu |
| Sprawdź dziennik obu kont | DEBIT i CREDIT po 250 pod tym samym identyfikatorem |
| Odczytaj cudze konto albo zleć przelew z niego | HTTP 404; konto nie jest ujawniane |
| Zaloguj się złym hasłem lub wyślij żądanie bez ważnego JWT | HTTP 401 |

Następnie pokaż przelew z `DEMO-001` na `DEMO-EUR`. Wybierz **Podgląd przelewu**,
pokaż numer tabeli NBP, dwie waluty i kwotę po przeliczeniu, a dopiero potem
zatwierdź. Po stronie odbiorcy wybierz konto EUR i pokaż wpis CREDIT w EUR,
powiązany z wpisem DEBIT w PLN. Możesz także utworzyć konto USD.

W terminalu uruchom `mvn test`. Na obronie pokaż szczególnie test równoległych przelewów: z salda 100 dwa żądania po 80 nie mogą zakończyć się sukcesem. Pokaż też test, w którym baza odrzuca zapis przelewu: nie powstaje wpis w historii ani dzienniku i oba salda pozostają bez zmian.

Wnioski do omówienia: czym różni się atomowość od idempotencji, po co konta są blokowane w stałym porządku, jakie własności sprawdzono na PostgreSQL i czego jeszcze nie wiadomo o środowisku docelowym.
