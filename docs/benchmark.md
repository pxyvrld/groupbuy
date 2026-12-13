# Plan badań: wydajność wyszukiwania kampanii w promieniu

Plan części badawczej pracy. Opisuje metody, dane, procedurę pomiaru i sposób raportowania;
implementacja powstaje w module `bench/` i w backendzie (profil `bench`). Powiązane decyzje:
D04, D13, D14, D15, D22, D27, D28. Powiązane wymagania: NFR01, NFR02.

## 1. Pytanie badawcze

Jak liczba kampanii i promień wyszukiwania wpływają na czas wyszukiwania kampanii w promieniu
w zależności od metody (M1, M2, M3)?

Hipotezy do sprawdzenia:

- **H1.** Czas M1 i M2 rośnie w przybliżeniu liniowo z liczbą kampanii, niezależnie od promienia,
  bo obie metody przeglądają całą tabelę.
- **H2.** Czas M3 zależy głównie od liczby zwróconych wyników, a nie od liczby kampanii w tabeli.
- **H3.** Przewaga M3 nad M2 maleje, gdy wynik obejmuje dużą część tabeli (duży promień przy
  dużej gęstości danych: scenariusz S2, promień 20 i 50 km).

## 2. Metody

Wszystkie metody mają ten sam kontrakt: dla punktu (lat, lng) i promienia R zwracają **wszystkie**
aktywne kampanie (`OPEN`, `THRESHOLD_REACHED`) z punktem odbioru w odległości ≤ R, jako listę
par (id, odległość w km) **posortowaną rosnąco według odległości**, **bez stronicowania**. Pomiar
nie obejmuje filtrów `q` i `category` (D14) ani wyliczania ceny (D15).

| Metoda | Opis |
|---|---|
| M1 | Pobranie wszystkich aktywnych kampanii (id, lat, lng) z bazy; odległość wzorem haversine w Javie, filtr d ≤ R i sortowanie w aplikacji. Bez wstępnego zawężenia prostokątem ograniczającym (celowo naiwna linia bazowa, D22). |
| M2 | `ST_DWithin` na `geography(Point,4326)` bez indeksu przestrzennego; odległość `ST_Distance`, sortowanie w bazie. |
| M3 | To samo zapytanie co M2, z indeksem GiST na `pickup_location` (D04). |

**M1, wzór haversine** (model kuli, R<sub>Z</sub> = 6371,0088 km, średni promień Ziemi według IUGG):

d = 2 · R<sub>Z</sub> · asin( √( sin²(Δφ/2) + cos φ₁ · cos φ₂ · sin²(Δλ/2) ) ),

gdzie φ to szerokość, λ długość geograficzna w radianach.

**M2 i M3, zapytanie** (identyczny tekst w obu metodach; różni je tylko istnienie indeksu):

```sql
SELECT id, ST_Distance(pickup_location, :p) / 1000.0 AS distance_km
FROM campaigns
WHERE status IN ('OPEN', 'THRESHOLD_REACHED')
  AND ST_DWithin(pickup_location, :p, :radius_m)
ORDER BY distance_km;
-- :p = ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography  (kolejność lng, lat)
```

`ST_DWithin` i `ST_Distance` na `geography` liczą na elipsoidzie WGS 84 (domyślnie
`use_spheroid = true`).

**Zgodność wyników:**

- M2 i M3 muszą zwrócić identyczny zbiór kampanii dla każdego zapytania. Runner porównuje
  odcisk wyniku (liczba id i suma ich skrótów 64-bitowych, niezależna od kolejności), liczony
  poza mierzonym odcinkiem czasu; przy 1 mln wyników pełne zbiory id z M3 nie mieściłyby się
  w pamięci do czasu pomiarów M2. Rozbieżność przerywa przebieg jako błąd (oznacza błąd
  w implementacji, nie różnicę metod).
