# Analiza prototypu `groupbuy-platform`

Źródło: <https://github.com/pxyvrld/groupbuy-platform> (gałąź `main`, commit `23fb01a`),
lokalnie w `../groupbuy-platform` (tylko do odczytu). Wcześniejszy projekt portfolio rozwijany
etapami (gałęzie `week1`–`week6`).

## Stan prototypu

| Obszar | Stan |
|---|---|
| Frontend | React 19 + TypeScript (strict) + Vite 7 (`plugin-react-swc`), React Router 7. 8 stron, 6 komponentów, CSS per komponent. Wszystkie dane z mocka `data/campaigns.ts`, UI po angielsku. |
| Auth | Atrapa: formularz zapisuje e-mail do `localStorage` i przekierowuje na `/dashboard`. Brak tokenu, brak ochrony tras. |
| Backend | Spring Boot 4.0.3, Java 25. CRUD kampanii w pamięci (`List<CampaignDto>`), `id: Long`, `SecurityConfig` z `permitAll`, błędy walidacji jako `{ "errors": {...} }`, `ddl-auto=update`. Gałąź `week6`: puste migracje Flyway. |
| Baza | `docker-compose.yml` z obrazem `postgres:16` (bez PostGIS). |
| Docs | README (portfolio), `progress.md`, `tech-stack.md`, `database_schema.md`, wireframe'y (5), screenshoty week1–week4 (desktop + mobile). |

## Frontend: struktura

```
src/
  App.tsx            BrowserRouter + Header/Footer + Routes
  main.tsx, index.css (reset, zmienne CSS), App.css (layout, siatka kart, media queries)
  types/index.ts     Campaign, Pricing, PricingTier{min,max,pricePerPerson}, People, Category, Organizer
  data/campaigns.ts  12 kampanii-atrap (obrazki z assets/)
  components/        Header, Footer, Hero, HowItWorks, CampaignCard, Filters  (+ styles/*.css)
  pages/             Home, Campaigns, CampaignDetails, Login, SignUp, Dashboard, CreateCampaign, NotFound (+ styles/*.css)
  assets/            logo.png, timeicon.png, peopleicon.png, 12 zdjęć produktów
```

Trasy: `/`, `/campaigns`, `/campaign/:id`, `/login`, `/signup`, `/dashboard`, `/create`, `*`.

Styl wizualny (do zachowania): ciemny pasek nawigacji `#111827`, tło `#0d7e58`, akcent
`#10B981`, białe karty z zaokrągleniami, pigułki kategorii i licznika czasu na zdjęciu,
pasek postępu, lista progów z wyróżnieniem aktywnego, menu „hamburger” na telefonie.
Zmienne w `index.css` (`--color-primary`, `--color-dark`, `--color-bg`, `--color-accent`),
choć część CSS ma kolory wpisane na sztywno.

## Co przenosimy

| Element | Pliki | Uwagi |
|---|---|---|
| Konfiguracja Vite/TS/ESLint | `vite.config.js`, `tsconfig.json`, `eslint.config.js`, `index.html`, `package.json` | Dodać zależności ze stacku (TanStack Query, react-leaflet + leaflet, react-hook-form, zod). W `vite.config` proxy `/api` → `localhost:8080` dla trybu dev. |
| Style globalne | `index.css`, `App.css` | Kolory sprowadzić do zmiennych CSS. |
| Układ | `Header.tsx`, `Footer.tsx` + CSS | Linki zależne od stanu zalogowania (Zaloguj / Moje kampanie / Wyloguj). |
| Strona główna | `Hero.tsx`, `HowItWorks.tsx`, `HomePage.tsx` + CSS | Teksty po polsku; kroki „Jak to działa” uzupełnić o odbiór osobisty. |
| Karta kampanii | `CampaignCard.tsx` + CSS | Główny komponent listy, patrz zmiany niżej. |
| Filtry | `Filters.tsx` + CSS | Rozszerzyć o promień i maks. cenę. |
| Szczegóły | `CampaignDetailsPage.tsx` + CSS | Sekcje postępu, progów i dołączenia zostają. |
| Formularze | `LoginPage`, `SignUpPage`, `CreateCampaignPage` + CSS | Zostaje wygląd; logika formularzy od nowa. |
| Panel | `DashboardPage.tsx` + CSS | Zakładki „Moje kampanie” / „Dołączone” odpowiadają `GET /api/me/campaigns` i `GET /api/me/participations`. |
| 404 | `NotFoundPage.tsx` + CSS | Tylko tłumaczenie. |
| Grafiki | `assets/logo.png`, `timeicon.png`, `peopleicon.png`, `public/favicon.png` | Zdjęcia produktów tylko jako dane przykładowe (seed), nie w kodzie UI. |

