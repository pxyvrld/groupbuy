# Diagramy projektowe

Źródła: PlantUML (`*.puml`) + wspólny styl `_style.iuml` (czarno-biały, do druku).
Obrazy: PNG 300 dpi.

Renderowanie po zmianach:

    plantuml -tpng -charset UTF-8 -DPLANTUML_LIMIT_SIZE=16384 [0-9]*.puml

> Przed wstawieniem do pracy każdy diagram należy sprawdzić względem wymagań i kodu.

## Podstawa normatywna (do literatury)

- OMG: *Unified Modeling Language (UML), Version 2.5.1*, formal/17-12-05, Object Management Group, 2017.
- OMG: *Object Constraint Language (OCL), Version 2.4*, formal/14-02-03, Object Management Group, 2014.
- Chen P.P.: *The Entity-Relationship Model: Toward a Unified View of Data*, ACM TODS 1(1), 1976 (model związków encji).
- Notacja „crow's foot” (Information Engineering, J. Martin) dla diagramu ERD; ERD nie jest diagramem UML.

## Spis diagramów

| Plik | Rodzaj (UML 2.5.1) | Kategoria | Rozdz. pracy |
|---|---|---|---|
| 01-use-cases | Diagram przypadków użycia | zachowanie | 4.3 |
| 02a-flow-find-and-join | Diagram aktywności z partycjami | zachowanie | 4.4 |
| 02b-flow-create-campaign | Diagram aktywności z partycjami | zachowanie | 4.4 |
| 03a-class-domain | Diagram klas: model dziedziny + OCL | struktura | 4.6 |
| 03b-class-design | Diagram klas: projekt warstw | struktura | 4.6 / 5.1 |
| 04-erd | Diagram związków encji (IE) | model danych (poza UML) | 4.5 |
| 05-campaign-states | Diagram maszyny stanów (behawioralnej) | zachowanie | 4.8 |
| 06a-seq-nearby | Diagram sekwencji | interakcja | 4.7 |
| 06b-seq-join | Diagram sekwencji | interakcja | 4.7 |
| 06c-seq-login | Diagram sekwencji | interakcja | 4.7 |
| 06d-seq-scheduler | Diagram sekwencji | interakcja | 4.7 |
| 07-components | Diagram komponentów | struktura | 4.9 |
| 08-deployment | Diagram wdrożenia | struktura | 4.9 / 5.7 |

## Definicje i użyte elementy notacji

### Diagram przypadków użycia (01)

**Co to jest:** pokazuje funkcjonalność systemu z perspektywy otoczenia: kto (aktor) osiąga jaki
cel (przypadek użycia) w granicach systemu (podmiot). Nie pokazuje kolejności ani sposobu realizacji.

**Elementy:**
- **Aktor**: rola pełniona przez byt zewnętrzny wobec systemu (człowiek, inny system, czas).
  „Czas” jest aktorem, bo zamykanie kampanii wyzwala upływ terminu, a nie człowiek.
- **Generalizacja aktorów**: aktor szczegółowy (Użytkownik zarejestrowany) przejmuje wszystkie
  powiązania aktora ogólnego (Gość).
- **Podmiot (granica systemu)**: prostokąt z nazwą systemu.
- **`<<include>>`**: przypadek bazowy zawsze wykonuje przypadek włączany (UC04 zawsze ustala lokalizację).
  Strzałka od bazowego do włączanego.
- **`<<extend>>`**: przypadek rozszerzający może się wykonać warunkowo w nazwanym **punkcie rozszerzenia**
  bazowego. Strzałka od rozszerzającego do bazowego, warunek w notatce.

**Decyzja projektowa do obrony:** „Zaloguj się” jest osobnym przypadkiem użycia, a nie `<<include>>`
w przypadkach chronionych. Uwierzytelnienie jest warunkiem wstępnym, a `<<include>>` dla warunków
wstępnych to częsty błąd modelowania.

### Diagram aktywności (02a, 02b)

**Co to jest:** modeluje przepływ sterowania między akcjami w procesie, w tym decyzje, współbieżność
i odpowiedzialność uczestników.

**Elementy:** węzeł początkowy (pełne koło), akcje (prostokąty zaokrąglone), węzeł decyzyjny i węzeł
scalenia (romb) z **dozorami** w nawiasach kwadratowych, **rozwidlenie i złączenie** (gruba belka:
mapa i lista rysowane równolegle), **partycje** (tory: Użytkownik, Aplikacja kliencka, Serwer),
węzeł końcowy aktywności (koło w kole).

