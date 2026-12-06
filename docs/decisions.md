# Decyzje projektowe

Każda decyzja ma numer, treść i krótkie uzasadnienie. Zmiana decyzji = nowy wpis albo
aktualizacja istniejącego z adnotacją, czego dotyczy zmiana.

## D01. Pakiety backendu per funkcja

Pakiety `auth`, `campaign`, `search`, `participation`, `common`; wewnątrz każdego warstwy
`web` / `service` / `persistence`.

*Uzasadnienie:* kod jednej funkcji leży razem, zależności między funkcjami są widoczne na poziomie
pakietów i odpowiadają komponentom z diagramu `07-components`. Warstwy wewnątrz zachowują podział
kontroler–serwis–repozytorium z diagramu `03b`.

## D02. Frontend przenoszony z prototypu, zwykłe CSS

Komponenty, strony i style pochodzą z `groupbuy-platform/frontend`; style jako pliki CSS per
komponent, bez Tailwinda.

*Uzasadnienie:* gotowy, przetestowany wizualnie interfejs (responsywny, z ekranami na telefon)
skraca implementację; zmiana technologii stylów nie wnosi nic do celu pracy.
Szczegóły w `docs/context/prototype-analysis.md`.

## D03. Jedna rola `USER`

Organizatorem jest autor kampanii, uczestnikiem każdy, kto do niej dołączył.

*Uzasadnienie:* uprawnienia wynikają z relacji użytkownika do konkretnej kampanii, nie z roli
globalnej. Autoryzacja operacji organizatora to sprawdzenie `campaign.organizerId == userId`.

## D04. `geography(Point,4326)` i indeks GiST

Kolumna `pickup_location` typu `geography(Point,4326)` z indeksem GiST.

*Uzasadnienie:* `geography` liczy odległości na elipsoidzie WGS 84 w metrach, co spełnia NFR02
bez ręcznych przeliczeń; `ST_DWithin` korzysta z indeksu GiST. Wariant bez indeksu jest jedną
z metod porównywanych w części badawczej.

## D05. Blokada pesymistyczna przy dołączaniu, `version` tylko przy edycji

Dołączanie chroni `SELECT ... FOR UPDATE` na wierszu kampanii. Kolumna `version` (blokada
optymistyczna) służy wyłącznie do wykrywania konfliktów przy edycji kampanii przez organizatora.

*Uzasadnienie:* przy jednoczesnych zgłoszeniach do popularnej kampanii blokada optymistyczna
powodowałaby wiele nieudanych transakcji i ponowień; blokada wiersza serializuje zgłoszenia
i gwarantuje niezmiennik limitu miejsc (FR11). Edycja jest rzadka i interaktywna, więc
optymistyczne wykrycie konfliktu (409) wystarcza.

## D06. Rezygnacja jako zmiana statusu, reaktywacja przy ponownym dołączeniu

Rezygnacja ustawia `participations.status = CANCELLED`. Ponowne dołączenie reaktywuje ten sam
rekord (`ACTIVE`, nowe `joined_at`). 409 tylko przy istniejącym aktywnym uczestnictwie.

*Uzasadnienie:* zachowuje ograniczenie `UNIQUE (campaign_id, user_id)` i historię zgłoszeń;
nie wymaga usuwania wierszy.

## D07. Logika statusów w klasie `Campaign`

Przejścia stanów w metodach encji: `join`, `leave`, `closeAfterDeadline`, `cancel`, `complete`.
Serwisy koordynują (transakcja, blokady, repozytoria, autoryzacja).

*Uzasadnienie:* reguły z maszyny stanów (`05-campaign-states`) i niezmienniki OCL (`03a`) są
w jednym miejscu i dają się testować jednostkowo bez Springa i bazy.

## D08. Transakcje przez `@Transactional`

Granice transakcji deklaratywnie na metodach serwisów (Spring `PlatformTransactionManager`).

*Uzasadnienie:* standardowy mechanizm Springa; blokada `FOR UPDATE` trwa do końca transakcji
metody serwisu.

## D09. JWT w `localStorage`, ważność 1 h; wyszukiwanie i szczegóły publiczne

Token zwracany przez `POST /api/auth/login`, przechowywany w `localStorage`, wysyłany w nagłówku
`Authorization: Bearer`. `GET /api/campaigns/nearby` i `GET /api/campaigns/{id}` dostępne bez logowania.

*Uzasadnienie:* bezstanowe uwierzytelnianie (NFR03) bez sesji po stronie serwera; nagłówek zamiast
ciasteczka eliminuje CSRF. Ryzyko XSS ograniczone krótką ważnością tokenu i brakiem wstawiania
surowego HTML. Gość może przeglądać oferty (aktor „Gość”).

## D10. Harmonogram zamykania kampanii

`@Scheduled` co 1 min; wygasłe kampanie przetwarzane partiami (`LIMIT 100`,
`FOR UPDATE SKIP LOCKED`), każda partia w osobnej transakcji.

*Uzasadnienie:* krótkie transakcje; `SKIP LOCKED` nie czeka na kampanie zablokowane przez trwające
dołączenia i pozwala bezpiecznie uruchomić więcej niż jedną instancję. Opóźnienie zamknięcia
do 1 min jest akceptowalne.

## D11. Wstrzykiwany `Clock`

Bieżący czas pobierany z wstrzykiwanego `java.time.Clock`, nigdy z `Instant.now()` bez argumentu.

*Uzasadnienie:* testy terminów (dołączanie przed terminem, zamykanie po terminie) z ustalonym
czasem, bez czekania.

## D12. nginx jako reverse proxy

Kontener `frontend` (nginx) serwuje zbudowaną SPA i przekazuje `/api` do kontenera `backend`.
Lokalnie HTTP, produkcyjnie HTTPS.

*Uzasadnienie:* jeden adres dla przeglądarki, więc w tym wdrożeniu nie ma potrzeby konfiguracji
CORS; backend nie jest wystawiony bezpośrednio.

## D13. Pomiary wyłącznie lokalnie

Pomiary do części badawczej wykonywane lokalnie, na sprzęcie opisanym w pracy.

*Uzasadnienie:* powtarzalność i kontrola warunków (brak współdzielonych zasobów chmury,
opóźnień sieci, zmiennej wydajności maszyn wirtualnych).
