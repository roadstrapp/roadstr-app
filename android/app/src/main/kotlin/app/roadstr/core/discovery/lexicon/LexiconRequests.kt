package app.roadstr.core.discovery.lexicon

/**
 * How people phrase a request, apart from the place they want: the command ("take me to"), the stop
 * on the way ("add a stop"), the arrival ("when I get there"), days, and everyday ways to say what
 * they need ("I'm hungry"). Each line is one building block; the parser combines them in any order,
 * so no whole sentence has to be listed. Collected from the examples Google Maps and Waze publish and
 * from everyday speech. Phrases to test go in `requests.tsv`, next to the parser test.
 *
 * The lines are read right after the vocabulary of the same language, in the same format.
 */
internal object LexiconRequests {
    private const val EN = """
command: find, find me, find us, search for, look for, looking for, show me, show us, get me, get me to, give me, take me to, take us to, take me, bring me to, drive me to, drive to, navigate to, navigate me to, navigate, go to, head to, let s go to, directions to, get directions to, route to, how do i get to, i want to go to, i need to go to, where is, where s, where are, where can i find, where can i get, where can i, is there, are there, can you find, can you find me, could you find me, can you show me, i m looking for, i am looking for, what s, what is, what are, do you know, recommend, suggest, list, locate
stop: add a stop, add a stop at, add a stop for, add stop, add stop at, make a stop, make a stop at, make a quick stop, stop at, stop by, stop for, stop off at, stop off, pull over for, pit stop, quick stop, a stop
open: open, opened, closes after, closing after, close after, still open, stay open, stays open, be open, still be open, will be open, will still be open, opening, not closed, isn t closed, won t be closed, not be closed, doesn t close, won t close, don t close
open_arrival: before it closes, before they close, before closing, before closing time, open in time
arrival: when i get there, when we get there, when i arrive, when we arrive, by the time i get there, by the time we get there, by the time i arrive, by the time we arrive, once i get there, once i arrive, once i m there, when i m there, when i reach it, on arrival, at arrival, upon arrival, at my eta, by my eta, at my arrival, for when i get there, for when i arrive
before_arrival: before i get there, before we get there, before i arrive, before we arrive, before my arrival, before my destination, before the destination
day TODAY: today
day TONIGHT: tonight, this evening
day TOMORROW: tomorrow
day LATE: late, until late, late at night, late night
weekday MONDAY: monday, mondays
weekday TUESDAY: tuesday, tuesdays
weekday WEDNESDAY: wednesday, wednesdays
weekday THURSDAY: thursday, thursdays
weekday FRIDAY: friday, fridays
weekday SATURDAY: saturday, saturdays
weekday SUNDAY: sunday, sundays
near_me: near us, nearby me, round here, round me, closest to me, nearest to me, nearest one, closest one, closeby, in the area, in this area, in the neighborhood, in the neighbourhood, in the vicinity, not far, not too far, not far from here, within walking distance, walking distance, right here, from here, from me
here: around, walkable, local, here
route: on route, on the route, off my route, off the route, off route, from my route, on our way, on my way, on our route, along our route, along the road, along the drive, along my drive, during the trip, during my trip, during the drive, on the road, on the way there, on my way there, on this trip, without a detour, without a big detour, without leaving my route, that s on the way, not off my route, off the highway
near_dest: near where i m going, where i m going, close to the destination, around my destination, around the destination, by my destination, close to where i m going
filler: show, search, that s, that has, that have, that serves, serves, serving, serve, has, have, having, with a, something, somewhere, someplace, a place, a place to, a place for, some place, a spot, spot, spots, good spots, places, options, option, close, one, ones, just, quick, quickly, now, right, will, would, should, it, it s, s, t, m, be, still, and that, which is, get, us, my, on, by, not, doesn, don, won, too, more, very, really, nice, great, decent, top rated, best rated, highly rated, well rated, popular, budget friendly, budget, affordable, inexpensive, low cost, lowest price, lowest prices, cheapest, cheaper, reasonably priced, trip, away, detour, extra, longer, add, adds, adding, thanks, thank you, hey, ok, okay, could, can, you, let s, gonna, going, stop, also, if possible, asap
g EAT: hungry, i m hungry, starving, i m starving, bite, a bite, a bite to eat, bite to eat, grab a bite, something to eat, get food, brunch, snack, snacks, breakfasts, lunches, dinners, food places, food options, places to eat, eating
g DRINK: thirsty, i m thirsty, something to drink, beer, beers, cocktails, cocktail
g LODGING: a place to sleep, somewhere to stay, place to sleep, places to stay, a room, rooms, spend the night, sleep
c CAFE: espresso, cappuccino, coffees, cafeteria, coffee place, coffee places, coffee stop, grab a coffee, get coffee
c FUEL: fill up, refuel, refuel the car, need gas, get gas, i need gas, low on fuel, low on gas, running out of gas, running out of fuel, out of gas, petrol pump, petrol pumps, gas pump, service station, service stations, gasoline
c CHARGING_STATION: charge my car, charge the car, recharge, recharge my car, charging, charging point, charging points, charge points, ev station, ev stations, ev charging station, ev charging stations, fast charger, fast chargers, supercharger, superchargers
c PARKING: where can i park, can i park, where do i park, where should i park, park my car, park the car, place to park, somewhere to park, parking spot, parking spots, parking space, parking spaces, parking lots, where to park, free parking
c TOILETS: need to pee, i need to pee, pee, loo, bathrooms, public toilets, public restroom, public restrooms, rest room
c ATM: withdraw money, withdraw cash, get cash, cash, cash point nearby
c PHARMACY: medicine, medicines
c HOSPITAL: er, a and e, emergency, emergency department, urgent care
c TOBACCO: tobacconist, tobacconists, tobacco shop, smoke shop, cigarettes
c STATIONERY: stationery shop, stationery store, stationer, stationery
a DOGS: dog friendly, dogs allowed, dogs welcome, pet friendly, pets allowed, with my dog, with a dog, allows dogs
"""

