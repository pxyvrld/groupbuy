# Wyniki pomiarów wyszukiwania w promieniu

Czas jednego zapytania w milisekundach: mediana i p95 (metoda najbliższej rangi), średnia liczba zwróconych kampanii. Plan badań: `docs/benchmark.md`.

## Scenariusz S1 „Polska”

| Liczba kampanii | Promień [km] | M1 mediana | M1 p95 | M2 mediana | M2 p95 | M3 mediana | M3 p95 | Śr. liczba wyników |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 tys. | 1 | 2,76 | 2,90 | 1,86 | 1,94 | 0,64 | 0,87 | 0,0 |
| 1 tys. | 5 | 2,75 | 2,88 | 1,86 | 1,95 | 0,64 | 0,79 | 0,2 |
| 1 tys. | 20 | 2,90 | 3,42 | 1,84 | 2,01 | 0,60 | 0,71 | 2,8 |
| 1 tys. | 50 | 2,89 | 3,23 | 1,87 | 1,99 | 0,63 | 0,69 | 17,0 |
| 10 tys. | 1 | 23,8 | 26,1 | 13,7 | 18,1 | 0,68 | 0,79 | 0,0 |
| 10 tys. | 5 | 23,2 | 25,7 | 13,7 | 14,4 | 0,72 | 0,80 | 1,8 |
| 10 tys. | 20 | 23,8 | 25,8 | 13,7 | 14,2 | 0,87 | 0,99 | 27,6 |
| 10 tys. | 50 | 22,7 | 24,6 | 14,0 | 14,4 | 1,58 | 1,77 | 163,7 |
| 100 tys. | 1 | 214 | 232 | 57,7 | 58,9 | 0,72 | 0,80 | 0,8 |
| 100 tys. | 5 | 214 | 224 | 57,9 | 59,9 | 0,82 | 0,90 | 17,6 |
| 100 tys. | 20 | 221 | 235 | 58,3 | 59,7 | 2,20 | 2,42 | 275,8 |
| 100 tys. | 50 | 214 | 226 | 59,5 | 63,9 | 11,6 | 12,1 | 1 630,4 |
| 1 mln | 1 | 2 304 | 2 441* | 505 | 638 | 0,85 | 0,95 | 7,7 |
| 1 mln | 5 | 2 287 | 2 420* | 461 | 571 | 2,31 | 2,76 | 176,1 |
| 1 mln | 20 | 2 284 | 2 427* | 463 | 543 | 21,2 | 22,7 | 2 758,7 |
| 1 mln | 50 | 2 309 | 2 451* | 481 | 583 | 77,1 | 132 | 16 345,6 |

Różnice M1 (kula) względem M3 (elipsoida), scenariusz S1: kampanie tylko w wyniku M1 i tylko w wyniku M3. Suma obejmuje wszystkie pomiary kombinacji (100, a dla 1 mln 20), więc sum nie należy porównywać między rozmiarami; do porównań służą średnia na zapytanie i odsetek, czyli suma różnic podzielona przez sumę liczby wyników M3 dla tych samych zapytań.

| Liczba kampanii | Promień [km] | Pomiary | Tylko M1: suma | Tylko M1: na zapytanie | Tylko M1: % wyników | Tylko M3: suma | Tylko M3: na zapytanie | Tylko M3: % wyników |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 tys. | 1 | 100 | 0 | 0,00 | – | 0 | 0,00 | – |
| 1 tys. | 5 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 1 tys. | 20 | 100 | 2 | 0,02 | 0,725% | 0 | 0,00 | 0,000% |
| 1 tys. | 50 | 100 | 8 | 0,08 | 0,469% | 0 | 0,00 | 0,000% |
| 10 tys. | 1 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 10 tys. | 5 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 10 tys. | 20 | 100 | 10 | 0,10 | 0,363% | 0 | 0,00 | 0,000% |
| 10 tys. | 50 | 100 | 67 | 0,67 | 0,409% | 0 | 0,00 | 0,000% |
| 100 tys. | 1 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 100 tys. | 5 | 100 | 6 | 0,06 | 0,340% | 0 | 0,00 | 0,000% |
| 100 tys. | 20 | 100 | 95 | 0,95 | 0,344% | 0 | 0,00 | 0,000% |
| 100 tys. | 50 | 100 | 597 | 5,97 | 0,366% | 0 | 0,00 | 0,000% |
| 1 mln | 1 | 20 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 1 mln | 5 | 20 | 12 | 0,60 | 0,338% | 0 | 0,00 | 0,000% |
| 1 mln | 20 | 20 | 186 | 9,30 | 0,335% | 0 | 0,00 | 0,000% |
| 1 mln | 50 | 20 | 1 181 | 59,05 | 0,364% | 0 | 0,00 | 0,000% |

## Scenariusz S2 „Kraków”

