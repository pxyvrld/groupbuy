# Przypadki użycia

## Lista

| ID | Nazwa | Aktor | Wymagania |
|---|---|---|---|
| UC01 | Zarejestruj konto | Gość | FR01 |
| UC02 | Zaloguj się | Gość | FR02 |
| UC03 | Ustal lokalizację | Użytkownik (abstrakcyjny) | FR03 |
| UC04 | Wyszukaj kampanie w promieniu | Użytkownik (abstrakcyjny) | FR04, FR06 |
| UC05 | Filtruj i sortuj kampanie | Użytkownik (abstrakcyjny) | FR05 |
| UC06 | Wyświetl szczegóły kampanii | Użytkownik (abstrakcyjny) | FR07, FR10 |
| UC07 | Dołącz do kampanii | Użytkownik zarejestrowany | FR08, FR10, FR11 |
| UC08 | Zrezygnuj z udziału | Uczestnik | FR09 |
| UC09 | Przeglądaj moje kampanie | Użytkownik zarejestrowany | FR16, FR17 |
| UC10 | Utwórz kampanię | Użytkownik zarejestrowany | FR12 |
| UC11 | Wskaż punkt odbioru na mapie | Użytkownik zarejestrowany | FR12 |
| UC12 | Edytuj kampanię | Organizator | FR13 |
| UC13 | Anuluj kampanię | Organizator | FR13 |
| UC14 | Przeglądaj uczestników kampanii | Organizator | FR15 |
| UC15 | Oznacz odbiór | Organizator | FR15 |
| UC16 | Zamknij kampanie po terminie | Czas | FR14 |
| UC17 | Zakończ kampanię | Organizator | FR15 |

Relacje: UC04 `<<include>>` UC03, UC10 i UC12 `<<include>>` UC11,
UC05 `<<extend>>` UC04 (punkt rozszerzenia: filtrowanie wyników),
UC07 `<<extend>>` UC06 (punkt rozszerzenia: akcje uczestnika).
Aktor abstrakcyjny **Użytkownik** {abstract} jest powiązany z UC04 i UC06 (i przez `<<include>>`/`<<extend>>`
z UC03 i UC05). Dziedziczą po nim **Gość** (UC01, UC02) i **Użytkownik zarejestrowany**;
po Użytkowniku zarejestrowanym dziedziczą **Uczestnik** i **Organizator**. UC07, UC09 i UC10
są powiązane z Użytkownikiem zarejestrowanym (UC11 przez `<<include>>`): uczestnikiem kampanii
zostaje się dopiero po dołączeniu, a organizatorem dopiero po utworzeniu kampanii. UC08 jest
powiązany z Uczestnikiem, bo dotyczy już istniejącego udziału. Gość i Użytkownik
zarejestrowany są rozłączni: zalogowany użytkownik nie rejestruje się ani nie loguje ponownie.
UC16 wyzwala aktor Czas (upływ terminu kampanii).

## Scenariusze kluczowych przypadków

### UC04: Wyszukaj kampanie w promieniu

- **Warunek początkowy:** brak (dostępne dla gościa i użytkownika zarejestrowanego).
- **Scenariusz główny:**
  1. Użytkownik otwiera stronę główną.
  2. System ustala lokalizację (UC03): używa zapamiętanej w przeglądarce, a jeśli jej brak,
     prosi o nową; użytkownik zgadza się na geolokalizację albo klika na mapie.
  3. Użytkownik ustawia promień (domyślnie 5 km).
  4. System zwraca kampanie z punktem odbioru w promieniu, posortowane według odległości.
  5. System pokazuje kampanie jako pinezki na mapie i karty na liście z odległością.
- **Scenariusze alternatywne:**
  - 2a. Brak zapamiętanej lokalizacji i brak zgody na geolokalizację: system centruje mapę
    na domyślnym mieście i prosi o kliknięcie.
  - 4a. Brak wyników: system informuje o braku wyników; jeśli promień jest mniejszy niż 50 km
    (maksimum, D27), proponuje jego zwiększenie.

### UC05: Filtruj i sortuj kampanie

