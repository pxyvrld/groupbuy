# Decyzje projektowe

Każda decyzja ma numer, treść i krótkie uzasadnienie. Zmiana decyzji = nowy wpis albo
aktualizacja istniejącego z adnotacją, czego dotyczy zmiana.

## D01. Pakiety backendu per funkcja

Pakiety `auth`, `campaign`, `search`, `participation`, `common`; wewnątrz każdego warstwy
`web` / `service` / `persistence`. Harmonogram zamykania kampanii (`CampaignDeadlineScheduler`)
leży w pakiecie `campaign`.

*Uzasadnienie:* kod jednej funkcji leży razem, zależności między funkcjami są widoczne na poziomie
pakietów i odpowiadają komponentom z diagramu `07-components`. Warstwy wewnątrz zachowują podział
kontroler–serwis–repozytorium z diagramów `03b` i `03c`.

## D02. Frontend: z prototypu tylko struktura

*Zmiana:* wcześniej zakładano przeniesienie komponentów i stylów z prototypu.

Interfejs zostanie zaprojektowany od nowa; makiety powstaną przed implementacją. Z prototypu
`groupbuy-platform/frontend` przenosimy tylko strukturę: listę ekranów, routing, typy danych
(po dostosowaniu do API) i przepływy użytkownika. Nie przenosimy wyglądu ani CSS. Sposób
stylowania zostanie wybrany po przygotowaniu makiet.

*Uzasadnienie:* prototyp powstał jako projekt portfolio z innym zakresem (brak mapy, punktu
odbioru, wyszukiwania w promieniu); nowe ekrany wymagają innego układu. Struktura i przepływy
pozostają użyteczne. Szczegóły w `docs/context/prototype-analysis.md`.

## D03. Jedna rola `USER`

Organizatorem jest autor kampanii, uczestnikiem każdy, kto do niej dołączył.

*Uzasadnienie:* uprawnienia wynikają z relacji użytkownika do konkretnej kampanii, nie z roli
globalnej. Autoryzacja operacji organizatora to sprawdzenie `campaign.organizerId == userId`.
Zobacz też D21.

## D04. `geography(Point,4326)` i indeks GiST

Kolumna `pickup_location` typu `geography(Point,4326)` z indeksem GiST.

*Uzasadnienie:* `geography` liczy odległości na elipsoidzie WGS 84 w metrach, co spełnia NFR02
bez ręcznych przeliczeń; `ST_DWithin` korzysta z indeksu GiST. Wariant bez indeksu jest jedną
z metod porównywanych w części badawczej.

## D05. Blokada pesymistyczna przy dołączaniu, `version` przede wszystkim przy edycji

Dołączanie i rezygnację chroni `SELECT ... FOR UPDATE` na wierszu kampanii. Kolumna `version`
(blokada optymistyczna) służy przede wszystkim do wykrywania konfliktów przy edycji kampanii
przez organizatora, a dodatkowo chroni limit miejsc, gdyby zabrakło blokady wiersza. Hibernate
zwiększa `version` przy każdej zmianie wiersza kampanii, także przy dołączeniu (zmienia się
`participant_count`, czasem `status`). Nie koliduje to z edycją, bo jest ona możliwa tylko bez
uczestnictw `ACTIVE` (D16); jeśli ktoś dołączy w trakcie edycji, edycja kończy się 409, co jest
pożądane.

*Uzasadnienie:* przy jednoczesnych zgłoszeniach do popularnej kampanii blokada optymistyczna
powodowałaby wiele nieudanych transakcji i ponowień; blokada wiersza serializuje zgłoszenia
i gwarantuje niezmiennik limitu miejsc (FR11). Edycja jest rzadka i interaktywna, więc
optymistyczne wykrycie konfliktu (409) wystarcza.

*Doprecyzowanie (implementacja):* tę samą blokadę (`CampaignRepository.findByIdForUpdate`) biorą
też anulowanie, zakończenie kampanii i oznaczenie odbioru, więc przejścia stanu jednej kampanii
są wykonywane po kolei. Bez niej anulowanie równoległe z dołączeniem kończyłoby się mylącym 409
`VERSION_CONFLICT`. Test współbieżności (50 równoległych zgłoszeń do kampanii z 10 miejscami)
przyjmuje z blokadą dokładnie 10 zgłoszeń, a pozostałe dostają 409 `CAMPAIGN_FULL`. Bez `@Lock`
w 10 przebiegach tego testu przyjęto 6 lub 7 osób, a reszta dostała 409 `VERSION_CONFLICT`: limit
nie został przekroczony, ale część miejsc pozostała wolna. Blokada wiersza pozwala wypełnić
wszystkie miejsca bez ponawiania żądań.

## D06. Rezygnacja jako zmiana statusu, reaktywacja przy ponownym dołączeniu

Rezygnacja ustawia `participations.status = CANCELLED`. Ponowne dołączenie reaktywuje ten sam
rekord (`ACTIVE`, nowe `joined_at`). 409 tylko przy istniejącym uczestnictwie `ACTIVE`.
Operacja domenowa: `Campaign.join(user, now, existing)`, gdzie `existing` to dotychczasowe
uczestnictwo (lub brak); przy `CANCELLED` metoda wywołuje `existing.reactivate(now)`. Rezygnacja
analogicznie: `Campaign.leave(now, existing)` (D18).

*Uzasadnienie:* zachowuje ograniczenie `UNIQUE (campaign_id, user_id)` i historię zgłoszeń;
nie wymaga usuwania wierszy. Przekazanie `existing` pozwala testować regułę bez JPA.

## D07. Logika statusów w klasie `Campaign`

Przejścia stanów w metodach encji: `join`, `leave`, `closeAfterDeadline`, `cancel`, `complete`.
Serwisy koordynują (transakcja, blokady, repozytoria, autoryzacja).

*Uzasadnienie:* reguły z maszyny stanów (`05-campaign-states`) i niezmienniki OCL (`03a`) są
w jednym miejscu i dają się testować jednostkowo bez Springa i bazy.

## D08. Transakcje przez `@Transactional`

Granice transakcji deklaratywnie na metodach serwisów (Spring `PlatformTransactionManager`).
Transakcję otwiera i zamyka proxy `@Transactional`; na diagramach sekwencji pokazuje to linia
życia `:TransactionManager` z notatką.

*Uzasadnienie:* standardowy mechanizm Springa; blokada `FOR UPDATE` trwa do końca transakcji
metody serwisu.

## D09. JWT w `localStorage`, ważność 1 h; wyszukiwanie i szczegóły publiczne

Token zwracany przez `POST /api/auth/login`, przechowywany w `localStorage`, wysyłany w nagłówku
`Authorization: Bearer`. `GET /api/campaigns/nearby` i `GET /api/campaigns/{id}` dostępne bez logowania.