## Co odrzucamy i dlaczego

| Element | Powód |
|---|---|
| `data/campaigns.ts` | Mock; dane pochodzą z API. |
| Atrapa auth w `localStorage` (`user`, `username`) | Zastąpiona przez JWT (D09). |
| `mockUser` i liczenie oszczędności w `DashboardPage` | Dane z API; „oszczędność” nie występuje w wymaganiach. |
| Wyszukiwanie tekstowe po tytule w `Filters` | Brak w wymaganiach i w API (`/nearby` nie ma parametru tekstowego). |
| Sortowanie „popular” i „price-desc” | API ma `distance`, `deadline`, `price` (rosnąco). |
| `slug`, `Organizer.username`, `Category.{icon,color}` w typach | Brak w modelu danych; ikona i kolor kategorii jako słownik po stronie frontu. |
| Cały backend prototypu | In-memory, `Long id`, własny format błędów, `ddl-auto=update`, brak PostGIS i JWT; nowy backend pisany od zera wg `docs/` (pakiety per funkcja, D01). |
| `docker-compose.yml` prototypu | Obraz `postgres:16` bez PostGIS; nowy compose z `postgis/postgis:16-3.4`, backendem i frontendem z nginx (D12). |
| README „dla rekruterów”, `progress.md`, `tech-stack.md` | Dokumenty portfolio, nie dotyczą pracy. |
| Java 25 / Spring Boot 4 z prototypu | Stack pracy: Java 21 (LTS). |

## Co trzeba zmienić przy przenoszeniu

1. **Mocki → API.** Klient HTTP (`fetch` z nagłówkiem `Authorization`) + hooki TanStack Query
   (`useNearbyCampaigns`, `useCampaign`, `useJoinCampaign`…). Obsługa błędów Problem Details
   (`title`, `detail`, `errors` pól) i stanów ładowania.
2. **Auth: localStorage-atrapa → JWT.** `AuthContext` przechowuje token z `POST /api/auth/login`
   (localStorage, ważność 1 h, `expiresIn`), pobiera `/api/me`, wylogowuje po 401 lub wygaśnięciu.
   Chronione trasy: `/dashboard`, `/create`, edycja kampanii.
3. **UI po polsku.** Wszystkie teksty, formaty dat `pl-PL`, waluta `zł`. `Footer`: aktualny rok,
   bez linków portfolio.
4. **`id: number` → UUID (`string`).** Trasy `/campaign/:id` bez `parseInt`; klucze list po UUID.
5. **Typy zgodne z API.** `CampaignSummary` (z `/nearby`, z `distanceKm`) i `CampaignDetails`.
   Progi: `{ minParticipants, unitPrice }` zamiast `{min, max, pricePerPerson}`; zakres „do” liczony
   z następnego progu. `currentUnitPrice`, `participants`, `maxParticipants`, `minParticipants`
   zamiast `people`/`pricing`. Kategorie wg enumu `Category` (FOOD, HOME, GARDEN, BEAUTY, SPORT,
   ELECTRONICS, OTHER). Statusy wg `CampaignStatus`.
6. **Brak mapy → react-leaflet.** Nowe komponenty: mapa z pinezkami wyników i okręgiem promienia,
   wybór lokalizacji (Geolocation API lub kliknięcie), wybór punktu odbioru w formularzu.
   Strona `/campaigns` jako widok mapa + lista (FR06). Atrybucja OSM (NFR07).
7. **Odległość i punkt odbioru.** Karta pokazuje `distanceKm` i adres odbioru; szczegóły pokazują
   punkt na mapie i termin odbioru.
8. **`CampaignCard`.** Licznik czasu: jeden wspólny interwał zamiast `setInterval` co sekundę w każdej
   karcie; usunąć zagnieżdżony `<button>` w `<Link>` (niepoprawny HTML); poprawić `campaign. id` (spacje).
   Pasek postępu względem `maxParticipants`, znacznik minimum.
9. **Formularz kampanii.** react-hook-form + zod: dynamiczna lista progów (`useFieldArray`), walidacja
   reguł z `03a` (progi rosnące wg liczby, malejące wg ceny, `min ≤ max`, `pickupTime > deadline`,
   terminy w przyszłości), punkt odbioru na mapie, termin odbioru (brak w prototypie).
10. **Szczegóły kampanii.** Przycisk „Dołącz” / „Zrezygnuj” zależnie od stanu uczestnictwa i statusu;
    widok organizatora: lista uczestników, „Oznacz odbiór”, „Anuluj”, „Edytuj”.
11. **Responsywność.** Media queries z `App.css` odwołują się do klas innych komponentów
    (`.hero`, `.filters`); przenieść je do plików CSS komponentów.
