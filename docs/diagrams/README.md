# Diagramy projektowe

Źródła: PlantUML (`*.puml`) + wspólny styl `_style.iuml` (czarno-biały, Arial, czcionka 10 pt,
notatki i etykiety 9 pt). Obrazy: SVG (do wstawienia do pracy) i PNG 300 dpi (podgląd w repozytorium).
Obrazy nie mają tytułów; podpis „Rys. X.Y” jest pod rysunkiem w dokumencie pracy, pełne nazwy
diagramów są w tabeli niżej.

## Renderowanie

Wymagania: Java 21, Graphviz (`winget install Graphviz.Graphviz`), PlantUML w `tools/plantuml.jar`
(`net.sourceforge.plantuml:plantuml` z Maven Central; katalog `tools/` jest w `.gitignore`).

PowerShell, z katalogu głównego repozytorium:

```powershell
$env:GRAPHVIZ_DOT = "C:\Program Files\Graphviz\bin\dot.exe"
java -jar tools/plantuml.jar -tsvg -charset UTF-8 docs/diagrams
java -jar tools/plantuml.jar -tpng -charset UTF-8 "-DPLANTUML_LIMIT_SIZE=16384" docs/diagrams
```

`GRAPHVIZ_DOT` wskazuje zainstalowany Graphviz (bez tego PlantUML może użyć starszej wersji).
`PLANTUML_LIMIT_SIZE` zapobiega przycięciu PNG szerszych niż 4096 px.

SVG odwołują się do czcionki Arial (`font-family="Arial"`), nie osadzają pliku czcionki; Word na
Windows ma Arial, polskie znaki są zapisane w UTF-8.

> Przed wstawieniem do pracy każdy diagram należy sprawdzić względem wymagań i kodu.

## Podstawa normatywna (do literatury)

- OMG: *Unified Modeling Language (UML), Version 2.5.1*, formal/17-12-05, Object Management Group, 2017.
- OMG: *Object Constraint Language (OCL), Version 2.4*, formal/14-02-03, Object Management Group, 2014.
- Chen P.P.: *The Entity-Relationship Model: Toward a Unified View of Data*, ACM TODS 1(1), 1976 (model związków encji).
- Notacja „crow's foot” (Information Engineering, J. Martin) dla diagramu ERD; ERD nie jest diagramem UML.

## Spis diagramów

Szerokość w pracy: przy której rysunek mieści się na stronie A4 pionowej (pole tekstu ok. 16 × 23 cm);
czcionka: efektywny rozmiar czcionki 10 pt po przeskalowaniu.
Próg minimalnej czcionki: 6,8 pt (wcześniej 7,0 pt). Obniżenie dotyczy 02a i 06b.
02a (6,8 pt) jest ograniczony wysokością strony (23 cm), a limit promienia (D27) i sprawdzanie
zapisanej lokalizacji zwiększyły jego wysokość; 06b (6,9 pt) jest ograniczony szerokością strony
(16 cm). Pozostałe diagramy mają co najmniej 7,0 pt.