*Uzasadnienie:* bezstanowe uwierzytelnianie (NFR03) bez sesji po stronie serwera; nagłówek zamiast
ciasteczka eliminuje CSRF. Ryzyko XSS ograniczone krótką ważnością tokenu i brakiem wstawiania
surowego HTML. Gość może przeglądać oferty (aktor „Gość”).

## D10. Harmonogram zamykania kampanii

`@Scheduled` co 1 min. `CampaignDeadlineScheduler.closeExpired()` wywołuje w pętli
`CampaignService.closeExpiredBatch(now, 100)`, dopóki partia nie jest pusta. Każde wywołanie to
osobna transakcja; repozytorium pobiera partię przez `findExpiredBatch(now, limit)`
(`LIMIT 100 FOR UPDATE SKIP LOCKED`). Harmonogram włącza właściwość `groupbuy.scheduler.enabled`
(domyślnie `true`); profil `test` ją wyłącza, a testy uruchamiają harmonogram jawnie z ustalonym
zegarem (D11).

*Uzasadnienie:* krótkie transakcje i krótkie blokady; `SKIP LOCKED` nie czeka na kampanie
zablokowane przez trwające dołączenia i pozwala bezpiecznie uruchomić więcej niż jedną instancję.
Metoda partii jest w osobnym serwisie, bo wywołanie metody `@Transactional` z tej samej klasy
pominęłoby proxy. Opóźnienie zamknięcia do 1 min jest akceptowalne.

## D11. Wstrzykiwany `Clock`

Bieżący czas pobierany z wstrzykiwanego `java.time.Clock`, nigdy z `Instant.now()` bez argumentu.

*Uzasadnienie:* testy terminów (dołączanie przed terminem, zamykanie po terminie) z ustalonym
czasem, bez czekania.

## D12. nginx jako reverse proxy

Kontener `frontend` (nginx) serwuje zbudowaną SPA i przekazuje `/api` do kontenera `backend`.
Lokalnie HTTP, produkcyjnie HTTPS. Protokoły i porty pokazuje tylko diagram wdrożenia (`08`);
diagram komponentów (`07`) jest od nich niezależny.

*Uzasadnienie:* jeden adres dla przeglądarki, więc w tym wdrożeniu nie ma potrzeby konfiguracji
CORS; backend nie jest wystawiony bezpośrednio.

## D13. Pomiary wyłącznie lokalnie

Pomiary do części badawczej wykonywane lokalnie, na sprzęcie opisanym w pracy.

*Uzasadnienie:* powtarzalność i kontrola warunków (brak współdzielonych zasobów chmury,
opóźnień sieci, zmiennej wydajności maszyn wirtualnych).

## D14. Parametry wyszukiwania

`GET /api/campaigns/nearby`: `lat`, `lng`, `radiusKm` (wymagane), `q` (opcjonalny, `ILIKE` po
`title`), `category`, `sort` = `distance` (domyślnie) | `deadline` | `newest`, `page`, `size`.
Bez filtra po terminie, bez `maxPrice` i bez sortowania po cenie. Strona wyników wymaga drugiego
zapytania `count(*)` z tym samym warunkiem `ST_DWithin`.

*Uzasadnienie:* filtry ceny działałyby na wartości pochodnej (D15) i komplikowały zapytanie;
w pomiarach chodzi o czyste wyszukiwanie przestrzenne.

## D15. Cena bieżąca jako atrybut pochodny liczony w aplikacji

`currentUnitPrice` nie jest przechowywana; aplikacja wylicza ją z progów i `participantCount`.
Przy wyszukiwaniu progi dla całej strony wyników pobiera jedno zapytanie
`PriceTierRepository.findByCampaignIdIn(ids)` (bez problemu N+1).

*Uzasadnienie:* brak redundancji ceny; zapytania mierzone w części badawczej pozostają czystym
wyszukiwaniem przestrzennym.

## D16. Edycja kampanii tylko bez aktywnych uczestnictw

Organizator może edytować kampanię, dopóki nie ma uczestnictw `ACTIVE` (`Campaign.isEditable()`).

*Uzasadnienie:* zmiana progów, limitu lub punktu odbioru po dołączeniu uczestników zmieniałaby
warunki, na które się zgodzili. Uczestnictwa `CANCELLED` nie blokują edycji.

*Doprecyzowanie (implementacja):* `isEditable()` = status `OPEN` i `participantCount = 0`.
`participantCount` liczy uczestnictwa `ACTIVE` i `PICKED_UP` (D23), a `PICKED_UP` występuje
dopiero w stanie CLOSED, więc w stanie OPEN brak uczestników oznacza brak uczestnictw `ACTIVE`.
Warunek na status wyklucza edycję kampanii anulowanej (jedyny poza OPEN stan bez uczestników).

## D17. Zakończenie kampanii i oznaczanie odbioru

`complete()` wywołuje organizator ręcznie, tylko ze stanu `CLOSED`; nie wymaga odbioru przez
wszystkich. Status `PICKED_UP` uczestnictwa ustawia organizator (`markPickedUp()`).

*Uzasadnienie:* odbiór osobisty odbywa się poza systemem; organizator najlepiej wie, kiedy
kampania jest zrealizowana. Nieodebrane zamówienia nie blokują zamknięcia.

## D18. Rezygnacja tylko przed terminem

Rezygnacja jest możliwa tylko w stanach `OPEN` i `THRESHOLD_REACHED` przed terminem
(`leave(now, existing)`).

*Zmiana:* wcześniej `leave(user, now)`. Encja `Campaign` nie mapuje kolekcji uczestnictw, więc
serwis przekazuje uczestnictwo wywołującego (`existing`, lub brak) tak jak przy `join` (D06);
reguła pozostaje testowalna bez JPA.

*Uzasadnienie:* po terminie organizator zamawia towar według liczby uczestników; późna
rezygnacja przerzucałaby koszt na pozostałych.

## D19. Bez ilości w uczestnictwie

Kolumna i atrybut `quantity` zostają usunięte. Jedno uczestnictwo = jedna sztuka.

*Uzasadnienie:* upraszcza model, progi i limit miejsc liczone w osobach; wymagania nie
przewidują zamawiania wielu sztuk.

## D20. Zdjęcie kampanii jako adres URL

*Zmiana:* zastąpiona przez D39 (zdjęcia wgrywane przez organizatora). Pole `imageUrl` i kolumna
`image_url` zostały usunięte.

`imageUrl` przechowywało tylko adres URL; brak przesyłania plików.

*Uzasadnienie (pierwotne):* przesyłanie i przechowywanie plików nie jest celem pracy.

## D21. Brak kolumny roli

Kolumna `users.role` i typ `Role` nie występują w modelu. Spring Security nadaje każdemu
uwierzytelnionemu użytkownikowi stałą rolę `ROLE_USER` w kodzie.