    private const val IT = """
command: trova, trovami, trovaci, trovare, trovarmi, cerca, cercami, cercare, sto cercando, stiamo cercando, cerco, mostra, mostrami, fammi vedere, dammi, portami, portami a, portami al, portami allo, portami alla, portami all, portami ai, portami in, portami da, accompagnami a, accompagnami al, vai a, vai al, vai alla, vai all, vai in, andiamo a, andiamo al, andiamo alla, andiamo in, naviga verso, naviga fino a, naviga a, indicazioni per, indicazioni stradali per, percorso per, come arrivo a, come arrivo al, come arrivo alla, come si arriva a, voglio andare a, voglio andare al, voglio andare alla, voglio andare in, devo andare a, devo andare al, devo andare alla, devo andare in, dov è, dove sono, dove si trova, dove posso trovare, dove trovo, dove posso, dove si può, c è, ci sono, mi trovi, puoi trovarmi, puoi trovare, puoi cercare, mi serve, mi servirebbe, ho bisogno di, avrei bisogno di, consigliami, suggeriscimi, qual è, quali sono, conosci, individua
stop: aggiungi una sosta, aggiungi sosta, aggiungi una sosta per, aggiungi una fermata, aggiungi fermata, aggiungi una tappa, aggiungi tappa, fai una sosta, fare una sosta, facciamo una sosta, fermati, fermiamoci, fermarmi, fermarci, voglio fermarmi, vorrei fermarmi, mi fermo, una sosta, sosta, una tappa, tappa
open_now: apre, aprono, chiude dopo, chiudono dopo, chiuda dopo, ancora aperto, ancora aperta, ancora aperti, ancora aperte, resta aperto, rimane aperto, non chiuso, non chiusa, non sia chiuso, non sia chiusa, non siano chiusi, non chiuda, non chiudano, non chiude
open_arrival: prima che chiuda, prima che chiudano, prima della chiusura, prima che chiude, faccio in tempo, aperto in tempo
arrival: quando arrivo, quando arriviamo, quando arriverò, quando arriveremo, quando ci arrivo, quando ci arriviamo, quando sono lì, quando sarò lì, quando sarò arrivato, quando sarò arrivata, al mio arrivo, all arrivo, per quando arrivo, per quando arriviamo, per quando ci arrivo, appena arrivo, una volta arrivato, una volta arrivati, all ora in cui arrivo, all orario di arrivo, all ora di arrivo, nel momento in cui arrivo
before_arrival: prima che arrivo, prima che arrivi, prima che arriviamo, prima che io arrivi, prima del mio arrivo, prima di arrivare, prima dell arrivo, prima della destinazione, prima di arrivare a destinazione
day TODAY: oggi
day TONIGHT: stasera, questa sera, stanotte
day TOMORROW: domani
day LATE: fino a tardi, tardi, a tarda notte, a tarda sera, di notte
weekday MONDAY: lunedì
weekday TUESDAY: martedì
weekday WEDNESDAY: mercoledì
weekday THURSDAY: giovedì
weekday FRIDAY: venerdì
weekday SATURDAY: sabato
weekday SUNDAY: domenica, domeniche
near_me: in zona, qui in zona, in questa zona, qui intorno, qui attorno, qui nei dintorni, da queste parti, più vicini, più vicine, i più vicini, le più vicine, vicini a me, vicina a me, vicine a me, vicino a noi, vicino a qui, da qui, poco lontano, non lontano, non troppo lontano, raggiungibile a piedi, a piedi, nel quartiere
here: attorno, qui
route: lungo il viaggio, lungo il mio percorso, lungo la mia strada, lungo la via, lungo il cammino, durante il viaggio, durante il percorso, durante il tragitto, durante il tragitto, per strada, strada facendo, di strada, di passaggio, sul mio percorso, sulla mia strada, sulla rotta, sulla via, nel tragitto, nel percorso, in viaggio, mentre vado, senza deviazioni, senza deviare, senza deviare troppo, senza allungare, senza allungare troppo, senza uscire dal percorso, in autostrada
near_dest: vicino a dove vado, vicino a dove sto andando, dove sto andando, vicino al mio arrivo, intorno alla destinazione, attorno alla destinazione, nei dintorni della destinazione, nella zona di arrivo
filler: che sia, sia, siano, che abbia, abbia, abbiano, che ha, ha, hanno, che faccia, che facciano, faccia, facciano, fa, fanno, fare, che serve, che serva, serva, servono, che servono, che offra, si, sul, sulla, su, questo, questa, qualche, qualcosa, qualcuno, un po, posto, un posto, posti, posticino, un posticino, locale, locali, opzioni, opzione, vicino, veloce, velocemente, rapido, rapida, anche, ancora, sarà, essere, è, non, più, troppo, molto, davvero, bel, bello, bella, buoni, buone, ottima, ottimi, ottime, ben recensito, ben recensiti, con buone recensioni, recensioni, più votati, consigliato, consigliati, conveniente, convenienti, poco costoso, poco costosi, a buon prezzo, buon prezzo, prezzi bassi, prezzo più basso, prezzi più bassi, meno caro, meno cari, più economico, più economici, economica, economici, economiche, low cost, viaggio, strada, allunghi, allungare, allunga, faccia allungare, deviazione, deviazioni, distanza, lontano, grazie, per favore, per piacere, ciao, ehi, ok, puoi, potresti, posso, dobbiamo, vogliamo, devo, noi, me, tipo, di turno
g EAT: ho fame, abbiamo fame, sono affamato, mangiare qualcosa, qualcosa da mangiare, mangiare un boccone, dove mangiare, colazioni, pranzare, cenare, pranzi, cene, merenda, brunch, spuntini, fare colazione, fare pranzo
g DRINK: ho sete, abbiamo sete, qualcosa da bere, birra, una birra, cocktail
g LODGING: dormire, passare la notte, posto per dormire, dove dormire, una stanza, camera, camere
c CAFE: espresso, un espresso, prendere un caffè, bere un caffè, cappuccino, cornetto e caffè, bar caffè
c FUEL: fare benzina, fare rifornimento, fare il pieno, fare gasolio, sono a secco, sono in riserva, in riserva, finendo la benzina, pompe di benzina, stazioni di servizio, distributori di benzina, area di servizio, aree di servizio, autogrill
c CHARGING_STATION: ricaricare l auto, ricaricare la macchina, caricare la macchina, caricare l auto, stazioni di ricarica, colonnina di ricarica, colonnine di ricarica, punti di ricarica, ricarica, ricariche
c PARKING: parcheggiare, parcheggiare la macchina, parcheggiare l auto, dove parcheggiare, posto auto, posto per parcheggiare, parcheggio gratuito, parcheggi gratuiti, parcheggio libero
c TOILETS: fare pipì, fare la pipì, andare in bagno, bagno pubblico, servizi igienici, wc
c ATM: prelevare, prelevare contanti, prelevare soldi, contanti, bancomat atm, sportelli bancomat
c PHARMACY: farmaci, medicine, medicinali
c HOSPITAL: ospedale più vicino, emergenza
c BUTCHER: macellai
c TOBACCO: tabaccaio, tabaccai, tabaccheria, tabaccherie, tabacchi, tabacchino, sigarette
c STATIONERY: cartoleria, cartolerie, cancelleria
a DOGS: accetta cani, accettano cani, cani ammessi, animali ammessi, pet friendly, dog friendly, con il cane, col cane, con cane
a VEGAN: opzioni vegane, piatti vegani
a VEGETARIAN: opzioni vegetariane, piatti vegetariani
"""