### Diagram klas (03a, 03b)

**Co to jest:** statyczna struktura systemu: klasy, ich atrybuty i operacje oraz związki między nimi.

**Elementy w 03a (model dziedziny):**
- atrybuty z widocznością (`-` prywatny, `+` publiczny), typem i **krotnością** (`[0..1]`),
- **atrybuty pochodne** oznaczone `/` (`/currentUnitPrice`), wyliczane według reguły `derive` w OCL,
- **asocjacje** z nazwą, kierunkiem czytania (`>`), **nazwami ról** i krotnościami na obu końcach,
- **kompozycja** (wypełniony romb): progi cenowe nie istnieją bez kampanii, `{ordered}` ustala kolejność,
- **klasa asocjacyjna** `Participation`: asocjacja User–Campaign, która ma własne atrybuty (status, data),
- **typ danych** `<<dataType>>` GeoPoint (wartość bez tożsamości) i **wyliczenia** `<<enumeration>>`,
- **ograniczenia OCL** (`inv`, `derive`) w notatce: niezmienniki, które implementacja musi zachować.

**Elementy w 03b (projekt):** stereotypy warstw (`<<controller>>`, `<<service>>`, `<<repository>>`,
`<<dto>>`), interfejsy, **generalizacja** interfejsów, **zależności** `<<use>>` (linia przerywana).

### Diagram związków encji (04)

**Co to jest:** model logiczny/fizyczny bazy danych: tabele, kolumny, klucze i związki. Notacja
Information Engineering („kurza łapka”) pokazuje krotność na końcach linii: `||` dokładnie jeden,
`o{` zero lub wiele, `|{` jeden lub wiele. Dodatkowo: ograniczenia `CHECK`, `UNIQUE`, akcje `ON DELETE`
i indeksy (w tym przestrzenny **GiST**).

### Diagram maszyny stanów (05)

**Co to jest:** dopuszczalne stany obiektu (kampanii) i przejścia między nimi wyzwalane zdarzeniami.

**Elementy:**
- **przejście** opisane jako `zdarzenie [dozór] / efekt`,
- **stan złożony** „Aktywna” z podstanami OPEN i THRESHOLD_REACHED: przejście `anuluj()` wychodzące
  z brzegu stanu złożonego dotyczy każdego podstanu (bez powielania strzałek),
- **przejścia wewnętrzne** zapisane w stanie: obsługują zdarzenie bez zmiany stanu,
- **zdarzenie zmiany** `when(now >= deadline)`: wyzwalane, gdy warunek staje się prawdziwy,
- **pseudostan wyboru** (romb) z dozorami `[n >= min]` i `[else]`,
- pseudostan początkowy i stan końcowy.

### Diagram sekwencji (06a–06d)

**Co to jest:** interakcja jako uporządkowana w czasie wymiana komunikatów między linią życia
obiektów.

**Elementy:**
- **linie życia** w formacie `nazwa : Typ` (lub `:Typ` dla anonimowej instancji),
- **komunikaty synchroniczne** (pełny grot) i **odpowiedzi** (linia przerywana),
- **specyfikacje wykonania** (paski aktywacji),
- **fragmenty łączone:** `alt` (alternatywa), `opt` (opcja), `loop` (pętla), `par` (współbieżność),
  `critical` (region krytyczny: blokada rekordu w 06b), `ref` (odwołanie do innej interakcji),
- numeracja komunikatów.

### Diagram komponentów (07)

**Co to jest:** podział systemu na wymienne moduły (komponenty) i ich połączenia przez interfejsy.

**Elementy:** komponenty i podsystemy `<<subsystem>>`, **interfejsy udostępniane** (notacja „lizaka”),
**interfejsy wymagane** (zależność od interfejsu), zależności `<<use>>` między komponentami.

### Diagram wdrożenia (08)

**Co to jest:** fizyczne rozmieszczenie artefaktów oprogramowania na węzłach sprzętowych
i programowych oraz ścieżki komunikacji.

**Elementy:** węzły `<<device>>` (sprzęt) i `<<executionEnvironment>>` (środowisko uruchomieniowe:
przeglądarka, JVM, PostgreSQL), **artefakty** `<<artifact>>` (backend.jar, dist/), **ścieżki komunikacji**
ze stereotypem protokołu. Stereotyp `<<container>>` (kontener Dockera) jest stereotypem
zdefiniowanym na potrzeby projektu (rozszerzenie profilu), co należy zaznaczyć w opisie w pracy.