*Uzasadnienie:* jedna rola (D03); kolumna nie niosłaby informacji.

## D22. Metoda M1 jako naiwna linia bazowa

Metoda haversine w Javie pobiera wszystkie aktywne kampanie i filtruje je w aplikacji, bez
wstępnego zawężenia prostokątem ograniczającym.

*Uzasadnienie:* celowo naiwna linia bazowa pokazuje koszt braku wsparcia bazy; wariant
z prostokątem byłby osobną metodą, niebędącą przedmiotem porównania.

## D23. Licznik uczestników `participant_count`

Kolumna `campaigns.participant_count` liczy uczestnictwa `ACTIVE` i `PICKED_UP`. Jest
aktualizowana w `join()`, `leave()` i przy reaktywacji rekordu `CANCELLED`, zawsze w tej samej
transakcji, pod `FOR UPDATE`. `CHECK (participant_count >= 0 AND participant_count <= max_participants)`.
W modelu dziedziny (`03a`) to atrybut pochodny `/participantCount` z regułą OCL `derive`.

*Uzasadnienie:* wyszukiwanie i szczegóły kampanii potrzebują liczby uczestników bez agregacji;
zapytanie przestrzenne pozostaje czyste (D15). Spójność zapewnia blokada wiersza (D05).

## D24. Lokalizacja użytkownika tylko w przeglądarce

Ostatnio wybraną lokalizację frontend zapamiętuje w `localStorage`; backend jej nie przechowuje
(usunięto `User.homeLocation` / `users.home_location`).

*Uzasadnienie:* minimalizacja danych osobowych; lokalizacja jest potrzebna tylko do bieżącego
wyszukiwania.

## D25. Szczegóły kampanii z kontekstem wywołującego (opcjonalne uwierzytelnienie)

`CampaignDetailsDto` zawiera `myParticipationStatus` (`ACTIVE`, `CANCELLED`, `PICKED_UP` albo
`null` dla gościa i użytkownika bez uczestnictwa) oraz `isOrganizer` (`false` dla gościa).
`GET /api/campaigns/{id}` pozostaje publiczny z opcjonalnym uwierzytelnieniem: `JwtAuthFilter`
odczytuje token, jeśli jest, ale go nie wymaga; bez tokenu żądanie jest anonimowe. Nieprawidłowy
lub wygasły token daje 401 także przy endpoincie publicznym.

*Uzasadnienie:* frontend jednym zapytaniem dostaje wszystko, czego potrzebuje do wyboru akcji
(„Dołącz”, „Zrezygnuj”, „Edytuj”, „Anuluj kampanię”), bez dodatkowego wywołania
`GET /api/me/participations`. 401 przy złym tokenie zamiast cichego przejścia do trybu
anonimowego pozwala klientowi wykryć wygaśnięcie sesji (D09).

## D26. Płatność przy odbiorze

Uczestnik płaci organizatorowi przy odbiorze towaru w punkcie odbioru (gotówka lub BLIK).
Platforma nie pośredniczy w płatnościach i nie przechowuje danych płatniczych; model danych
i API nie zawierają płatności. Interfejs informuje o tym napisem „Płatność przy odbiorze”
na karcie i w szczegółach kampanii (NFR08).

*Uzasadnienie:* płatności online wymagałyby integracji z bramką płatniczą w modelu marketplace
(rozliczenie między uczestnikami a organizatorem) oraz obsługi zwrotów przy anulowaniu kampanii
(UC13) i przy rezygnacji (D18). Wykracza to poza zakres pracy; płatności online są w kierunkach
rozwoju.

## D27. Zakres promienia wyszukiwania 0,5–50 km

*Zmiana:* wcześniej `api.md` dopuszczał promień 0,1–100 km.

`radiusKm` w `GET /api/campaigns/nearby` jest wymagany i spełnia 0,5 ≤ `radiusKm` ≤ 50; wartość
spoza zakresu daje 400 (Problem Details). API przyjmuje dowolną wartość z zakresu. Interfejs
oferuje szybkie przyciski 1, 5 i 20 km oraz suwak 0,5–50 km z krokiem 0,5 km; domyślnie 5 km
(UC04).

*Uzasadnienie:* platforma opiera się na odbiorze osobistym, więc dojazd dłuższy niż kilkadziesiąt
kilometrów przekreśla oszczędność na wysyłce; 50 km to też granica, dla której określono
dokładność odległości (NFR02). Górny limit chroni bazę (NFR09): przy dużym promieniu warunek
`ST_DWithin` obejmuje znaczną część tabeli, indeks GiST traci przewagę nad pełnym skanem,
a `count(*)` i sortowanie po odległości przetwarzają wiele wierszy. Dolna granica 0,5 km
odpowiada dokładności lokalizacji z przeglądarki (często kilkaset metrów); mniejszy promień
dawałby wyniki zależne od błędu geolokalizacji. Szybkie opcje 1, 5 i 20 km to promienie
mierzone w części badawczej; krok suwaka 0,5 km wystarcza do ustawienia promienia na mapie.

## D28. Plan badań wydajności wyszukiwania

Część badawczą opisuje `docs/benchmark.md`. Najważniejsze ustalenia:

- M1, M2 i M3 zwracają pełny wynik (wszystkie kampanie w promieniu z odległością, rosnąco),
  bez stronicowania; M2 i M3 muszą dać identyczny zbiór wyników, różnice M1 (model kuli)
  są raportowane osobno.
- Dane syntetyczne generowane w SQL (`generate_series`, `setseed`), dwa scenariusze gęstości:
  S1 „Polska” i S2 „Kraków”; 1 tys. – 1 mln kampanii; promienie 1, 5, 20 i 50 km.
- Czas mierzony w runnerze Spring Boot (`System.nanoTime`) razem z transferem danych; ciepły
  cache (rozgrzewka przed każdą metodą), domyślna konfiguracja PostgreSQL w Dockerze z jednym
  wyjątkiem: sesja pomiarowa ustawia `SET jit = off` dla M2 i M3. Sterownik JDBC z
  `prepareThreshold=0`, więc każde zapytanie ma plan dla własnego promienia.
- M2 i M3 działają na tej samej tabeli; kolejność dla każdego rozmiaru: ładowanie z indeksem
  i `VACUUM ANALYZE`, M3, `DROP INDEX`, M2, M1, `CREATE INDEX`.