- M1 liczy na kuli, M2 i M3 na elipsoidzie, więc kampanie leżące blisko granicy promienia mogą
  zostać zakwalifikowane inaczej. Różnice M1 względem M3 są raportowane osobno: liczba kampanii
  tylko w wyniku M1 i tylko w wyniku M3 (kolumny `only_m1`, `only_m3`). Wynik M3 do porównania
  jest pobierany poza mierzonym odcinkiem czasu.

## 3. Dane testowe

### 3.1. Baza i generator

- Osobna baza `groupbuy_bench` w kontenerze `postgis/postgis:16-3.4`; schemat z migracji Flyway,
  czyli ta sama tabela `campaigns` (ta sama szerokość wiersza i te same indeksy) co w aplikacji.
- Dane syntetyczne generuje skrypt SQL: `setseed(...)` ze stałym ziarnem, potem
  `INSERT ... SELECT ... FROM generate_series(1, N)`; punkt jako
  `ST_SetSRID(ST_MakePoint(lng, lat), 4326)::geography`.
- Współrzędne w S1: równomiernie na powierzchni kuli. Szerokość losowana przez sinus
  (równe przedziały sinusa szerokości odpowiadają równym polom pasów), długość równomiernie:

  ```sql
  lat = degrees(asin(sin(radians(49.0)) + random() * (sin(radians(54.8)) - sin(radians(49.0)))))
  lng = 14.1 + random() * (24.1 - 14.1)
  ```

- Współrzędne w S2: równomiernie w stopniach, `lat = lat_min + random() * (lat_max − lat_min)`,
  analogicznie `lng`.
- Wszystkie kampanie w stanie `OPEN` z terminem w przyszłości, więc N = liczba aktywnych kampanii.
  Jeden syntetyczny organizator. Pozostałe kolumny wypełnione stałymi wartościami o realistycznej
  długości (tytuł ok. 40 znaków, opis ok. 300 znaków). Bez progów cenowych i uczestnictw (pomiar
  ich nie czyta, D15).
- Po załadowaniu każdego zestawu: `VACUUM (ANALYZE, PARALLEL 0) campaigns`. Statystyki są te same
  co po `ANALYZE`, a VACUUM dodatkowo ustawia bity podpowiedzi (hint bits) i mapę widoczności
  oraz zeruje licznik wstawień. Bez tego pierwszy odczyt każdej strony zapisywałby bity
  podpowiedzi w trakcie mierzonych zapytań (w S1 punkty pomiarowe trafiają w strony nieodczytane
  podczas rozgrzewki), a po wstawieniu 1 mln wierszy w trakcie pomiarów mógłby ruszyć
  autovacuum. `PARALLEL 0`, bo równoległy VACUUM trzyma pamięć w dynamicznej pamięci
  współdzielonej, która przy 1 mln wierszy nie mieści się w domyślnym `/dev/shm` kontenera
  (64 MB).
- Każda para (scenariusz, rozmiar) jest ładowana od nowa (`TRUNCATE`, generowanie, `CREATE INDEX`,
  `VACUUM ANALYZE`); kolejność kroków w 5.1.
- Identyfikatory kampanii wynikają z numeru wiersza (`md5('bench-' || i)::uuid`), a punkty
  z kolejnych wywołań `random()`, więc mniejszy zestaw jest początkiem większego (wiersz *i*
  ma zawsze ten sam punkt).

### 3.2. Rozmiary i scenariusze

Rozmiary: **1 tys., 10 tys., 100 tys., 1 mln** kampanii.

| Scenariusz | Rozmieszczenie | Szerokość (lat) | Długość (lng) |
|---|---|---|---|
| S1 „Polska” | równomiernie na powierzchni, w prostokącie obejmującym Polskę (ok. 440 tys. km²) | 49,0–54,8 | 14,1–24,1 |
| S2 „Kraków” | równomiernie w obszarze ok. 30 × 30 km wokół (50,0614; 19,9366) | 49,9265–50,1963 (±0,1349°) | 19,7265–20,1467 (±0,2101°) |