- **Warunek początkowy:** wykonano UC04.
- **Scenariusz główny:**
  1. Użytkownik wpisuje frazę z tytułu i/lub wybiera kategorię.
  2. Użytkownik wybiera sortowanie: odległość (domyślnie), termin lub najnowsze.
  3. System powtarza wyszukiwanie w promieniu z filtrami i pokazuje wyniki.

### UC07: Dołącz do kampanii

- **Warunek początkowy:** użytkownik zalogowany, kampania w stanie OPEN lub THRESHOLD_REACHED, przed terminem.
- **Scenariusz główny:**
  1. Użytkownik zarejestrowany w szczegółach kampanii klika „Dołącz”.
  2. System blokuje kampanię na czas transakcji i sprawdza: status, termin, wolne miejsca,
     brak aktywnego udziału.
  3. System zapisuje nowe uczestnictwo albo reaktywuje wcześniej anulowane, zwiększa liczbę
     uczestników i przelicza aktualną cenę według progów.
  4. Jeśli osiągnięto minimalną liczbę uczestników, system zmienia status na THRESHOLD_REACHED.
  5. System pokazuje potwierdzenie, nową liczbę uczestników i aktualną cenę.
- **Scenariusze alternatywne:**
  - 2a. Brak miejsc: komunikat „Brak wolnych miejsc” (HTTP 409).
  - 2b. Użytkownik ma już aktywne uczestnictwo: komunikat (HTTP 409).
  - 2c. Kampania zamknięta lub po terminie: komunikat (HTTP 409).

### UC08: Zrezygnuj z udziału

- **Warunek początkowy:** aktywne uczestnictwo; kampania w stanie OPEN lub THRESHOLD_REACHED, przed terminem.
- **Scenariusz główny:**
  1. Uczestnik klika „Zrezygnuj”.
  2. System blokuje kampanię, oznacza uczestnictwo jako anulowane, zmniejsza liczbę uczestników
     i w razie spadku poniżej minimum przywraca status OPEN.
- **Scenariusze alternatywne:**
  - 2a. Kampania po terminie lub zamknięta: komunikat (HTTP 409).

### UC10: Utwórz kampanię

- **Warunek początkowy:** użytkownik zalogowany.
- **Scenariusz główny:**
  1. Użytkownik zarejestrowany wybiera „Utwórz kampanię”.
  2. Podaje dane produktu (nazwa, opis, kategoria) i opcjonalnie wybiera zdjęcie z urządzenia;
     system od razu je wysyła, usuwa z niego metadane (D40) i pokazuje podgląd.
  3. Definiuje progi cenowe, minimalną liczbę uczestników i limit miejsc.
  4. Wskazuje punkt odbioru na mapie i podaje adres (UC11).
  5. Ustala termin zbiórki i termin odbioru.
  6. System waliduje dane i zapisuje kampanię w stanie OPEN.
- **Scenariusze alternatywne:**
  - 2a. Plik nie jest zdjęciem JPEG, PNG ani WebP albo ma ponad 5 MB: komunikat, użytkownik
    zarejestrowany wybiera inny plik albo tworzy kampanię bez zdjęcia.
  - 6a. Błędy walidacji (np. progi nierosnące wg liczby uczestników, termin w przeszłości):
    system wskazuje pola do poprawy, użytkownik zarejestrowany wraca do edycji formularza.

### UC12: Edytuj kampanię

- **Warunek początkowy:** użytkownik jest autorem kampanii, kampania nie ma aktywnych uczestnictw.
- **Scenariusz główny:** jak UC10, kroki 2–6, na danych istniejącej kampanii.
- **Scenariusze alternatywne:**
  - Kampania ma aktywne uczestnictwa albo w międzyczasie ktoś dołączył: komunikat (HTTP 409).

### UC15: Oznacz odbiór

- **Warunek początkowy:** organizator kampanii w stanie CLOSED.
- **Scenariusz główny:** organizator na liście uczestników (UC14) oznacza uczestnictwo jako odebrane.

### UC17: Zakończ kampanię

- **Warunek początkowy:** organizator kampanii w stanie CLOSED.
- **Scenariusz główny:**
  1. Organizator wybiera „Zakończ kampanię”.
  2. System zmienia status na COMPLETED. Odbiór przez wszystkich uczestników nie jest wymagany.
