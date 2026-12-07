# Specyfikacja API (szkic)

> Wersja robocza. Format błędów: RFC 9457 Problem Details (`application/problem+json`).
> Uwierzytelnianie: nagłówek `Authorization: Bearer <JWT>`. Endpointy publiczne działają bez tokenu;
> jeśli token jest przesłany, jest weryfikowany (opcjonalne uwierzytelnienie, D25), a nieprawidłowy
> lub wygasły token daje 401 także przy endpoincie publicznym.
> Współrzędne w API: `lat`, `lng` (stopnie, WGS 84). Czas: ISO 8601 w UTC. Kwoty: liczby dziesiętne (PLN).

## Uwierzytelnianie

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| POST | `/api/auth/register` | publiczny | Rejestracja. Body: `email`, `displayName`, `password` | 201 `UserDto` |
| POST | `/api/auth/login` | publiczny | Logowanie. Body: `email`, `password`; 401 przy błędnych danych | 200 `TokenDto` |
| GET | `/api/me` | zalogowany | Dane użytkownika | 200 `UserDto` |

## Kampanie

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| GET | `/api/campaigns/nearby` | publiczny | Wyszukiwanie w promieniu (parametry niżej) | 200 `Page<CampaignSummaryDto>` |
| GET | `/api/campaigns/{id}` | publiczny, opcjonalnie z tokenem | Szczegóły, progi, aktualna cena, liczba uczestników; z tokenem także `myParticipationStatus` i `isOrganizer` | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns` | zalogowany | Utworzenie kampanii | 201 `CampaignDetailsDto` + `Location` |
| PUT | `/api/campaigns/{id}` | autor | Edycja; tylko bez uczestnictw `ACTIVE`, z `version` (409 przy konflikcie lub aktywnych uczestnictwach) | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns/{id}/cancel` | autor | Anulowanie (OPEN, THRESHOLD_REACHED, CLOSED) | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns/{id}/complete` | autor | Zakończenie kampanii; tylko ze stanu CLOSED, nie wymaga odbioru przez wszystkich (409 w innym stanie) | 200 `CampaignDetailsDto` |
| GET | `/api/campaigns/{id}/participants` | autor | Lista uczestników | 200 `ParticipantDto[]` |

`imageUrl` w treści żądania to wyłącznie adres URL (bez przesyłania plików).

### `GET /api/campaigns/nearby`

| Parametr | Typ | Wymagany | Opis |
|---|---|---|---|
| `lat` | double | tak | Szerokość geograficzna (−90..90) |
| `lng` | double | tak | Długość geograficzna (−180..180) |
| `radiusKm` | double | tak | Promień w km: 0,5 ≤ `radiusKm` ≤ 50 (D27) |
| `q` | string | nie | Fraza w tytule (`ILIKE`, bez rozróżniania wielkości liter) |
| `category` | enum | nie | Kategoria (`FOOD`, `HOME`, `GARDEN`, `BEAUTY`, `SPORT`, `ELECTRONICS`, `OTHER`) |
| `sort` | enum | nie | `distance` (domyślnie), `deadline`, `newest` |
| `page`, `size` | int | nie | Paginacja (domyślnie 0, 20) |

Brak `lat`, `lng` lub `radiusKm` albo wartość spoza zakresu (np. `radiusKm=0.2` lub `radiusKm=80`)
daje 400 Bad Request (Problem Details). API przyjmuje dowolną wartość z zakresu; krok 0,5 km
dotyczy tylko suwaka w interfejsie (szybkie przyciski 1, 5, 20 km i suwak 0,5–50 km).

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
      "imageUrl": "https://example.com/miod.jpg",
      "currentUnitPrice": 32.00,
      "participantCount": 7,
      "minParticipants": 5,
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

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| POST | `/api/campaigns/{id}/participations` | zalogowany | Dołączenie; reaktywuje wcześniejsze uczestnictwo `CANCELLED`; 409 gdy brak miejsc / aktywne uczestnictwo / kampania zamknięta lub po terminie | 201 `ParticipationDto` |
| DELETE | `/api/campaigns/{id}/participations/me` | uczestnik | Rezygnacja (OPEN, THRESHOLD_REACHED, przed terminem); 409 w innym przypadku | 204 (bez treści) |
| POST | `/api/campaigns/{id}/participations/{pid}/picked-up` | autor | Oznaczenie odbioru (kampania w stanie CLOSED) | 200 `ParticipantDto` |
| GET | `/api/me/participations` | zalogowany | Moje kampanie (uczestnik), także zakończone | 200 `Page<ParticipationDto>` |
| GET | `/api/me/campaigns` | zalogowany | Moje kampanie (organizator), wszystkie statusy | 200 `Page<CampaignSummaryDto>` (`distanceKm` = `null`) |

## Obiekty odpowiedzi (DTO)

### `CampaignSummaryDto` (lista, mapa)

| Pole | Typ | Opis |
|---|---|---|
| `id` | UUID | Identyfikator kampanii |
| `title` | string | Tytuł |
| `category` | enum | Kategoria |
| `imageUrl` | string \| null | Adres URL zdjęcia |
| `currentUnitPrice` | decimal | Cena bieżąca wg progów (wyliczana) |
| `participantCount` | int | Liczba uczestnictw ACTIVE i PICKED_UP |
| `minParticipants` | int | Minimum do realizacji |
| `maxParticipants` | int | Limit miejsc |
| `deadline` | datetime | Termin zbiórki |
| `pickup` | `{ lat, lng, address }` | Punkt odbioru |
| `distanceKm` | double \| null | Odległość od punktu wyszukiwania (tylko `/nearby`) |
| `status` | enum | `CampaignStatus` |

### `CampaignDetailsDto` (szczegóły, wynik operacji organizatora)

Wszystkie pola `CampaignSummaryDto` bez `distanceKm`, oraz:

| Pole | Typ | Opis |
|---|---|---|
| `description` | string \| null | Opis |
| `basePrice` | decimal | Cena bazowa (gdy żaden próg nie obowiązuje) |
| `priceTiers` | `[{ minParticipants, unitPrice }]` | Progi cenowe rosnąco wg `minParticipants` |
| `pickupTime` | datetime | Termin odbioru |
| `organizer` | `{ id, displayName }` | Organizator |
| `createdAt` | datetime | Data utworzenia |
| `version` | long | Wersja do blokady optymistycznej przy edycji (D05) |
| `myParticipationStatus` | enum \| null | Status uczestnictwa wywołującego: `ACTIVE`, `CANCELLED`, `PICKED_UP`; `null` dla gościa i użytkownika bez uczestnictwa (D25) |
| `isOrganizer` | boolean | `true`, gdy wywołujący jest autorem kampanii (frontend pokazuje „Edytuj” i „Anuluj kampanię”); `false` dla gościa (D25) |

### `ParticipationDto` (dołączenie, moje kampanie)

| Pole | Typ | Opis |
|---|---|---|
| `id` | UUID | Identyfikator uczestnictwa |
| `status` | enum | `ParticipationStatus` (ACTIVE, CANCELLED, PICKED_UP) |
| `joinedAt` | datetime | Data dołączenia (po reaktywacji: data ponownego dołączenia) |
| `campaignId` | UUID | Kampania |
| `campaignTitle` | string | Tytuł kampanii |
| `campaignStatus` | enum | `CampaignStatus` |
| `currentUnitPrice` | decimal | Cena bieżąca kampanii |
| `participantCount` | int | Liczba uczestników po operacji |
| `maxParticipants` | int | Limit miejsc |
| `deadline` | datetime | Termin zbiórki |
| `pickupTime` | datetime | Termin odbioru |
| `pickup` | `{ lat, lng, address }` | Punkt odbioru |

### Pozostałe

| DTO | Pola |
|---|---|
| `UserDto` | `id`, `email`, `displayName`, `createdAt` |
| `TokenDto` | `token`, `expiresIn` (sekundy, 3600) |
| `ParticipantDto` | `participationId`, `userId`, `displayName`, `status`, `joinedAt` |
| `Page<T>` | `content: T[]`, `page`, `size`, `totalElements` |