S1 odpowiada małej gęstości (kampanie w całym kraju), S2 dużej gęstości (kampanie w jednym mieście).

### 3.3. Punkty zapytań

- Losowane w tym samym obszarze i w ten sam sposób co dane danego scenariusza, tym samym
  skryptem SQL z osobnym, stałym ziarnem; zapisane w tabeli pomocniczej `bench_query_point`.
- Ten sam ciąg punktów dla wszystkich metod, promieni i rozmiarów w scenariuszu, co pozwala
  porównywać metody parami na tych samych zapytaniach.
- Osobne punkty dla rozgrzewki i dla pomiarów.

### 3.4. Oczekiwana liczba wyników (szacunek)

Średni udział tabeli zwracany przez jedno zapytanie, oszacowany symulacją Monte Carlo
(z uwzględnieniem efektu brzegu obszaru); liczba wyników ≈ udział × N. Służy do interpretacji
wyników i do kontroli: zmierzona średnia liczba wyników powinna mieć ten sam rząd wielkości.

| Promień | S1: udział | S1: wyniki przy 1 mln | S2: udział | S2: wyniki przy 1 mln |
|---|---|---|---|---|
| 1 km | 0,0007% | ok. 7 | 0,34% | ok. 3 400 |
| 5 km | 0,018% | ok. 180 | 7,5% | ok. 75 000 |
| 20 km | 0,28% | ok. 2 800 | 70% | ok. 700 000 |
| 50 km | 1,67% | ok. 16 700 | 100% | 1 000 000 |

W S2 przy 50 km każde zapytanie zwraca całą tabelę (przekątna obszaru to ok. 42 km < 50 km).
W S1 przy 1 km i małych rozmiarach większość zapytań zwraca 0 wyników.

## 4. Promienie

| Promień | Uzasadnienie |
|---|---|
| 1, 5, 20 km | szybkie opcje promienia w aplikacji (FR05) |
| 50 km | maksimum dopuszczane przez API (D27); przy dużej liczbie wyników pokazuje spadek przewagi indeksu (H3) |

## 5. Procedura pomiaru

### 5.1. Przebieg

Dla każdego scenariusza (S1, S2) i rozmiaru (1 tys. … 1 mln):

1. Załadowanie danych, zbudowanie indeksu GiST na załadowanej tabeli, `VACUUM ANALYZE` (3.1).
2. Pomiary M3.
3. `DROP INDEX` indeksu GiST, `ANALYZE`.
4. Pomiary M2.
5. Pomiary M1 (bez predykatu przestrzennego, więc brak indeksu nie ma znaczenia).
6. `CREATE INDEX` indeksu GiST przed kolejnym rozmiarem albo świeże ładowanie tabeli
   z migracji (krok 1).

Pomiary każdej metody: dla każdego promienia najpierw rozgrzewka, potem pomiary. Rozgrzewka
przed każdą metodą sprawia, że każda zaczyna od tego samego ciepłego cache, niezależnie od
tego, która metoda była mierzona wcześniej.

M2 i M3 działają na tej samej tabeli z tymi samymi danymi; jedyna różnica to indeks.

| Kombinacja | Zapytania rozgrzewkowe | Pomiary |
|---|---|---|
| każda (scenariusz, rozmiar, metoda, promień) | 20 | 100 |
| wyjątek: M1 przy 1 mln | 5 | 20 |

Wyniki rozgrzewki nie są zapisywane.

### 5.2. Co jest mierzone

- Czas mierzony `System.nanoTime()` bezpośrednio przed wywołaniem metody i po zwróceniu pełnej
  listy wyników. Obejmuje: wykonanie zapytania SQL, transfer wszystkich wierszy przez JDBC
  i mapowanie na obiekty Javy; w M1 także obliczenie odległości, filtr i sortowanie w aplikacji.
