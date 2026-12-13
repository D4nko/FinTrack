# FinTrack

Projekt pracy inżynierskiej: symulowane przelewy między kontami w Spring Boot.

## Uruchomienie lokalnego demo w IntelliJ IDEA

1. Otwórz `pom.xml` jako projekt Maven (Java 17).
2. Uruchom klasę `pl.engineering.Main` z argumentem programu `--spring.profiles.active=demo`.
3. API jest dostępne lokalnie pod `http://127.0.0.1:8080`. Profil demo nie łączy się z MySQL. Baza H2 jest tworzona na nowo przy każdym uruchomieniu.

| Metoda | Ścieżka |
| --- | --- |
| GET | `/api/v1/accounts/DEMO-001` |
| POST | `/api/v1/transactions` |
| GET | `/api/v1/transactions/history` |

Przykładowy JSON do POST (nagłówek `Content-Type: application/json`):

```json
{
  "senderAccountNumber": "DEMO-001",
  "recipientAccountNumber": "DEMO-002",
  "amount": 250.00
}
```

Po przelewie 250 początkowe salda 1000 i 200 zmienią się na 750 i 450.
Nieprawidłowa kwota lub to samo konto: 400. Brak konta: 404. Brak środków: 409.

## Ponawianie żądania przelewu

Wyślij np. nagłówek `Idempotency-Key: demo-transfer-001`. Pierwszy zapis zwraca
201, a ponowienie z tym samym kluczem, kontami i kwotą zwraca 200 i ten sam ID
bez ponownej zmiany sald. Użycie klucza z innymi danymi przelewu zwraca 409.
Klucz jest opcjonalny dla zgodności z wcześniejszym API i jest unikalny w obrębie
konta nadawcy. Bez klucza każde żądanie zleca nowy przelew.

## Postman

Zaimportuj `postman/FinTrack-demo.postman_collection.json` do Postmana i uruchom
kolekcję od początku na świeżo uruchomionym profilu demo. Sprawdza ona salda,
utworzenie przelewu, jego ponowienie, konflikt klucza i historię.

## Testy

`mvn test` sprawdza poprawny przelew i historię, odrzucanie niepoprawnych żądań,
wycofanie zmian przy błędzie zapisu historii oraz jednoczesne przelewy z tego samego konta.

Demo używa fikcyjnych danych i nie ma uwierzytelniania. Nie nadaje się do
udostępniania w sieci ani do prawdziwych rozliczeń.