    private const val DE = """
command: finde mir, zeig, zeig mir, zeige mir, such, such mir, suche mir, bring mich zu, bring mich zum, bring mich zur, bring mich nach, fahr zu, fahr zum, fahr zur, fahr nach, fahre nach, navigiere zu, navigiere zum, navigiere zur, navigiere nach, navigier zu, navigier nach, route nach, route zu, route zum, weg nach, weg zum, ich suche, ich brauche, ich möchte zu, ich möchte nach, ich will zu, ich will nach, wo ist, wo sind, wo finde ich, wo gibt es, wo kann ich, gibt es, wie komme ich zu, wie komme ich zum, wie komme ich nach
stop: stopp hinzufügen, zwischenstopp hinzufügen, zwischenstopp, füge einen stopp hinzu, füge einen zwischenstopp hinzu, zwischenhalt, halt an, anhalten, einen stopp, stopp
open_now: noch offen, noch geöffnet, auf hat, noch auf hat, offen hat, geöffnet hat, geöffnete, geöffneten, geöffneter, geöffnetes, offene, offenen, offener, offenes, schließt nach, schließen nach, nicht geschlossen, nicht zu
open_arrival: bevor es schließt, bevor sie schließen, vor ladenschluss
arrival: wenn ich ankomme, wenn wir ankommen, wenn ich da bin, wenn ich dort bin, wenn ich dort ankomme, bis ich da bin, bis ich ankomme, bei ankunft, bei meiner ankunft, zur ankunftszeit
before_arrival: bevor ich ankomme, bevor wir ankommen, vor der ankunft, vor dem ziel
day TODAY: heute
day TONIGHT: heute abend, heute nacht
day TOMORROW: morgen
day LATE: spät, bis spät, spätabends, nachts
weekday MONDAY: montag, montags
weekday TUESDAY: dienstag, dienstags
weekday WEDNESDAY: mittwoch, mittwochs
weekday THURSDAY: donnerstag, donnerstags
weekday FRIDAY: freitag, freitags
weekday SATURDAY: samstag, samstags, sonnabend
weekday SUNDAY: sonntag, sonntags
near_me: nicht weit, nicht weit von hier, in dieser gegend, in der gegend, zu fuß erreichbar, von hier
here: hier
route: während der fahrt, am weg, auf meinem weg, auf dem weg dorthin, auf der strecke, ohne umweg, ohne großen umweg
near_dest: in der nähe von meinem ziel, wo ich hinfahre
filler: etwas, was, irgendwo, ort, einen ort, platz, hat, haben, anbietet, bietet, serviert, noch, ist, sind, mir, mich, uns, optionen, preiswert, günstig, günstige, günstiges, günstigste, billigste, gut bewertet, gut bewertete, umweg, entfernung, bitte, danke, hallo, ok, kann, können, kannst, du, nicht, mehr, als, auch, schnell, schnelle, wird, sein
g EAT: ich habe hunger, hunger, was zu essen, etwas zu essen, brunch
g DRINK: ich habe durst, durst, etwas zu trinken, bier
c CAFE: espresso, cappuccino, kaffee trinken
c FUEL: tanken, volltanken, sprit
c CHARGING_STATION: auto laden, auto aufladen, aufladen, schnelllader
c PARKING: parken, auto parken, kostenlose parkplätze, kostenloser parkplatz
c TOILETS: aufs klo, klo
c ATM: geld abheben, bargeld
c TOBACCO: tabakladen, trafik, tabakwaren, zigaretten
c STATIONERY: schreibwarenladen, schreibwaren
a DOGS: hunde erlaubt, hundefreundlich, mit hund, hundefreundliches
"""