- Nie obejmuje: HTTP, serializacji JSON, wyliczania ceny, zapytania `count(*)`.
- Zapytania wykonywane sekwencyjnie, w jednym wątku, przez jedno połączenie z puli; zapytanie
  przygotowane (`PreparedStatement`) z parametrami.
- Sterownik JDBC z `prepareThreshold=0`: zapytanie pozostaje `PreparedStatement` z parametrami,
  ale nie staje się instrukcją przygotowaną po stronie serwera. Przy domyślnym ustawieniu po
  5 wykonaniach PostgreSQL mógłby przejść na plan ogólny (generic plan), który nie zna wartości
  promienia; w S2 przy 20 i 50 km wymuszałby skan indeksu tam, gdzie plan dla konkretnego
  promienia wybiera pełny skan. Każde zapytanie jest więc planowane dla własnych parametrów,
  tak jak w `EXPLAIN` (5.5). To ustawienie klienta, nie konfiguracja bazy.

### 5.3. Warunki

- **Ciepły cache:** bez restartu bazy i czyszczenia pamięci podręcznej między zapytaniami;
  rozgrzewka wypełnia `shared_buffers` i pamięć podręczną systemu oraz rozgrzewa kompilator JIT
  maszyny wirtualnej Javy.
- **Domyślna konfiguracja PostgreSQL** z obrazu Dockera, bez strojenia (m.in. `shared_buffers`
  128 MB, `work_mem` 4 MB, zapytania równoległe włączone). Użycie równoległego skanu jest
  widoczne w planach zapytań (5.5) i opisywane, nie wyłączane.
- **Wyjątek: `SET jit = off`** w sesji pomiarowej dla M2 i M3 (M1 działa w tej samej sesji).
  Przy 1 mln wierszy koszt planu M2 przekracza `jit_above_cost` (domyślnie 100 000), więc
  PostgreSQL kompilowałby wyrażenia JIT przy każdym zapytaniu; czas kompilacji zaburzałby
  porównanie metod, bo dotyczyłby tylko części kombinacji. Reszta konfiguracji domyślna.
- Pomiary lokalnie, na sprzęcie opisanym w rozdziale 7 (D13).

### 5.4. Statystyki i pliki wyników

Dla każdej kombinacji (scenariusz, rozmiar, metoda, promień):

- **mediana** czasu [ms],
- **p95** czasu [ms], metodą najbliższej rangi: wartość na pozycji ⌈0,95 · n⌉ w posortowanej
  próbie (dla n = 100 to 95. wartość, dla n = 20 to 19.),
- **średnia liczba wyników**,
- dla M1: `only_m1` i `only_m3` (rozdział 2) jako suma ze wszystkich pomiarów, średnia na zapytanie
  i odsetek wyników (suma różnic podzielona przez sumę liczby wyników M3 dla tych samych zapytań);
  sama suma zależy od liczby pomiarów (100 albo 20), więc nie nadaje się do porównań.

Statystyki liczy skrypt `bench/scripts/plot.py` z surowych pomiarów (runner wypisuje w logu
tylko orientacyjne mediany i p95).

| Plik | Zawartość |
|---|---|
| `bench/results/raw_S1.csv`, `bench/results/raw_S2.csv` | surowe pomiary (runner), jeden wiersz na zapytanie: `scenario, n, method, radius_km, iteration, query_id, query_lat, query_lng, elapsed_ns, result_count, only_m1, only_m3` |
| `bench/results/summary.csv` | statystyki (`plot.py`): `scenario, n, method, radius_km, samples, median_ms, p95_ms, mean_results, only_m1, only_m3, only_m1_per_query, only_m3_per_query, only_m1_pct, only_m3_pct` (`only_*` tylko dla M1) |
| `bench/results/summary.md` | te same statystyki jako tabele do pracy (format polski), podsumowanie testu dokładności i kierunek błędu haversine (`plot.py`) |
| `bench/results/accuracy.csv` | test dokładności (rozdział 6) |
| `bench/results/parameters.txt` | parametry przebiegu, ziarna, adres bazy, `jit` sesji |
| `bench/results/environment.txt` | środowisko pomiarowe (rozdział 7) |
| `bench/results/run.log` | log runnera; w repozytorium ścieżki lokalne zastąpione przez `<repo>` i `<user>`, a części po dziennej rotacji logu (o północy) połączone w jeden plik |

