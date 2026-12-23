# Analiza prototypu `groupbuy-platform`

Źródło: <https://github.com/pxyvrld/groupbuy-platform> (gałąź `main`, commit `23fb01a`),
lokalnie w `../groupbuy-platform` (tylko do odczytu). Wcześniejszy projekt portfolio rozwijany
etapami (gałęzie `week1`–`week6`).

**Zasada (D02):** z prototypu przenosimy wyłącznie **strukturę**: listę ekranów, routing, typy
danych (po dostosowaniu do API) i przepływy użytkownika. **Nie przenosimy wyglądu ani CSS.**
Interfejs zostanie zaprojektowany od nowa na podstawie makiet przygotowanych przed implementacją;
sposób stylowania wybierzemy po makietach.

## Stan prototypu

| Obszar | Stan |
|---|---|
| Frontend | React 19 + TypeScript (strict) + Vite 7 (`plugin-react-swc`), React Router 7. 8 stron, 6 komponentów, CSS per komponent. Wszystkie dane z mocka `data/campaigns.ts`, UI po angielsku. |
| Auth | Atrapa: formularz zapisuje e-mail do `localStorage` i przekierowuje na `/dashboard`. Brak tokenu, brak ochrony tras. |
| Backend | Spring Boot 4.0.3, Java 25. CRUD kampanii w pamięci (`List<CampaignDto>`), `id: Long`, `SecurityConfig` z `permitAll`, błędy walidacji jako `{ "errors": {...} }`, `ddl-auto=update`. Gałąź `week6`: puste migracje Flyway. |
| Baza | `docker-compose.yml` z obrazem `postgres:16` (bez PostGIS). |
| Docs | README (portfolio), `progress.md`, `tech-stack.md`, `database_schema.md`, wireframe'y (5), screenshoty week1–week4 (desktop + mobile). |

## Co przenosimy (struktura)

### Lista ekranów i routing

| Trasa w prototypie | Ekran | W nowej aplikacji |
|---|---|---|
| `/` | Strona główna (hero, wyróżnione kampanie, „Jak to działa”) | Strona główna z wejściem do wyszukiwania w okolicy |
| `/campaigns` | Lista kampanii z filtrami | Wyszukiwanie: mapa + lista, promień, fraza, kategoria, sortowanie (UC04, UC05) |
| `/campaign/:id` | Szczegóły kampanii | Szczegóły z mapą punktu odbioru; akcje uczestnika i organizatora (UC06–UC08, UC12–UC15, UC17) |
| `/login`, `/signup` | Logowanie, rejestracja | Bez zmian funkcjonalnych (UC01, UC02), JWT |
| `/dashboard` | Panel: „Moje kampanie” / „Dołączone” | Bez zmian (UC09, UC14, FR17), dane z `GET /api/me/campaigns` i `GET /api/me/participations` |
| `/create` | Formularz kampanii | Formularz z progami, mapą punktu odbioru i terminem odbioru (UC10, UC11); ten sam formularz do edycji (UC12) |
| `*` | 404 | Bez zmian |

Trasy chronione: `/dashboard`, `/create`, edycja kampanii.

### Typy danych (po dostosowaniu do API)

Prototyp (`types/index.ts`) ma `Campaign` z zagnieżdżonymi `pricing`, `people`, `category`,
`organizer`. Przenosimy podział na podtypy, ale pola zgodnie z `docs/api.md`:

- `id: number` → UUID (`string`); trasy bez `parseInt`;
- progi `{min, max, pricePerPerson}` → `{ minParticipants, unitPrice }` (zakres „do” liczony
  z następnego progu);
- `people.{current, capacity, minRequired}` → `participantCount`, `maxParticipants`, `minParticipants`;
- `pricing.currentPrice` → `currentUnitPrice` (wyliczana na serwerze);
- nowe: `pickup { lat, lng, address }`, `pickupTime`, `distanceKm`, `status` wg `CampaignStatus`;
- kategorie wg enumu `Category` (FOOD, HOME, GARDEN, BEAUTY, SPORT, ELECTRONICS, OTHER);
- usunięte: `slug`, `organizer.username`, `category.{icon,color}`.

