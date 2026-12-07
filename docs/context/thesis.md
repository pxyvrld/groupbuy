# Kontekst pracy dyplomowej

## Dane formalne

| | |
|---|---|
| Uczelnia | Politechnika Krakowska, Wydział Mechaniczny |
| Kierunek | Informatyka Stosowana, studia stacjonarne I stopnia (inżynierskie) |
| Promotor | dr hab. inż. Grzegorz Filo, prof. PK |
| Tytuł roboczy | Projekt i implementacja platformy lokalnych zakupów grupowych z wykorzystaniem danych przestrzennych |

## Problem i rozwiązanie

- **Problem:** w zakupach grupowych cena jednostkowa spada wraz z liczbą uczestników, ale przy
  małych zamówieniach koszt wysyłki zjada uzyskaną zniżkę.
- **Rozwiązanie:** kampania kończy się odbiorem osobistym w lokalnym punkcie (brak wysyłki),
  a użytkownik wyszukuje kampanie w zadanym promieniu od swojej lokalizacji (PostgreSQL + PostGIS).

## Część badawcza

Porównanie wydajności trzech metod wyszukiwania kampanii w promieniu:

| Metoda | Opis |
|---|---|
| M1 | Haversine w Javie: pobranie wszystkich aktywnych kampanii z bazy, odległość i filtr liczone w aplikacji, bez wstępnego zawężenia prostokątem; celowo naiwna linia bazowa (D22) |
| M2 | `ST_DWithin` na `geography` bez indeksu przestrzennego |
| M3 | `ST_DWithin` na `geography` z indeksem GiST |

- Liczba kampanii: 1 tys., 10 tys., 100 tys., 1 mln; scenariusze S1 „Polska” i S2 „Kraków”.
- Promienie: 1, 5, 20 km (szybkie opcje w aplikacji) i 50 km (maksimum API, D27).
- Szczegółowy plan badań: `docs/benchmark.md` (D28).
- Pomiary wyłącznie lokalnie, na opisanym w pracy sprzęcie (moduł `bench/`).
- Mierzone jest czyste zapytanie przestrzenne (bez liczenia ceny i bez filtrów cenowych, D14, D15).
- Powiązane wymagania: NFR01 (wydajność), NFR02 (dokładność odległości).

## Harmonogram

| Termin | Etap |
|---|---|
| do 6.12 | Projekt (wymagania, przypadki użycia, API, diagramy) |
| 12–15.12 | Implementacja |
| 16–17.12 | Pomiary |
| 22.12 | Pełny tekst pracy do promotora |

## Środowisko pracy

Windows (PowerShell), VS Code, Docker Desktop. Backend uruchamiany przez `./mvnw.cmd`.
