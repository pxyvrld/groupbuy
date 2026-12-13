# Pomiary wyszukiwania kampanii w promieniu

Moduł części badawczej pracy. Plan badań (metody M1–M3, dane S1/S2, procedura, pliki wyników):
[`docs/benchmark.md`](../docs/benchmark.md). Runner jest w backendzie (pakiet `pl.groupbuy.bench`,
profil Springa `bench`), generator danych w `sql/`, statystyki i wykresy w `scripts/`.

## Wymagania

- Docker Desktop (backend WSL 2), JDK 21, PowerShell 5.1 lub nowszy: jak do zwykłego uruchomienia
  projektu.
- Plik `.env` w katalogu głównym repozytorium (kopia `.env.example`, wypełniony `JWT_SECRET`):
  `docker compose` wymaga go także przy starcie samej bazy.
- Python 3.13 do wykresów (raz):

  ```powershell
  python -m venv bench/.venv
  bench/.venv/Scripts/python -m pip install -r bench/scripts/requirements.txt
  ```

## Przygotowanie komputera

Warunki z `docs/benchmark.md` (rozdział 7), sprawdzane przed każdym pełnym przebiegiem:

1. Zasilanie sieciowe; w laptopie ładowarka podłączona przez cały przebieg.
2. Plan zasilania o najwyższej wydajności (Ustawienia → System → Zasilanie, albo
   `powercfg /setactive SCHEME_MIN`). Wyłączone usypianie i wygaszanie dysku na czas pomiaru.
3. Zamknięte inne programy (przeglądarka, IDE, komunikatory, synchronizacja plików), wstrzymane
   aktualizacje Windows i skanowanie antywirusowe.
4. Zatrzymane pozostałe kontenery projektu: `docker compose stop backend frontend`. Skrypt
   ostrzega, jeśli obok bazy działają inne kontenery.
5. Komputer nieużywany w trakcie pomiaru.

## Uruchomienie

Z katalogu głównego repozytorium, w PowerShell:

```powershell
.\bench\run.ps1                                   # pełny plan: S1 i S2, 1 tys. – 1 mln, wszystkie metody
.\bench\run.ps1 -Scenarios S2                     # jeden scenariusz
.\bench\run.ps1 -Sizes 1000,10000 -Measurements 5 -OutputDir C:\tmp\bench-check   # przebieg kontrolny
```

Skrypt:

1. uruchamia kontener `db` z `docker-compose.yml` z portem `127.0.0.1:5432` z
   `docker-compose.dev.yml` (jeśli kontener działał bez portu, compose odtworzy go; dane zostają
   w wolumenie) i zakłada bazę `groupbuy_bench`, jeśli jej nie ma; schemat tworzą migracje Flyway
   przy starcie runnera;
2. zapisuje sprzętową część `results/environment.txt`;
3. uruchamia runner (`./mvnw.cmd spring-boot:run` z profilem `bench`, heap 4 GB), który ładuje
   dane, mierzy M3, M2, M1, zapisuje wyniki i kończy proces; kod wyjścia różny od 0 oznacza błąd
   (np. różne wyniki M2 i M3).

Parametry skryptu (pominięte biorą wartości z `backend/src/main/resources/application-bench.yml`,
czyli pełny plan):

| Parametr | Znaczenie | Domyślnie |
|---|---|---|
| `-Scenarios` | scenariusze | `S1,S2` |
| `-Sizes` | liczby kampanii | `1000,10000,100000,1000000` |
| `-Radii` | promienie [km] | `1,5,20,50` |
| `-Methods` | metody (kolejność dla rozmiaru zawsze M3, M2, M1) | `M1,M2,M3` |
| `-Warmup` | zapytania rozgrzewkowe na kombinację | `20` |
| `-Measurements` | pomiary na kombinację | `100` (M1 przy 1 mln: 5 + 20) |
| `-ExplainSizes` | rozmiary z planami zapytań (promień 5 km) | `100000,1000000` |
| `-OutputDir` | katalog z `results/` i `plans/` | `bench/` |
| `-NoAccuracy` | bez testu dokładności | test wykonywany |
| `-Heap` | heap JVM runnera | `4g` |