*Uzasadnienie:* pełny wynik bez stronicowania pokazuje koszt samego wyszukiwania przestrzennego
i jego zależność od liczby wyników; przy stronicowaniu czas M3 przestałby zależeć od promienia.
Pomiar z transferem odpowiada temu, co odczuwa aplikacja, i pozwala uczciwie porównać M1, która
przenosi całą tabelę. Generator SQL ze stałym ziarnem daje powtarzalne dane bez zewnętrznych
plików. Dwa scenariusze rozdzielają wpływ liczby kampanii i gęstości: w S2 przy 20 i 50 km wynik
obejmuje większość tabeli, co pokazuje granice przydatności indeksu. Ta sama tabela dla M2 i M3
eliminuje różnice w układzie danych na dysku. Ciepły cache i domyślna konfiguracja odpowiadają
typowej pracy aplikacji i są powtarzalne; strojenie bazy nie jest przedmiotem badania. JIT jest
wyłączony, bo przy 1 mln wierszy koszt planu M2 przekracza `jit_above_cost` i czas kompilacji
JIT, doliczany tylko w części kombinacji, zaburzałby porównanie metod.

## D29. Spring Boot 4.1.3

Backend na Spring Boot 4.1.3 z Javą 21. Wersje zależności pochodzą z BOM Boota, bez
nadpisywania: Hibernate ORM i Hibernate Spatial 7.4.15.Final (`org.hibernate.orm:hibernate-spatial`),
Spring Framework 7.0, Flyway 12.4.0, Testcontainers 2.0.5, sterownik PostgreSQL 42.7.14. Poza BOM:
springdoc-openapi 3.2.0 (`springdoc-openapi-starter-webmvc-ui`, zbudowany na Spring Boot 4.1.2).

*Uzasadnienie (stan na grudzień 2026):* Spring Boot 3.5 nie ma już darmowego wsparcia (koniec
30.06.2026), a linia 4.0 traci je 31.12.2026, czyli przed obroną pracy. Linia 4.1 ma darmowe
wsparcie do 31.07.2027 i jest dojrzała (trzecie wydanie poprawkowe); 4.2.0 jest pierwszym
wydaniem nowej linii, jeszcze bez poprawek. Hibernate Spatial jest modułem Hibernate ORM w tej
samej wersji, więc zgodność zapewnia BOM; springdoc 3.2.x to linia przeznaczona dla Boot 4.1.
Java 21 (LTS) spełnia wymagania Boot 4 (Java 17+).

## D30. Implementacja JWT

Tokeny wydaje i weryfikuje `JwtService` na module `spring-security-oauth2-jose` (Nimbus), w wersji
z BOM Boota; bez autokonfiguracji resource server, filtr `JwtAuthFilter` jest własny (06c, 06e).

- Podpis HS256; `sub` = id użytkownika, `iat`, `exp` = czas wydania + 1 h (D09). Czas wydania
  i sprawdzania ważności pochodzi ze wstrzykiwanego `Clock` (D11), bez tolerancji przesunięcia
  zegara.
- Sekret: zmienna środowiskowa `JWT_SECRET`, klucz w Base64, po zdekodowaniu min. 256 bitów
  (32 bajty). Wartość domyślną mają tylko profile `dev` i `test`; w każdym innym przypadku brak
  albo za krótki sekret zatrzymuje start aplikacji.
- Token nieprawidłowy i wygasły dają ten sam kod `INVALID_TOKEN` (401).
- Wyjątek od D25: `JwtAuthFilter` pomija `/api/auth/**` i nie czyta tam nagłówka `Authorization`.
  Zasada „nieprawidłowy token = 401” dotyczy pozostałych endpointów publicznych.

*Uzasadnienie:* moduł Spring Security ma wersję z BOM (D29), weryfikuje algorytm i podpis
i pozwala podać własny zegar przy sprawdzaniu `exp`, co umożliwia testy wygaśnięcia bez czekania.
Tokeny wydaje i sprawdza ten sam serwer, więc tolerancja zegara nie jest potrzebna. Brak wartości
domyślnej poza `dev` i `test` wyklucza uruchomienie produkcyjne ze znanym sekretem. Klient
w obu przypadkach 401 robi to samo (usuwa token, 06c), więc osobny kod dla wygaśnięcia nie jest
potrzebny. Klient trzyma token w `localStorage` (D09) i może go wysłać także po wygaśnięciu;
gdyby logowanie odrzucało wtedy żądanie z 401, użytkownik nie mógłby się ponownie zalogować
bez ręcznego usunięcia tokenu. Logowanie i rejestracja nie zależą od tożsamości wywołującego,
więc pominięcie nagłówka niczego nie osłabia.

## D31. Progi cenowe: ceny poniżej bazowej, najbliższy próg, limit progów

Każdy próg ma `unitPrice` ostro mniejszą od `basePrice` (nowy niezmiennik `progiPonizejBazowej`
w `03a`), oprócz istniejących reguł: progi rosnąco wg `minParticipants`, ceny ściśle malejące,
`minParticipants` progu ≤ `maxParticipants`. Kampania ma od 1 do 10 progów.
`CampaignDetailsDto.nextTier` = `{ minParticipants, unitPrice, participantsNeeded }` najbliższego
nieosiągniętego progu albo `null`, gdy osiągnięto ostatni próg.

*Uzasadnienie:* `basePrice` to cena wyjściowa, od której progi obniżają cenę (makieta szczegółów:
cena bazowa przekreślona); próg z ceną równą lub wyższą nie byłby obniżką. Próg powyżej limitu
miejsc byłby nieosiągalny, więc `nextTier` nigdy go nie wskaże. `participantsNeeded` pozwala
frontendowi pokazać „Jeszcze N osób i cena spadnie do X zł” bez własnych obliczeń. Limit 10 progów
wystarcza w praktyce i ogranicza rozmiar żądania.

## D32. Anulowanie kampanii nie zmienia uczestnictw

Anulowanie kampanii, ręczne (`cancel()`, UC13) albo przez harmonogram po terminie bez minimum
(`closeAfterDeadline()`, UC16), zmienia tylko status kampanii. Uczestnictwa zachowują status
(`ACTIVE`, `PICKED_UP`, `CANCELLED`), a `participant_count` się nie zmienia. Szczegóły kampanii
i lista „moje udziały” (`GET /api/me/participations`) zwracają status kampanii (`status`,
`campaignStatus`), na podstawie którego frontend pokazuje „Kampania anulowana”. Ponowne dołączenie
do anulowanej kampanii jest odrzucane kodem stanu kampanii `CAMPAIGN_NOT_ACTIVE`, bo stan kampanii
jest sprawdzany przed uczestnictwem.

*Uzasadnienie:* status uczestnictwa opisuje decyzję uczestnika (rezygnacja to `CANCELLED`, D06);
masowe ustawienie `CANCELLED` przy anulowaniu kampanii zatarłoby różnicę między rezygnacją
a anulowaniem przez organizatora i liczbę uczestników w chwili anulowania. Licznik zgodny
z uczestnictwami (D23) nie wymaga dodatkowej aktualizacji.

## D33. Progi i termin odbioru w wynikach wyszukiwania

`CampaignSummaryDto` (wyniki `GET /api/campaigns/nearby` i `GET /api/me/campaigns`) zawiera także
`basePrice`, `priceTiers`, `nextTier` (jak w szczegółach, D31) i `pickupTime`. Nie zawiera
organizatora: w podglądzie kampanii na mapie zamiast nazwy organizatora jest adres punktu odbioru.

