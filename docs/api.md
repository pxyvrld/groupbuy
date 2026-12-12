# Specyfikacja API (szkic)

> Wersja robocza. Format błędów: RFC 9457 Problem Details (`application/problem+json`) z polem
> `code` (sekcja „Błędy”).
> Uwierzytelnianie: nagłówek `Authorization: Bearer <JWT>`. Endpointy publiczne działają bez tokenu;
> jeśli token jest przesłany, jest weryfikowany (opcjonalne uwierzytelnienie, D25), a nieprawidłowy
> lub wygasły token daje 401 także przy endpoincie publicznym. Wyjątek: endpointy `/api/auth/**`
> ignorują nagłówek `Authorization`, więc stary wygasły token nie blokuje ponownego logowania
> ani rejestracji (D30).
> Współrzędne w API: `lat`, `lng` (stopnie, WGS 84). Czas: ISO 8601 w UTC. Kwoty: liczby dziesiętne (PLN).

## Błędy

Każdy błąd ma format Problem Details (`application/problem+json`): `title`, `status`, `detail`,
`instance` (ścieżka żądania) oraz dodatkowe pole `code`, po którym klient rozpoznaje rodzaj błędu.

| `code` | Status | Kiedy |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Brak wymaganego parametru, zły typ lub format wartości (także w treści żądania, np. nieznana kategoria albo niepoprawna data), naruszenie ograniczeń (np. `radiusKm` poza 0,5–50). Zawiera listę `errors`. |
| `MALFORMED_REQUEST` | 400 | Treści żądania nie da się odczytać (np. niepoprawny JSON). |
| `UNAUTHORIZED` | 401 | Endpoint wymaga zalogowania, a żądanie nie ma tokenu. |
| `INVALID_TOKEN` | 401 | Token nieprawidłowy (format, podpis) albo wygasły; także przy endpoincie publicznym (D25), z wyjątkiem `/api/auth/**` (D30). Klient usuwa token i prosi o ponowne logowanie. |
| `INVALID_CREDENTIALS` | 401 | Logowanie: nieznany e-mail albo złe hasło (ta sama odpowiedź w obu przypadkach). |
| `FORBIDDEN` | 403 | Zalogowany użytkownik nie ma uprawnień do operacji. |
| `NOT_FOUND` | 404 | Zasób nie istnieje. |
| `UNSUPPORTED_REQUEST` | 405, 406, 415 | Nieobsługiwana metoda HTTP lub typ treści. |
| `CONFLICT` | 409 | Operacja niezgodna ze stanem zasobu. |
| `EMAIL_TAKEN` | 409 | Rejestracja: konto z tym adresem e-mail już istnieje. |
| `CAMPAIGN_NOT_EDITABLE` | 409 | Edycja kampanii, która ma uczestnictwa `ACTIVE` albo nie jest w stanie OPEN (D16). |
| `VERSION_CONFLICT` | 409 | Edycja kampanii na podstawie nieaktualnej `version`: kampania zmieniła się w międzyczasie (D05). Klient pobiera szczegóły ponownie. |
| `CAMPAIGN_NOT_CANCELLABLE` | 409 | Anulowanie kampanii w stanie COMPLETED albo CANCELLED. |
| `CAMPAIGN_NOT_ACTIVE` | 409 | Dołączenie albo rezygnacja, gdy kampania nie jest w stanie OPEN ani THRESHOLD_REACHED (zamknięta, zakończona, anulowana; także ponowne dołączenie do anulowanej, D32). |
| `DEADLINE_PASSED` | 409 | Dołączenie albo rezygnacja w chwili terminu zbiórki lub po nim, zanim harmonogram zamknął kampanię (D18). |
| `ALREADY_JOINED` | 409 | Dołączenie przy istniejącym uczestnictwie `ACTIVE` (D06). |
| `CAMPAIGN_FULL` | 409 | Dołączenie, gdy wszystkie miejsca są zajęte (FR11). |
| `NOT_PARTICIPATING` | 409 | Rezygnacja bez uczestnictwa `ACTIVE` (brak uczestnictwa albo już `CANCELLED`). |
| `CAMPAIGN_NOT_CLOSED` | 409 | Zakończenie kampanii albo oznaczenie odbioru, gdy kampania nie jest w stanie CLOSED (D17). |
| `PARTICIPATION_NOT_ACTIVE` | 409 | Oznaczenie odbioru uczestnictwa `CANCELLED` albo już `PICKED_UP`. |
| `IMAGE_TOO_LARGE` | 413 | Wgrywane zdjęcie ma ponad 5 MB (D39). |
| `IMAGE_TYPE_NOT_SUPPORTED` | 415 | Treść pliku nie jest zdjęciem JPEG, PNG ani WebP, niezależnie od nazwy i deklarowanego typu (D39). |
| `IMAGE_UNREADABLE` | 400 | Zdjęcia nie da się odczytać: plik uszkodzony albo rozdzielczość ponad 50 Mpx (D39). |
| `IMAGE_UPLOAD_LIMIT` | 429 | Ponad 30 wgrań zdjęć jednego użytkownika w ciągu godziny; nagłówek `Retry-After` podaje, po ilu sekundach spróbować (D39). |
| `INTERNAL_ERROR` | 500 | Nieoczekiwany błąd serwera; `detail` nie zawiera szczegółów wewnętrznych. |