    private const val FR = """
command: trouve moi, trouver moi, montre moi, montre, affiche, emmène moi à, emmène moi au, emmène moi chez, amène moi à, amène moi au, va à, va au, aller à, aller au, aller chez, naviguer vers, navigue vers, itinéraire vers, itinéraire pour, je cherche, je veux aller à, je veux aller au, je voudrais, j ai besoin de, j ai besoin d, où est, où sont, où se trouve, où trouver, où puis je trouver, où puis je, où je peux, y a t il, est ce qu il y a, il y a t il, comment aller à, comment aller au
stop: ajoute un arrêt, ajouter un arrêt, ajoute une étape, ajouter une étape, faire une pause, un arrêt, arrête toi, arrêtons nous, m arrêter
open_now: ferme après, ferment après, encore ouvert, encore ouverte, toujours ouvert, toujours ouverte, qui ouvre, pas fermé, pas fermée, soit ouvert, soit ouverte
open_arrival: avant la fermeture, avant que ça ferme, avant qu il ferme
arrival: à mon arrivée, à notre arrivée, à l heure d arrivée, quand j arrive, quand j arriverai, quand on arrive, quand nous arriverons, quand j y serai, lorsque j arrive, lorsque j arriverai, d ici mon arrivée
before_arrival: avant d arriver, avant mon arrivée, avant la destination, avant l arrivée
day TODAY: aujourd hui
day TONIGHT: ce soir, cette nuit
day TOMORROW: demain
day LATE: tard, jusqu à tard, tard le soir, la nuit
weekday MONDAY: lundi, lundis
weekday TUESDAY: mardi, mardis
weekday WEDNESDAY: mercredi, mercredis
weekday THURSDAY: jeudi, jeudis
weekday FRIDAY: vendredi, vendredis
weekday SATURDAY: samedi, samedis
weekday SUNDAY: dimanche, dimanches
near_me: d ici, par ici, pas loin, pas trop loin, pas loin d ici, dans le quartier, accessible à pied, à pied, les plus proches
here: ici
route: pendant le trajet, pendant le voyage, sur mon chemin, sur mon trajet, sur mon itinéraire, en route, sans détour, sans grand détour
near_dest: là où je vais, près de là où je vais
filler: quelque chose, quelque part, un endroit, endroit, endroits, options, option, sert, servent, propose, proposent, ont, ait, est, soit, encore, me, mon, ma, on, ne, n, pas, plus, moins cher, moins chère, le moins cher, abordable, abordables, économique, bien noté, bien notés, détour, distance, s il te plaît, s il vous plaît, merci, bonjour, ok, peux, tu, rapide, aussi, qu
g EAT: j ai faim, on a faim, quelque chose à manger, à manger, brunch, casse croûte
g DRINK: j ai soif, quelque chose à boire, à boire, bière
c CAFE: expresso, un expresso, prendre un café, boire un café
c FUEL: faire le plein, faire de l essence, prendre de l essence, mettre de l essence, aire de service
c CHARGING_STATION: recharger ma voiture, recharger la voiture, recharger, charger la voiture
c PARKING: me garer, se garer, garer ma voiture, où me garer, parking gratuit, parkings gratuits
c TOILETS: aller aux toilettes, faire pipi
c ATM: retirer de l argent, retirer du liquide
c TOBACCO: tabac, bureau de tabac, buraliste, cigarettes
c STATIONERY: papeterie, papeteries
a DOGS: chiens acceptés, chien accepté, chiens admis, avec mon chien, avec un chien, accepte les chiens
"""