*Uzasadnienie:* karta kampanii na liście (makieta `desktop-main`) pokazuje progi cenowe z ceną
bazową i komunikat „Jeszcze N osób i cena spadnie do X zł”, a podgląd na mapie termin odbioru.
Bez tych pól frontend musiałby pobierać szczegóły każdej kampanii osobno (N+1 po stronie klienta).
Progi całej strony wyników i tak pobiera jedno zapytanie (D15), a `base_price` i `pickup_time` to
kolumny tego samego wiersza `campaigns`, więc liczba zapytań się nie zmienia (strona, `count(*)`,
progi). Warunek przestrzenny i plan zapytania mierzonego jako M3 pozostają bez zmian. Nazwa
organizatora wymagałaby złączenia z tabelą `users` w zapytaniu wyszukiwania, dlatego zostaje
tylko w szczegółach.

## D34. Nazwa wybranej lokalizacji z Nominatim

Frontend wyświetla wybraną lokalizację jako nazwę okolicy („Krowodrza, Kraków”), ustalaną przez
odwrotne geokodowanie w usłudze Nominatim (OpenStreetMap,
`GET https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&accept-language=pl`).
Ochrona prywatności:

- przed wysłaniem współrzędne są zaokrąglane do 2 miejsc po przecinku (ok. 1 km), co wystarcza
  do ustalenia dzielnicy; wyszukiwanie kampanii używa dokładnego punktu;
- jedno zapytanie na jeden wybór lokalizacji (geolokalizacja albo kliknięcie na mapie), nigdy przy
  zmianie promienia ani przesuwaniu mapy;
- nazwa jest zapamiętywana w `localStorage` pod kluczem z zaokrąglonych współrzędnych, więc ponowny
  wybór tego samego miejsca nie wysyła zapytania;
- przy błędzie lub braku odpowiedzi etykieta to „Moja lokalizacja” albo „Punkt na mapie”
  z krótkimi współrzędnymi.

*Uzasadnienie:* nazwa okolicy jest czytelniejsza niż współrzędne (makiety `desktop-main`,
`mobile-location`). Zgodnie z D24 lokalizacja nie trafia do backendu ani do konta użytkownika;
do zewnętrznej usługi trafia tylko punkt przybliżony do ok. 1 km. Sposób użycia spełnia zasady
publicznego serwera Nominatim (*Nominatim Usage Policy*): pojedyncze zapytania wywołane działaniem
użytkownika (znacznie poniżej 1 zapytania na sekundę), zapamiętywanie wyników, brak masowego
geokodowania i autouzupełniania, przeglądarka identyfikuje aplikację nagłówkiem `Referer`,
atrybucja OpenStreetMap jest widoczna na mapie (NFR07). Interfejs informuje, że przybliżony punkt
jest wysyłany do OpenStreetMap.

## D35. Stylowanie frontendu: CSS Modules i tokeny

Style frontendu to zwykłe CSS: plik `*.module.css` przy każdym komponencie (CSS Modules w Vite)
oraz globalne `styles/tokens.css` (kolory motywu jasnego w `:root` i ciemnego w
`[data-theme="dark"]`, odstępy, promienie, typografia) i `styles/global.css`. Bez Tailwinda i bez
bibliotek komponentów. Czcionki Fraunces (nagłówki, ceny) i Inter (tekst) z pakietów
`@fontsource-variable`. Motyw domyślnie według `prefers-color-scheme`, wybór użytkownika
w `localStorage`.

*Uzasadnienie:* uzupełnia D02 (sposób stylowania wybrany po makietach). Makiety mają jedną
paletę w dwóch wariantach, więc kolory jako zmienne CSS przełączane atrybutem `data-theme` dają
oba motywy bez duplikowania reguł. CSS Modules izolują klasy komponentów (w prototypie media
queries w `App.css` odwoływały się do klas innych komponentów). Czcionki z pakietów npm są
serwowane z własnego serwera, bez zapytań do zewnętrznych CDN.

## D36. Adres punktu odbioru z Nominatim

W kreatorze kampanii (UC10, UC11, UC12) kliknięcie na mapie ustawia punkt odbioru, a frontend
podpowiada jego adres przez odwrotne geokodowanie w Nominatim (`GET https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&addressdetails=1&accept-language=pl`).
W odróżnieniu od D34 wysyłany jest dokładny punkt i poziom `zoom=18` (ulica i numer budynku),
bo punkt odbioru jest i tak publiczny: trafia do backendu i widzi go każdy użytkownik. Pozostałe
zasady jak w D34:
- jedno zapytanie na jedno kliknięcie na mapie, nigdy przy przesuwaniu ani przybliżaniu mapy;
- wynik zapamiętywany w `localStorage` pod kluczem ze współrzędnych, więc ponowny wybór tego
  samego punktu nie wysyła zapytania;
- podpowiedź trafia do pola adresu, które organizator może poprawić; nie nadpisuje adresu
  wpisanego ręcznie;
- przy błędzie lub braku odpowiedzi pole pozostaje do wypełnienia ręcznie.

*Uzasadnienie:* adres dzielnicy z D34 nie wystarcza uczestnikowi do znalezienia punktu odbioru,
a przepisywanie adresu ze współrzędnych byłoby uciążliwe. Wysłanie dokładnego punktu nie ujawnia
niczego poza tym, co i tak zostanie opublikowane w kampanii. Lokalizacja użytkownika (D24) nadal
nie trafia do Nominatim w dokładnej postaci. Sposób użycia spełnia *Nominatim Usage Policy* tak
jak w D34.

## D37. Zachęty tylko na rzeczywistych danych

Interfejs zachęca do dołączenia i zapraszania wyłącznie informacjami wyliczonymi z danych API:

- oszczędność „Razem taniej o X zł” = `basePrice` − `currentUnitPrice`, ukryta, gdy 0;
- plakietki na karcie (najwyżej jedna, w tej kolejności): „Prawie próg” (do `minParticipants` albo
  do `nextTier` brakuje 1–2 osób), „Ostatnia doba” (do `deadline` mniej niż 24 h), „Nowa”
  (od `createdAt` mniej niż 24 h); tylko dla kampanii zbierającej chętnych (OPEN lub
  THRESHOLD_REACHED, przed terminem, z wolnymi miejscami);
- komunikat po dołączeniu „Jesteś N. osobą” z `participantCount` zwróconego przez
  `POST …/participations` (liczony pod blokadą wiersza, D05) i brakująca liczba osób do minimum
  albo do kolejnego progu;
- tekst zaproszenia z bieżących `nextTier`, `minParticipants` i `currentUnitPrice`; udostępnia
  wyłącznie użytkownik przyciskiem „Zaproś sąsiada” (Web Share API albo skopiowanie linku);