### 5.5. Plany zapytań

`EXPLAIN (ANALYZE, BUFFERS)` dla M2 i M3, w obu scenariuszach, przy 100 tys. i 1 mln kampanii,
promień 5 km, dla pierwszego punktu pomiarowego, po rozgrzewce. Zapis tekstowy do
`bench/plans/<scenariusz>_<rozmiar>_<metoda>_r5.txt` (8 plików), np. `S1_100k_M3_r5.txt`.

Plany pokazują rodzaj skanu (`Seq Scan` / `Parallel Seq Scan` w M2, `Index Scan` albo
`Bitmap Heap Scan` z warunkiem na indeksie GiST w M3), liczbę odczytanych bloków (`shared hit`,
`read`). Plany powstają w tej samej sesji (`jit = off`). Czas z `EXPLAIN ANALYZE` nie obejmuje
transferu do klienta, więc różnica względem czasu z 5.2 pokazuje koszt transferu i mapowania.

**Plany dodatkowe: M3 w S2 przy 1 mln dla wszystkich promieni.** Plany przy 5 km nie pokazują,
przy jakim udziale tabeli w wyniku planer rezygnuje z indeksu (H3). Dlatego dla M3 w S2 przy 1 mln
kampanii są też plany dla 1, 20 i 50 km: `S2_1M_M3_r1.txt`, `S2_1M_M3_r20.txt`, `S2_1M_M3_r50.txt`.
Powstały po przebiegu, poza runnerem (`psql` w kontenerze bazy, ten sam tekst zapytania,
`jit = off`), na danych pozostawionych przez runner: S2, 1 mln kampanii, indeks GiST odtworzony
w kroku 6 i statystyki z wykonanego po nim `ANALYZE`. Ciepły cache jak w planach runnera: przed
planem dla każdego promienia 20 zapytań rozgrzewkowych i 100 pomiarowych M3, promienie kolejno
1, 5, 20, 50 km; plan dla pierwszego punktu pomiarowego. Statystyki pochodzą z innej próbki
`ANALYZE` niż przy pomiarach M3, więc szacunki kosztów mogą nieznacznie różnić się od planów
runnera. Stan, w jakim powstał plan, opisuje nagłówek pliku.

## 6. Dokładność odległości (NFR02)

- **Próba:** 1000 par punktów. Punkt początkowy losowany jak dane S1 (równomiernie na
  powierzchni), azymut równomiernie z [0°, 360°), odległość nominalna równomiernie z 1–20 km;
  punkt końcowy wyznacza `ST_Project` na `geography`. Losowanie w SQL ze stałym ziarnem.
- **Odniesienie:** `ST_Distance` na `geography` (elipsoida WGS 84), d<sub>e</sub>.
- **Badana wartość:** haversine z R<sub>Z</sub> = 6371,0088 km (ta sama implementacja co w M1), d<sub>h</sub>.
- **Błąd względny:** δ = |d<sub>h</sub> − d<sub>e</sub>| / d<sub>e</sub>. Raportowane: średni
  i maksymalny δ [%] oraz maksymalny błąd bezwzględny [m]; porównanie z progiem NFR02 (1%).
  Błąd modelu kuli zależy od szerokości geograficznej i azymutu (inny dla kierunku
  północ–południe i wschód–zachód); oczekiwany rząd wielkości to dziesiąte części procenta.
