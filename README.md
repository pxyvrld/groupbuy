# groupbuy

Platforma lokalnych zakupów grupowych. Zarejestrowany użytkownik tworzy kampanię wspólnego zakupu
z progami cenowymi: im więcej uczestników, tym niższa cena jednostkowa. Zamiast wysyłki towar
odbiera się osobiście w lokalnym punkcie, a użytkownik wyszukuje kampanie w zadanym promieniu
od swojej lokalizacji (PostgreSQL + PostGIS). Projekt jest realizowany w ramach pracy inżynierskiej;
część badawcza porównuje wydajność metod wyszukiwania w promieniu.

## Status

Zrealizowane: projekt (wymagania, przypadki użycia, kontrakt API, diagramy UML,
decyzje projektowe), backend (Spring Boot 4.1: uwierzytelnianie JWT, kampanie z progami cenowymi,
wyszukiwanie w promieniu z PostGIS, udział w kampaniach, zdjęcia kampanii), frontend (wyszukiwanie
z mapą, szczegóły, kreator kampanii, moje kampanie), wdrożenie w Docker Compose z danymi
demonstracyjnymi i moduł pomiarów wydajności (`bench/`). Pomiary są zakończone, wyniki są
w `bench/results`.

## Wymagania

- Uruchomienie: Docker Desktop (Docker Compose v2).
- Rozwój lokalny: dodatkowo Java 21 i Node.js 24.

Polecenia w PowerShell, z katalogu głównego repozytorium.

## Uruchomienie

Jednorazowo plik `.env` z kluczem do podpisywania tokenów JWT (D30, D42):

```powershell
Copy-Item .env.example .env
$b = [byte[]]::new(32); [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
# wklej wynik w .env po JWT_SECRET=
```

Start całości (baza, backend, frontend z nginx):

```powershell
docker compose up --build
```

Aplikacja: <http://localhost:8080>. Na zewnątrz jest wystawiony tylko ten port; baza i backend są
dostępne wyłącznie w sieci Dockera, a nginx przekazuje do backendu zapytania `/api`. Pierwszy start
trwa kilka minut (budowanie obrazów); kolejne kilkanaście sekund.

Domyślnie działa profil `demo` (D43): przy pierwszym starcie do pustej bazy trafia 30 kampanii
w Krakowie (ze zdjęciami, w różnych stanach) i konta demo:

| Konto | E-mail | Hasło |
|---|---|---|
| Organizatorka (Ewa Kowalska) | `organizator@groupbuy.test` | `demo1234` |
| Uczestnik (Tomasz Nowak) | `uczestnik@groupbuy.test` | `demo1234` |
| Druga uczestniczka (Kasia Wiśniewska) | `uczestniczka@groupbuy.test` | `demo1234` |

Organizatorka ma kampanie w każdym stanie (w tym zamkniętą do oznaczania odbiorów i zakończoną),
uczestnik ma oszczędności z zakończonych zbiórek. Terminy są liczone od chwili wstawienia danych.
Dane i zdjęcia zostają po restarcie (`docker compose down` + `up`) w wolumenach `groupbuy_db-data`
i `groupbuy_images`. Świeże dane demo: `docker compose down -v`, potem `docker compose up`.
Bez danych demo: w `.env` puste `SPRING_PROFILES_ACTIVE=`.

Zdjęcia demo pochodzą z Unsplash (licencja Unsplash), szczegóły w
[`docs/demo-photos.md`](docs/demo-photos.md).

## Rozwój lokalny

Baza w Dockerze z portem `127.0.0.1:5432` (plik `docker-compose.dev.yml`, używany razem
z głównym; samo `docker compose up` bazy nie wystawia):

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d db
```

Backend (migracje Flyway, API na <http://localhost:8080>; nie uruchamiaj równocześnie całego
compose, bo frontend zajmuje ten sam port):

```powershell
cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Profil `dev` ma domyślny sekret JWT; bez niego trzeba ustawić zmienną `JWT_SECRET` (D30). Profile
można łączyć, np. `"-Dspring-boot.run.profiles=dev,demo"` wstawia dane demo do pustej bazy.

Dokumentacja API: <http://localhost:8080/api/docs/ui> (Swagger UI), specyfikacja OpenAPI:
<http://localhost:8080/api/docs>.

Frontend (serwer Vite przekazuje `/api` do backendu na porcie 8080):

```powershell
cd frontend
npm install
npm run dev          # http://localhost:5173
```

Testy i kontrola jakości:

```powershell
cd backend; ./mvnw.cmd verify; cd ..    # JUnit + Testcontainers (postgis/postgis:16-3.4), wymaga Dockera
cd frontend; npm run lint; npm run typecheck; npm test; npm run build; cd ..
```

Zatrzymanie bazy: `docker compose down` (dane zostają w wolumenie; `docker compose down -v` je usuwa).

## Testy end-to-end

Scenariusze przypadków użycia w Playwright (`frontend/e2e/`, D44) biegną na całej aplikacji
z Docker Compose, w Chromium, w dwóch projektach: `desktop` (1440×900) i `phone` (390×844).
Każdy test zakłada przez API własne konta i kampanie; geolokalizacja, Nominatim i kafelki mapy
są podstawione w teście, więc nic nie idzie do usług publicznych.

```powershell
docker compose up --build -d --wait     # aplikacja na http://localhost:8080 (wymaga .env, patrz wyżej)
cd frontend
npm install
npx playwright install chromium         # jednorazowo
npm run test:e2e                        # wszystkie testy, oba projekty
npm run test:e2e -- --project=desktop   # jeden projekt
npm run test:e2e:ui                     # tryb UI Playwright
npx playwright show-report              # raport HTML ostatniego przebiegu
```

Inny adres aplikacji: zmienna `E2E_BASE_URL` (domyślnie `http://localhost:8080`). Testy
zamknięcia zbiórki czekają na harmonogram (co 60 s), więc przebieg trwa około 1,5–2 minut. Konta
i kampanie testów zostają w bazie i nie przeszkadzają kolejnym przebiegom; test dymny danych demo
wymaga danych sprzed mniej niż ok. tygodnia (terminy demo liczą się od ich wstawienia), świeże
dane: `docker compose down -v`, potem `docker compose up --build -d --wait`.

## Pomiary wydajności

Porównanie metod wyszukiwania w promieniu (M1 haversine w aplikacji, M2 `ST_DWithin` bez indeksu,
M3 z indeksem GiST) na danych syntetycznych do 1 mln kampanii. Plan badań: `docs/benchmark.md`,
uruchomienie i przygotowanie komputera: `bench/README.md`.

```powershell
.\bench\run.ps1                                       # pełny plan, wyniki w bench/results i bench/plans
bench/.venv/Scripts/python bench/scripts/plot.py      # statystyki i wykresy w bench/plots
```

## Stos

- Backend: Java 21, Spring Boot (Web, Data JPA, Security, Validation, Actuator), Hibernate Spatial
  + JTS, Flyway, springdoc-openapi
- Baza danych: PostgreSQL 16 + PostGIS, `geography(Point,4326)`, indeks GiST
- Frontend: React 19 + TypeScript + Vite, React Router, TanStack Query, react-leaflet,
  react-hook-form + zod
- Testy: JUnit 5, AssertJ, Spring Boot Test, Testcontainers (PostGIS), Vitest, Playwright (E2E)
- Uruchomienie: Docker Compose (nginx jako reverse proxy dla `/api`, wolumeny na dane bazy i zdjęcia)

## Dokumentacja (`docs/`)

```
docs/
  requirements.md        aktorzy, wymagania funkcjonalne i niefunkcjonalne, słownik pojęć
  use-cases.md           przypadki użycia i scenariusze
  api.md                 kontrakt REST API
  decisions.md           decyzje projektowe (D01, D02, ...) z uzasadnieniem
  demo-photos.md         źródło i licencja zdjęć danych demo
  context/
    thesis.md            kontekst pracy i części badawczej
    prototype-analysis.md  analiza wcześniejszego prototypu
  diagrams/
    README.md            spis diagramów, notacja, renderowanie
    *.puml               źródła PlantUML
    *.svg, *.png         wyrenderowane diagramy
  mockups/               makiety interfejsu (PNG)
```

## Projekt interfejsu

Makiety interfejsu są w [`docs/mockups/`](docs/mockups/), każdy ekran w motywie jasnym i ciemnym
(`-light`, `-dark`):

- desktop (4 ekrany): wyszukiwanie kampanii z mapą (`desktop-main`), szczegóły kampanii
  (`desktop-campaign-details`), kreator kampanii (`desktop-create-campaign`), moje kampanie
  (`desktop-my-campaigns`),
- mobile (3 ekrany): mapa (`mobile-map`), wybór lokalizacji (`mobile-location`), logowanie (`mobile-login`).

[<img src="docs/mockups/desktop-main-light.png" width="480" alt="Makieta: wyszukiwanie kampanii z mapą (desktop, motyw jasny)">](docs/mockups/)