### Przepływy użytkownika

- Przeglądanie bez logowania, logowanie dopiero przy akcji wymagającej konta (dołączenie,
  utworzenie kampanii) — zgodne z D09 i diagramami 02a–02c.
- Karta kampanii jako punkt wejścia do szczegółów; postęp zbiórki (liczba uczestników / limit)
  i lista progów z wyróżnieniem aktywnego.
- Panel z dwiema zakładkami (organizowane / dołączone) i przyciskiem tworzenia kampanii.
- Formularz kampanii w sekcjach: dane produktu, ceny i progi, liczba uczestników, terminy.

## Czego nie przenosimy i dlaczego

| Element | Powód |
|---|---|
| Wygląd i wszystkie pliki CSS (`components/styles/*.css`, `pages/styles/*.css`, `index.css`, `App.css`) | Interfejs projektowany od nowa na podstawie makiet (D02). |
| Kod komponentów JSX jako taki | Przeniesiona jest struktura ekranów, nie implementacja; komponenty powstaną według makiet. |
| Grafiki (`assets/*`) | Nowa identyfikacja wizualna według makiet; zdjęcia produktów mogą posłużyć wyłącznie jako dane przykładowe (seed). |
| `data/campaigns.ts` | Mock; dane pochodzą z API. |
| Atrapa auth w `localStorage` (`user`, `username`) | Zastąpiona przez JWT (D09). |
| `mockUser` i liczenie oszczędności w `DashboardPage` | Dane z API; sumę oszczędności (FR16) liczy serwer (`GET /api/me/savings`, D38). |
| Sortowanie „popular” i po cenie | API ma `distance`, `deadline`, `newest` (D14). |
| Cały backend prototypu | In-memory, `Long id`, własny format błędów, `ddl-auto=update`, brak PostGIS i JWT; nowy backend pisany od zera wg `docs/` (pakiety per funkcja, D01). |
| `docker-compose.yml` prototypu | Obraz `postgres:16` bez PostGIS; nowy compose z `postgis/postgis:16-3.4`, backendem i frontendem z nginx (D12). |
| README „dla rekruterów”, `progress.md`, `tech-stack.md` | Dokumenty portfolio, nie dotyczą pracy. |
| Java 25 i Spring Boot 4.0.3 z prototypu | Stack pracy: Java 21 (LTS) i Spring Boot 4.1.3 (D29). |

Wyszukiwanie tekstowe po tytule z prototypu wraca jako parametr `q` (D14).

## Co trzeba zmienić względem prototypu

1. **Mocki → API.** Klient HTTP z nagłówkiem `Authorization` + hooki TanStack Query. Obsługa
   błędów Problem Details i stanów ładowania.
2. **Auth: atrapa → JWT.** `AuthContext` z tokenem z `POST /api/auth/login` (localStorage, 1 h),
   `/api/me`, wylogowanie po 401 lub wygaśnięciu; chronione trasy.
3. **UI po polsku.** Teksty, formaty dat `pl-PL`, waluta `zł`.
4. **Mapa (react-leaflet).** Wyniki jako pinezki z okręgiem promienia, wybór lokalizacji
   (Geolocation API lub kliknięcie, ostatnia lokalizacja w `localStorage`, D24), wybór punktu
   odbioru w formularzu, atrybucja OSM (NFR07).
5. **Formularz kampanii.** react-hook-form + zod: dynamiczna lista progów, walidacja reguł z `03a`,
   zdjęcie wgrywane z urządzenia (D39, wcześniej adres URL, D20), termin odbioru.
6. **Szczegóły kampanii.** „Dołącz” / „Zrezygnuj” zależnie od stanu uczestnictwa i statusu; widok
   organizatora: lista uczestników, „Oznacz odbiór”, „Zakończ kampanię”, „Anuluj”, „Edytuj”
   (tylko bez aktywnych uczestnictw, D16).
7. **Uwagi do kodu prototypu, których nie powtarzamy:** licznik czasu z `setInterval` w każdej
   karcie, `<button>` zagnieżdżony w `<Link>`, media queries w `App.css` odwołujące się do klas
   innych komponentów, kolory wpisane na sztywno obok zmiennych CSS.