    private const val ES = """
command: encuéntrame, encuentra me, búscame, busca, muéstrame, muestra, enséñame, llévame a, llévame al, ve a, ve al, ir a, ir al, vamos a, vamos al, navega a, navega hasta, navegar a, cómo llegar a, cómo llegar al, cómo llego a, cómo llego al, indicaciones para, ruta a, ruta hacia, estoy buscando, necesito, quiero ir a, quiero ir al, quisiera, dónde está, dónde están, dónde hay, dónde puedo encontrar, dónde puedo, hay algún, hay alguna, recomiéndame
stop: añade una parada, añadir una parada, añadir parada, agrega una parada, agregar una parada, hacer una parada, haz una parada, una parada, parar en, parar a, parar para
open_now: cierra después, cierre después, cierran después, todavía abierto, todavía abierta, aún abierto, aún abierta, siga abierto, siga abierta, sigue abierto, esté abierto, esté abierta, estén abiertos, que abra, que abre, no cerrado, no esté cerrado, no cierre
open_arrival: antes de que cierre, antes de que cierren, antes del cierre
arrival: cuando llegue, cuando lleguemos, cuando llego, cuando esté allí, cuando esté ahí, a mi llegada, a la llegada, al llegar, para cuando llegue, a la hora de llegada
before_arrival: antes de llegar, antes de que llegue, antes de mi llegada, antes del destino
day TODAY: hoy
day TONIGHT: esta noche
day TOMORROW: mañana
day LATE: tarde, hasta tarde, de noche, de madrugada
weekday MONDAY: lunes
weekday TUESDAY: martes
weekday WEDNESDAY: miércoles
weekday THURSDAY: jueves
weekday FRIDAY: viernes
weekday SATURDAY: sábado, sábados
weekday SUNDAY: domingo, domingos
near_me: de aquí, por la zona, en la zona, en esta zona, no muy lejos, no lejos, a pie, a poca distancia, los más cercanos, más cerca
here: aquí, cerca, cercanías
route: durante el trayecto, de camino, de paso, en mi camino, en ruta, sin desviarme, sin desvíos, sin desvío
near_dest: cerca de donde voy, donde voy
filler: algo, alguno, un sitio, sitio, sitios, un lugar, lugar, lugares, opciones, opción, tenga, tengan, tiene, tienen, sirva, sirvan, sirve, sirven, ofrezca, esté, sea, siga, está, me, no, más, muy, buenos, buenas, económico, económica, económicos, barata, baratos, baratas, más barato, más barata, más baratos, asequible, bien valorado, bien valorados, desvío, distancia, por favor, gracias, hola, ok, puedes, puedo, también, rápido, rápida, se, viaje, alargue
g EAT: tengo hambre, tenemos hambre, algo de comer, algo para comer, brunch, merienda, tapear
g DRINK: tengo sed, algo de beber, algo para beber, cerveza, cervezas, cañas
c CAFE: espresso, expreso, tomar un café, tomar café
c FUEL: echar gasolina, poner gasolina, repostar, llenar el tanque, llenar el depósito, área de servicio
c CHARGING_STATION: cargar el coche, recargar el coche, cargar el carro, cargar mi coche
c PARKING: aparcar, estacionar, dónde aparcar, dónde estacionar, aparcamiento gratuito, parking gratis, aparcar el coche
c TOILETS: ir al baño, hacer pis
c ATM: sacar dinero, retirar dinero, efectivo
c TOBACCO: estanco, estancos, tabaquería, cigarrillos
c STATIONERY: papelería, papelerías
a DOGS: admiten perros, admite perros, se admiten perros, con perro, con mi perro, acepta perros, aceptan perros
"""