| Plik | Pełna nazwa (podpis) | Rodzaj (UML 2.5.1) | Rozdz. | Szer. w pracy | Czcionka | Strona |
|---|---|---|---|---|---|---|
| 01-use-cases | Diagram przypadków użycia platformy | przypadków użycia | 4.3 | 15,7 cm | 7,5 pt | pionowa |
| 02a-flow-find-campaigns | Diagram aktywności: wyszukanie kampanii w promieniu | aktywności z partycjami | 4.4 | 15,7 cm | 6,8 pt | pionowa |
| 02b-flow-create-campaign | Diagram aktywności: utworzenie kampanii | aktywności z partycjami | 4.4 | 16,0 cm | 7,3 pt | pionowa |
| 02c-flow-join-campaign | Diagram aktywności: dołączenie do kampanii | aktywności z partycjami | 4.4 | 16,0 cm | 7,4 pt | pionowa |
| 03a-class-domain | Diagram klas: model dziedziny z ograniczeniami OCL | klas | 4.6 | 15,3 cm | 8,1 pt | pionowa |
| 03b-class-design-participation | Diagram klas: projekt modułów kampanii i uczestnictwa | klas | 4.6 / 5.1 | 16,0 cm | 7,1 pt | pionowa |
| 03c-class-design-search | Diagram klas: projekt modułu wyszukiwania | klas | 4.6 / 5.1 | 15,7 cm | 7,2 pt | pionowa |
| 04-erd | Fizyczny model danych (notacja Information Engineering) | model danych (poza UML) | 4.5 | 16,0 cm | 7,9 pt | pionowa |
| 05-campaign-states | Diagram maszyny stanów kampanii | maszyny stanów | 4.8 | 16,0 cm | 7,8 pt | pionowa |
| 06a-seq-nearby | Diagram sekwencji: wyszukiwanie kampanii w promieniu | sekwencji | 4.7 | 16,0 cm | 7,5 pt | pionowa |
| 06b-seq-join | Diagram sekwencji: dołączenie do kampanii | sekwencji | 4.7 | 16,0 cm | 6,9 pt | pionowa |
| 06c-seq-login | Diagram sekwencji: logowanie z użyciem JWT | sekwencji | 4.7 | 16,0 cm | 7,5 pt | pionowa |
| 06d-seq-scheduler | Diagram sekwencji: zamykanie kampanii po terminie | sekwencji | 4.7 | 16,0 cm | 7,2 pt | pionowa |
| 06e-seq-jwt-filter | Diagram sekwencji: weryfikacja tokenu JWT (opcjonalne uwierzytelnienie) | sekwencji | 4.7 | 16,0 cm | 9,6 pt | pionowa |
| 07-components | Diagram komponentów | komponentów | 4.9 | 16,0 cm | 7,2 pt | pionowa |
| 08-deployment | Diagram wdrożenia | wdrożenia | 4.9 / 5.7 | 15,3 cm | 7,3 pt | pionowa |

Diagramy o układzie wyższym niż szerszy nie zyskują na stronie poziomej (ogranicza je wysokość
ok. 16 cm), dlatego wszystkie są na stronie pionowej. Diagram wdrożenia (08) ma układ pionowy
(kontenery jeden pod drugim): wariant poziomy przy szerokości 16 cm dawał czcionkę 4,9 pt,
a ściśnięcie wariantu pionowego poniżej ok. 23 cm wymagałoby czcionki mniejszej niż 7 pt.

## Zasada nazewnictwa

Identyfikatory z kodu po angielsku: klasy, atrybuty, operacje, linie życia, tabele, kolumny,
endpointy. Stany na diagramie stanów nazwane jak wartości enuma `CampaignStatus`; stan złożony
„Aktywna” jest po polsku, bo nie istnieje w kodzie. Przypadki użycia, akcje na diagramach
aktywności, notatki i opisy po polsku.

## Definicje i użyte elementy notacji

### Diagram przypadków użycia (01)

**Co to jest:** pokazuje funkcjonalność systemu z perspektywy otoczenia: kto (aktor) osiąga jaki
cel (przypadek użycia) w granicach systemu (podmiot). Nie pokazuje kolejności ani sposobu realizacji.

**Elementy:**
- **Aktor**: rola pełniona przez byt zewnętrzny wobec systemu (człowiek, inny system, czas).
  „Czas” jest aktorem, bo zamykanie kampanii wyzwala upływ terminu, a nie człowiek.
- **Aktor abstrakcyjny** `{abstract}` (nazwa kursywą): „Użytkownik” nie ma bezpośrednich instancji;
  jest powiązany z UC04 i UC06, a dziedziczą po nim „Gość” (UC01, UC02) i „Użytkownik zarejestrowany”.
- **Generalizacja aktorów**: aktor szczegółowy przejmuje wszystkie powiązania aktora ogólnego
  (Uczestnik i Organizator po Użytkowniku zarejestrowanym). UC07 „Dołącz do kampanii”,
  UC09 „Przeglądaj moje kampanie” i UC10 „Utwórz kampanię” są powiązane z Użytkownikiem
  zarejestrowanym: uczestnikiem zostaje się dopiero po dołączeniu, a organizatorem dopiero
  po utworzeniu kampanii. Uczestnik ma UC08, który dotyczy istniejącego udziału.