Odpowiedzi 401 mają nagłówek `WWW-Authenticate: Bearer` (przy `INVALID_TOKEN`:
`Bearer error="invalid_token"`).

`errors` (tylko przy `VALIDATION_ERROR`): lista `{ field, message }`, gdzie `field` to nazwa pola
treści albo parametru zapytania, dla pól zagnieżdżonych ścieżka (np. `pickup.lat`,
`priceTiers[1].unitPrice`), a `null` dla błędu całego obiektu; `message` to komunikat po polsku.

Przykład (`GET /api/campaigns/nearby?lat=50.06&lng=19.94&radiusKm=80`):

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Żądanie zawiera nieprawidłowe dane.",
  "instance": "/api/campaigns/nearby",
  "code": "VALIDATION_ERROR",
  "errors": [
    { "field": "radiusKm", "message": "musi być równe lub mniejsze od 50" }
  ]
}
```

## Uwierzytelnianie

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| POST | `/api/auth/register` | publiczny | Rejestracja. Body: `email`, `displayName`, `password`; 409 `EMAIL_TAKEN` przy zajętym adresie | 201 `UserDto` |
| POST | `/api/auth/login` | publiczny | Logowanie. Body: `email`, `password`; 401 `INVALID_CREDENTIALS` przy błędnych danych | 200 `TokenDto` |
| GET | `/api/me` | zalogowany | Dane użytkownika | 200 `UserDto` |

Endpointy `/api/auth/**` ignorują nagłówek `Authorization` (D30): przesłany stary lub wygasły token
nie powoduje 401.

Walidacja rejestracji (400 `VALIDATION_ERROR`):

| Pole | Reguły |
|---|---|
| `email` | wymagany, poprawny adres e-mail, maks. 255 znaków; zapisywany małymi literami, więc adresy różniące się tylko wielkością liter to to samo konto (także przy logowaniu) |
| `displayName` | wymagany, niepusty, maks. 100 znaków; obcinane spacje na początku i końcu |
| `password` | wymagane, 8–72 znaki i maks. 72 bajty w UTF-8 (limit BCrypt); zapisywany tylko hash BCrypt |

Token (`TokenDto.token`): JWT podpisany HS256, `sub` = id użytkownika, `iat`, `exp` = czas wydania
+ 1 h (D09, D30). Brak tokenów odświeżających: po wygaśnięciu użytkownik loguje się ponownie.

## Kampanie

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| GET | `/api/campaigns/nearby` | publiczny | Wyszukiwanie w promieniu (parametry niżej) | 200 `Page<CampaignSummaryDto>` |
| GET | `/api/campaigns/{id}` | publiczny, opcjonalnie z tokenem | Szczegóły, progi, aktualna cena, liczba uczestników; z tokenem także `myParticipationStatus`, `isOrganizer` i `isEditable` | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns` | zalogowany | Utworzenie kampanii | 201 `CampaignDetailsDto` + `Location` |
| PUT | `/api/campaigns/{id}` | autor | Edycja; tylko w stanie OPEN bez uczestnictw `ACTIVE` (409 `CAMPAIGN_NOT_EDITABLE`), z `version` (409 `VERSION_CONFLICT` przy nieaktualnej wersji) | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns/{id}/cancel` | autor | Anulowanie (OPEN, THRESHOLD_REACHED, CLOSED); 409 `CAMPAIGN_NOT_CANCELLABLE` w innym stanie | 200 `CampaignDetailsDto` |
| POST | `/api/campaigns/{id}/complete` | autor | Zakończenie kampanii; tylko ze stanu CLOSED, nie wymaga odbioru przez wszystkich (409 `CAMPAIGN_NOT_CLOSED` w innym stanie) | 200 `CampaignDetailsDto` |
| GET | `/api/campaigns/{id}/participants` | autor | Lista uczestników: uczestnictwa `ACTIVE` i `PICKED_UP` (bez `CANCELLED`), rosnąco wg `joinedAt` | 200 `ParticipantDto[]` |

`imageId` w treści żądania to identyfikator zdjęcia wgranego wcześniej przez `POST /api/images`
(sekcja „Zdjęcia”).

Operacje autora (PUT, cancel, complete, participants, picked-up) wywołane przez innego zalogowanego
użytkownika dają 403 `FORBIDDEN`, bez tokenu 401 `UNAUTHORIZED`; nieistniejąca kampania daje 404
`NOT_FOUND`. Kolejność sprawdzeń: walidacja treści (400), istnienie (404), autor (403), stan (409).

Anulowanie kampanii (ręczne albo przez harmonogram) nie zmienia uczestnictw ani `participantCount`
(D32): klient rozpoznaje anulowaną kampanię po jej statusie (`status` w szczegółach,
`campaignStatus` w `ParticipationDto`).

### Treść żądania `POST /api/campaigns` i `PUT /api/campaigns/{id}`

```json
{
  "title": "Miód wielokwiatowy, słoik 900 g",
  "description": "Miód z pasieki pod Wieliczką.",
  "category": "FOOD",
  "imageId": "3f8e2c1a-5b7d-4e9f-a012-6c4d8b1e7f20",
  "basePrice": 42.00,
  "minParticipants": 10,
  "maxParticipants": 30,
  "priceTiers": [
    { "minParticipants": 10, "unitPrice": 36.00 },
    { "minParticipants": 20, "unitPrice": 32.00 }
  ],
  "deadline": "2026-12-17T19:00:00Z",
  "pickupTime": "2026-12-19T09:00:00Z",
  "pickup": { "lat": 50.0614, "lng": 19.9366, "address": "ul. Królewska 57, Kraków" },
  "version": 0
}
```

Walidacja (400 `VALIDATION_ERROR`, każdy błąd z nazwą pola):

| Pole | Reguły |
|---|---|
| `title` | wymagany, niepusty, maks. 150 znaków; obcinane spacje na początku i końcu |
| `description` | opcjonalny, maks. 5000 znaków |
| `category` | wymagana, wartość `Category` |
| `imageId` | opcjonalny, UUID zdjęcia wgranego przez wywołującego, nieużytego w innej kampanii (przy edycji może zostać zdjęcie tej kampanii); `null` = bez zdjęcia. Zdjęcie nieznane, usunięte przez sprzątanie, cudze albo użyte w innej kampanii daje ten sam błąd pola `imageId` (D39) |
| `basePrice` | wymagana, > 0, maks. 2 miejsca po przecinku i 8 przed |
| `minParticipants` | wymagane, ≥ 1 |
| `maxParticipants` | wymagane, ≥ `minParticipants` |
| `priceTiers` | wymagane, 1–10 progów (D31), rosnąco wg `minParticipants` (bez powtórzeń) i ściśle malejąco wg `unitPrice` |
| `priceTiers[i].minParticipants` | wymagane, ≥ 1, ≤ `maxParticipants` |
| `priceTiers[i].unitPrice` | wymagana, > 0, < `basePrice` (D31), format jak `basePrice` |
| `deadline` | wymagany, w przyszłości |
| `pickupTime` | wymagany, później niż `deadline` |
| `pickup.lat`, `pickup.lng` | wymagane, −90..90 i −180..180 |
| `pickup.address` | wymagany, niepusty, maks. 255 znaków |
| `version` | tylko PUT: wymagana, wartość `version` z ostatnio pobranych szczegółów (D05); przy POST ignorowana |

PUT zastępuje wszystkie pola kampanii (także progi i zdjęcie). Każda udana edycja zwiększa
`version` o 1. Błąd pola `imageId` jest częścią walidacji treści (400), więc poprzedza 404, 403 i 409.

### `GET /api/campaigns/nearby`

| Parametr | Typ | Wymagany | Opis |
|---|---|---|---|
| `lat` | double | tak | Szerokość geograficzna (−90..90) |
| `lng` | double | tak | Długość geograficzna (−180..180) |
| `radiusKm` | double | tak | Promień w km: 0,5 ≤ `radiusKm` ≤ 50 (D27) |
| `q` | string | nie | Fraza w tytule (`ILIKE`, bez rozróżniania wielkości liter); znaki `%`, `_` i `\` traktowane dosłownie; pusta lub z samych spacji = brak filtra |
| `category` | enum | nie | Kategoria (`FOOD`, `HOME`, `GARDEN`, `BEAUTY`, `SPORT`, `ELECTRONICS`, `OTHER`) |
| `sort` | enum | nie | `distance` (domyślnie), `deadline`, `newest` |
| `page` | int | nie | Numer strony od 0 (domyślnie 0) |
| `size` | int | nie | Rozmiar strony 1–50 (domyślnie 20) |

Brak `lat`, `lng` lub `radiusKm` albo wartość spoza zakresu (np. `radiusKm=0.2` lub `radiusKm=80`)
daje 400 Bad Request (Problem Details). API przyjmuje dowolną wartość z zakresu; krok 0,5 km
dotyczy tylko suwaka w interfejsie (szybkie przyciski 1, 5, 20 km i suwak 0,5–50 km).
Również `page` < 0, `size` spoza 1–50 oraz nieznana wartość `sort` lub `category` dają 400
`VALIDATION_ERROR` z nazwą parametru w `errors`.

Sortowanie: `distance` rosnąco wg odległości; `deadline` rosnąco wg terminu zbiórki (najbliższy
termin pierwszy); `newest` malejąco wg daty utworzenia. Przy równych wartościach decyduje
odległość, a potem `id`, więc kolejne strony nie gubią ani nie powtarzają kampanii.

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
      "image": {
        "imageId": "3f8e2c1a-5b7d-4e9f-a012-6c4d8b1e7f20",
        "url": "/api/images/3f8e2c1a-5b7d-4e9f-a012-6c4d8b1e7f20",
        "thumbnailUrl": "/api/images/3f8e2c1a-5b7d-4e9f-a012-6c4d8b1e7f20/thumb"
      },
      "basePrice": 42.00,
      "currentUnitPrice": 36.00,
      "priceTiers": [
        { "minParticipants": 5, "unitPrice": 36.00 },
        { "minParticipants": 10, "unitPrice": 32.00 }
      ],
      "nextTier": { "minParticipants": 10, "unitPrice": 32.00, "participantsNeeded": 3 },
      "participantCount": 7,
      "minParticipants": 5,
      "maxParticipants": 20,
      "deadline": "2026-12-20T18:00:00Z",
      "pickupTime": "2026-12-22T09:00:00Z",
      "pickup": { "lat": 50.0614, "lng": 19.9366, "address": "ul. Przykładowa 1, Kraków" },
      "distanceKm": 2.4,
      "status": "OPEN"
    }
  ],
  "page": 0, "size": 20, "totalElements": 1
}
```

## Zdjęcia

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| POST | `/api/images` | zalogowany | Wgranie zdjęcia kampanii: `multipart/form-data`, część `file`. 413 `IMAGE_TOO_LARGE`, 415 `IMAGE_TYPE_NOT_SUPPORTED`, 400 `IMAGE_UNREADABLE`, 429 `IMAGE_UPLOAD_LIMIT`; brak części `file` to 400 `VALIDATION_ERROR` z polem `file` | 201 `ImageDto` + `Location` |
| GET | `/api/images/{id}` | publiczny | Pełna wersja zdjęcia (JPEG) | 200 `image/jpeg` |
| GET | `/api/images/{id}/thumb` | publiczny | Miniatura (JPEG) | 200 `image/jpeg` |

Wgranie (D39, D40):

- Przyjmowane formaty: JPEG, PNG, WebP, rozpoznawane po pierwszych bajtach pliku (magic bytes),
  nie po rozszerzeniu ani nagłówku `Content-Type`. Plik do 5 MB, obraz do 50 Mpx (sprawdzane
  z nagłówka obrazu przed dekodowaniem).
- Serwer zawsze dekoduje zdjęcie i koduje je od nowa jako JPEG: obraca je według orientacji
  z EXIF, a potem zapisuje bez żadnych metadanych (EXIF z pozycją GPS i danymi aparatu, XMP,
  IPTC, komentarze, profil ICC). Oryginalny plik nie jest zapisywany. Przezroczyste tło PNG
  i WebP staje się białe.
- Wersje: pełna (dłuższy bok do 1200 px) i miniatura (dłuższy bok do 400 px), bez powiększania
  mniejszych zdjęć. Kadr ustala interfejs.
- Limit: 30 wgrań jednego użytkownika na godzinę (okno przesuwne); liczą się próby, które przeszły
  sprawdzenie rozmiaru i typu.
- Zdjęcie, którego żadna kampania nie używa przez 24 h od wgrania, jest usuwane razem z plikami.

Pobranie: pod danym `id` treść się nie zmienia (nowe wgranie dostaje nowe `id`), dlatego odpowiedź
ma `Cache-Control: public, max-age=31536000, immutable`. Nieznane `id` daje 404 `NOT_FOUND`.
Zdjęcia są publiczne jak kampanie, które je pokazują; `id` (UUID) nie da się odgadnąć.

## Uczestnictwo

Jedno uczestnictwo = jedna sztuka towaru (brak pola `quantity`).

| Metoda | Ścieżka | Dostęp | Opis | Odpowiedź |
|---|---|---|---|---|
| POST | `/api/campaigns/{id}/participations` | zalogowany | Dołączenie; reaktywuje wcześniejsze uczestnictwo `CANCELLED` (ten sam `id`, nowe `joinedAt`); 409 `CAMPAIGN_NOT_ACTIVE`, `DEADLINE_PASSED`, `ALREADY_JOINED`, `CAMPAIGN_FULL` | 201 `ParticipationDto` |
| DELETE | `/api/campaigns/{id}/participations/me` | uczestnik | Rezygnacja (OPEN, THRESHOLD_REACHED, przed terminem); 409 `CAMPAIGN_NOT_ACTIVE`, `DEADLINE_PASSED`, `NOT_PARTICIPATING` | 204 (bez treści) |
| POST | `/api/campaigns/{id}/participations/{pid}/picked-up` | autor | Oznaczenie odbioru (kampania w stanie CLOSED, uczestnictwo `ACTIVE`); 404 `NOT_FOUND`, gdy uczestnictwo nie należy do kampanii; 409 `CAMPAIGN_NOT_CLOSED`, `PARTICIPATION_NOT_ACTIVE` | 200 `ParticipantDto` |
| GET | `/api/me/participations` | zalogowany | Moje kampanie (uczestnik), uczestnictwa we wszystkich statusach (także `CANCELLED`), także zakończone kampanie; malejąco wg `joinedAt` | 200 `Page<ParticipationDto>` |
| GET | `/api/me/campaigns` | zalogowany | Moje kampanie (organizator), wszystkie statusy; malejąco wg daty utworzenia | 200 `Page<CampaignSummaryDto>` (`distanceKm` = `null`) |
| GET | `/api/me/savings` | zalogowany | Oszczędność wywołującego w zakończonych kampaniach (D38) | 200 `SavingsDto` |

Dołączenie sprawdza kolejno: stan kampanii (`CAMPAIGN_NOT_ACTIVE`), termin (`DEADLINE_PASSED`),
aktywne uczestnictwo (`ALREADY_JOINED`), wolne miejsca (`CAMPAIGN_FULL`); rezygnacja: stan, termin,
uczestnictwo (`NOT_PARTICIPATING`). Termin minął, gdy bieżący czas jest równy terminowi lub późniejszy.
Kampania i jej licznik są zablokowane na czas operacji (D05), więc limit miejsc obowiązuje także
przy jednoczesnych zgłoszeniach.

Parametry `GET /api/me/participations` i `GET /api/me/campaigns`: `page` (od 0, domyślnie 0) i `size`
(1–50, domyślnie 20); wartości spoza zakresu dają 400 `VALIDATION_ERROR` z nazwą parametru.

## Obiekty odpowiedzi (DTO)

### `CampaignSummaryDto` (lista, mapa)

| Pole | Typ | Opis |
|---|---|---|
| `id` | UUID | Identyfikator kampanii |
| `title` | string | Tytuł |
| `category` | enum | Kategoria |
| `image` | `ImageDto` \| null | Zdjęcie kampanii (D39); `null` bez zdjęcia |
| `basePrice` | decimal | Cena bazowa (gdy żaden próg nie obowiązuje) |
| `currentUnitPrice` | decimal | Cena bieżąca wg progów (wyliczana) |
| `priceTiers` | `[{ minParticipants, unitPrice }]` | Progi cenowe rosnąco wg `minParticipants` (D33) |
| `nextTier` | `{ minParticipants, unitPrice, participantsNeeded }` \| null | Najbliższy nieosiągnięty próg; `participantsNeeded` = brakująca liczba uczestników („Jeszcze 6 osób i cena spadnie do 32 zł”); `null` po osiągnięciu ostatniego progu (D31, D33) |
| `participantCount` | int | Liczba uczestnictw ACTIVE i PICKED_UP |
| `minParticipants` | int | Minimum do realizacji |
| `maxParticipants` | int | Limit miejsc |
| `deadline` | datetime | Termin zbiórki |
| `pickupTime` | datetime | Termin odbioru (D33) |
| `pickup` | `{ lat, lng, address }` | Punkt odbioru |
| `distanceKm` | double \| null | Odległość od punktu wyszukiwania w km, bez zaokrąglenia (tylko `/nearby`) |
| `status` | enum | `CampaignStatus` |
| `createdAt` | datetime | Data utworzenia (plakietka „Nowa”, D37) |

### `CampaignDetailsDto` (szczegóły, wynik operacji organizatora)

Wszystkie pola `CampaignSummaryDto` bez `distanceKm` (w tym `basePrice`, `priceTiers`, `nextTier`,
`pickupTime` i `createdAt`), oraz:

| Pole | Typ | Opis |
|---|---|---|
| `description` | string \| null | Opis |
| `organizer` | `{ id, displayName }` | Organizator |
| `version` | long | Wersja do blokady optymistycznej przy edycji (D05) |
| `myParticipationStatus` | enum \| null | Status uczestnictwa wywołującego: `ACTIVE`, `CANCELLED`, `PICKED_UP`; `null` dla gościa i użytkownika bez uczestnictwa (D25) |
| `isOrganizer` | boolean | `true`, gdy wywołujący jest autorem kampanii (frontend pokazuje „Edytuj” i „Anuluj kampanię”); `false` dla gościa (D25) |
| `isEditable` | boolean | `true`, gdy wywołujący jest autorem kampanii, a kampania jest edytowalna (stan OPEN bez uczestników, D16): frontend pokazuje wtedy „Edytuj”; `false` dla gościa i innych użytkowników |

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
| `ImageDto` | `imageId` (UUID), `url` (pełna wersja, `/api/images/{id}`), `thumbnailUrl` (miniatura, `/api/images/{id}/thumb`); ścieżki względne, pod tym samym adresem co API (D12) |
| `TokenDto` | `token`, `expiresIn` (sekundy, 3600) |
| `ParticipantDto` | `participationId`, `userId`, `displayName`, `status`, `joinedAt` |
| `SavingsDto` | `totalSaved` (decimal, zł, 2 miejsca po przecinku), `campaignsCount` (int): suma `basePrice` − cena końcowa po uczestnictwach `ACTIVE` i `PICKED_UP` w kampaniach CLOSED i COMPLETED oraz ich liczba, także z oszczędnością 0 (D38) |
| `Page<T>` | `content: T[]`, `page`, `size`, `totalElements` |
