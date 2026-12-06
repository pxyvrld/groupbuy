# Specyfikacja API (szkic)

> Wersja robocza. Format błędów: RFC 9457 Problem Details (`application/problem+json`).
> Uwierzytelnianie: nagłówek `Authorization: Bearer <JWT>`.

## Uwierzytelnianie

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| POST | `/api/auth/register` | publiczny | Rejestracja. Body: `email`, `displayName`, `password`. 201 |
| POST | `/api/auth/login` | publiczny | Logowanie. Body: `email`, `password`. 200 `{ "token": "...", "expiresIn": 3600 }`; 401 przy błędnych danych |
| GET | `/api/me` | zalogowany | Dane użytkownika |

## Kampanie

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| GET | `/api/campaigns/nearby` | publiczny | Wyszukiwanie w promieniu (parametry niżej) |
| GET | `/api/campaigns/{id}` | publiczny | Szczegóły, progi, aktualna cena, liczba uczestników |
| POST | `/api/campaigns` | zalogowany | Utworzenie kampanii. 201 + `Location` |
| PUT | `/api/campaigns/{id}` | autor | Edycja; tylko bez uczestnictw `ACTIVE`, z `version` (409 przy konflikcie lub aktywnych uczestnictwach) |
| POST | `/api/campaigns/{id}/cancel` | autor | Anulowanie (OPEN, THRESHOLD_REACHED, CLOSED) |
| POST | `/api/campaigns/{id}/complete` | autor | Zakończenie kampanii; tylko ze stanu CLOSED, nie wymaga odbioru przez wszystkich (409 w innym stanie) |
| GET | `/api/campaigns/{id}/participants` | autor | Lista uczestników |

`imageUrl` w treści żądania to wyłącznie adres URL (bez przesyłania plików).

### `GET /api/campaigns/nearby`

| Parametr | Typ | Wymagany | Opis |
|---|---|---|---|
| `lat` | double | tak | Szerokość geograficzna (−90..90) |
| `lng` | double | tak | Długość geograficzna (−180..180) |
| `radiusKm` | double | tak | Promień 0,1..100 |
| `q` | string | nie | Fraza w tytule (`ILIKE`, bez rozróżniania wielkości liter) |
| `category` | enum | nie | Kategoria (`FOOD`, `HOME`, `GARDEN`, `BEAUTY`, `SPORT`, `ELECTRONICS`, `OTHER`) |
| `sort` | enum | nie | `distance` (domyślnie), `deadline`, `newest` |
| `page`, `size` | int | nie | Paginacja (domyślnie 0, 20) |

Zwraca tylko kampanie w stanach OPEN i THRESHOLD_REACHED. `totalElements` pochodzi z osobnego
zapytania `count(*)` z tym samym warunkiem przestrzennym.

Przykładowa odpowiedź (fragment):

```json
{
  "content": [
    {
      "id": "6f1c...",
      "title": "Miód wielokwiatowy z pasieki pod Wieliczką",
      "category": "FOOD",
      "currentUnitPrice": 32.00,
      "participantCount": 7,
      "maxParticipants": 20,
      "deadline": "2026-12-20T18:00:00Z",
      "pickup": { "lat": 50.0614, "lng": 19.9366, "address": "ul. Przykładowa 1, Kraków" },
      "distanceKm": 2.4,
      "status": "OPEN"
    }
  ],
  "page": 0, "size": 20, "totalElements": 1
}
```

## Uczestnictwo

Jedno uczestnictwo = jedna sztuka towaru (brak pola `quantity`).

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| POST | `/api/campaigns/{id}/participations` | zalogowany | Dołączenie. 201; reaktywuje wcześniejsze uczestnictwo `CANCELLED`; 409 gdy brak miejsc / aktywne uczestnictwo / kampania zamknięta lub po terminie |
| DELETE | `/api/campaigns/{id}/participations/me` | uczestnik | Rezygnacja (OPEN, THRESHOLD_REACHED, przed terminem). 204; 409 w innym przypadku |
| POST | `/api/campaigns/{id}/participations/{pid}/picked-up` | autor | Oznaczenie odbioru (kampania w stanie CLOSED) |
| GET | `/api/me/participations` | zalogowany | Moje kampanie (uczestnik) |
| GET | `/api/me/campaigns` | zalogowany | Moje kampanie (organizator) |
