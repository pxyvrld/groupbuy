package pl.groupbuy.demo;

import static pl.groupbuy.demo.DemoCampaign.days;
import static pl.groupbuy.demo.DemoCampaign.hours;

import java.util.List;

import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.demo.DemoCampaign.Outcome;

/**
 * Accounts and campaigns of the demo (D43): three accounts to log in with, background accounts
 * that make the participant counts look real, and about thirty campaigns in Kraków districts.
 * Every campaign is created and joined through the domain model, so the counts and states follow
 * the same rules as in normal use.
 */
final class DemoData {

    /** Password of the three demo accounts; listed in the README. */
    static final String PASSWORD = "demo1234";

    static final String ORGANIZER = "ewa";
    static final String PARTICIPANT = "tomasz";
    static final String SECOND_PARTICIPANT = "kasia";

    /**
     * @param demoAccount whether the account has {@link #PASSWORD}; background accounts get a random
     *                    password nobody knows
     */
    record DemoUser(String key, String email, String displayName, boolean demoAccount) {
    }

    static final List<DemoUser> USERS = List.of(
            new DemoUser(ORGANIZER, "organizator@groupbuy.test", "Ewa Kowalska", true),
            new DemoUser(PARTICIPANT, "uczestnik@groupbuy.test", "Tomasz Nowak", true),
            new DemoUser(SECOND_PARTICIPANT, "uczestniczka@groupbuy.test", "Kasia Wiśniewska", true),
            background("anna", "Anna M."),
            background("piotr", "Piotr K."),
            background("magda", "Magdalena W."),
            background("jakub", "Jakub Z."),
            background("ola", "Ola S."),
            background("michal", "Michał D."),
            background("karolina", "Karolina P."),
            background("bartek", "Bartek L."),
            background("zofia", "Zofia R."),
            background("marcin", "Marcin G."),
            background("natalia", "Natalia B."),
            background("pawel", "Paweł C."),
            background("julia", "Julia T."),
            background("krzysztof", "Krzysztof J."),
            background("agnieszka", "Agnieszka F."));