- **Podmiot (granica systemu)**: prostokąt z nazwą systemu.
  Wszystkie powiązania aktorów prowadzą do przypadków bez wychodzenia poza granicę systemu;
  na diagramie jest niewidoczny element pomocniczy (`<<pad>>`), który poszerza kolumnę przypadków
  tak, by notatka warunku `<<extend>>` mieściła się w granicy.
- **`<<include>>`**: przypadek bazowy zawsze wykonuje przypadek włączany (UC04 zawsze ustala lokalizację).
  Strzałka od bazowego do włączanego.
- **`<<extend>>`**: przypadek rozszerzający może się wykonać warunkowo w nazwanym **punkcie rozszerzenia**
  bazowego. Strzałka od rozszerzającego do bazowego; warunek i punkt rozszerzenia w notatce
  przypiętej do relacji.

**Decyzja projektowa do obrony:** „Zaloguj się” jest osobnym przypadkiem użycia, a nie `<<include>>`
w przypadkach chronionych. Uwierzytelnienie jest warunkiem wstępnym, a `<<include>>` dla warunków
wstępnych to częsty błąd modelowania. UC17 „Zakończ kampanię” odpowiada operacji `complete()`;
UC15 „Oznacz odbiór” dotyczy pojedynczego uczestnictwa (`markPickedUp()`).

### Diagram aktywności (02a, 02b, 02c)

**Co to jest:** modeluje przepływ sterowania między akcjami w procesie, w tym decyzje, współbieżność
i odpowiedzialność uczestników.

**Elementy:** węzeł początkowy (pełne koło), akcje (prostokąty zaokrąglone) nazwane biznesowo,
węzeł decyzyjny i węzeł scalenia (romb) z **dozorami** w nawiasach kwadratowych, **rozwidlenie
i złączenie** (gruba belka: mapa i lista rysowane równolegle), **partycje** (tory: Użytkownik,
Aplikacja kliencka, Serwer), węzeł końcowy aktywności (koło w kole). Akcje „Zaloguj się (UC02)”
i „Dołącz do kampanii (UC07)” to wywołania innych zachowań (CallBehaviorAction); odwołanie podano
w nawiasie.

**Łączniki** (kółka z literą, np. `A`, `B`, `C`): para łączników o tej samej nazwie to jedna krawędź
przepływu narysowana w dwóch kawałkach (UML 2.5.1, notacja ActivityEdge). Pętle
powrotu są narysowane łącznikami zamiast długich strzałek w górę, żeby nie krzyżowały innych
przepływów: w 02a „Zaproponuj większy promień” wraca (A) do „Ustaw promień i filtry”, w 02b
błędy formularza i błędy walidacji z serwera (400) wracają (C → B) do edycji danych.
Dozór każdej gałęzi stoi przy jej krawędzi; gałąź prowadząca w lewo jest zapisana jako pierwsza.

### Diagram klas (03a, 03b, 03c)

**Co to jest:** statyczna struktura systemu: klasy, ich atrybuty i operacje oraz związki między nimi.

**Elementy w 03a (model dziedziny):**
- atrybuty z widocznością (`-` prywatny, `+` publiczny), typem i **krotnością** (`[0..1]`),
- **typy prymitywne** `<<primitive>>` (UUID, DateTime, Decimal) obok standardowych typów UML
  (Integer, Real, String, Boolean); `DateTime` z modelu dziedziny (03a) odpowiada w projekcie
  (03b) typowi `java.time.Instant` (chwila w UTC, kolumny `timestamptz`), `Decimal` typowi `BigDecimal`,
- **atrybuty pochodne** oznaczone `/` (`/participantCount`, `/currentUnitPrice`), wyliczane według
  reguły `derive` w OCL (w bazie `participant_count` jest przechowywany, D23),
- **asocjacje** z nazwą, kierunkiem czytania (`>`), **nazwami ról** i krotnościami na obu końcach,
- **kompozycja** (wypełniony romb): progi cenowe nie istnieją bez kampanii; `{ordered by minParticipants}`
  oznacza, że kolekcja `priceTiers` jest uporządkowana rosnąco według `minParticipants`
  (na tym polega `t->last()` w regule `derive currentUnitPrice`),