- licznik oszczędności w „Moich kampaniach” z `GET /api/me/savings` (D38).

Interfejs nie stosuje: odliczania z sekundami ani terminów innych niż `deadline` kampanii,
komunikatów o aktywności innych osób spoza `participantCount` („X osób ogląda”, „ktoś właśnie
kupił”), sztucznego niedoboru miejsc, automatycznego udostępniania ani wstępnie zaznaczonych zgód.
Kolejność plakietek: „Prawie próg” mówi, co zmieni jedna osoba; czas do końca jest i tak na każdej
karcie; „Nowa” nie mówi nic o cenie.

*Uzasadnienie:* zakup grupowy naturalnie zachęca presją czasu i liczbą uczestników, więc łatwo
przekroczyć granicę wzorców manipulacyjnych. Raport OECD *Dark commercial patterns* (OECD Digital
Economy Papers, nr 336, 2022) wymienia fałszywą pilność (fałszywe liczniki i ograniczenia czasowe)
i fałszywy dowód społeczny (zmyślone powiadomienia o aktywności innych) jako typowe kategorie dark
patterns. Dyrektywa 2005/29/WE o nieuczciwych praktykach handlowych (UCPD) zakazuje działań
i zaniechań wprowadzających w błąd (art. 6 i 7), a jej załącznik I (pkt 7) uznaje za nieuczciwe
w każdych okolicznościach fałszywe twierdzenie, że produkt będzie dostępny przez bardzo ograniczony
czas, w celu wymuszenia natychmiastowej decyzji; wytyczne Komisji do UCPD (2021/C 526/01, pkt 4.2.7)
odnoszą te przepisy wprost do dark patterns. W Polsce dyrektywę wdraża ustawa z 23 sierpnia 2007 r.
o przeciwdziałaniu nieuczciwym praktykom rynkowym. Termin zbiórki i liczba osób są prawdziwymi
warunkami zakupu grupowego, więc ich pokazanie jest informacją, a nie presją, pod warunkiem że
pochodzą z danych i znikają, gdy przestają być prawdziwe (plakietki liczone na bieżąco z zegarem
klienta).

## D38. Licznik oszczędności

`GET /api/me/savings` zwraca `{ totalSaved, campaignsCount }`. Liczone są uczestnictwa wywołującego
o statusie `ACTIVE` lub `PICKED_UP` w kampaniach `CLOSED` lub `COMPLETED`. Oszczędność jednego
uczestnictwa = `basePrice` − cena końcowa (`Campaign.unitPriceFor` z progów i `participantCount`),
za jedną sztukę (D19). `campaignsCount` to liczba policzonych uczestnictw (jedno na kampanię),
także tych z oszczędnością 0, np. w kampanii zamkniętej poniżej pierwszego progu. Frontend pokazuje
licznik tylko przy `totalSaved` > 0.

*Uzasadnienie:* cena jest końcowa dopiero po zamknięciu zbiórki: po terminie nie można dołączyć ani
zrezygnować (D18), więc `participantCount` i cena się nie zmieniają. Kampanie w trakcie mają cenę
tymczasową, a anulowane nie doszły do skutku, więc wliczenie ich zawyżałoby wynik (D37). Rezygnacja
(`CANCELLED`) oznacza, że użytkownik nic nie kupił. Cena liczona w aplikacji tą samą metodą co
w szczegółach i wyszukiwaniu (D15), z progami wszystkich kampanii z jednego zapytania; liczba
uczestnictw jednego użytkownika jest mała, więc wynik bez stronicowania nie obciąża bazy.

## D39. Zdjęcia kampanii wgrywane przez organizatora

Organizator wgrywa zdjęcie w kreatorze (`POST /api/images`), a kampania wskazuje je przez
`imageId`. Szczegóły kontraktu są w `api.md` (sekcja „Zdjęcia”).

- **Przechowywanie:** pliki na dysku w katalogu z konfiguracji (`groupbuy.images.dir`, zmienna
  `IMAGES_DIR`; w Dockerze wolumen `images`, D42), w bazie tylko wiersz `images`
  (`id`, `owner_id`, `created_at`). Nazwy plików to `{id}.jpg` i `{id}-thumb.jpg`, gdzie `id` to
  UUID nadany przez serwer; nazwa pliku od użytkownika nigdzie nie trafia. Plik jest zapisywany
  obok docelowego i przenoszony atomowo. Wiersz powstaje przed zapisem plików, a jeśli zapis się
  nie uda, wiersz jest usuwany.
- **Wersje:** pełna (dłuższy bok do 1200 px) i miniatura (do 400 px), zawsze JPEG (D41). Karta na
  liście używa miniatury, szczegóły pełnej wersji. Kadr ustala interfejs (`object-fit: cover`).
- **Własność i przypięcie:** zdjęcia może użyć tylko jego autor i tylko w jednej kampanii
  (`UNIQUE (campaigns.image_id)`, klucz obcy `ON DELETE RESTRICT`). Przy edycji kampania może
  zachować swoje zdjęcie. Zdjęcie nieznane, usunięte, cudze albo użyte w innej kampanii daje ten
  sam błąd 400 pola `imageId`, więc odpowiedź nie zdradza, czy cudze zdjęcie istnieje.
- **Sprzątanie:** zdjęcia bez kampanii starsze niż 24 h usuwa co godzinę `ImageCleanupScheduler`,
  partiami jak w D10 (`FOR UPDATE SKIP LOCKED`, każda partia w osobnej transakcji, pliki usuwane
  po jej zatwierdzeniu). Zapis kampanii blokuje wiersz zdjęcia (`FOR UPDATE`) do końca transakcji,
  więc sprzątanie nie usunie go w trakcie; gdyby mimo to doszło do wyścigu, klucz obcy `RESTRICT`
  odrzuci usunięcie zdjęcia przypiętego do kampanii.
- **Odczyt:** `GET /api/images/{id}` i `/{id}/thumb` są publiczne jak kampanie i czytają plik bez
  zapytania do bazy. Treść pod danym `id` się nie zmienia, więc odpowiedź ma
  `Cache-Control: public, max-age=31536000, immutable`.
- **Limity:** plik do 5 MB (`spring.servlet.multipart`, sprawdzane też w serwisie), obraz do
  50 Mpx sprawdzane z nagłówka przed dekodowaniem, 30 wgrań na użytkownika na godzinę (okno
  przesuwne w pamięci, wstrzykiwany `Clock`, D11), najwyżej 2 dekodowania naraz (semafor).
  Kolejność sprawdzeń od najtańszego: rozmiar, typ po magic bytes, limit, dekodowanie.
- **Migracja V2:** kolumna `image_url` jest usuwana bez przenoszenia wartości.