| Liczba kampanii | Promień [km] | M1 mediana | M1 p95 | M2 mediana | M2 p95 | M3 mediana | M3 p95 | Śr. liczba wyników |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 tys. | 1 | 2,66 | 2,84 | 1,73 | 1,82 | 0,58 | 0,68 | 3,7 |
| 1 tys. | 5 | 2,71 | 2,83 | 1,90 | 2,03 | 0,94 | 1,08 | 74,2 |
| 1 tys. | 20 | 2,85 | 3,18 | 2,89 | 3,29 | 3,12 | 3,55 | 689,0 |
| 1 tys. | 50 | 2,90 | 3,24 | 3,35 | 3,78 | 3,37 | 3,69 | 1 000,0 |
| 10 tys. | 1 | 22,5 | 24,7 | 12,2 | 12,6 | 0,89 | 1,00 | 34,4 |
| 10 tys. | 5 | 22,6 | 24,7 | 13,5 | 14,1 | 4,45 | 4,84 | 748,1 |
| 10 tys. | 20 | 23,7 | 25,5 | 23,2 | 27,2 | 24,4 | 28,9 | 6 931,6 |
| 10 tys. | 50 | 24,6 | 25,5 | 26,8 | 28,4 | 27,1 | 28,9 | 10 000,0 |
| 100 tys. | 1 | 215 | 235 | 52,9 | 54,7 | 2,61 | 2,82 | 335,5 |
| 100 tys. | 5 | 214 | 226 | 61,4 | 63,5 | 29,5 | 31,8 | 7 437,0 |
| 100 tys. | 20 | 231 | 257 | 139 | 175 | 139 | 174 | 69 323,0 |
| 100 tys. | 50 | 236 | 258 | 175 | 182 | 177 | 198 | 100 000,0 |
| 1 mln | 1 | 2 277 | 2 484* | 409 | 504 | 23,5 | 25,5 | 3 347,9 |
| 1 mln | 5 | 2 346 | 2 451* | 515 | 612 | 455 | 523 | 74 241,2 |
| 1 mln | 20 | 2 590 | 2 793* | 1 363 | 1 678 | 1 438 | 1 779 | 692 361,3 |
| 1 mln | 50 | 2 715 | 2 825* | 1 679 | 1 922 | 1 722 | 1 908 | 1 000 000,0 |

Różnice M1 (kula) względem M3 (elipsoida), scenariusz S2: kampanie tylko w wyniku M1 i tylko w wyniku M3. Suma obejmuje wszystkie pomiary kombinacji (100, a dla 1 mln 20), więc sum nie należy porównywać między rozmiarami; do porównań służą średnia na zapytanie i odsetek, czyli suma różnic podzielona przez sumę liczby wyników M3 dla tych samych zapytań.

| Liczba kampanii | Promień [km] | Pomiary | Tylko M1: suma | Tylko M1: na zapytanie | Tylko M1: % wyników | Tylko M3: suma | Tylko M3: na zapytanie | Tylko M3: % wyników |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 tys. | 1 | 100 | 1 | 0,01 | 0,270% | 0 | 0,00 | 0,000% |
| 1 tys. | 5 | 100 | 22 | 0,22 | 0,297% | 0 | 0,00 | 0,000% |
| 1 tys. | 20 | 100 | 158 | 1,58 | 0,229% | 0 | 0,00 | 0,000% |
| 1 tys. | 50 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 10 tys. | 1 | 100 | 12 | 0,12 | 0,349% | 0 | 0,00 | 0,000% |
| 10 tys. | 5 | 100 | 233 | 2,33 | 0,311% | 0 | 0,00 | 0,000% |
| 10 tys. | 20 | 100 | 1 413 | 14,13 | 0,204% | 0 | 0,00 | 0,000% |
| 10 tys. | 50 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 100 tys. | 1 | 100 | 113 | 1,13 | 0,337% | 0 | 0,00 | 0,000% |
| 100 tys. | 5 | 100 | 2 357 | 23,57 | 0,317% | 0 | 0,00 | 0,000% |
| 100 tys. | 20 | 100 | 14 056 | 140,56 | 0,203% | 0 | 0,00 | 0,000% |
| 100 tys. | 50 | 100 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |
| 1 mln | 1 | 20 | 208 | 10,40 | 0,313% | 0 | 0,00 | 0,000% |
| 1 mln | 5 | 20 | 4 501 | 225,05 | 0,304% | 0 | 0,00 | 0,000% |
| 1 mln | 20 | 20 | 29 441 | 1 472,05 | 0,216% | 0 | 0,00 | 0,000% |
| 1 mln | 50 | 20 | 0 | 0,00 | 0,000% | 0 | 0,00 | 0,000% |

Liczba pomiarów w kombinacji: 20, 100. * p95 z mniej niż 100 pomiarów (dla M1 przy 1 mln: 20 pomiarów, 19. wartość).

## Dokładność odległości (NFR02)

Haversine (kula, R = 6371,0088 km) względem `ST_Distance` na elipsoidzie WGS 84.

| Pary | Średni błąd względny | Maks. błąd względny | Maks. błąd bezwzględny | Pary z różną decyzją przy 1/5/20 km |
|---:|---:|---:|---:|---:|
| 1000 | 0,188% | 0,335% | 61,9 m | 0 |

**Kierunek błędu.** Haversine daje odległość mniejszą niż elipsoida w 1000 z 1000 par, większą w 0. Błąd zależy od azymutu: średnio 0,067% dla kierunku północ–południe (±15°) i 0,314% dla kierunku wschód–zachód; najmniejszy błąd w próbie to 0,0147%. Na szerokościach 49–55° oba główne promienie krzywizny elipsoidy WGS 84 są większe od promienia kuli R = 6371,0088 km (południkowy ok. 6372–6378 km, w pierwszym wertykale ok. 6390–6393 km), więc model kuli zaniża odległość w każdym kierunku: najmniej wzdłuż południka, najbardziej wzdłuż równoleżnika. Skutek w pomiarach: M1 nigdy nie pomija kampanii zwróconej przez M3 (tylko M3 = 0 we wszystkich kombinacjach), a dołącza kampanie leżące tuż za granicą promienia (tylko M1 > 0). Ich udział, od 0,20% do 0,41% wyniku M3 w kombinacjach z co najmniej 50 takimi kampaniami, odpowiada w przybliżeniu dwukrotności błędu względnego, bo liczba kampanii w kole rośnie z kwadratem promienia; w S2 przy 20 km jest mniejszy, bo część pierścienia przy granicy promienia wychodzi poza obszar danych. W S2 przy 50 km różnic nie ma, bo każde zapytanie obejmuje całą tabelę.