Runner można też uruchomić bez skryptu (bez sprzętowej części `environment.txt`), z parametrami
Springa:

```powershell
cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=bench" "-Dspring-boot.run.arguments=--bench.scenarios=S2 --bench.sizes=1000"
```

## Ile to trwa

Szacunek dla pełnego planu na komputerze z `results/environment.txt`, z przebiegu kontrolnego
(1 i 10 tys.) i z krótkiej próby przy 1 mln kampanii: **około 45 minut – 1 godziny**. Prawie cały
czas zajmuje 1 mln kampanii (ładowanie ok. 20 s, zapytania M1 i M2 po 0,5–3 s, w S2 przy 20
i 50 km także M3 po 1–2 s); S2 przy 1 mln to ok. 20–25 minut, S1 przy 1 mln ok. 10 minut,
rozmiary do 100 tys. razem kilka minut. Przebieg kontrolny trwa około pół minuty. Runner wypisuje
postęp po każdej kombinacji (mediana, p95, czas kroku) w konsoli i w `results/run.log`.

## Wyniki

| Ścieżka | Zawartość |
|---|---|
| `results/raw_S1.csv`, `raw_S2.csv` | surowe pomiary, wiersz na zapytanie (czas w ns) |
| `results/accuracy.csv` | test dokładności: 1000 par, haversine i elipsoida |
| `results/environment.txt` | sprzęt, system, Docker, WSL, wersje oprogramowania, ustawienia bazy |
| `results/parameters.txt` | parametry przebiegu i ziarna |
| `results/run.log` | log runnera |
| `plans/<scenariusz>_<rozmiar>_<metoda>_r5.txt` | `EXPLAIN (ANALYZE, BUFFERS)` dla M2 i M3 |
| `plans/S2_1M_M3_r1.txt`, `_r20.txt`, `_r50.txt` | plany dodatkowe M3 dla pozostałych promieni, wykonane po przebiegu (`docs/benchmark.md`, 5.5) |
| `results/summary.csv`, `summary.md` | statystyki i tabele do pracy (tworzy `plot.py`) |
| `plots/*.png`, `plots/*.svg` | wykresy (tworzy `plot.py`) |

Kolejny przebieg nadpisuje pliki scenariuszy, które obejmuje (`raw_S1.csv` przy `-Scenarios S1`
itd.); pliki innych scenariuszy zostają. Przebiegi próbne warto kierować do innego katalogu
(`-OutputDir`), żeby nie trafiły do repozytorium.

## Statystyki i wykresy

```powershell
bench/.venv/Scripts/python bench/scripts/plot.py
bench/.venv/Scripts/python bench/scripts/plot.py --results C:\tmp\bench-check\results --plots C:\tmp\bench-check\plots
```

Skrypt liczy medianę i p95 (najbliższa ranga) dla każdej kombinacji, zapisuje `summary.csv`
i `summary.md` (tabele median i p95 w formacie polskim oraz podsumowanie testu dokładności),
a dla każdego scenariusza dwa wykresy w PNG i SVG: czas względem liczby kampanii (skala
logarytmiczna, panel na promień) i czas względem promienia przy największej liczbie kampanii.
Wykresy są w czerni i szarościach, metody różnią się znacznikiem i stylem linii.

## Gdy coś nie działa

- **Port 5432 zajęty:** ustaw inny `DB_PORT` w `.env`; skrypt i runner go użyją.
- **`could not resize shared memory segment`:** brak miejsca w `/dev/shm` kontenera (64 MB). Runner
  wykonuje VACUUM bez równoległych procesów właśnie z tego powodu; jeśli błąd pojawi się
  w zapytaniu, opisz to i zwiększ `shm_size` usługi `db` tylko na czas pomiarów.
- **Brak pamięci JVM przy M1 z 1 mln kampanii:** zwiększ `-Heap` (np. `6g`).
- **Przerwany przebieg:** pliki `raw_*.csv` są zapisywane po każdej kombinacji, ale przebieg
  trzeba powtórzyć dla danego scenariusza, żeby mieć komplet z jednego uruchomienia; indeks GiST
  zostaje odtworzony przy następnym ładowaniu.