- **Punkty graniczne:**
  - w teście dokładności: liczba par, dla których d<sub>h</sub> i d<sub>e</sub> leżą po różnych
    stronach któregoś z promieni 1, 5, 20 km (różna decyzja „w promieniu”),
  - w pomiarach: łączna liczba kampanii zakwalifikowanych różnie przez M1 i M3 (`only_m1`, `only_m3`).
- Wyniki: `bench/results/accuracy.csv` (`pair_id, lat1, lng1, lat2, lng2, azimuth_deg,
  d_ellipsoid_m, d_haversine_m, rel_error`).

## 7. Środowisko pomiarowe

Do opisania w pracy. `bench/run.ps1` zapisuje te dane przy każdym przebiegu do
`bench/results/environment.txt`: część sprzętową skrypt (źródła z tabeli, plan zasilania, obraz
bazy z digestem, wersja WSL), część programową runner (wersje, ustawienia sesji pomiarowej,
heap JVM).

| Element | Wartość | Źródło |
|---|---|---|
| Procesor | model, rdzenie / wątki, taktowanie | Menedżer zadań, `Get-CimInstance Win32_Processor` |
| RAM | pojemność, typ, taktowanie | `Get-CimInstance Win32_PhysicalMemory` |
| Dysk | model, typ (NVMe / SATA SSD) | `Get-PhysicalDisk` |
| System | Windows 11 Pro, wersja i kompilacja | `winver` |
| Docker | wersja Docker Desktop, backend WSL 2, limity CPU i RAM dla WSL | `docker version`, `.wslconfig` |
| PostgreSQL | wersja | `SELECT version();` |
| PostGIS | wersja (z GEOS, PROJ) | `SELECT postgis_full_version();` |
| Java | dostawca i wersja | `java -version` |
| Spring Boot | wersja | `pom.xml` |
| Sterownik JDBC PostgreSQL | wersja | `pom.xml` (zależność zarządzana) |

Warunki: zasilanie sieciowe, plan zasilania o najwyższej wydajności, zamknięte inne aplikacje.
Runner działa na hoście, baza w kontenerze; połączenie przez `localhost` przechodzi przez sieć
Docker Desktop, co dotyczy jednakowo wszystkich metod, ale ma znaczenie przy dużym transferze (M1).

## 8. Implementacja (opis)

- **Uruchomienie:** `bench/run.ps1` (PowerShell) uruchamia kontener bazy z `docker-compose.yml`
  z portem z `docker-compose.dev.yml`, zakłada bazę `groupbuy_bench`, jeśli jej nie ma, zapisuje
  środowisko (rozdział 7) i uruchamia runner przez `./mvnw.cmd spring-boot:run` z profilem
  `bench` i stałym heapem JVM (`-Xms4g -Xmx4g`). Instrukcja: `bench/README.md`.
- **Runner:** pakiet `pl.groupbuy.bench` w backendzie, aktywny tylko w profilu `bench`
  (`CommandLineRunner` uruchamiany po starcie aplikacji). Profil `bench` wskazuje bazę
  `groupbuy_bench` (schemat z migracji Flyway, które mają własne połączenie), ma pulę jednego
  połączenia z `SET jit = off` przy jego otwarciu, wyłącza harmonogram zamykania kampanii (D10),
  żeby statusy nie zmieniały się w trakcie pomiaru, i nie uruchamia serwera HTTP
  (`server.port=-1`; kontekst webowy zostaje, bo wymaga go konfiguracja bezpieczeństwa). Po
  przebiegu proces kończy się sam; błąd (np. różnica M2 i M3) kończy go kodem różnym od 0.
  Runner odmawia pracy w bazie, której nazwa nie zawiera `bench` (czyści tabelę `campaigns`),
  razem z profilem `demo` i przy włączonym JIT.