*Uzasadnienie:* zdjęcia z zewnętrznych adresów psują się, gdy link wygaśnie, a przeglądarka
każdego oglądającego wysyła zapytanie do obcego serwera. Organizator ma zdjęcie zwykle w telefonie,
nie pod adresem URL. Pliki na dysku są najprostsze przy jednej instancji (D10) i nie obciążają
bazy mierzonej w części badawczej; zapytanie wyszukiwania czyta tylko kolumnę `image_id` tego
samego wiersza, bez złączenia, więc plan M3 się nie zmienia (D33). Magazyn obiektowy (S3)
wymagałby dodatkowej usługi bez korzyści dla jednej instancji. Relacja 1:1 upraszcza sprzątanie
i usuwanie: zdjęcie nie zostaje nagle bez kampanii, która je pokazywała. Limit godzinowy w pamięci
wystarcza na jedną instancję; przy kilku instancjach trzeba by go przenieść do wspólnego magazynu.
Dotychczasowe wartości `image_url` to wyłącznie adresy z lokalnych testów. Pobranie ich przez
serwer byłoby ryzykiem SSRF i dałoby zdjęcia bez jasnej licencji, a wdrożenia produkcyjnego
jeszcze nie ma.

## D40. Prywatność zdjęć: zawsze nowe kodowanie bez metadanych

Serwer nigdy nie zapisuje pliku od użytkownika. Każde zdjęcie jest dekodowane do pikseli,
obracane według orientacji EXIF (wartości 1–8: obroty i odbicia) i dopiero wtedy kodowane od
nowa jako JPEG bez żadnych metadanych: bez EXIF (pozycja GPS, model aparatu, data, numer
seryjny), XMP, IPTC, komentarzy i profilu ICC (piksele są wcześniej przeliczane do sRGB). Typ
pliku jest rozpoznawany po zawartości, a do dekodowania służy tylko czytnik rozpoznanego formatu.

*Uzasadnienie:* zdjęcie zrobione telefonem zwykle zawiera współrzędne GPS miejsca wykonania,
często domu organizatora, a kampanie są publiczne. Usuwanie wybranych znaczników zostawiałoby
nieznane bloki metadanych (np. XMP albo dane producenta), a nowe kodowanie z pikseli niczego nie
przenosi z pliku. Orientację trzeba uwzględnić przed usunięciem EXIF, bo bez niej zdjęcie
z telefonu trzymanego pionowo leżałoby na boku. Nowe kodowanie neutralizuje też pliki
spreparowane tak, by przeglądarka uznała je za inny typ (poliglota HTML/JPEG): serwowany jest
tylko JPEG wygenerowany przez serwer, z nagłówkiem `X-Content-Type-Options: nosniff`. Zgodnie
z D24 platforma nie zbiera lokalizacji użytkownika poza tym, co sam publikuje; testy sprawdzają
usunięcie GPS na pliku z pozycją w EXIF.

## D41. Biblioteki do obrazów i JPEG jako format wynikowy

Dekodowanie: JDK ImageIO z wtyczkami TwelveMonkeys `imageio-jpeg` i `imageio-webp` 3.15.3
(BSD-3, czysta Java). Orientacja EXIF: `com.drewnoakes:metadata-extractor` 2.22.0 (Apache 2.0),
który czyta EXIF z JPEG, PNG (`eXIf`) i WebP. Skalowanie i obroty: Java2D (skalowanie
dwuliniowe w krokach połowienia), kodowanie: wbudowany koder JPEG (jakość 0,85, miniatura 0,80).
Żadna z tych bibliotek nie jest zarządzana przez BOM Spring Boota ani nie publikuje własnego BOM
(sprawdzone w Maven Central, grudzień 2026), więc wersje są we właściwościach `pom.xml`, obok
springdoc (D29). Czytnik jest tworzony dla formatu rozpoznanego po magic bytes, bez
`ImageIO.read`; dostawca TwelveMonkeys jest w razie potrzeby rejestrowany w `IIORegistry`
(w spakowanej aplikacji skanowanie wtyczek może go pominąć).

*Uzasadnienie:* sam JDK nie czyta WebP i ma problemy z częścią JPEG z aparatów (CMYK, uszkodzone
profile ICC), które TwelveMonkeys obsługuje; obie biblioteki są dojrzałe i aktywnie wydawane.
Biblioteki natywne (libvips, ImageMagick) są szybsze, ale wymagają bibliotek systemowych
w obrazie Dockera i mostu JNI/FFM, a dekodery w C mają historię luk bezpieczeństwa przy
spreparowanych plikach; przy kilku wgraniach na godzinę wydajność Javy wystarcza. Thumbnailator
byłby wygodny, ale Java2D wystarcza do skalowania, a orientację i tak trzeba czytać dla PNG
i WebP. Format wynikowy to JPEG, bo w czystej Javie nie ma dojrzałego kodera WebP (TwelveMonkeys
tylko odczytuje WebP), a JPEG wyświetla każda przeglądarka; przy 1200 px różnica rozmiaru jest
niewielka.

## D42. Uruchomienie w Docker Compose

Całość startuje poleceniem `docker compose up --build` (NFR05) z trzech kontenerów: `db`
(PostGIS), `backend` i `frontend` (nginx, D12).