    private const val PT = """
command: encontra, encontre, encontra me, encontre me, mostra, mostra me, mostre, mostre me, procura, procure, leva me a, leva me ao, leva me à, leve me a, leve me ao, me leve para, me leva para, vai para, vá para, ir para, ir ao, navegar para, navega para, navegue para, como chegar a, como chegar ao, como chegar à, direções para, rota para, estou à procura de, estou procurando, preciso de, quero ir a, quero ir ao, quero ir para, queria, gostaria de, onde fica, onde está, onde há, onde tem, onde posso encontrar, onde posso, há algum, há alguma, tem algum, tem alguma
stop: adiciona uma paragem, adicionar uma paragem, adicionar paragem, adiciona uma parada, adicionar uma parada, adicionar parada, fazer uma paragem, fazer uma parada, uma paragem, uma parada, parar em, parar no, parar na, parar para
open_now: fecha depois, feche depois, fecham depois, ainda aberto, ainda aberta, ainda abertos, esteja aberto, esteja aberta, ainda esteja aberto, ainda esteja aberta, estejam abertos, não fechado, não esteja fechado, não feche
open_arrival: antes de fechar, antes que feche, antes do fecho
arrival: quando eu chegar, quando chegar, quando chegarmos, quando lá chegar, quando eu estiver lá, à minha chegada, na minha chegada, à chegada, na chegada, à hora de chegada
before_arrival: antes de chegar, antes de eu chegar, antes da chegada, antes do destino
day TODAY: hoje
day TONIGHT: hoje à noite, esta noite, essa noite
day TOMORROW: amanhã
day LATE: até tarde, tarde da noite, de madrugada
weekday MONDAY: segunda feira, segunda
weekday TUESDAY: terça feira, terça
weekday WEDNESDAY: quarta feira, quarta
weekday THURSDAY: quinta feira, quinta
weekday FRIDAY: sexta feira, sexta
weekday SATURDAY: sábado, sábados
weekday SUNDAY: domingo, domingos
near_me: por perto, não muito longe, não longe, a pé, mais próximos, mais próximas, mais perto, na zona, nesta zona, na região
here: aqui, daqui, perto
route: durante o percurso, durante o trajeto, no meu caminho, a caminho, pelo caminho, de passagem, no meu percurso, sem desvio, sem desvios
near_dest: perto de onde vou, para onde vou
filler: algo, alguma coisa, algum, alguma, um sítio, sítio, um lugar, lugar, lugares, opções, opção, tenha, tenham, tem, sirva, sirvam, serve, servem, ofereça, esteja, seja, ainda, me, não, mais, muito, bons, boas, barata, baratos, baratas, mais barato, mais barata, mais baratos, económico, econômico, bem avaliado, bem avaliados, desvio, distância, por favor, obrigado, obrigada, olá, ok, pode, posso, também, rápido, rápida, se, viagem
g EAT: tenho fome, estou com fome, algo para comer, alguma coisa para comer, brunch, lanche, lanchar
g DRINK: tenho sede, estou com sede, algo para beber, cerveja, chope
c CAFE: expresso, tomar um café, tomar café, beber um café
c FUEL: abastecer, pôr gasolina, meter gasolina, colocar gasolina, encher o tanque, encher o depósito, área de serviço
c CHARGING_STATION: carregar o carro, recarregar o carro, carregar o meu carro
c PARKING: estacionar, estacionar o carro, onde estacionar, estacionamento gratuito, estacionamento grátis
c TOILETS: ir à casa de banho, ir ao banheiro, fazer xixi
c ATM: levantar dinheiro, sacar dinheiro, dinheiro vivo
c TOBACCO: tabacaria, tabacarias, cigarros
c STATIONERY: papelaria, papelarias
a DOGS: aceita cães, aceitam cães, cães permitidos, com cão, aceita cachorro, aceita cachorros, pet friendly
"""