    static final List<DemoCampaign> CAMPAIGNS = List.of(
            // --- Ewa (organizer account): one campaign in each state of the organizer panel ---
            DemoCampaign.of("Miód wielokwiatowy z pasieki pod Myślenicami (słoik 1 kg)", Category.FOOD, ORGANIZER)
                    .description("Miód prosto od pszczelarza, tegoroczne zbiory. Odbiór w bramie kamienicy, "
                            + "płatność przy odbiorze. Słoiki zwrotne mile widziane.")
                    .photo("miod.jpg")
                    .price("45.00", 8, 25).tier(8, "39.00").tier(15, "35.00")
                    .pickup("ul. Józefińska 14, Kraków", 50.0455, 19.9470)
                    .created(days(12)).deadline(days(-2)).pickupAt(2, 16)
                    .joined(PARTICIPANT, SECOND_PARTICIPANT).others(10)
                    .outcome(Outcome.CLOSED).pickedUp(3, SECOND_PARTICIPANT),
            DemoCampaign.of("Jaja z wolnego wybiegu (wytłaczanka 30 szt.)", Category.FOOD, ORGANIZER)
                    .description("Jaja z małego gospodarstwa pod Wieliczką, dostawa raz w tygodniu.")
                    .photo("jajka.jpg")
                    .price("36.00", 6, 20).tier(6, "31.00").tier(12, "28.00")
                    .pickup("ul. Królewska 57, Kraków", 50.0705, 19.9235)
                    .created(days(20)).deadline(days(-10)).pickupAt(2, 18)
                    .joined(PARTICIPANT).others(11)
                    .outcome(Outcome.COMPLETED).pickedUp(9, PARTICIPANT),
            DemoCampaign.of("Olej rzepakowy tłoczony na zimno (butelka 1 l)", Category.FOOD, ORGANIZER)
                    .description("Olej z małej olejarni, tłoczony na zamówienie.")
                    .photo("olej.jpg")
                    .price("32.00", 12, 30).tier(12, "26.00")
                    .pickup("Plac Nowy 1, Kraków", 50.0516, 19.9446)
                    .created(days(14)).deadline(days(-3)).pickupAt(3, 17)
                    .joined(PARTICIPANT, SECOND_PARTICIPANT).others(5)
                    .outcome(Outcome.CANCELLED),
            DemoCampaign.of("Świece sojowe ręcznie robione (3 szt.)", Category.HOME, ORGANIZER)
                    .description("Świece z wosku sojowego w szklanych słoiczkach, zapach do wyboru przy odbiorze.")
                    .photo("swieca.jpg")
                    .price("39.00", 5, 20).tier(5, "34.00").tier(10, "30.00")
                    .pickup("ul. Karmelicka 30, Kraków", 50.0665, 19.9300)
                    .created(hours(5)).deadline(days(9)).pickupAt(2, 18),
            DemoCampaign.of("Kawa ziarnista z krakowskiej palarni (1 kg)", Category.FOOD, ORGANIZER)
                    .description("Mieszanka arabik ze świeżego palenia.")
                    .photo("kawa.jpg")
                    .price("89.00", 6, 20).tier(6, "79.00").tier(12, "72.00")
                    .pickup("ul. Grzegórzecka 21, Kraków", 50.0590, 19.9530)
                    .created(days(4)).deadline(days(4)).pickupAt(2, 17)
                    .joined(SECOND_PARTICIPANT).others(4),
            DemoCampaign.of("Sadzonki ziół i pomidorów na parapet (zestaw 6 szt.)", Category.GARDEN, ORGANIZER)
                    .description("Bazylia, mięta, rozmaryn i pomidorki koktajlowe w doniczkach 9 cm.")
                    .photo("sadzonkipomidor.jpg")
                    .price("30.00", 5, 30).tier(5, "25.00").tier(10, "22.00").tier(15, "19.00")
                    .pickup("ul. Rydla 40, Kraków", 50.0810, 19.8920)
                    .created(days(6)).deadline(days(6)).pickupAt(1, 16)
                    .joined(PARTICIPANT).others(6),

            // --- background organizers, with photos ---
            DemoCampaign.of("Chleb żytni na zakwasie (bochenek 1 kg)", Category.FOOD, "piotr")
                    .description("Pieczony w sobotę rano w piekarni rzemieślniczej.")
                    .photo("chleb.jpg")
                    .price("18.00", 6, 30).tier(6, "15.00").tier(12, "13.00")
                    .pickup("ul. Józefa 12, Kraków", 50.0507, 19.9458)
                    .created(days(3)).deadline(days(2)).pickupAt(1, 9)
                    .joined(PARTICIPANT, SECOND_PARTICIPANT, ORGANIZER).others(7),
            DemoCampaign.of("Jabłka z sadu w Łącku (skrzynka 10 kg)", Category.FOOD, "magda")
                    .description("Odmiany Szampion i Ligol, jabłka deserowe i do przetworów.")
                    .photo("jablka.jpg")
                    .price("45.00", 5, 20).tier(5, "38.00").tier(10, "34.00").tier(15, "30.00")
                    .pickup("Plac Centralny 1, Kraków", 50.0717, 20.0378)
                    .created(days(8)).deadline(days(3)).pickupAt(2, 15)
                    .joined(SECOND_PARTICIPANT, ORGANIZER).others(13),
            DemoCampaign.of("Kask rowerowy miejski (rozmiar M/L)", Category.SPORT, "jakub")
                    .description("Kask z regulacją obwodu i wentylacją, kolor czarny mat.")
                    .photo("kask.jpg")
                    .price("189.00", 5, 15).tier(5, "169.00").tier(10, "149.00")
                    .pickup("al. Jana Pawła II 39, Kraków", 50.0717, 20.0050)
                    .created(days(5)).deadline(days(8)).pickupAt(3, 18)
                    .others(2),
            DemoCampaign.of("Krem nawilżający i serum (zestaw)", Category.BEAUTY, "karolina")
                    .description("Zestaw do pielęgnacji twarzy: krem 50 ml i serum 30 ml.")
                    .photo("kosmetyki.jpg")
                    .price("120.00", 4, 15).tier(4, "99.00").tier(8, "89.00")
                    .pickup("ul. Barska 12, Kraków", 50.0505, 19.9260)
                    .created(days(6)).deadline(days(5)).pickupAt(2, 17)
                    .joined(SECOND_PARTICIPANT).others(4),
            DemoCampaign.of("Mydło naturalne z oliwą (4 kostki)", Category.BEAUTY, "zofia")
                    .description("Mydło robione metodą na zimno, bez dodatku barwników.")
                    .photo("mydlo.jpg")
                    .price("48.00", 8, 20).tier(8, "40.00")
                    .pickup("ul. Opolska 12, Kraków", 50.0895, 19.9300)
                    .created(hours(10)).deadline(days(10)).pickupAt(2, 18)
                    .others(2),
            DemoCampaign.of("Powerbank 20 000 mAh z USB-C", Category.ELECTRONICS, "michal")
                    .description("Ładowanie 20 W, dwa porty, wyświetlacz poziomu naładowania.")
                    .photo("powerbank.jpg")
                    .price("139.00", 8, 25).tier(8, "119.00").tier(15, "105.00")
                    .pickup("ul. Dobrego Pasterza 100, Kraków", 50.0905, 19.9740)
                    .created(days(7)).deadline(hours(6)).pickupAt(2, 18)
                    .joined(PARTICIPANT).others(3),
            DemoCampaign.of("Ziemia uniwersalna do kwiatów (worek 50 l)", Category.GARDEN, "natalia")
                    .description("Podłoże do roślin doniczkowych i balkonowych, odbiór z garażu.")
                    .photo("ziemia.jpg")
                    .price("29.00", 6, 30).tier(6, "24.00").tier(12, "21.00")
                    .pickup("ul. Kobierzyńska 98, Kraków", 50.0300, 19.9150)
                    .created(days(9)).deadline(days(7)).pickupAt(1, 10)
                    .others(8),
            DemoCampaign.of("Paczka książek dla dzieci po angielsku (10 szt.)", Category.OTHER, "pawel")
                    .description("Klasyka literatury dziecięcej i młodzieżowej w twardej oprawie.")
                    .photo("ksiazki.jpg")
                    .price("160.00", 4, 12).tier(4, "140.00").tier(8, "125.00")
                    .pickup("ul. Królowej Jadwigi 50, Kraków", 50.0560, 19.8990)
                    .created(days(2)).deadline(days(6)).pickupAt(2, 17)
                    .others(2),

            // --- background organizers, without photos ---
            DemoCampaign.of("Oscypki od bacy (5 szt.)", Category.FOOD, "julia")
                    .description("Wędzone oscypki z owczego mleka, przywożone w piątek.")
                    .price("60.00", 10, 25).tier(10, "50.00")
                    .pickup("ul. Bieżanowska 180, Kraków", 50.0200, 20.0170)
                    .created(days(4)).deadline(days(5)).pickupAt(1, 17)
                    .others(6),
            DemoCampaign.of("Ręczniki bawełniane (komplet 4 szt.)", Category.HOME, "krzysztof")
                    .description("Gruba bawełna 500 g/m², dwa duże i dwa małe ręczniki.")
                    .price("110.00", 5, 20).tier(5, "95.00").tier(10, "85.00")
                    .pickup("ul. Witosa 5, Kraków", 50.0115, 19.9550)
                    .created(hours(3)).deadline(days(8)).pickupAt(2, 18)
                    .others(5),
            DemoCampaign.of("Cebulki tulipanów (50 szt.)", Category.GARDEN, "agnieszka")
                    .description("Mieszanka kolorów, do posadzenia w doniczkach lub w ogrodzie.")
                    .price("55.00", 10, 30).tier(10, "45.00")
                    .pickup("ul. Wielicka 30, Kraków", 50.0390, 19.9640)
                    .created(days(5)).deadline(days(4)).pickupAt(2, 16)
                    .others(6),
            DemoCampaign.of("Mata do jogi 6 mm", Category.SPORT, "anna")
                    .description("Antypoślizgowa mata z paskiem do noszenia.")
                    .price("99.00", 5, 20).tier(5, "85.00").tier(10, "75.00")
                    .pickup("ul. Stachiewicza 20, Kraków", 50.0900, 19.9100)
                    .created(days(6)).deadline(days(9)).pickupAt(2, 19)
                    .joined(SECOND_PARTICIPANT).others(5),
            DemoCampaign.of("Żarówki LED E27 (10 szt.)", Category.ELECTRONICS, "bartek")
                    .description("Barwa ciepła 2700 K, odpowiednik 60 W.")
                    .price("79.00", 8, 30).tier(8, "65.00").tier(14, "55.00")
                    .pickup("os. Kazimierzowskie 20, Kraków", 50.0860, 20.0270)
                    .created(days(10)).deadline(days(5)).pickupAt(2, 18)
                    .others(11),
            DemoCampaign.of("Kiszona kapusta z beczki (5 kg)", Category.FOOD, "marcin")
                    .description("Kapusta kiszona tradycyjnie, z marchewką. Własne pojemniki mile widziane.")
                    .price("40.00", 6, 20).tier(6, "34.00")
                    .pickup("Rynek Podgórski 1, Kraków", 50.0427, 19.9505)
                    .created(days(7)).deadline(days(3)).pickupAt(1, 12)
                    .others(9),
            DemoCampaign.of("Szampon w kostce (zestaw 3 szt.)", Category.BEAUTY, "ola")
                    .description("Szampony bez plastikowych opakowań, do włosów normalnych i suchych.")
                    .price("54.00", 6, 20).tier(6, "45.00")
                    .pickup("ul. Mazowiecka 25, Kraków", 50.0760, 19.9260)
                    .created(hours(20)).deadline(days(7)).pickupAt(2, 18)
                    .others(1),
            DemoCampaign.of("Pierogi ruskie domowe (1 kg)", Category.FOOD, "piotr")
                    .description("Lepione ręcznie, mrożone. Odbiór w torbie termicznej zalecany.")
                    .price("35.00", 8, 25).tier(8, "30.00").tier(16, "27.00")
                    .pickup("ul. Starowiślna 30, Kraków", 50.0575, 19.9440)
                    .created(days(3)).deadline(days(5)).pickupAt(1, 17)
                    .others(12),
            DemoCampaign.of("Pościel lniana 160×200", Category.HOME, "julia")
                    .description("Komplet: poszwa i dwie poszewki, len prany, kolor naturalny.")
                    .price("250.00", 4, 12).tier(4, "219.00").tier(8, "199.00")
                    .pickup("os. Oświecenia 20, Kraków", 50.0960, 20.0130)
                    .created(days(5)).deadline(days(11)).pickupAt(3, 18)
                    .others(5),
            DemoCampaign.of("Ładowarka USB-C 65 W", Category.ELECTRONICS, "michal")
                    .description("Ładowarka GaN z dwoma portami USB-C, do laptopa i telefonu.")
                    .price("119.00", 8, 25).tier(8, "99.00")
                    .pickup("ul. Zakopiańska 62, Kraków", 50.0240, 19.9340)
                    .created(hours(2)).deadline(days(10)).pickupAt(2, 18),
            DemoCampaign.of("Nawóz do roślin balkonowych (2 l)", Category.GARDEN, "natalia")
                    .description("Płynny nawóz mineralny, wystarcza na cały sezon.")
                    .price("35.00", 10, 30).tier(10, "29.00").tier(15, "26.00")
                    .pickup("ul. Lipowa 4, Kraków", 50.0480, 19.9610)
                    .created(days(6)).deadline(days(3)).pickupAt(2, 17)
                    .others(9),
            DemoCampaign.of("Gry planszowe: zamówienie hurtowe", Category.OTHER, "pawel")
                    .description("Wspólne zamówienie z hurtowni; lista tytułów w opisie przy odbiorze.")
                    .price("150.00", 5, 15).tier(5, "130.00").tier(10, "115.00")
                    .pickup("ul. Szewska 20, Kraków", 50.0617, 19.9345)
                    .created(days(4)).deadline(days(6)).pickupAt(2, 18)
                    .joined(PARTICIPANT).others(6),
            DemoCampaign.of("Hantle regulowane 2×10 kg", Category.SPORT, "krzysztof")
                    .description("Zestaw z obciążeniami żeliwnymi i gryfami z zakręcanymi zaciskami.")
                    .price("220.00", 5, 15).tier(5, "195.00")
                    .pickup("os. Teatralne 10, Kraków", 50.0790, 20.0320)
                    .created(days(2)).deadline(days(12)).pickupAt(3, 18)
                    .others(2),
            DemoCampaign.of("Herbata zielona liściasta (500 g)", Category.FOOD, "zofia")
                    .description("Sencha z bezpośredniego importu, pakowana w torby strunowe.")
                    .price("65.00", 8, 30).tier(8, "55.00").tier(14, "49.00")
                    .pickup("ul. Królowej Jadwigi 220, Kraków", 50.0620, 19.8750)
                    .created(days(3)).deadline(days(9)).pickupAt(2, 17)
                    .others(4),
            DemoCampaign.of("Karma sucha dla kota (worek 10 kg)", Category.OTHER, "agnieszka")
                    .description("Karma dla dorosłych kotów, z drobiem. Odbiór z samochodu pod blokiem.")
                    .price("175.00", 6, 20).tier(6, "155.00").tier(12, "140.00")
                    .pickup("ul. Wielicka 250, Kraków", 50.0225, 19.9980)
                    .created(days(8)).deadline(days(4)).pickupAt(2, 18)
                    .others(8),
            DemoCampaign.of("Kosz wiklinowy na pranie", Category.HOME, "anna")
                    .description("Kosz z pokrywą i bawełnianym wkładem, wysokość 55 cm.")
                    .price("85.00", 5, 15).tier(5, "72.00")
                    .pickup("ul. Lublańska 10, Kraków", 50.0790, 19.9640)
                    .created(days(3)).deadline(days(11)).pickupAt(2, 17));

    private DemoData() {
    }

    private static DemoUser background(String key, String displayName) {
        return new DemoUser(key, "sasiad." + key + "@groupbuy.test", displayName, false);
    }
}
