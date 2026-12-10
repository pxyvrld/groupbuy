# groupbuy

Platforma lokalnych zakupów grupowych. Organizator tworzy kampanię wspólnego zakupu z progami
cenowymi: im więcej uczestników, tym niższa cena jednostkowa. Zamiast wysyłki towar odbiera się
osobiście w lokalnym punkcie, a użytkownik wyszukuje kampanie w zadanym promieniu od swojej
lokalizacji (PostgreSQL + PostGIS). Projekt jest realizowany w ramach pracy inżynierskiej;
część badawcza porównuje wydajność metod wyszukiwania w promieniu.

## Status

W trakcie realizacji: gotowy projekt (wymagania, przypadki użycia, kontrakt API, diagramy UML,
decyzje projektowe), szkielet backendu (Spring Boot 4.1, schemat bazy, obsługa błędów, CI),
uwierzytelnianie (rejestracja, logowanie, JWT), kampanie z progami cenowymi (tworzenie, edycja,
anulowanie), wyszukiwanie kampanii w promieniu (PostGIS), udział w kampaniach oraz baza
frontendu z ekranem „Kampanie w okolicy”. Pozostałe ekrany i pomiary w przygotowaniu.

## Uruchomienie (backend)

Wymagania: Java 21, Docker Desktop. Polecenia w PowerShell, z katalogu głównego repozytorium.

```powershell
Copy-Item .env.example .env          # jednorazowo; wartości domyślne pasują do backendu
docker compose up -d db              # PostgreSQL 16 + PostGIS na 127.0.0.1:5432
docker compose ps                    # usługa db powinna mieć status (healthy)

cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"   # migracje Flyway, API na http://localhost:8080
```

Profil `dev` ma domyślny sekret do podpisywania tokenów JWT. Bez tego profilu trzeba ustawić zmienną
`JWT_SECRET` (klucz w Base64, min. 256 bitów, np. `openssl rand -base64 32`); bez niej aplikacja
nie wystartuje (D30).

Dokumentacja API: <http://localhost:8080/api/docs/ui> (Swagger UI), specyfikacja OpenAPI:
<http://localhost:8080/api/docs>.

Testy (jednostkowe i integracyjne na Testcontainers z obrazem `postgis/postgis:16-3.4`; wymagają
działającego Dockera):

```powershell
cd backend
./mvnw.cmd verify
```

Zatrzymanie bazy: `docker compose down` (dane zostają w wolumenie `groupbuy_db-data`;
`docker compose down -v` usuwa je).

## Uruchomienie (frontend)

Wymagania: Node.js 24. Backend musi działać na <http://localhost:8080>: serwer Vite przekazuje
do niego zapytania `/api`.

```powershell
cd frontend
npm install
npm run dev          # http://localhost:5173
```

Pozostałe polecenia: `npm run lint`, `npm run typecheck`, `npm test` (Vitest), `npm run build`
(wynik w `frontend/dist`).

## Planowany stos

- Backend: Java 21, Spring Boot (Web, Data JPA, Security, Validation), Hibernate Spatial + JTS,
  Flyway, springdoc-openapi
- Baza danych: PostgreSQL 16 + PostGIS, `geography(Point,4326)`, indeks GiST
- Frontend: React 19 + TypeScript + Vite, React Router, TanStack Query, react-leaflet,
  react-hook-form + zod
- Testy: JUnit 5, AssertJ, Spring Boot Test, Testcontainers (PostGIS)
- Uruchomienie: Docker Compose (nginx jako reverse proxy dla `/api`)

## Dokumentacja (`docs/`)

```
docs/
  requirements.md        aktorzy, wymagania funkcjonalne i niefunkcjonalne, słownik pojęć
  use-cases.md           przypadki użycia i scenariusze
  api.md                 kontrakt REST API
  decisions.md           decyzje projektowe (D01, D02, ...) z uzasadnieniem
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
