# Wymagania: platforma lokalnych zakupów grupowych

## 1. Opis problemu

Zakupy grupowe obniżają cenę jednostkową, gdy więcej osób kupuje ten sam produkt. Przy małych
zamówieniach koszt wysyłki często zjada uzyskaną zniżkę. Platforma łączy zakupy grupowe z
**odbiorem osobistym w punkcie lokalnym**, dzięki czemu wysyłka znika, a użytkownik szuka ofert
w zadanym promieniu od siebie.

## 2. Aktorzy

| Aktor | Opis |
|---|---|
| Użytkownik (abstrakcyjny) | Każdy użytkownik platformy: przegląda kampanie na mapie i liście, szuka w promieniu, ogląda szczegóły. Uogólnienie Gościa i Użytkownika zalogowanego. |
| Gość | Niezalogowany użytkownik. Może się zarejestrować i zalogować. |
| Użytkownik zarejestrowany | Użytkownik z kontem, zalogowany. Dołącza do kampanii, może utworzyć własną i przegląda listę swoich kampanii; może występować jako uczestnik i jako organizator. |
| Uczestnik | Użytkownik zarejestrowany, który ma udział w kampanii i może z niego zrezygnować. |
| Organizator | Użytkownik, który utworzył kampanię. Zarządza nią i oznacza odbiór. |
| System (harmonogram) | Proces cykliczny, który zmienia statusy kampanii po upływie terminu. |

Uwaga projektowa: w systemie jest jedna rola `USER`. Organizatorem jest autor danej kampanii,
uczestnikiem każdy, kto do niej dołączył.

## 3. Wymagania funkcjonalne

| ID | Wymaganie |
|---|---|
| FR01 | System umożliwia rejestrację konta (e-mail, nazwa wyświetlana, hasło). |
| FR02 | System umożliwia logowanie i wylogowanie. |
| FR03 | Użytkownik może ustalić swoją lokalizację: z przeglądarki (Geolocation API) lub przez kliknięcie na mapie. Ostatnio wybraną lokalizację zapamiętuje przeglądarka (`localStorage`); serwer jej nie przechowuje. |
| FR04 | System wyszukuje kampanie, których punkt odbioru leży w promieniu R km od lokalizacji użytkownika; R jest dowolną wartością z zakresu 0,5–50 km (domyślnie 5 km). |
| FR05 | Użytkownik ustawia promień szybkimi przyciskami 1, 5 i 20 km albo suwakiem (0,5–50 km, krok 0,5 km). Wyniki można zawęzić frazą w tytule i kategorią oraz sortować według odległości (domyślnie), terminu lub daty utworzenia (najnowsze). |
| FR06 | Kampanie są prezentowane jednocześnie na mapie i na liście, z odległością w km. |
| FR07 | Szczegóły kampanii zawierają: opis, progi cenowe, aktualną cenę, liczbę uczestników, limit miejsc, punkt i termin odbioru. |
| FR08 | Zalogowany użytkownik może dołączyć do otwartej kampanii przed terminem, jeśli są wolne miejsca. Udział dotyczy jednej sztuki towaru. |
| FR09 | Uczestnik może zrezygnować z udziału, gdy kampania jest w stanie OPEN lub THRESHOLD_REACHED i nie minął termin. Ponowne dołączenie przywraca wcześniejsze uczestnictwo. |
| FR10 | Aktualna cena jednostkowa jest wyznaczana według progów cenowych na podstawie liczby uczestników. |
| FR11 | Kampania ma limit miejsc. Liczba aktywnych uczestników nigdy nie przekracza limitu, także przy jednoczesnych zgłoszeniach. |
| FR12 | Zalogowany użytkownik może utworzyć kampanię, wskazując punkt odbioru na mapie oraz progi cenowe. Opcjonalnie może dodać zdjęcie. |
| FR13 | Organizator może edytować kampanię, dopóki nie ma aktywnych uczestnictw, i anulować ją przed realizacją. |
| FR14 | System automatycznie zamyka kampanię po terminie: przechodzi ona do oczekiwania na odbiór (CLOSED), gdy osiągnięto minimalną liczbę uczestników, w przeciwnym razie zostaje anulowana. |
| FR15 | Organizator widzi listę uczestników, oznacza odbiór towaru przez poszczególnych uczestników i ręcznie kończy (realizuje) zamkniętą kampanię; zakończenie nie wymaga odbioru przez wszystkich. |
| FR16 | Uczestnik widzi listę kampanii, do których dołączył, oraz sumę oszczędności. |
| FR17 | Organizator widzi listę swoich kampanii ze statusami. |

## 4. Wymagania niefunkcjonalne

| ID | Wymaganie |
|---|---|
| NFR01 | Wydajność: wyszukiwanie w promieniu do 20 km przy 100 tys. kampanii trwa poniżej 200 ms (mediana, po stronie serwera). |
| NFR02 | Dokładność: błąd wyznaczonej odległości poniżej 1% dla promieni do 50 km. |
| NFR03 | Bezpieczeństwo: hasła hashowane (BCrypt), uwierzytelnianie bezstanowe (JWT), autoryzacja operacji organizatora. |
| NFR04 | Użyteczność: interfejs responsywny (telefon i komputer), w języku polskim. |
| NFR05 | Przenośność: całość uruchamiana jednym poleceniem `docker compose up`. |
| NFR06 | Jakość: testy automatyczne dla logiki biznesowej i wyszukiwania przestrzennego. |
| NFR07 | Zgodność: dane przestrzenne w układzie WGS 84 (SRID 4326), mapa na danych OpenStreetMap z atrybucją. |
| NFR08 | Przejrzystość: platforma nie obsługuje płatności; płatność następuje przy odbiorze (gotówka lub BLIK, D26). Interfejs pokazuje informację „Płatność przy odbiorze” na karcie kampanii i w szczegółach kampanii. |
| NFR09 | Ochrona bazy: serwer odrzuca wyszukiwanie z promieniem spoza zakresu 0,5–50 km (400, Problem Details), więc pojedyncze zapytanie nie obejmuje bardzo dużego obszaru i nie zwraca znacznej części tabeli kampanii (D27). |

## 5. Słownik pojęć

| Pojęcie | Znaczenie |
|---|---|
| Kampania | Oferta wspólnego zakupu produktu z terminem, limitem miejsc, progami cen i punktem odbioru. |
| Próg cenowy | Para (minimalna liczba uczestników, cena jednostkowa). |
| Minimalna liczba uczestników | Liczba potrzebna do realizacji kampanii. |
| Punkt odbioru | Miejsce (współrzędne + adres), w którym uczestnicy odbierają towar. |
| Promień wyszukiwania | Odległość w km od lokalizacji użytkownika, w której szukane są kampanie; od 0,5 do 50 km. |
| Uczestnictwo | Zgłoszenie użytkownika do kampanii na jedną sztukę towaru (aktywne, anulowane, odebrane). |
| Liczba uczestników | Liczba uczestnictw aktywnych i odebranych w kampanii; od niej zależy cena bieżąca. |
| Cena bieżąca | Cena jednostkowa wynikająca z progów i liczby uczestników; wyliczana, nieprzechowywana. |