- **Porty:** na zewnątrz tylko `frontend` (`8080:80`, aplikacja pod <http://localhost:8080>).
  Baza i backend są dostępne wyłącznie w sieci compose. Do rozwoju lokalnego (backend z Mavena)
  port bazy `127.0.0.1:5432` dodaje osobny plik `docker-compose.dev.yml`, łączony jawnie:
  `docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d db`.
- **Konfiguracja:** wyłącznie przez zmienne środowiskowe (`DB_HOST`, `POSTGRES_*`, `JWT_SECRET`,
  `IMAGES_DIR`, `SPRING_PROFILES_ACTIVE`) z pliku `.env`. `JWT_SECRET` nie ma wartości domyślnej:
  bez niego `docker compose` kończy się komunikatem (zgodnie z D30); `.env.example` podaje polecenie
  do wygenerowania klucza.
- **Obrazy:** backend budowany wieloetapowo (Maven na JDK 21, potem sam jar na JRE 21), uruchamiany
  przez użytkownika systemowego `app` bez uprawnień roota; frontend budowany na Node 24 i serwowany
  przez nginx. Testy nie są uruchamiane przy budowaniu obrazu (wymagają Dockera); uruchamia je CI.
- **Wolumeny:** `db-data` (dane bazy) i `images` (pliki zdjęć, `/data/images`, D39). Katalog
  w obrazie należy do użytkownika `app`, a nowy nazwany wolumen przejmuje jego właściciela.
- **Kolejność startu i stan:** healthchecki `pg_isready` (db), `/actuator/health/readiness`
  (backend, Spring Boot Actuator z wystawionym tylko endpointem `health` bez szczegółów) i pobranie
  strony przez nginx (frontend); każdy kontener czeka na zdrowy poprzedni (`depends_on`
  z `service_healthy`). Gotowość backendu przychodzi po wykonaniu `ApplicationRunner`, więc
  frontend startuje dopiero po wczytaniu danych demo (D43). nginx przekazuje tylko `/api`, więc
  `/actuator` nie jest dostępny spoza sieci compose.
- **nginx:** `client_max_body_size 6m` równy limitowi żądania w Springu (wgrywanie zdjęcia, D39;
  413 z nginx frontend pokazuje jako `IMAGE_TOO_LARGE`), fallback SPA na `index.html`,
  `Cache-Control` `immutable` na rok dla plików z hashem w `/assets/`, `no-cache` dla `index.html`
  i manifestu (`application/manifest+json`), jeden dzień dla ikon. Adres kontenera `backend` jest
  ustalany przez DNS Dockera przy żądaniach (`resolver`), więc restart backendu nie psuje proxy.

*Uzasadnienie:* jeden opublikowany port to jedno miejsce wejścia, jak przy wdrożeniu za reverse
proxy (D12); wystawiona baza byłaby zbędną powierzchnią ataku. Plik `docker-compose.override.yml`
nie nadaje się do rozwoju, bo compose wczytuje go automatycznie i zwykłe `docker compose up`
wystawiłoby bazę. Domyślny sekret w compose dawałby uruchomienie bez kroku konfiguracji, ale każda
instalacja podpisywałaby tokeny tym samym, publicznie znanym kluczem. Aplikacja bez roota ogranicza
skutki ewentualnej luki (np. w dekodowaniu obrazów, D41). Healthcheck przez Actuator sprawdza też
połączenie z bazą, a sama dostępność portu nie mówi, czy aplikacja wstała; publiczny endpoint API
w tej roli obciążałby bazę zapytaniem wyszukiwania.

## D43. Dane demonstracyjne

Profil Springa `demo` (domyślny w `docker-compose.yml`) wstawia przy starcie dane do prezentacji,
tylko gdy w bazie nie ma żadnego konta; restart zachowuje istniejące dane. Odświeżenie danych:
`docker compose down -v`.

- **Konta:** trzy konta do logowania (organizatorka, uczestnik, druga uczestniczka; hasła
  w README) i 15 kont w tle z losowymi hasłami, które tylko uczestniczą i organizują.
- **Kampanie:** 30 kampanii w różnych dzielnicach Krakowa, wszystkie kategorie, 1–3 progi.
  Terminy, odbiory i daty utworzenia są liczone względem chwili wstawienia danych, więc demo nie
  wygasa z kalendarzem. Wśród nich są kampanie z odznakami z D37 („Prawie próg”, „Ostatnia doba”,
  „Nowa”), kampania z osiągniętym ostatnim progiem oraz po jednej `CLOSED`, `COMPLETED`
  i `CANCELLED` organizatorki demo, w których uczestnik demo ma oszczędność (D38).
- **Spójność:** wszystko powstaje w jednej transakcji kodem domeny, bez SQL: konta przez
  `AuthService.register`, kampanie konstruktorem `Campaign` (niezmienniki 03a), uczestnictwa
  i przejścia stanów operacjami `join`, `closeAfterDeadline`, `complete`, `markPickedUp`
  z jawną chwilą (kampanie zakończone wymagają dołączeń w przeszłości, a serwisy zawsze biorą
  bieżący czas, D11). `participant_count` jest więc zgodny z uczestnictwami (D23).
- **Zdjęcia:** 14 zdjęć z Unsplash (licencja Unsplash, `docs/demo-photos.md`), w repozytorium
  zmniejszonych do 1200 px bez metadanych; przy starcie przechodzą przez `ImageService`, jak
  zwykłe wgranie (D40), i trafiają na wolumen `images`.

*Uzasadnienie:* prezentacja i ocena pracy wymagają danych, które pokazują wszystkie stany i
ekrany bez ręcznego przygotowania. Wstawianie tylko do pustej bazy nie nadpisuje danych
użytkownika, a profil oddziela dane demo od zwykłego uruchomienia (puste
`SPRING_PROFILES_ACTIVE`). Ścieżka przez kod domeny zamiast skryptu SQL sprawdza dane tymi samymi
regułami co aplikacja; skrypt SQL musiałby powielać licznik, stany i przetwarzanie zdjęć.

## D44. Testy end-to-end

Testy interfejsu są pisane w Playwright (`@playwright/test`, wersja przypięta) w
`frontend/e2e/`, jako scenariusze przypadków użycia (nazwy z numerami UC). Biegną na całej
aplikacji z Docker Compose (profil `demo`, D42, D43) w Chromium, w dwóch projektach: desktop
(1440×900) i telefon (390×844). W CI osobny job `e2e` po jobach `backend` i `frontend`.

- **Izolacja danych:** każdy test zakłada przez API własne konta (unikalny e-mail) i kampanie,
  więc testy nie zależą od kolejności ani od siebie nawzajem i biegną równolegle. Kampanie testu
  stoją wokół jego własnego losowego punktu (między 60° S a 60° N, z dala od Krakowa), więc
  w promieniu wyszukiwania nie ma kampanii innych testów ani wcześniejszych przebiegów na tej
  samej bazie. Dane demo są tylko czytane, w jednym teście dymnym.
- **Bez ruchu do usług publicznych:** geolokalizacja przeglądarki jest ustawiona przez
  Playwright, a odwrotne geokodowanie Nominatim (D34, D36) i kafelki OpenStreetMap dostają
  odpowiedzi z testu. Każde inne żądanie poza adres aplikacji jest blokowane i oblewa test.
- **Zamknięcie po terminie (UC16):** test zakłada kampanię z terminem 10 s od czasu serwera
  (nagłówek `Date`), dołącza uczestników i czeka, aż harmonogram (co 60 s, D10) zamknie
  kampanię, najwyżej 100 s. Testy czekające na harmonogram biegną równolegle, więc cały zestaw
  wydłuża się o najwyżej jeden przebieg harmonogramu.
- **Selektory:** role, etykiety i teksty widoczne dla użytkownika (`getByRole`, `getByLabel`),
  bez klas CSS; testy sprawdzają więc przy okazji, że kontrolki mają dostępne nazwy.

*Uzasadnienie:* logika bez interfejsu jest testowana w Vitest, a interfejs w prawdziwej
przeglądarce na prawdziwym backendzie i bazie PostGIS, bez drugiego stosu testów komponentów
(jsdom). Mocki dotyczą tylko usług zewnętrznych, których test nie kontroluje i których zasady
użycia nie pozwalają na ruch automatyczny. Czekanie na harmonogram sprawdza rzeczywiste
zamknięcie kampanii zamiast podmieniać zegar albo dane w bazie; jego koszt to około minuty.