    private const val NL = """
command: vind me, zoek me, zoek naar, laat zien, toon, toon me, geef me, breng me naar, ga naar, rij naar, navigeer naar, navigeer me naar, route naar, routebeschrijving naar, ik zoek, ik ben op zoek naar, op zoek naar, ik heb nodig, ik wil naar, ik moet naar, waar is, waar zijn, waar vind ik, waar kan ik, is er een, zijn er, hoe kom ik bij, hoe kom ik in
stop: voeg een stop toe, stop toevoegen, voeg een tussenstop toe, tussenstop toevoegen, tussenstop, een stop, stoppen bij, stop bij, stop voor
open_now: sluit na, sluiten na, nog open, nog geopend, open is, nog open is, open zijn, niet gesloten, niet dicht
open_arrival: voor het sluit, voordat het sluit, voor sluitingstijd
arrival: als ik aankom, als we aankomen, als ik er ben, als ik daar ben, wanneer ik aankom, wanneer ik er ben, bij aankomst, bij mijn aankomst, tegen de tijd dat ik aankom, tegen de tijd dat ik er ben
before_arrival: voordat ik aankom, voor ik aankom, voor mijn aankomst, voor de bestemming
day TODAY: vandaag
day TONIGHT: vanavond, vannacht
day TOMORROW: morgen
day LATE: laat, tot laat, s nachts
weekday MONDAY: maandag, maandags
weekday TUESDAY: dinsdag, dinsdags
weekday WEDNESDAY: woensdag, woensdags
weekday THURSDAY: donderdag, donderdags
weekday FRIDAY: vrijdag, vrijdags
weekday SATURDAY: zaterdag, zaterdags
weekday SUNDAY: zondag, zondags
near_me: niet ver, niet te ver, niet ver van hier, op loopafstand, in deze buurt
here: hier, hiervandaan
route: tijdens de rit, op mijn weg, op de weg ernaartoe, zonder omweg, zonder grote omweg
near_dest: waar ik heen ga, in de buurt van mijn bestemming
filler: iets, ergens, een plek, plek, plekken, opties, optie, heeft, hebben, serveert, nog, is, zijn, mij, me, ons, niet, meer, dan, heel, betaalbaar, betaalbare, goedkoopste, goed beoordeeld, goed beoordeelde, omweg, afstand, alsjeblieft, alstublieft, bedankt, hallo, ok, kun, kan, je, ook, snel, snelle, om
g EAT: ik heb honger, honger, iets te eten, wat te eten, brunch
g DRINK: ik heb dorst, dorst, iets te drinken, bier, biertje
c CAFE: espresso, cappuccino, koffie drinken
c FUEL: tanken, voltanken
c CHARGING_STATION: auto opladen, auto laden, opladen, snellader, snelladers
c PARKING: parkeren, auto parkeren, gratis parkeren
c TOILETS: naar de wc, plassen
c ATM: geld opnemen, contant geld
c TOBACCO: tabakswinkel, sigarettenwinkel, sigaretten
c STATIONERY: kantoorboekhandel
a DOGS: honden toegestaan, hondvriendelijk, met hond, honden welkom
"""

    private val full: Map<String, String> =
        mapOf("en" to EN, "it" to IT, "de" to DE, "fr" to FR, "es" to ES, "pt" to PT, "nl" to NL)

    fun textFor(language: String): String = full[language] ?: LexiconRequestsCore.textFor(language)
}
