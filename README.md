# groupbuy

Platforma lokalnych zakupów grupowych. Organizator tworzy kampanię wspólnego zakupu z progami
cenowymi: im więcej uczestników, tym niższa cena jednostkowa. Zamiast wysyłki towar odbiera się
osobiście w lokalnym punkcie, a użytkownik wyszukuje kampanie w zadanym promieniu od swojej
lokalizacji (PostgreSQL + PostGIS). Projekt jest realizowany w ramach pracy inżynierskiej;
część badawcza porównuje wydajność metod wyszukiwania w promieniu.

## Status

W trakcie realizacji: gotowy projekt (wymagania, przypadki użycia, kontrakt API, diagramy UML,
decyzje projektowe). Implementacja i pomiary w przygotowaniu.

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
```
