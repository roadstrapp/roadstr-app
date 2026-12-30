package app.roadstr.core.discovery.lexicon

/**
 * The building blocks of [LexiconRequests] for the twenty languages with a core vocabulary, plus the
 * kinds of place those vocabularies did not list. Written without a native-speaker review: see
 * `docs/world-discovery/LOCALIZATION_REVIEW.md`.
 */
internal object LexiconRequestsCore {
    /** One block per language: a line with its code in brackets, then the lines of the vocabulary format. */
    private const val TEXT = """
[bg]
command: намери, намери ми, търси, покажи, покажи ми, заведи ме до, заведи ме в, закарай ме до, навигирай до, маршрут до, как да стигна до, къде е, къде са, къде има, къде мога да намеря, къде мога, има ли, търся
stop: добави спирка, добави спирка на, спри на, спри за, спирка
arrival: когато пристигна, когато пристигнем, когато стигна, като стигна, при пристигане, при пристигането ми, докато стигна
before_arrival: преди да пристигна, преди да стигна, преди дестинацията
open_now: още отворено, още отворена, още отворен, все още отворено, все още отворена, все още отворен, да е отворено, да е отворена, отворени, не е затворено, не е затворена, работи, работят, затваря след
open_arrival: преди да затвори, преди затваряне
day TODAY: днес
day TONIGHT: довечера, тази вечер, тази нощ
day TOMORROW: утре
day LATE: до късно, късно
weekday MONDAY: понеделник
weekday TUESDAY: вторник
weekday WEDNESDAY: сряда
weekday THURSDAY: четвъртък
weekday FRIDAY: петък
weekday SATURDAY: събота
weekday SUNDAY: неделя
here: оттук, тук, пеша
route: по време на пътуването, без отклонение
filler: ми, ме, се, да, е, нещо, място, още, приема, бързо, моля, благодаря, не, повече, отклонение, разстояние, ще, бъде, мога, искаме
g EAT: гладен съм, гладна съм, гладни сме, нещо за ядене, да хапна, храна, закуска, обяд, вечеря
g DRINK: жаден съм, жадна съм, нещо за пиене, бира
c FUEL: да заредя, зареждане на гориво, трябва ми бензин
c CHARGING_STATION: да заредя колата, зареждане на електромобил, зарядни станции
c PARKING: да паркирам, къде да паркирам, безплатен паркинг
c ATM: да изтегля пари, пари в брой
c TOILETS: тоалетна, тоалетни, обществена тоалетна
c BAKERY: пекарна, хлебарница, фурна
c CAR_REPAIR: автосервиз, сервиз, автомонтьор
c HAIRDRESSER: фризьор, фризьорски салон, бръснар
c AIRPORT: летище
c TOBACCO: магазин за цигари, цигари, тютюн
c STATIONERY: книжарница за канцеларски материали, канцеларски материали
a DOGS: разрешени кучета, с куче
a WIFI: безплатен wifi, с wifi
near_me: най близк*, най близкия, най близката
c FUEL: бензинова станция, бензиностанцията
c TRAIN_STATION: гарата
c BAKERY: пекарн*, хлебарниц*, фурната
c CHARGING_STATION: зарядната станция
[cs]
command: najdi, najdi mi, najít, hledám, ukaž, ukaž mi, zobraz, vezmi mě do, vezmi mě na, vezmi mě k, zavez mě do, zavez mě na, naviguj do, naviguj na, naviguj k, trasa do, cesta do, jak se dostanu do, jak se dostanu na, kde je, kde jsou, kde najdu, kde můžu, kde mohu, je tu, jsou tu
stop: přidej zastávku, přidat zastávku, přidej zastávku na, zastav u, zastav na, zastávka, zastávku
arrival: až dorazím, až dorazíme, až přijedu, až přijedeme, až tam budu, při příjezdu, v době příjezdu
before_arrival: než dorazím, než přijedu, před příjezdem, před cílem
open_now: ještě otevřeno, ještě otevřený, ještě otevřená, stále otevřeno, stále otevřený, stále otevřená, otevřenou, má otevřeno, mají otevřeno, bude otevřeno, není zavřeno, není zavřená, zavírá po
open_arrival: než zavře, než zavřou, před zavřením
day TODAY: dnes, dneska
day TONIGHT: dnes večer, dnes v noci
day TOMORROW: zítra
day LATE: dlouho do noci, do noci, pozdě
weekday MONDAY: pondělí
weekday TUESDAY: úterý
weekday WEDNESDAY: středa, středu
weekday THURSDAY: čtvrtek
weekday FRIDAY: pátek
weekday SATURDAY: sobota, sobotu
weekday SUNDAY: neděle, neděli
here: odsud, odtud, tady, pěšky
route: po cestě, během jízdy, bez zajížďky
filler: mi, mě, něco, místo, přijímá, bere, ještě, prosím, díky, rychle, ne, více, víc, zajížďka, zajížďky, vzdálenost, bude, by, že, chceme, to
g EAT: mám hlad, máme hlad, něco k jídlu, najíst se, jídlo, snídaně, oběd, večeře
g DRINK: mám žízeň, něco k pití, pivo
c FUEL: natankovat, tankovat, dochází mi benzín
c CHARGING_STATION: nabít auto, nabíjení, nabíječka, nabíječky
c PARKING: zaparkovat, kde zaparkovat, parkování zdarma
c ATM: vybrat peníze, hotovost
c TOILETS: záchod, záchody, toaleta, toalety, veřejné toalety
c BAKERY: pekárna, pekárny, pekařství
c CAR_REPAIR: autoservis, servis, automechanik
c HAIRDRESSER: kadeřnictví, kadeřník, holičství
c AIRPORT: letiště
c TOBACCO: trafika, trafiky, tabák, cigarety
c STATIONERY: papírnictví
a DOGS: se psem, psi povoleni, vstup se psy
a WIFI: s wifi, wifi zdarma
near_me: nejbližš*
c RESTAURANT: hospodu, hospodě
c CAFE: kavárn*, kávu, kafe, kávičku
c FUEL: benzín*, benzink*, pumpu, pumpě, pumpy, čerpací stanici, čerpacích stanic, čerpačku, čerpačce, čerpačky
c CHARGING_STATION: nabíjecí stanici, nabíječku, nabíječce, dobíjecí stanici
c PARKING: parkovišt*
c BANK: banku, bance
c POST_OFFICE: poštu
c TRAIN_STATION: nádražím, vlakovém nádraží, železniční stanici
c TOILETS: toaletu, záchodem
c BAKERY: pekárn*, pekařstv*
c TOBACCO: trafiku, trafice
c CAR_REPAIR: autoservisu
[da]
command: find mig, find en, vis, vis mig, søg efter, jeg leder efter, tag mig til, kør mig til, naviger til, kør til, rute til, hvordan kommer jeg til, hvor er, hvor ligger, hvor finder jeg, hvor kan jeg, er der, er der en, er der et
stop: tilføj et stop, tilføj stop, tilføj et stop ved, stop ved, stop for, et stop, lav et stop
arrival: når jeg ankommer, når vi ankommer, når jeg kommer frem, når vi kommer frem, når jeg er der, når jeg er fremme, ved ankomst
before_arrival: før jeg ankommer, inden jeg ankommer, før jeg er fremme, inden jeg er fremme, før destinationen
open_now: stadig åben, stadig åbent, stadig er åben, stadig er åbent, har åbent, har åben, stadig har åbent, holder åbent, ikke lukket, ikke er lukket, lukker efter
open_arrival: før det lukker, inden det lukker, før lukketid, inden lukketid
day TODAY: i dag
day TONIGHT: i aften, i nat
day TOMORROW: i morgen
day LATE: sent, til sent
weekday MONDAY: mandag
weekday TUESDAY: tirsdag
weekday WEDNESDAY: onsdag
weekday THURSDAY: torsdag
weekday FRIDAY: fredag
weekday SATURDAY: lørdag
weekday SUNDAY: søndag
near_me: i gåafstand, i området
here: herfra, her
route: på turen, undervejs dertil, uden omvej, uden omveje
filler: mig, noget, et sted, sted, tager, imod, stadig, tak, venligst, hurtigt, ikke, mere, end, omvej, afstand, kan, vi, om, har, skal, gratis
g EAT: jeg er sulten, vi er sultne, sulten, noget at spise, spise, mad, morgenmad, frokost, aftensmad
g DRINK: jeg er tørstig, tørstig, noget at drikke, øl
c FUEL: tanke, tanke op, tanke bilen, brændstof
c CHARGING_STATION: lade bilen, oplade bilen, oplade, opladning, lynlader
c PARKING: parkere, parkere bilen, hvor kan jeg parkere, gratis parkering
c ATM: hæve penge, kontanter
c TOILETS: toilet, toiletter, offentligt toilet, wc
c BAKERY: bager, bageri, bagerier
c CAR_REPAIR: autoværksted, værksted, bilværksted, mekaniker
c HAIRDRESSER: frisør, frisører, barber
c AIRPORT: lufthavn, lufthavnen
c TOBACCO: tobaksbutik, tobakshandler, cigaretter
c STATIONERY: papirhandel, kontorartikler
a DOGS: hunde tilladt, hund tilladt, hundevenlig, med hund
a WIFI: med wifi, gratis wifi
open_now: åben, åbne, åbent
c FUEL: tankstationen, benzintank, benzintanken
[el]
command: βρες, βρες μου, ψάχνω, ψάξε, δείξε, δείξε μου, πήγαινέ με, πήγαινέ με σε, πήγαινέ με στο, πήγαινέ με στη, πήγαινέ με στην, πήγαινέ με στον, οδηγίες για, διαδρομή προς, πώς πάω, πώς πάω στο, πώς πάω στην, πού είναι, πού βρίσκεται, πού μπορώ να βρω, πού μπορώ, πού έχει, υπάρχει, υπάρχουν
stop: πρόσθεσε στάση, πρόσθεσε μια στάση, κάνε στάση, κάνε μια στάση, μια στάση, στάση
arrival: όταν φτάσω, όταν φτάσουμε, όταν θα φτάσω, μόλις φτάσω, κατά την άφιξη, στην άφιξη, την ώρα που θα φτάσω
before_arrival: πριν φτάσω, πριν φτάσουμε, πριν την άφιξη, πριν τον προορισμό
open_now: ακόμα ανοιχτό, ακόμα ανοιχτή, ακόμη ανοιχτό, ακόμη ανοιχτή, να είναι ανοιχτό, να είναι ανοιχτή, θα είναι ανοιχτό, είναι ανοιχτό, είναι ανοιχτή, όχι κλειστό, ανοίγει, κλείνει μετά
open_arrival: πριν κλείσει, πριν κλείσουν, πριν το κλείσιμο
day TODAY: σήμερα
day TONIGHT: απόψε, σήμερα το βράδυ
day TOMORROW: αύριο
day LATE: μέχρι αργά, αργά
weekday MONDAY: δευτέρα
weekday TUESDAY: τρίτη
weekday WEDNESDAY: τετάρτη
weekday THURSDAY: πέμπτη
weekday FRIDAY: παρασκευή
weekday SATURDAY: σάββατο
weekday SUNDAY: κυριακή
near_me: από εδώ, με τα πόδια, στην περιοχή
here: εδώ
route: στη διάρκεια του ταξιδιού, χωρίς παράκαμψη
filler: μου, κάτι, κάπου, μέρος, ακόμα, ακόμη, είναι, θα, να, δέχεται, παρακαλώ, ευχαριστώ, γρήγορα, δεν, όχι, περισσότερο, παράκαμψη, απόσταση, κάποιο, κάποια, έχει, δωρεάν
g EAT: πεινάω, πεινάμε, κάτι να φάω, κάτι να φάμε, φαγητό, να φάω, πρωινό, μεσημεριανό, βραδινό
g DRINK: διψάω, διψάμε, κάτι να πιω, μπύρα, ποτό
c FUEL: να βάλω βενζίνη, βάλω βενζίνη, καύσιμα
c CHARGING_STATION: να φορτίσω το αυτοκίνητο, φορτίσω το αυτοκίνητο, φόρτιση αυτοκινήτου, φορτιστής, φορτιστές
c PARKING: να παρκάρω, παρκάρω, δωρεάν πάρκινγκ
c ATM: να βγάλω λεφτά, βγάλω λεφτά, μετρητά
c TOILETS: τουαλέτα, τουαλέτες, δημόσιες τουαλέτες
c BAKERY: φούρνος, φούρνο, φούρνοι, αρτοποιείο, αρτοποιεία
c CAR_REPAIR: συνεργείο, συνεργείο αυτοκινήτων, μηχανικός αυτοκινήτων
c HAIRDRESSER: κομμωτήριο, κομμωτήρια, κουρείο
c AIRPORT: αεροδρόμιο
c TOBACCO: καπνοπωλείο, καπνοπωλεία, τσιγάρα
c STATIONERY: χαρτοπωλείο, χαρτοπωλεία
a DOGS: επιτρέπονται σκύλοι, με σκύλο
a WIFI: με wifi, δωρεάν wifi
near_me: κοντινότερη, πλησιέστερη, κοντινότερος, πλησιέστερος, κοντινή
c RESTAURANT: εστιατορίου, εστιατορίων
c CAFE: καφετέριας, καφετέριες, καφετεριών
c PHARMACY: φαρμακείου, φαρμακείων
c FUEL: βενζινάδικου, βενζινάδικων
c PARKING: χώρο στάθμευσης
c HOTEL: ξενοδοχείου, ξενοδοχείων
c HOSPITAL: νοσοκομείου
c BANK: τράπεζας
c CHARGING_STATION: σταθμό φόρτισης, σταθμούς φόρτισης
c TRAIN_STATION: σιδηροδρομικό σταθμό, σταθμό τρένου
c CINEMA: κινηματογράφο
[et]
command: leia, leia mulle, otsi mulle, otsin, näita, näita mulle, vii mind, juhata mind, navigeeri, teekond, kuidas ma saan, kus on, kus asub, kust leian, kust ma leian, kus ma saan, kus saab, kas on, kas siin on
stop: lisa peatus, tee peatus, peatus
arrival: kui ma kohale jõuan, kui kohale jõuan, kui me kohale jõuame, kui ma jõuan, kui jõuan, saabumisel, kohale jõudes
before_arrival: enne kui kohale jõuan, enne kohale jõudmist, enne saabumist, enne sihtkohta
open_now: veel avatud, veel lahti, ikka avatud, ikka lahti, on avatud, on lahti, ei ole suletud, pole suletud, avatud on, suletakse pärast
open_arrival: enne sulgemist, enne kui suletakse, enne kui kinni pannakse
day TODAY: täna
day TONIGHT: täna õhtul, täna öösel
day TOMORROW: homme
day LATE: hiliseni, hilja, hilisõhtuni
weekday MONDAY: esmaspäev*
weekday TUESDAY: teisipäev*
weekday WEDNESDAY: kolmapäev*
weekday THURSDAY: neljapäev*
weekday FRIDAY: reede, reedel, reedeti
weekday SATURDAY: laupäev*
weekday SUNDAY: pühapäev*
here: siin, siit, jalgsi, läheduses, siinkandis
route: tee peal, sõidu jooksul, ilma ümbersõiduta
filler: mulle, midagi, koht, kohta, veel, võtab, vastu, palun, aitäh, kiiresti, ei, rohkem, ümbersõit, ümbersõitu, kaugus, ma, saan, saab, mõni, tasuta, me
g EAT: mul on kõht tühi, kõht on tühi, kõht tühi, midagi süüa, süüa, söök, hommikusöök, lõuna, õhtusöök
g DRINK: mul on janu, janu, midagi juua, õlu
c FUEL: tankida, tankima, autot tankida, kütus
c CHARGING_STATION: autot laadida, laadida autot, elektriauto laadimine, kiirlaadija
c PARKING: parkida, autot parkida, tasuta parkimine
c ATM: raha välja võtta, sularaha
c TOILETS: tualett, wc, avalik tualett, tualetid
c BAKERY: pagariäri, pagarikoda, pagar
c CAR_REPAIR: autoremont, autoteenindus, autotöökoda
c HAIRDRESSER: juuksur, juuksurisalong
c AIRPORT: lennujaam*
c TOBACCO: tubakapood, sigaretid
c STATIONERY: kirjatarbed, kirjatarvete pood
a DOGS: koerad lubatud, koeraga, koerasõbralik
a WIFI: wifiga, tasuta wifi
near_me: lähima, lähimasse, lähimat, lähimas
c RESTAURANT: söögikohta, söögikohad
c CAFE: kohvi*
c SUPERMARKET: toidupoodi
c CONVENIENCE: poodi, poes, poed
c PHARMACY: apteeg*
c FUEL: kütusejaama, bensiini
c BANK: panga, panka, pangas
c PARKING: parkimismaja*
c BAKERY: pagariär*
c TOILETS: tualetti, tualetis
[fi]
command: etsi, etsi minulle, etsin, näytä, näytä minulle, vie minut, navigoi, reitti, miten pääsen, missä on, missä ovat, mistä löydän, mistä löytyy, missä voin, missä voi, onko täällä, onko lähellä
stop: lisää pysähdys, lisää välipysähdys, pysähdy, pysähdytään, pysähdys
arrival: kun saavun, kun saavumme, kun pääsen perille, kun olen perillä, kun olemme perillä, kun tulen perille, saapuessani, saapumisaikaan
before_arrival: ennen kuin saavun, ennen kuin olen perillä, ennen saapumista, ennen määränpäätä
open_now: vielä auki, yhä auki, edelleen auki, on auki, on vielä auki, vielä avoinna, avoin, avoimia, avoimet, ei ole kiinni, ei kiinni, sulkeutuu jälkeen
open_arrival: ennen kuin se menee kiinni, ennen sulkemista, ennen sulkemisaikaa
day TODAY: tänään
day TONIGHT: tänä iltana, tänä yönä, illalla
day TOMORROW: huomenna
day LATE: myöhään, myöhään asti
weekday MONDAY: maanantai*
weekday TUESDAY: tiistai*
weekday WEDNESDAY: keskiviikko*, keskiviikkona
weekday THURSDAY: torstai*
weekday FRIDAY: perjantai*
weekday SATURDAY: lauantai*
weekday SUNDAY: sunnuntai*
near_me: kävelymatkan päässä, tällä alueella
here: täällä, täältä, lähistöltä
route: matkan varrella, matkan aikana, ilman kiertotietä
filler: minulle, jotain, jossain, paikka, vielä, ottaa, kiitos, ole hyvä, nopeasti, ei, enemmän, kuin, kiertotie, kiertotietä, etäisyys, voin, voi, ilmainen, ilmaiset, me, se
g EAT: minulla on nälkä, on nälkä, nälkä, jotain syötävää, syödä, ruokaa, ruoka, aamiainen, lounas, illallinen
g DRINK: minulla on jano, jano, jotain juotavaa, olut, olutta
c FUEL: tankata, tankata auto, tankkaamaan
c CHARGING_STATION: ladata auto, ladata autoa, sähköauton lataaminen, pikalaturi, pikalaturit
c PARKING: pysäköidä, parkkeerata, ilmainen pysäköinti
c ATM: nostaa rahaa, käteistä
c TOILETS: vessa, vessat, wc, yleinen vessa
c BAKERY: leipomo, leipomot, konditoria
c CAR_REPAIR: autokorjaamo, korjaamo, autohuolto
c HAIRDRESSER: kampaamo, kampaaja, parturi
c AIRPORT: lentokenttä, lentoasema, lentokentän, lentokentälle
c TOBACCO: tupakkakauppa, tupakkaa, savukkeet
c STATIONERY: paperikauppa
a DOGS: koirat sallittu, koiraystävällinen, koiran kanssa
a WIFI: wifillä, ilmainen wifi
near_me: lähimpään, lähimmän, lähimmälle, lähimmässä, lähintä
c RESTAURANT: ravintol*
c CAFE: kahvil*, kahville, kahvia
c SUPERMARKET: ruokakauppaan, ruokakaupan, ruokakaupat
c CONVENIENCE: kauppaan, kaupan, kaupat, kioskille
c PHARMACY: apteek*
c FUEL: huoltoasem*, tankille
c CHARGING_STATION: latausasem*, latauspistee*
c HOTEL: hotell*
c HOSPITAL: sairaal*
c ATM: pankkiautomaat*
c BANK: pankkiin, pankin
c POST_OFFICE: postiin, postin
c BAKERY: leipomoon, leipomon, leipomo*
c TOILETS: vessaan, vessan, vessaa
c TRAIN_STATION: rautatieasem*, juna asemalle
[ga]
command: aimsigh, aimsigh dom, cuardaigh, taispeáin, taispeáin dom, táim ag lorg, tá mé ag lorg, tabhair mé go, tabhair mé chuig, téigh go, treoracha go, conas a rachaidh mé go, cá bhfuil, cá bhfaighidh mé, cár féidir liom, an bhfuil
stop: cuir stad leis, déan stad, stad ag, stad
arrival: nuair a shroichfidh mé, nuair a shroichfimid, nuair a thiocfaidh mé, nuair a bheidh mé ann, ar theacht dom, nuair a shroicheann mé
before_arrival: sula sroichfidh mé, sula dtiocfaidh mé, roimh an gceann scríbe
open_now: fós oscailte, atá oscailte, atá fós oscailte, a bheidh oscailte, a bheidh fós oscailte, nach bhfuil dúnta, dúnann tar éis
open_arrival: sula ndúnann sé, sula ndúnfaidh sé, roimh am dúnta
day TODAY: inniu
day TONIGHT: anocht
day TOMORROW: amárach
day LATE: go déanach, déanach
weekday MONDAY: dé luain, luan
weekday TUESDAY: dé máirt, máirt
weekday WEDNESDAY: dé céadaoin, céadaoin
weekday THURSDAY: déardaoin
weekday FRIDAY: dé haoine, aoine
weekday SATURDAY: dé sathairn, satharn
weekday SUNDAY: dé domhnaigh, domhnach
near_me: as seo, sa cheantar seo, de shiúl na gcos
here: anseo
route: ar an turas, gan timpeall
filler: dom, rud éigin, áit, fós, glacann, más é do thoil é, go raibh maith agat, tapa, níos mó, ná, timpeall, achar, atá, bheidh, mé, sé, saor in aisce
g EAT: tá ocras orm, tá ocras orainn, ocras, rud éigin le hithe, bia, bricfeasta, lón, dinnéar
g DRINK: tá tart orm, tart, rud éigin le hól, beoir
c FUEL: an carr a líonadh, breosla a fháil
c CHARGING_STATION: an carr a luchtú, carr a luchtú, luchtaire tapa
c PARKING: páirceáil a dhéanamh, an carr a pháirceáil, páirceáil saor in aisce
c ATM: airgead a tharraingt, airgead tirim
c TOILETS: leithreas, leithris, leithreas poiblí
c BAKERY: bácús, bácúis
c CAR_REPAIR: garáiste, meicneoir
c HAIRDRESSER: gruagaire, bearbóir
c AIRPORT: aerfort
c TOBACCO: siopa tobac, toitíní
c STATIONERY: siopa páipéarachais, páipéarachas
a DOGS: cead ag madraí, le madra
a WIFI: le wifi, wifi saor in aisce
near_me: is giorra, an ceann is gaire
c RESTAURANT: bhialann*, mbialann*
c CAFE: chaifé, gcaifé
c PHARMACY: chógaslann*, gcógaslann*, siopa poitigéara
c SUPERMARKET: ollmhargaidh
c FUEL: stáisiún peitril, stáisiúin peitril
c PARKING: charrchlós*, gcarrchlós*
c HOTEL: t óstán, óstáin, n óstán
c HOSPITAL: t ospidéal, ospidéil
c BANK: bhanc, mbanc
c CINEMA: phictiúrlann*, bpictiúrlann*
c BAKERY: bhácús, mbácús
c TOILETS: leithris
[hr]
command: pronađi, pronađi mi, nađi, nađi mi, tražim, pokaži, pokaži mi, odvedi me do, odvedi me u, odvedi me na, vodi me do, navigiraj do, ruta do, kako doći do, kako da dođem do, gdje je, gdje su, gdje mogu naći, gdje mogu, ima li, postoji li
stop: dodaj stanicu, dodaj zaustavljanje, dodaj stajanje, stani kod, stani na, zaustavi se, zaustavljanje
arrival: kad stignem, kada stignem, kad stignemo, kada stignemo, kad dođem, kada dođem, kad budem tamo, po dolasku, pri dolasku
before_arrival: prije nego stignem, prije nego što stignem, prije dolaska, prije odredišta
open_now: još otvoreno, još otvoren, još otvorena, još uvijek otvoreno, još uvijek otvoren, još uvijek otvorena, otvorenu, otvoreni, bude otvoreno, bude otvorena, nije zatvoreno, nije zatvorena, radi, rade, zatvara se nakon
open_arrival: prije nego se zatvori, prije nego što se zatvori, prije zatvaranja
day TODAY: danas
day TONIGHT: večeras, noćas
day TOMORROW: sutra
day LATE: do kasno, kasno
weekday MONDAY: ponedjeljak, ponedjeljkom
weekday TUESDAY: utorak, utorkom
weekday WEDNESDAY: srijeda, srijedu, srijedom
weekday THURSDAY: četvrtak, četvrtkom
weekday FRIDAY: petak, petkom
weekday SATURDAY: subota, subotu, subotom
weekday SUNDAY: nedjelja, nedjelju, nedjeljom
here: odavde, ovdje, pješice
route: tijekom puta, tijekom vožnje, putem, bez skretanja, bez obilaska
filler: mi, me, nešto, mjesto, još, uvijek, molim, hvala, brzo, ne, više, od, obilazak, obilaska, udaljenost, da, bude, biti, mogu, neki, neka, besplatan, besplatno, će
g EAT: gladan sam, gladna sam, gladni smo, nešto za jelo, nešto za pojesti, jesti, hrana, doručak, ručak, večera
g DRINK: žedan sam, žedna sam, nešto za piće, pivo
c FUEL: natočiti gorivo, točiti gorivo, natočiti benzin, gorivo
c CHARGING_STATION: napuniti auto, puniti auto, punjenje auta, punjači, brzi punjač
c PARKING: parkirati, parkirati auto, besplatan parking, besplatno parkiranje
c ATM: podići novac, gotovina
c TOILETS: wc, zahod, javni wc, toalet
c BAKERY: pekara, pekare, pekaru, pekarnica
c CAR_REPAIR: automehaničar, autoservis, mehaničar
c HAIRDRESSER: frizer, frizerski salon, brijač
c AIRPORT: zračna luka, zračne luke, aerodrom
c TOBACCO: trafika, trafike, trafiku, cigarete, duhan
c STATIONERY: papirnica, papirnice, papirnicu
a DOGS: psi dozvoljeni, dozvoljeni psi, sa psom
a WIFI: s wifi, besplatan wifi
near_me: najbliž*
c CAFE: kafića, kafiću, kavanu, kavani, kavu, na kavu
c SUPERMARKET: supermarketu
c CONVENIENCE: trgovinu, trgovini, trgovine, dućanu, dućana
c FUEL: benzinsku, benzinskoj, benzinske, benzinsku postaju, benzinskoj postaji, benzinske postaje, benzinsku pumpu, benzinskoj pumpi, benzinske pumpe, pumpu, pumpi, crpka, crpki, crpku
c CHARGING_STATION: punionic*, punjača, punjaču, stanicu za punjenje, stanici za punjenje, stanice za punjenje
c PARKING: parkirališ*, parkinga, parkingu, garažu, garaži
c HOTEL: smještaja, prenoćišt*
c POST_OFFICE: poštu, pošti
c TRAIN_STATION: željezničkog kolodvora, željezničkom kolodvoru
c PHARMACY: apotek*
c BAKERY: pekari, pekarnicu
c TOBACCO: trafici
[hu]
command: keress, keresek, keresd meg, találj, mutass, mutasd, mutasd meg, vigyél, vigyél el, navigálj, útvonal, hogy jutok el, hogyan jutok el, hol van, hol vannak, hol találok, hol lehet, hol tudok, van a közelben
stop: adj hozzá egy megállót, megálló hozzáadása, álljunk meg, állj meg, megálló, egy megálló
arrival: amikor odaérek, mire odaérek, amikor odaérünk, mire odaérünk, ha odaérek, amikor megérkezem, mire megérkezem, érkezéskor, érkezésemkor
before_arrival: mielőtt odaérek, mielőtt megérkezem, az érkezés előtt, a cél előtt
open_now: még nyitva, még nyitva van, nyitva lesz, még nyitva lesz, nyitott, nincs zárva, nem zárt, utána zár
open_arrival: mielőtt bezár, zárás előtt
day TODAY: ma
day TONIGHT: ma este, ma éjjel, ma éjszaka
day TOMORROW: holnap
day LATE: későig, késő estig, késő este
weekday MONDAY: hétfő, hétfőn
weekday TUESDAY: kedd, kedden
weekday WEDNESDAY: szerda, szerdán
weekday THURSDAY: csütörtök, csütörtökön
weekday FRIDAY: péntek, pénteken
weekday SATURDAY: szombat, szombaton
weekday SUNDAY: vasárnap, vasárnaponként
near_me: a környékemen
here: innen, itt, gyalog
route: az útvonalon, menet közben, az út során, kitérő nélkül
filler: nekem, valami, valahol, hely, még, elfogad, kérem, köszönöm, gyorsan, nem, több, mint, kitérő, kitérővel, távolság, lesz, tudok, lehet, ingyenes, valamilyen, ami, amely
g EAT: éhes vagyok, éhesek vagyunk, éhes, valami ennivaló, enni, étel, reggeli, ebéd, vacsora
g DRINK: szomjas vagyok, szomjas, valami innivaló, sör
c FUEL: tankolni, tankolnék, üzemanyag
c CHARGING_STATION: autót tölteni, feltölteni az autót, tölteni az autót, elektromos autó töltés, villámtöltő
c PARKING: parkolni, hol parkoljak, ingyenes parkolás, ingyenes parkoló
c ATM: pénzt felvenni, készpénz
c TOILETS: wc, mosdó, nyilvános wc, vécé
c BAKERY: pékség, pékségek, pék
c CAR_REPAIR: autószerelő, autószerviz, autójavító
c HAIRDRESSER: fodrász, fodrászat, borbély
c AIRPORT: repülőtér, reptér
c TOBACCO: dohánybolt, trafik, trafikok, cigaretta
c STATIONERY: papírbolt, írószerbolt
a DOGS: kutyabarát, kutyával, kutya bevihető
a WIFI: wifivel, ingyenes wifi
near_me: legközelebb*
c RESTAURANT: étterm*, vendéglőt, étkezdét
c CAFE: kávézót, kávéra, kávézóba, kávézónál, kávét
c SUPERMARKET: élelmiszerboltot, élelmiszerboltba, közértet
c CONVENIENCE: boltot, boltba, bolt
c FUEL: benzinkút*, benzinkut*, benzint, töltőállomás*
c CHARGING_STATION: elektromos töltőt, elektromos töltőnél, töltőpontot, autótöltőt
c PARKING: parkolóhelyet, parkolóházat
c HOTEL: szállod*, szállást
c BAKERY: pékség*
c TOILETS: mosdót, vécét
c TOBACCO: dohánybolt*
[ja]
command: 探して, を探して, 見つけて, を見つけて, 教えて, を教えて, 表示して, を表示して, 見せて, に連れて行って, まで連れて行って, まで案内して, に案内して, へ案内して, までナビして, までの道順, までの行き方, はどこ, はどこですか, どこですか, はありますか, ありますか, を追加して
stop: 経由地を追加, 経由地に追加, 立ち寄り, 立ち寄りたい, に立ち寄る, 寄りたい, に寄って
arrival: 到着時に, 到着時, 到着する頃に, 着いた時に, 着いたときに, 着く頃に, 着く頃, 着く時に, 着いたら
before_arrival: 着く前に, 到着前に, 目的地の前に
open_now: まだ開いている, まだ営業している, まだ営業中, 開いてる, まだ開いてる, 空いている, やっている, やってる, 閉まっていない
open_arrival: 閉まる前に, 閉店前に
day TODAY: 今日, 本日
day TONIGHT: 今夜, 今晩
day TOMORROW: 明日
day LATE: 深夜, 深夜まで, 夜遅く, 夜遅くまで
weekday MONDAY: 月曜日, 月曜
weekday TUESDAY: 火曜日, 火曜
weekday WEDNESDAY: 水曜日, 水曜
weekday THURSDAY: 木曜日, 木曜
weekday FRIDAY: 金曜日, 金曜
weekday SATURDAY: 土曜日, 土曜
weekday SUNDAY: 日曜日, 日曜
near_me: ここから, この近く, この近くの, 徒歩圏内, 歩いて行ける
route: ルート沿いの, 途中の, 途中で, 途中にある, 行く途中, 寄り道しないで
filler: まだ, 店, お店, 場所, な, か, です, ます, から, まで, 以内, 以内の, 以降, 以降も, 後, 過ぎ, 下さい, お願いします, ありがとう, 無料, 無料の, できる, 寄り道, 使える店, どこか, どこ, したい, 私
g EAT: お腹が空いた, お腹すいた, おなかがすいた, 食事, 食べる, 食べたい, 何か食べたい, ご飯, 朝食, 昼食, 夕食, ランチ, ディナー
g DRINK: 喉が渇いた, 飲みたい, 何か飲みたい, ビール
c FUEL: 給油, 給油したい, ガソリンを入れたい
c CHARGING_STATION: 車を充電, 車を充電したい, 充電, ev充電
c PARKING: 駐車したい, 駐車, 車を停めたい, 車を止めたい, 無料駐車場
c ATM: お金をおろしたい, 現金
c TOILETS: トイレ, お手洗い, 公衆トイレ, 公衆便所
c BAKERY: パン屋, パン屋さん, ベーカリー
c CAR_REPAIR: 自動車修理, 修理工場, 車の修理, 整備工場
c HAIRDRESSER: 美容院, 美容室, 理髪店, 床屋
c AIRPORT: 空港
c TOBACCO: たばこ屋, タバコ屋, たばこ, タバコ
c STATIONERY: 文房具店, 文房具屋, 文房具
a DOGS: 犬同伴, 犬同伴可, ペット可, 犬連れ
a WIFI: wifiあり, wifiのある
filler: までの
[lt]
command: rask, rask man, surask, surask man, ieškau, ieškok, parodyk, parodyk man, nuvesk mane į, vesk mane į, naviguok į, maršrutas į, kaip nuvykti į, kur yra, kur galiu rasti, kur rasti, kur galiu, ar yra
stop: pridėk sustojimą, sustok, sustokime, sustojimas, sustojimą
arrival: kai atvyksiu, kai atvyksime, kai nuvyksiu, kai būsiu ten, atvykus, atvykstant
before_arrival: prieš atvykstant, kol atvyksiu, prieš kelionės tikslą
open_now: dar atidaryta, dar atidarytas, dar dirba, vis dar atidaryta, vis dar dirba, dirba, dirbanti, dirbantis, atidarytą, atvira, neuždaryta, nėra uždaryta, užsidaro po
open_arrival: prieš užsidarant, kol neužsidarė, prieš uždarymą
day TODAY: šiandien
day TONIGHT: šįvakar, šiąnakt
day TOMORROW: rytoj
day LATE: iki vėlumos, vėlai
weekday MONDAY: pirmadien*
weekday TUESDAY: antradien*
weekday WEDNESDAY: trečiadien*
weekday THURSDAY: ketvirtadien*
weekday FRIDAY: penktadien*
weekday SATURDAY: šeštadien*
weekday SUNDAY: sekmadien*
near_me: iš čia, netoli manęs
here: čia, pėsčiomis
route: kelionės metu, pakeliui į, be aplankos, be lankstų
filler: man, mane, ką nors, vieta, vietą, dar, vis, prašau, ačiū, greitai, ne, ne daugiau, daugiau, nei, kaip, aplanka, aplankos, atstumas, bus, būtų, galiu, nemokamas, nemokama, kokia, koks, mes
g EAT: aš alkanas, esu alkanas, esu alkana, alkanas, ką nors pavalgyti, pavalgyti, valgyti, maistas, pusryčiai, pietūs, vakarienė
g DRINK: esu ištroškęs, noriu gerti, ką nors atsigerti, atsigerti, alus
c FUEL: įsipilti degalų, įsipilti kuro, užsipilti degalų, kuras
c CHARGING_STATION: įkrauti automobilį, įkrauti mašiną, elektromobilio įkrovimas
c PARKING: pasistatyti automobilį, pastatyti automobilį, nemokamas parkavimas
c ATM: išsigryninti pinigų, grynieji, grynųjų
c TOILETS: tualetas, tualetai, tualetą, viešasis tualetas, wc
c BAKERY: kepykla, kepyklos, kepyklą, kepyklėlė
c CAR_REPAIR: autoservisas, automobilių remontas, automobilių servisas
c HAIRDRESSER: kirpykla, kirpyklos, kirpyklą, kirpėjas
c AIRPORT: oro uostas, oro uosto, oro uostą
c TOBACCO: tabako parduotuvė, cigaretės, tabakas
c STATIONERY: kanceliarinės prekės, kanceliarijos parduotuvė
a DOGS: galima su šunimi, su šunimi, draugiška šunims
a WIFI: su wifi, nemokamas wifi
near_me: artimiaus*
open_now: atidarytos, atidarytą, veikianti, veikiantis
c RESTAURANT: restoraną
c CAFE: kavinę, kavinėje, kavin*
c SUPERMARKET: prekybos centr*
c CHARGING_STATION: įkrovimo stotelę, įkrovimo stotelės, įkrovimo stotelėje, įkrovimo stotelių
c PARKING: stovėjimo aikštelę, stovėjimo aikštelėje, stovėjimo aikštelės, automobilių aikštelę
c HOTEL: nakvynę, svečių namus
c FUEL: degalinę, degalinėje, kuro
c TRAIN_STATION: geležinkelio stotį, geležinkelio stoties, traukinių stoties, stotį, stoties
c BAKERY: kepykl*
c TOILETS: tualet*
c HAIRDRESSER: kirpykl*
[lv]
command: atrodi, atrodi man, meklēju, meklē, parādi, parādi man, ved mani uz, aizved mani uz, navigē uz, maršruts uz, kā nokļūt uz, kā nokļūt, kur ir, kur atrodas, kur varu atrast, kur varu, vai ir, vai šeit ir
stop: pievieno pieturu, apstājies, apstāsimies, pietura, pieturu
arrival: kad ieradīšos, kad ieradīsimies, kad būšu tur, kad būšu klāt, kad nokļūšu, ierodoties
before_arrival: pirms ierašanās, pirms ierodos, pirms galamērķa
open_now: vēl atvērts, vēl atvērta, joprojām atvērts, joprojām atvērta, būs atvērts, būs atvērta, atvērtu, strādā, vēl strādā, nav slēgts, nav slēgta, slēdzas pēc
open_arrival: pirms aizveras, pirms slēgšanas, kamēr nav slēgts
day TODAY: šodien
day TONIGHT: šovakar, šonakt
day TOMORROW: rīt
day LATE: līdz vēlam, vēlu
weekday MONDAY: pirmdien*
weekday TUESDAY: otrdien*
weekday WEDNESDAY: trešdien*
weekday THURSDAY: ceturtdien*
weekday FRIDAY: piektdien*
weekday SATURDAY: sestdien*
weekday SUNDAY: svētdien*
near_me: no šejienes
here: šeit, kājām
route: brauciena laikā, pa ceļam, bez līkuma
filler: man, mani, kaut ko, kaut kur, vieta, vietu, vēl, joprojām, lūdzu, paldies, ātri, ne, ne vairāk, vairāk, nekā, līkums, līkumu, attālums, būs, varu, bezmaksas, kāds, kāda, mēs
g EAT: esmu izsalcis, esmu izsalkusi, izsalcis, kaut ko ēdamu, paēst, ēst, ēdiens, brokastis, pusdienas, vakariņas
g DRINK: man slāpst, slāpst, kaut ko dzeramu, padzerties, alus
c FUEL: uzpildīt degvielu, uzpildīt auto, degviela
c CHARGING_STATION: uzlādēt auto, uzlādēt mašīnu, elektroauto uzlāde
c PARKING: novietot auto, novietot mašīnu, bezmaksas autostāvvieta
c ATM: izņemt naudu, skaidra nauda, skaidru naudu
c TOILETS: tualete, tualetes, tualeti, sabiedriskā tualete, wc
c BAKERY: maiznīca, maiznīcas, maiznīcu, beķereja
c CAR_REPAIR: autoserviss, auto remonts, autoservisu
c HAIRDRESSER: frizētava, frizieris, frizētavu, bārddzinis
c AIRPORT: lidosta, lidostas, lidostu
c TOBACCO: tabakas veikals, cigaretes, tabaka
c STATIONERY: kancelejas preces, kancelejas preču veikals
a DOGS: suņiem draudzīgs, ar suni, suņi atļauti
a WIFI: ar wifi, bezmaksas wifi
near_me: tuvāk*
open_now: atvērtu, atvērtas, atvērti
c RESTAURANT: ēstuvi
c CAFE: kafiju
c FUEL: degvielas uzpildes staciju, degvielas uzpildes stacijā, degvielas uzpildes stacijas, uzpildes staciju, uzpildes stacijas, uzpildes stacijā
c CHARGING_STATION: uzlādes staciju, uzlādes stacijas, uzlādes stacijā, uzlādes punktu
c PARKING: autostāvviet*, stāvviet*
c HOTEL: naktsmājas
c TRAIN_STATION: vilcienu staciju, vilcienu stacijas, staciju, stacijas
c POST_OFFICE: pastu, pastā
c BAKERY: maiznīc*
c TOILETS: tualet*
[mt]
command: sib, sibli, urini, fittex, qed infittex, ħudni, ħudni lejn, ħudni sa, mur, direzzjonijiet għal, kif nasal, fejn hu, fejn hi, fejn hemm, fejn nista nsib, fejn nista, hemm
stop: żid waqfa, ieqaf, nieqfu, waqfa
arrival: meta nasal, meta naslu, sakemm nasal, meta nkun hemm, mal wasla
before_arrival: qabel nasal, qabel naslu, qabel id destinazzjoni
open_now: għadu miftuħ, għadha miftuħa, għadhom miftuħin, ikun miftuħ, tkun miftuħa, ikun għadu miftuħ, tkun għadha miftuħa, miftuħin, mhux magħluq, mhux magħluqa, jagħlaq wara
open_arrival: qabel jagħlaq, qabel tagħlaq
day TODAY: illum
day TONIGHT: illejla
day TOMORROW: għada
day LATE: sa tard, tard
weekday MONDAY: it tnejn, tnejn
weekday TUESDAY: it tlieta, tlieta
weekday WEDNESDAY: l erbgħa, erbgħa
weekday THURSDAY: il ħamis, ħamis
weekday FRIDAY: il ġimgħa, ġimgħa
weekday SATURDAY: is sibt, sibt
weekday SUNDAY: il ħadd, ħadd
near_me: minn hawn, bil mixi, f din iż żona
here: hawn
route: matul il vjaġġ, tul ir rotta, mingħajr devjazzjoni
filler: lili, xi ħaġa, post, għadu, għadha, jaċċetta, jekk jogħġbok, grazzi, malajr, mhux, aktar, minn, devjazzjoni, distanza, li, ikun, tkun, nista, b xejn
g EAT: bil ġuħ, jien bil ġuħ, ġuħ, xi ħaġa x niekol, niekol, ikel, kolazzjon, ikla, ċena
g DRINK: bil għatx, xi ħaġa x nixrob, birra
c FUEL: nimla l karozza, nimla l petrol, fjuwil
c CHARGING_STATION: niċċarġja l karozza, niċċarġja, ċarġer
c PARKING: nipparkja, nipparkja l karozza, parkeġġ b xejn
c ATM: niġbed il flus, flus kontanti
c TOILETS: toilet, toilets, kamra tal banju, wc
c BAKERY: forn, furnara, forn tal ħobż
c CAR_REPAIR: mekkanik, garaxx tat tiswija
c HAIRDRESSER: parrukkier, parrukkiera, barbier
c AIRPORT: ajruport
c TOBACCO: tal tabakk, sigaretti, tabakk
c STATIONERY: kartolerija, stazzjonarju
a DOGS: klieb permessi, bil kelb
a WIFI: bil wifi, wifi b xejn
c PHARMACY: spiżeriji, l ispiżerija, ispiżerija
c CAFE: kafetterija, kafetteriji, kafè
c FUEL: pompi tal petrol, stazzjonijiet tal petrol
c HOTEL: lukandi
c PARKING: parkeġġ, parkeġġi
c CONVENIENCE: ħwienet
c BAKERY: il forn
[pl]
command: znajdź, znajdź mi, szukam, szukaj, wyszukaj, pokaż, pokaż mi, zabierz mnie do, zabierz mnie na, zawieź mnie do, zawieź mnie na, prowadź do, prowadź na, nawiguj do, nawiguj na, trasa do, jak dojechać do, jak dojechać na, jak dotrzeć do, gdzie jest, gdzie są, gdzie znajdę, gdzie mogę, gdzie można, czy jest, czy są
stop: dodaj przystanek, dodaj postój, dodaj przystanek na, zatrzymaj się na, zatrzymaj się przy, zatrzymajmy się na, zatrzymajmy się, zrób przystanek, przystanek, postój
arrival: kiedy dotrę, gdy dotrę, jak dotrę, kiedy dotrzemy, gdy dotrzemy, kiedy dojadę, gdy dojadę, jak dojadę, kiedy dojedziemy, gdy dojedziemy, kiedy przyjadę, gdy przyjadę, kiedy tam będę, po przyjeździe, w momencie przyjazdu, w chwili przyjazdu
before_arrival: zanim dotrę, zanim dojadę, zanim przyjadę, przed przyjazdem, przed celem
open_now: jeszcze otwarte, jeszcze otwarty, jeszcze otwarta, nadal otwarte, nadal otwarty, nadal otwarta, wciąż otwarte, wciąż otwarta, otwartą, otwartej, otwartego, będzie otwarte, będzie otwarta, będzie otwarty, nie zamknięte, nie jest zamknięte, zamykane po
open_arrival: zanim zamkną, przed zamknięciem
day TODAY: dziś, dzisiaj
day TONIGHT: dziś wieczorem, dzisiaj wieczorem, dziś w nocy
day TOMORROW: jutro
day LATE: do późna, późno, do późnej nocy
weekday MONDAY: poniedziałek, poniedziałki
weekday TUESDAY: wtorek, wtorki
weekday WEDNESDAY: środa, środę, środy
weekday THURSDAY: czwartek, czwartki
weekday FRIDAY: piątek, piątki
weekday SATURDAY: sobota, sobotę, soboty
weekday SUNDAY: niedziela, niedzielę, niedziele
near_me: w okolicy, w pobliżu mnie, najbliższą, najbliższej, najbliższego, niedaleko stąd
here: stąd, tutaj, tu, pieszo
route: na mojej drodze, w trasie, podczas jazdy, bez objazdu, bez nadkładania drogi
filler: mi, mnie, coś, gdzieś, miejsce, jeszcze, nadal, wciąż, proszę, dziękuję, szybko, nie, więcej, niż, objazd, objazdu, odległość, będzie, by, się, mogę, można, jakąś, darmowy, darmowe, chcemy, którą, że
g EAT: jestem głodny, jestem głodna, jesteśmy głodni, coś do jedzenia, coś zjeść, zjeść, jedzenie, śniadanie, obiad, kolacja, kolację
g DRINK: chce mi się pić, coś do picia, piwo
c FUEL: zatankować, tankować, tankowanie, kończy mi się paliwo, paliwo, stację benzynową
c CHARGING_STATION: naładować samochód, naładować auto, ładować samochód, ładowanie samochodu, szybka ładowarka, stację ładowania
c PARKING: zaparkować, zaparkować samochód, gdzie zaparkować, darmowy parking
c ATM: wypłacić pieniądze, wypłacić gotówkę, gotówka
c TOILETS: toaleta, toalety, toaletę, wc, toaleta publiczna, łazienka
c BAKERY: piekarnia, piekarnie, piekarnię, cukiernia
c CAR_REPAIR: warsztat samochodowy, warsztat, mechanik, mechanik samochodowy
c HAIRDRESSER: fryzjer, fryzjerzy, barber, salon fryzjerski
c AIRPORT: lotnisko, lotniska, port lotniczy
c TOBACCO: sklep tytoniowy, trafika, papierosy, tytoń
c STATIONERY: sklep papierniczy, papierniczy, artykuły papiernicze
a DOGS: przyjazne psom, przyjazny psom, z psem, psy dozwolone
a WIFI: z wifi, darmowe wifi
near_me: najbliżs*
c CAFE: kawiarnię, kawiarniach, kawę, na kawę
c FUEL: stacji benzynowych, stacją benzynową, stacji paliw, stację paliw, benzynę, orlen
c CHARGING_STATION: stacji ładowania, ładowarkę, ładowarek, punktu ładowania
c CONVENIENCE: sklepu spożywczego, sklep, sklepu
c PHARMACY: aptekę, apteka
c PARKING: miejsca parkingowego
c BANK: banku
c POST_OFFICE: pocztę, poczcie
c TRAIN_STATION: dworca kolejowego, dworcu, dworcem
c HOTEL: pensjonat*, noclegu
c BAKERY: piekarni, cukiernię, cukierni
c TOILETS: toalecie, łazienkę
c CAR_REPAIR: warsztatu, mechanika
c TOBACCO: trafikę
[ro]
command: găsește, găsește mi, caută, caut, arată, arată mi, du mă la, du mă în, condu mă la, navighează la, navighează spre, traseu spre, cum ajung la, cum ajung în, unde este, unde e, unde sunt, unde găsesc, unde pot găsi, unde pot, există
stop: adaugă o oprire, adaugă oprire, adaugă o oprire la, oprește te la, oprește la, să oprim la, o oprire, oprire
arrival: când ajung, când ajungem, când voi ajunge, când vom ajunge, până ajung, la sosire, la sosirea mea, la ora sosirii
before_arrival: înainte să ajung, înainte de sosire, înainte de destinație
open_now: încă deschis, încă deschisă, mai este deschis, mai este deschisă, să fie deschis, să fie deschisă, să fie încă deschis, să fie încă deschisă, va fi deschis, este deschis, nu e închis, nu este închis, să nu fie închis, se închide după
open_arrival: înainte să se închidă, înainte de închidere
day TODAY: astăzi, azi
day TONIGHT: diseară, în seara asta, la noapte
day TOMORROW: mâine
day LATE: până târziu, târziu
weekday MONDAY: luni
weekday TUESDAY: marți
weekday WEDNESDAY: miercuri
weekday THURSDAY: joi
weekday FRIDAY: vineri
weekday SATURDAY: sâmbătă, sâmbăta
weekday SUNDAY: duminică, duminica
near_me: de aici, pe jos, pe aici
here: aici
route: pe timpul călătoriei, în timpul călătoriei, fără ocol, fără ocoluri
filler: mi, mă, ceva, undeva, un loc, loc, încă, acceptă, te rog, vă rog, mulțumesc, rapid, nu, mult, decât, ocol, distanță, să, fie, va, fi, pot, gratuit, gratuită, e, vrem, vreo, vreun
g EAT: mi e foame, îmi este foame, ne e foame, foame, ceva de mâncare, să mănânc, mâncare, mic dejun, prânz, cină
g DRINK: mi e sete, sete, ceva de băut, bere
c FUEL: să alimentez, alimentez, să fac plinul, fac plinul, combustibil
c CHARGING_STATION: să încarc mașina, încarc mașina, încărcare mașină electrică, încărcător rapid
c PARKING: să parchez, parchez, parchez mașina, parcare gratuită
c ATM: să scot bani, scot bani, numerar
c TOILETS: toaletă, toalete, toaleta, wc, toaletă publică, baie
c BAKERY: brutărie, brutării, patiserie
c CAR_REPAIR: service auto, atelier auto, mecanic auto, mecanic
c HAIRDRESSER: frizerie, frizer, coafor
c AIRPORT: aeroport, aeroportul, aeroportului
c TOBACCO: tutungerie, tutungerii, țigări
c STATIONERY: papetărie, papetării
a DOGS: câini acceptați, acceptă câini, cu câinele, cu câine
a WIFI: cu wifi, wifi gratuit
near_me: cel mai apropiat, cele mai apropiate, cei mai apropiați, cea mai apropiata, apropiat, apropiată, apropiate
c RESTAURANT: restaurantul, restaurantului
c CAFE: cafenelei, cafenelele, cafea, o cafea
c PHARMACY: farmacia, farmaciei, farmaciile
c FUEL: benzinăria, benzinăriei, stația de benzină, stația peco, peco, benzina
c CHARGING_STATION: stația de încărcare, stații de încărcare
c PARKING: parcarea, parcării, un loc de parcare
c HOTEL: hotelul, hotelului, cazare
c HOSPITAL: spitalul, spitalului
c ATM: bancomatul, bancomatului
c BANK: banca, băncii
c POST_OFFICE: poșta
c TRAIN_STATION: gara, gării
c BAKERY: brutăria, patiseria
c CONVENIENCE: magazin, magazine, magazinul
[ru]
command: найди, найди мне, найти, ищу, покажи, покажи мне, поищи, отвези меня в, отвези меня к, отвези меня на, поехали в, поехали к, поехали на, веди в, веди к, проложи маршрут до, проложи маршрут в, построй маршрут до, маршрут до, как доехать до, как добраться до, где находится, где найти, где я могу, где можно, где мне, есть ли, мне нужен, мне нужна, мне нужно, подскажи
stop: добавь остановку, добавить остановку, добавь остановку на, добавь заезд, сделай остановку, остановись у, остановись на, остановимся, остановка, остановку, заехать в, заехать на
arrival: когда я приеду, когда приеду, когда мы приедем, когда приедем, когда доеду, когда я доеду, когда доедем, когда буду там, когда я буду там, к моему приезду, к моменту приезда, к приезду, по прибытии, на момент прибытия
before_arrival: до того как приеду, прежде чем приеду, до приезда, перед пунктом назначения
open_now: еще открыто, еще открыт, еще открыта, все еще открыто, все еще открыт, все еще открыта, открытую, открытое, открытая, открытой, будет открыто, будет открыт, будет открыта, еще работает, все еще работает, будет работать, работают, работающая, работающий, не закрыто, не закрыт, не закрыта, закрывается после
open_arrival: до закрытия, пока не закрылось, пока не закрылся, пока не закрылась
day TODAY: сегодня
day TONIGHT: сегодня вечером, вечером, сегодня ночью
day TOMORROW: завтра
day LATE: допоздна, поздно
weekday MONDAY: понедельник, понедельникам
weekday TUESDAY: вторник, вторникам
weekday WEDNESDAY: среда, среду, средам
weekday THURSDAY: четверг, четвергам
weekday FRIDAY: пятница, пятницу, пятницам
weekday SATURDAY: суббота, субботу, субботам
weekday SUNDAY: воскресенье, воскресеньям
near_me: ближайшую, ближайшей, ближайшего, в этом районе, недалеко отсюда
here: отсюда, здесь, тут, пешком
route: по дороге, во время поездки, в дороге, без крюка, без объезда
filler: мне, меня, что нибудь, где нибудь, место, еще, все, пожалуйста, спасибо, быстро, не, более, больше, чем, крюк, крюка, объезд, расстояние, будет, я, мы, могу, можно, какое, какие, какую, который, которая, которое, бесплатный, бесплатная, хотим, чтобы, было, был, была, по
g EAT: я голоден, я голодна, хочу есть, мы голодны, что нибудь поесть, поесть, перекусить, где поесть, еда, завтрак, обед, ужин, позавтракать, пообедать, поужинать
g DRINK: хочу пить, что нибудь попить, попить, выпить, пиво
c FUEL: заправиться, заправить машину, залить бензин, кончается бензин, топливо, заправку
c CHARGING_STATION: зарядить машину, зарядить электромобиль, зарядка для электромобиля, быстрая зарядка
c PARKING: припарковаться, припарковать машину, где припарковаться, бесплатная парковка, бесплатную парковку, парковку
c ATM: снять деньги, снять наличные, наличные
c TOILETS: туалет, туалеты, общественный туалет, в туалет
c BAKERY: пекарня, пекарни, пекарню, булочная, булочную
c CAR_REPAIR: автосервис, автосервисы, автомастерская, автомеханик, ремонт авто
c HAIRDRESSER: парикмахерская, парикмахерские, парикмахерскую, барбершоп
c AIRPORT: аэропорт, аэропорта, аэропорту, аэропортом
c TOBACCO: табачный магазин, табачная лавка, табак, сигареты
c STATIONERY: канцтовары, магазин канцтоваров, канцелярия
a DOGS: можно с собакой, с собакой, с собаками
a WIFI: с wifi, с вайфаем, бесплатный wifi
near_me: ближайш*
c CAFE: кофе, за кофе, кофейне, кофеен
c BAR: баре, баров
c FUEL: заправк*, заправочную станцию, заправочной станции, заправочные станции, бензоколонк*, бензина
c CHARGING_STATION: зарядную станцию, зарядной станции, зарядных станций, электрозаправк*
c CONVENIENCE: продуктового магазина, продуктовом магазине, магазин, магазины, магазина
c TRAIN_STATION: железнодорожного вокзала, железнодорожном вокзале
c PARKING: парковочное место
c TOILETS: туалет*
c BAKERY: пекарн*, булочн*
c HAIRDRESSER: парикмахерск*
c CAR_REPAIR: автосервис*
[sk]
command: nájdi, nájdi mi, nájsť, hľadám, ukáž, ukáž mi, zobraz, zober ma do, zober ma na, zober ma k, zavez ma do, zavez ma na, naviguj do, naviguj na, naviguj k, trasa do, cesta do, ako sa dostanem do, ako sa dostanem na, kde je, kde sú, kde nájdem, kde môžem, je tu, sú tu
stop: pridaj zastávku, pridať zastávku, zastav pri, zastav na, zastávka, zastávku
arrival: keď dorazím, keď dorazíme, keď prídem, keď prídeme, keď tam budem, pri príchode, v čase príchodu
before_arrival: kým dorazím, kým prídem, pred príchodom, pred cieľom
open_now: ešte otvorené, ešte otvorený, ešte otvorená, stále otvorené, stále otvorený, stále otvorená, otvorenú, má otvorené, majú otvorené, bude otvorené, bude otvorená, nie je zatvorené, zatvára po
open_arrival: kým zatvoria, pred zatvorením
day TODAY: dnes
day TONIGHT: dnes večer, dnes v noci
day TOMORROW: zajtra
day LATE: do neskora, dlho do noci, neskoro
weekday MONDAY: pondelok
weekday TUESDAY: utorok
weekday WEDNESDAY: streda, stredu
weekday THURSDAY: štvrtok
weekday FRIDAY: piatok
weekday SATURDAY: sobota, sobotu
weekday SUNDAY: nedeľa, nedeľu
here: odtiaľto, tu, peši, pešo
route: po ceste, počas jazdy, bez obchádzky
filler: mi, ma, niečo, miesto, ešte, stále, prosím, ďakujem, rýchlo, nie, viac, ako, obchádzka, obchádzky, vzdialenosť, bude, by, že, môžem, nejaký, nejaká, zadarmo, chceme, to
g EAT: som hladný, som hladná, sme hladní, mám hlad, niečo na jedenie, najesť sa, jedlo, raňajky, obed, večera
g DRINK: som smädný, som smädná, niečo na pitie, pivo
c FUEL: natankovať, tankovať, dochádza mi benzín, palivo
c CHARGING_STATION: nabiť auto, nabíjanie, nabíjačka, nabíjačky
c PARKING: zaparkovať, kde zaparkovať, parkovanie zadarmo
c ATM: vybrať peniaze, hotovosť
c TOILETS: záchod, záchody, toaleta, toalety, verejné toalety, wc
c BAKERY: pekáreň, pekárne, pekárstvo
c CAR_REPAIR: autoservis, servis, automechanik
c HAIRDRESSER: kaderníctvo, kaderník, holičstvo
c AIRPORT: letisko, letiska
c TOBACCO: trafika, trafiky, tabak, cigarety
c STATIONERY: papiernictvo
a DOGS: so psom, psy povolené, vstup so psom
a WIFI: s wifi, wifi zadarmo
near_me: najbližš*
c CAFE: kaviarn*, kávu, na kávu
c PHARMACY: lekárn*
c FUEL: benzínk*, benzink*, pumpu, pumpe, pumpy, čerpaciu stanicu, čerpacej stanici, čerpacej stanice, čerpacie stanice
c CHARGING_STATION: nabíjaciu stanicu, nabíjacej stanici, nabíjacie stanice, nabíjačku, nabíjačke
c PARKING: parkovisk*
c HOTEL: ubytovania
c BANK: banku, banke
c POST_OFFICE: poštu, pošte
c TRAIN_STATION: železničnú stanicu, železničnej stanice, železničnej stanici, stanicu, stanice, stanici
c BAKERY: pekárn*, pekárstv*
c TOILETS: toaletu, toalete
c TOBACCO: trafiku, trafike
[sl]
command: najdi, najdi mi, poišči mi, iščem, pokaži, pokaži mi, pelji me do, pelji me v, pelji me na, navigiraj do, pot do, kako pridem do, kako do, kje je, kje so, kje najdem, kje lahko najdem, kje lahko, ali je, ali obstaja
stop: dodaj postanek, dodaj postajo, ustavi se pri, ustavi se na, ustavimo se, postanek
arrival: ko prispem, ko prispemo, ko pridem, ko pridemo, ko bom tam, ob prihodu, ob mojem prihodu
before_arrival: preden prispem, preden pridem, pred prihodom, pred ciljem
open_now: še odprto, še odprt, še odprta, še vedno odprto, še vedno odprt, še vedno odprta, odprto trgovino, odprto lekarno, bo odprto, bo odprta, bo še odprto, bo še odprta, ni zaprto, ni zaprta, zapre po
open_arrival: preden zaprejo, preden se zapre, pred zaprtjem
day TODAY: danes
day TONIGHT: nocoj, danes zvečer
day TOMORROW: jutri
day LATE: do poznega, pozno, pozno v noč
weekday MONDAY: ponedeljek, ponedeljkih
weekday TUESDAY: torek, torkih
weekday WEDNESDAY: sreda, sredo, sredah
weekday THURSDAY: četrtek, četrtkih
weekday FRIDAY: petek, petkih
weekday SATURDAY: sobota, soboto, sobotah
weekday SUNDAY: nedelja, nedeljo, nedeljah
near_me: od tu
here: tukaj, tu, peš
route: na poti tja, med vožnjo, spotoma, brez ovinka, brez obvoza
filler: mi, me, nekaj, nekje, mesto, kraj, še, vedno, prosim, hvala, hitro, ne, več, kot, ovinek, ovinka, obvoz, razdalja, bo, bi, da, lahko, kakšna, kakšno, brezplačen, brezplačno, želimo
g EAT: lačen sem, lačna sem, lačni smo, nekaj za jesti, nekaj za pojesti, jesti, hrana, zajtrk, kosilo, večerja
g DRINK: žejen sem, žejna sem, nekaj za piti, nekaj za popiti, pivo
c FUEL: natočiti gorivo, tankati, zmanjkuje mi goriva, gorivo
c CHARGING_STATION: napolnim avto, polnim avto, napolniti avto, polniti avto, polnjenje avta, hitra polnilnica
c PARKING: parkirati, parkirati avto, brezplačno parkirišče, brezplačno parkiranje
c ATM: dvigniti denar, gotovina
c TOILETS: stranišče, stranišča, wc, javno stranišče
c BAKERY: pekarna, pekarne, pekarno, pekarija
c CAR_REPAIR: avtoservis, avtomehanik, mehanik, servis
c HAIRDRESSER: frizer, frizerski salon, frizerka, brivec
c AIRPORT: letališče, letališča, letališču
c TOBACCO: trafika, trafike, trafiko, cigareti, cigarete
c STATIONERY: papirnica, papirnice, papirnico
a DOGS: psi dovoljeni, s psom, psom prijazno
a WIFI: z wifi, brezplačen wifi
near_me: najbliž*
c CAFE: kavo, na kavo
c PHARMACY: lekarn*
c RESTAURANT: gostiln*
c FUEL: bencinsko črpalko, bencinski črpalki, bencinskih črpalk, črpalko, črpalki, črpalke, bencinskem servisu
c CHARGING_STATION: polnilnic*, polnilno postajo, polnilni postaji, polnilne postaje
c CONVENIENCE: trgovina, trgovino, trgovini, trgovine
c PARKING: parkirišč*
c HOTEL: prenočišč*, nastanitve
c POST_OFFICE: pošto, pošti
c TRAIN_STATION: železniško postajo, železniški postaji, železniške postaje
c BAKERY: pekarn*
c TOBACCO: trafiki
[sv]
command: hitta, hitta en, hitta ett, hitta mig, sök, sök efter, visa, visa mig, jag letar efter, jag söker, ta mig till, kör mig till, navigera till, kör till, åk till, vägbeskrivning till, rutt till, hur kommer jag till, var är, var ligger, var finns, var hittar jag, var kan jag, finns det, finns det en, finns det ett
stop: lägg till ett stopp, lägg till stopp, lägg till ett stopp vid, stanna vid, stanna för, gör ett stopp, ett stopp
arrival: när jag kommer fram, när vi kommer fram, när jag är framme, när vi är framme, när jag anländer, när jag är där, vid ankomst, vid min ankomst
before_arrival: innan jag kommer fram, innan jag är framme, innan ankomst, före destinationen
open_now: fortfarande öppet, fortfarande öppen, fortfarande är öppet, fortfarande är öppen, har öppet, fortfarande har öppet, är öppet, är öppen, håller öppet, inte stängt, inte stängd, inte är stängt, stänger efter
open_arrival: innan det stänger, innan de stänger, före stängning, före stängningsdags
day TODAY: idag, i dag
day TONIGHT: ikväll, i kväll, i natt
day TOMORROW: imorgon, i morgon
day LATE: sent, till sent
weekday MONDAY: måndag, måndagar
weekday TUESDAY: tisdag, tisdagar
weekday WEDNESDAY: onsdag, onsdagar
weekday THURSDAY: torsdag, torsdagar
weekday FRIDAY: fredag, fredagar
weekday SATURDAY: lördag, lördagar
weekday SUNDAY: söndag, söndagar
near_me: på gångavstånd, i krokarna
here: härifrån, här
route: på väg dit, längs resan, på resan, utan omväg, utan omvägar
filler: mig, något, någonstans, ett ställe, ställe, tar, emot, fortfarande, tack, snälla, snabbt, inte, mer, än, omväg, avstånd, kan, vi, gratis, att, om
g EAT: jag är hungrig, vi är hungriga, hungrig, något att äta, äta, mat, frukost, middag
g DRINK: jag är törstig, törstig, något att dricka, öl
c FUEL: tanka, tanka bilen, bränsle
c CHARGING_STATION: ladda bilen, ladda elbilen, snabbladdare, elbilsladdning
c PARKING: parkera, parkera bilen, var kan jag parkera, gratis parkering
c ATM: ta ut pengar, kontanter
c TOILETS: toalett, toaletter, offentlig toalett, wc
c BAKERY: bageri, bagerier
c CAR_REPAIR: bilverkstad, verkstad, mekaniker
c HAIRDRESSER: frisör, frisörer, hårfrisör, barberare
c AIRPORT: flygplats, flygplatsen
c TOBACCO: tobaksaffär, tobaksbutik, cigaretter
c STATIONERY: pappershandel, kontorsmaterial
a DOGS: hundar tillåtna, hundvänlig, hundvänligt, med hund
a WIFI: med wifi, gratis wifi
open_now: öppen, öppna, öppet
c SUPERMARKET: mataffär, mataffären, mataffärer, matbutik
c CAFE: kaffe, fika
c FUEL: bensinstationen, mack, macken
[zh]
command: 找, 找一下, 帮我找, 帮我找一下, 查找, 搜索, 搜一下, 显示, 給我找, 幫我找, 带我去, 帶我去, 导航到, 導航到, 导航去, 去, 我要去, 我想去, 怎么去, 怎麼去, 在哪, 在哪里, 在哪裡, 哪里有, 哪裡有, 哪里可以, 哪裡可以, 有没有, 有沒有
stop: 添加停靠点, 添加途经点, 添加一个途经点, 新增停靠點, 新增途經點, 加一个停靠点, 顺路去, 順路去, 中途停
arrival: 到达时, 到達時, 我到的时候, 我到的時候, 我到达时, 我到達時, 我到那里时, 到的时候, 到的時候, 抵达时, 抵達時, 等我到
before_arrival: 到达之前, 到達之前, 我到之前, 到之前
open_now: 还开着, 還開著, 还开门, 還開門, 还在营业, 還在營業, 仍在营业, 仍然营业, 开着, 開著, 开门, 開門, 开着的, 開著的, 没关门, 沒關門, 開放
open_arrival: 关门前, 關門前, 关门之前, 打烊前
day TODAY: 今天
day TONIGHT: 今晚, 今天晚上
day TOMORROW: 明天
day LATE: 深夜, 到很晚, 很晚
weekday MONDAY: 星期一, 周一, 週一, 礼拜一
weekday TUESDAY: 星期二, 周二, 週二, 礼拜二
weekday WEDNESDAY: 星期三, 周三, 週三, 礼拜三
weekday THURSDAY: 星期四, 周四, 週四, 礼拜四
weekday FRIDAY: 星期五, 周五, 週五, 礼拜五
weekday SATURDAY: 星期六, 周六, 週六, 礼拜六
weekday SUNDAY: 星期天, 星期日, 周日, 週日, 礼拜天
near_me: 这附近, 這附近, 这里, 這裡, 离这里, 離這裡, 离我, 步行可到, 走路能到
route: 顺路, 順路, 顺路的, 在路上, 路线沿途, 不绕路, 不繞路
filler: 家, 间, 間, 地方, 还, 還, 仍, 能, 可以, 会, 會, 是, 吗, 嗎, 呢, 以内, 以內, 之内, 内, 以后, 以後, 之后, 之後, 还在, 不超过, 不超過, 绕路, 繞路, 距离, 距離, 谢谢, 謝謝, 免费, 免費, 免费的, 要, 时候, 時候, 点, 吃, 我们, 我們, 了, 一下, 分钟的, 要去, 做
g EAT: 我饿了, 我餓了, 饿了, 餓了, 吃的, 吃饭, 吃飯, 吃东西, 吃東西, 吃点东西, 早餐, 午餐, 晚餐, 美食
g DRINK: 我渴了, 渴了, 喝的, 喝东西, 喝東西, 啤酒
c FUEL: 加油, 给车加油, 給車加油, 没油了, 沒油了
c CHARGING_STATION: 给车充电, 給車充電, 充电, 充電, 快充
c PARKING: 停车, 停車, 免费停车场, 免費停車場, 停车位, 停車位
c ATM: 取钱, 取錢, 取现金, 现金, 現金
c TOILETS: 厕所, 廁所, 洗手间, 洗手間, 卫生间, 衛生間, 公共厕所, 公厕
c BAKERY: 面包店, 麵包店, 烘焙店
c CAR_REPAIR: 汽车修理, 汽車修理, 修车, 修車, 修车店, 汽修店
c HAIRDRESSER: 理发店, 理髮店, 美发店, 美髮店
c AIRPORT: 机场, 機場
c TOBACCO: 烟草店, 煙草店, 香烟, 香煙, 买烟
c STATIONERY: 文具店, 文具
a DOGS: 可以带狗, 可以帶狗, 宠物友好, 寵物友好
a WIFI: 有wifi, 有wifi的, 免费wifi
"""

    private val blocks: Map<String, String> = buildMap {
        for (block in TEXT.split("\n[").drop(1)) put(block.substringBefore(']'), block.substringAfter(']'))
    }

    fun textFor(language: String): String = blocks[language].orEmpty()
}
