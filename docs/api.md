# Specyfikacja API (szkic)

> Wersja robocza. Format błędów: RFC 9457 Problem Details (`application/problem+json`).
> Uwierzytelnianie: nagłówek `Authorization: Bearer <JWT>`.

## Uwierzytelnianie

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| POST | `/api/auth/register` | publiczny | Rejestracja. Body: `email`, `displayName`, `password`. 201 |
| POST | `/api/auth/login` | publiczny | Logowanie. Body: `email`, `password`. 200 `{ "token": "...", "expiresIn": 3600 }` |
| GET | `/api/me` | zalogowany | Dane użytkownika |

## Kampanie

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| GET | `/api/campaigns/nearby` | publiczny | Wyszukiwanie w promieniu (parametry niżej) |
| GET | `/api/campaigns/{id}` | publiczny | Szczegóły, progi, aktualna cena, liczba uczestników |
| POST | `/api/campaigns` | zalogowany | Utworzenie kampanii. 201 + `Location` |
| PUT | `/api/campaigns/{id}` | autor | Edycja (tylko bez uczestników) |
| POST | `/api/campaigns/{id}/cancel` | autor | Anulowanie |
| POST | `/api/campaigns/{id}/complete` | autor | Oznaczenie realizacji (po odbiorze) |
| GET | `/api/campaigns/{id}/participants` | autor | Lista uczestników |

### `GET /api/campaigns/nearby`

| Parametr | Typ | Wymagany | Opis |
|---|---|---|---|
| `lat` | double | tak | Szerokość geograficzna (−90..90) |
| `lng` | double | tak | Długość geograficzna (−180..180) |
| `radiusKm` | double | tak | Promień 0,1..100 |
| `category` | string | nie | Kategoria |
| `maxPrice` | decimal | nie | Maks. aktualna cena |
| `sort` | enum | nie | `distance` (domyślnie), `deadline`, `price` |
| `page`, `size` | int | nie | Paginacja (domyślnie 0, 20) |

Przykładowa odpowiedź (fragment):

```json
{
  "content": [
    {
      "id": "6f1c...",
      "title": "Miód wielokwiatowy z pasieki pod Wieliczką",
      "category": "FOOD",
      "currentUnitPrice": 32.00,
      "participants": 7,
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

| Metoda | Ścieżka | Dostęp | Opis |
|---|---|---|---|
| POST | `/api/campaigns/{id}/participations` | zalogowany | Dołączenie. 201; 409 gdy brak miejsc / już uczestniczy / zamknięta |
| DELETE | `/api/campaigns/{id}/participations/me` | uczestnik | Rezygnacja. 204 |
| POST | `/api/campaigns/{id}/participations/{pid}/picked-up` | autor | Oznaczenie odbioru |
| GET | `/api/me/participations` | zalogowany | Moje kampanie (uczestnik) |
| GET | `/api/me/campaigns` | zalogowany | Moje kampanie (organizator) |