- Runner wykonuje skrypty generatora SQL (`bench/sql/*.sql`: funkcje PL/pgSQL i tabele
  pomocnicze `bench_query_point`, `bench_accuracy_pair`, poza schematem aplikacji), zarządza
  indeksem GiST, wykonuje rozgrzewkę i pomiary, sprawdza zgodność M2 i M3, liczy różnice M1
  względem M3, zapisuje pliki CSV i plany.
- Zapytania M1–M3 przez `NamedParameterJdbcTemplate` (natywny SQL), bez encji JPA, żeby narzut
  mapowania był jednakowy we wszystkich metodach. Punkt wyszukiwania i warunek `ST_DWithin` w M2
  i M3 pochodzą z tej samej stałej co w `CampaignSearchRepository`.
- Parametry przebiegu (scenariusze, rozmiary, promienie, metody, liczby powtórzeń, rozmiary
  z planami zapytań, ziarna, katalog wyników) w `application-bench.yml`, nadpisywane z linii
  poleceń (`--bench.sizes=...` albo parametry `run.ps1`), zapisywane razem z wynikami.
- **Wykresy i statystyki:** `bench/scripts/plot.py` (pandas, matplotlib) czyta surowe pomiary,
  zapisuje `summary.csv` i `summary.md` (5.4) i tworzy, osobno dla S1 i S2:
  - czas (mediana, p95 jako wąs w górę) względem liczby kampanii, obie osie w skali
    logarytmicznej, jedna linia na metodę, osobny panel dla każdego promienia
    (`<scenariusz>_czas_od_liczby_kampanii`);
  - czas (mediana, p95) względem promienia (1, 5, 20, 50 km) przy największej liczbie kampanii
    (1 mln), jedna linia na metodę (`<scenariusz>_czas_od_promienia`).

  Metody rozróżnione kształtem znacznika i stylem linii, w czerni i szarościach (wydruk
  czarno-biały). Wynik: SVG do pracy i PNG do podglądu w `bench/plots/`.

Struktura katalogu:

```
bench/
  run.ps1     uruchomienie pomiarów (baza, środowisko, runner)
  sql/        generator danych, punktów zapytań i par do testu dokładności
  scripts/    statystyki i wykresy (Python: plot.py, requirements.txt)
  results/    surowe pomiary, podsumowania, środowisko, parametry
  plans/      plany zapytań EXPLAIN (ANALYZE, BUFFERS)
  plots/      wykresy SVG i PNG
```

## 9. Zagrożenia dla trafności

- Dane równomierne nie odwzorowują skupień kampanii w miastach; S2 przybliża przypadek dużej
  gęstości lokalnej.
- S2 jest losowany równomiernie w stopniach, a nie na powierzchni; na tak małym obszarze
  różnica gęstości jest pomijalna.
- Ciepły cache: wyniki nie opisują pierwszego zapytania po starcie bazy.
- Docker Desktop na Windows (WSL 2) dodaje narzut wirtualizacji i sieci.
- Domyślna konfiguracja PostgreSQL: strojenie mogłoby zmienić czasy bezwzględne; nie jest
  przedmiotem badania.
- M1 jest celowo naiwna (D22); wariant z prostokątem ograniczającym nie jest porównywany.
- Dla M1 przy 1 mln p95 wyznaczany z 20 pomiarów (mała próba); oznaczone w wynikach.

## 10. Powiązanie z wymaganiami

- **NFR01** (wyszukiwanie do 20 km przy 100 tys. kampanii poniżej 200 ms, mediana): sprawdzane
  wynikiem M3 dla 100 tys. kampanii i promienia 20 km, w obu scenariuszach. Pomiar obejmuje
  transfer pełnego wyniku bez stronicowania, więc jest oszacowaniem górnym względem zapytania
  aplikacji, które zwraca jedną stronę.
- **NFR02** (błąd odległości poniżej 1% do 50 km): rozdział 6; w aplikacji odległość liczy
  `ST_Distance` na elipsoidzie, test pokazuje, jaki błąd wprowadziłby model kuli (M1).