- **klasa asocjacyjna** `Participation`: asocjacja User–Campaign, która ma własne atrybuty (status, data),
- **typ danych** `<<dataType>>` GeoPoint (wartość bez tożsamości) i **wyliczenia** `<<enumeration>>`,
- **ograniczenia OCL** (`inv`, `derive`) w notatce, w tym unikalność e-maila
  `User.allInstances()->isUnique(email)`, próg w limicie miejsc i zdjęcie wgrane przez
  organizatora kampanii (`zdjecieOrganizatora`, D39).

**Elementy w 03b i 03c (projekt):** pakiety per funkcja z warstwami `web` / `service` /
`persistence` w środku (D01), stereotypy (`<<controller>>`, `<<service>>`, `<<repository>>`,
`<<dto>>`, `<<projection>>`, `<<scheduler>>`), klasa abstrakcyjna `java.time.Clock`,
**szablon** `JpaRepository<T, ID>` i **elementy związane** `JpaRepository<T -> Campaign, ID -> UUID>`
z zależnością `<<bind>>`, **generalizacja** interfejsów, **zależności** `<<use>>` i `<<create>>`.
03c: zapytania `CampaignSearchRepository` to natywne zapytania PostGIS (`ST_DWithin`, `ST_Distance`)
na `geography(Point,4326)` z indeksem GiST; punkt JTS w kolejności (lng, lat). W 03c jest jeden
pakiet funkcji, więc warstwy pokazano jako pakiety o nazwach kwalifikowanych (`search.web` itd.)
bez ramy nadrzędnej; `PriceTierRepository` z innego pakietu ma nazwę kwalifikowaną
`campaign.persistence::PriceTierRepository`. `PickupDto` jest wspólny z modułem kampanii,
więc leży w pakiecie `campaign.web`; **zależność między pakietami** `<<use>>` od `search.web`
do `campaign.web` pokazuje, że warstwa web wyszukiwania korzysta z DTO modułu kampanii.

### Fizyczny model danych (04)

**Co to jest:** model fizyczny bazy danych: tabele, kolumny, klucze i związki. Notacja
Information Engineering („kurza łapka”) pokazuje krotność na końcach linii: `||` dokładnie jeden,
`o{` zero lub wiele, `|{` jeden lub wiele. Dodatkowo: ograniczenia `CHECK`, `UNIQUE`, akcje `ON DELETE`
i indeksy (w tym przestrzenny **GiST**). „Co najmniej jeden próg” pilnuje walidacja aplikacji.

### Diagram maszyny stanów (05)

**Co to jest:** dopuszczalne stany obiektu (kampanii) i przejścia między nimi wyzwalane zdarzeniami.

**Elementy:**
- **przejście** opisane jako `zdarzenie [dozór]`; zdarzenia to wywołania operacji z 03a
  (`join()`, `leave()`, `cancel()`, `complete()`, `closeAfterDeadline()`),
- **stan złożony** „Aktywna” z podstanami OPEN i THRESHOLD_REACHED: przejście `cancel()` wychodzące
  z brzegu stanu złożonego dotyczy każdego podstanu (bez powielania strzałek); „Aktywna” nie jest
  wartością w bazie,
- **przejścia wewnętrzne** zapisane w stanie: obsługują zdarzenie bez zmiany stanu,
- **pseudostan wyboru** (romb) z dozorami `[n >= min]` i `[else]`,
- pseudostan początkowy (bez etykiety przejścia) i stan końcowy.

Cena bieżąca jest atrybutem pochodnym, więc przejścia nie mają efektu „przelicz cenę”.

### Diagram sekwencji (06a–06e)

**Co to jest:** interakcja jako uporządkowana w czasie wymiana komunikatów między liniami życia
obiektów.

**Elementy:**
- **linie życia** w formacie `nazwa : Typ` (lub `:Typ` dla anonimowej instancji),
- **komunikaty synchroniczne** (pełny grot) i **odpowiedzi** (linia przerywana),
- **komunikaty znalezione i utracone** (bramki na brzegu diagramu): żądanie HTTP przychodzi od
  aplikacji klienckiej, która nie jest pokazana jako linia życia, żeby diagram zmieścił się
  na stronie; przebieg po stronie klienta pokazują diagramy aktywności 02a i 02c,
- **specyfikacje wykonania** (paski aktywacji),
- **fragmenty łączone:** `alt`, `opt`, `loop`, `par`, `critical` (region krytyczny: blokada wiersza
  kampanii w 06b, kończy się na COMMIT/ROLLBACK), `ref` (weryfikacja JWT, pokazana na 06e),
- w 06b nie ma linii życia bazy danych (szerokość strony); zapytanie `SELECT ... FOR UPDATE`
  i zapis przy `commit()` opisuje notatka; linie życia `c : Campaign` i `p : Participation`
  pokazują reaktywację (`reactivate`) albo utworzenie (`<<create>>`) uczestnictwa,
- 06e pokazuje opcjonalne uwierzytelnienie (D25): bez tokenu żądanie przechodzi jako anonimowe,
  nieprawidłowy token daje 401 także przy endpoincie publicznym; wyjątkiem jest `/api/auth/**`,
  gdzie filtr nie sprawdza tokenu i ignoruje nagłówek `Authorization` (D30),
- linia życia `:TransactionManager`: komunikaty `getTransaction()`, `commit()`, `rollback()`
  wysyła proxy `@Transactional`, nie kod serwisu (notatka na diagramach 06b i 06d),
- numeracja komunikatów; dozory fragmentów mają białe tło, żeby linie życia i paski aktywacji
  nie przekreślały tekstu.

### Diagram komponentów (07)

**Co to jest:** podział systemu na wymienne moduły (komponenty) i ich połączenia przez interfejsy.

**Elementy:** komponenty i podsystemy `<<subsystem>>`, **porty** na brzegu podsystemu serwerowego,
**łączniki delegujące** `<<delegate>>` od portów do komponentów wewnętrznych, **łączniki składające**
w notacji „kula i gniazdo” (interfejs udostępniany i wymagany), zależności `<<use>>` między
komponentami. Komponenty `<<external>>` (serwer kafelków OpenStreetMap i Nominatim) są poza
systemem; aplikacja kliencka korzysta z nich przez interfejsy Tile API i Geocoding API. Common jest
używany przez wszystkie komponenty serwera; zależności te pominięto (notatka na diagramie). Bez protokołów i portów sieciowych (te są na 08, D12). Porty (search,
participation, campaign, image, auth) stoją w tej samej kolejności co komponenty, do których
delegują, więc łączniki `<<delegate>>` się nie krzyżują. Katalog plików zdjęć (D39) jest częścią
komponentu Image; na diagramie wdrożenia (08) jest wolumenem `images`.

### Diagram wdrożenia (08)

**Co to jest:** fizyczne rozmieszczenie artefaktów oprogramowania na węzłach sprzętowych
i programowych oraz ścieżki komunikacji.

**Elementy:** węzły `<<device>>` (sprzęt) i `<<executionEnvironment>>` (przeglądarka, Docker Engine),
**artefakty** `<<artifact>>` (backend.jar, dist/, nginx.conf), **manifestacja** `<<manifest>>` artefaktów
w podsystemach z diagramu 07, **ścieżki komunikacji** ze stereotypem protokołu (HTTPS produkcyjnie,
HTTP lokalnie z portem 8080 hosta przekierowanym na port 80 kontenera, reverse proxy `/api`, JDBC),
**wolumeny** `<<volume>>` (`images` z plikami zdjęć przy kontenerze backend, `db-data` przy bazie)
połączone z kontenerami ścieżkami bez protokołu (montowanie, nie komunikacja sieciowa). Stereotypy
`<<container>>` (kontener Dockera, rozszerzenie ExecutionEnvironment) i `<<volume>>` (wolumen
Dockera, rozszerzenie Node, rysowany kształtem magazynu) są zdefiniowane na potrzeby projektu, co
należy zaznaczyć w opisie w pracy. Notatka podaje elementy konfiguracji z D42: jedyny port na
zewnątrz ma kontener frontend, a nginx przyjmuje żądania do 6 MB (limit wgrywania zdjęcia, D39).
