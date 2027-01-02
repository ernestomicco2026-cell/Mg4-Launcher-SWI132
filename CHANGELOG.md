# MG4 Launcher SWI132 — versioni / changelog

[Italiano](#italiano) · [English](#english)

## Italiano

#### 1.0.4
Correzioni
- Levetta destra del volante: la rotella del volume non cambia più stazione o brano, e le frecce avanti e indietro funzionano di nuovo (nella 1.0.3 i codici del volume erano letti come avanti e indietro). I codici del volume imparati per sbaglio nel Controllo funzioni si cancellano da soli
- I fari accesi si vedono di nuovo sulla figura dell'auto, con la voce «Luci e gomme» attiva (l'auto segnala solo «luci accese», senza distinguere posizione e anabbaglianti)
- La temperatura delle gomme, se attivata, si aggiorna anche in marcia: ogni 10 secondi, solo con la home davanti, mai in retromarcia
- Il grafico dei consumi non si interrompe più a bassa velocità (ora si disegna da circa 2 km/h). Corretto da rocchellid
- Musica USB: copertine dei brani quando l'auto le fornisce (dalla sessione media della USB, mai dai file della chiavetta), e titoli in turco scritti con la codifica turca mostrati correttamente quando la lingua è il turco

#### 1.0.3
Novità
- Grafico dei consumi (contributo di rocchellid), in Impostazioni › Home, spento di serie: scheda «Consumi» accanto a Mappa e Media, nel riquadro dell'auto al posto della figura, oppure nel pannello Media sotto la musica. Scala fissa da −10 a 30 kWh/100 km, recupero in frenata sotto lo zero in verde, media dall'accensione; riparte da zero a ogni accensione e legge la potenza solo quando è acceso
- Collegamento con MG4 Radio (dalla 0.1.9): se è installata, home e app mostrano la stessa stazione, lo stesso testo, le stesse preferite e gli stessi loghi, e i tasti del launcher comandano MG4 Radio. Senza MG4 Radio il launcher fa da solo come prima
- Elenco dei brani della chiavetta USB nel pannello di destra, con il brano in onda evidenziato: un tocco per ascoltarne un altro (fino a 500 brani)
- Opzione «Musica nella barra in basso: Sempre / Solo se non è già nella home» in Barra in basso, di serie «Sempre»: con la seconda scelta, quando il pannello Media è aperto, i tasti del clima usano tutta la barra
- Modalità officina comune a tutte le app MG4, in Impostazioni › Sistema: un solo interruttore per 1, 3 o 7 giorni, che qualunque app MG4 o lo Store possono accendere e terminare. Se era attiva la vecchia officina del launcher, passa a quella comune
- Il tema giorno/notte deciso dal launcher è disponibile anche per le altre app MG4

Correzioni
- Levetta destra del volante: avanti, indietro e pressione (play/pausa) tornano a funzionare con radio, USB, USB 2, Bluetooth e app in riproduzione. Se l'auto non risponde entro mezzo secondo, il comando lo dà il launcher; mai in retromarcia, durante le chiamate o con Android Auto/CarPlay. Con le preferite la radio passa tra le preferite
- Loghi radio: le parole generiche («radio», «FM», «the», «die»…) non bastano più per abbinare un logo; il «#» davanti ai nomi DAB non blocca più il logo («#RTL 102.5»); un logo trasmesso in DAB si salva solo se arriva due volte uguale per la stessa stazione
- «Aggiorna» dei loghi svuota anche i loghi DAB salvati nella cartella comune (MG4 Radio li riscarica)
- Menu Clima: un tocco su volante o sedili che arriva subito dopo un tocco su un altro di questi tasti viene ignorato (prima un tocco veloce sul sedile poteva spegnere il volante)
- Controllo funzioni: niente falsi errori del nome della stazione e dei tasti appena accesa l'auto; se non si può controllare entro 2 minuti, la riga dice «non controllato»
- Corretto un arresto del launcher con la prova del tema di Halloween.

#### 1.0.2
Novità
- Luce di stop sulla figura dell'auto quando l'auto recupera più di 2 kW (solo estetica, con «Luci e gomme» accesa)
- Ricerca delle stazioni FM tenendo premuti per mezzo secondo i tasti avanti e indietro del riquadro radio, tramite il servizio radio dell'auto; il tocco breve resta il salto di prima. DAB e preferiti non cambiano
- Opzione «Un solo player quando il grande è occupato» in Media e navigazione, spenta di serie: con una mappa nel pannello grande la musica resta solo nella barra in basso e la mappa usa tutto lo spazio
- «Solo parabrezza» nel giro della direzione dell'aria (sparisce se l'auto non lo accetta)
- Pressione della levetta destra = play/pausa per la USB 2 del launcher (le altre sorgenti le gestisce già l'auto)
- Opzione «Levetta: solo stazioni preferite», spenta di serie, solo dove i tasti del volante arrivano al launcher: sulla SWI132 li gestisce l'auto, quindi la voce resta nascosta
- Modalità officina comune a tutte le app MG4: se un'altra app la accende, il launcher si mette da parte fino alla fine
- Icone del ricircolo nuove (disegno di rocchellid) nella home e nel menu Clima
- Opzione «Al collegamento del telefono: Mappa» in Media e navigazione, spenta di serie e solo con MG4 Link: quando si collega Android Auto il pannello di destra passa alla mappa (idea di rocchellid)

Correzioni
- Luci sulla figura dell'auto: l'opzione «Luci e gomme» funzionava al contrario. Ora accesa = luci, frecce e temperatura gomme visibili, spenta = nascoste
- Il tema «Festa del Paese» prende il paese dei loghi radio (scelta a mano o automatica) e non più la sola regione di sistema: con la regione «it-CH» usciva la Svizzera
- Loghi radio: alias del Portogallo rifatti (sigle RDS come «OBSRVDOR» e «COMRCIAL», nomi delle radio principali) e tolti gli abbinamenti sbagliati, in Portogallo e negli altri paesi. Con la sola frequenza la stazione non si riconosce e resta senza logo
- Frecce della temperatura sempre colorate (blu per abbassare, arancione per alzare), di giorno e di notte
- Riquadro radio grande: compare sempre il nome della stazione (RDS o DAB), con la stessa fonte del riquadro in basso; senza nome, la frequenza
- Barra del consumo con «Entrambe»: ora compare subito all'avvio
- Retromarcia all'accensione: una R letta per un attimo all'avvio conta solo se confermata; il tasto Home riporta sempre il launcher, tranne in R con la telecamera davanti
- Temperature delle gomme: in marcia resta l'ultimo valore valido, fino a 10 minuti
- Loghi radio: un logo «per inizio del nome» vale solo con un candidato sicuro, niente logo ereditato dalla stazione di prima, e «Aggiorna» svuota anche la memoria dei loghi
- Ripresa all'accensione: se allo spegnimento la sorgente era in pausa, riparte in pausa
- App nel riquadro mappe (es. ABRP) che si bloccava: in marcia, con l'immagine ferma da oltre 20 s, il launcher la risveglia senza riaprirla
- Tasti del volante e ingranaggi: niente più falsi errori nel Controllo funzioni per le schermate non aperte
- Home di riserva della prima configurazione di Android rimasta attiva: il launcher torna home predefinita, senza lasciare l'auto senza home

#### 1.0.1
Novità
- Opzione «Margini ridotti» in Impostazioni › Aspetto e lingua, spenta di serie: meno spazio intorno ai riquadri, la home occupa meglio lo schermo
- Con la Radio attiva, un tocco sul riquadro multimediale (fuori dai tasti) apre MG4 Radio, se è installata. Stazione e sorgente non cambiano
- MG4 Energia si apre direttamente dal riquadro dell'auto e dall'elenco app quando sostituisce l'app Energia originale, senza la schermata SAIC che compariva per un attimo
- Voce «Licenza» in Impostazioni › Sistema: GNU GPL-3.0 o successive, indirizzo del codice sorgente, parti di terzi e testo completo della licenza, leggibile anche senza internet

Correzioni
- Icone: le app MG4 mostrano l'icona chiara col tema chiaro e quella scura col tema scuro; le scorciatoie alle app esterne nella barra in basso hanno la stessa misura delle altre icone
- Barra grande: le scorciatoie Radio e Impostazioni restano, come nella barra normale
- Preferiti della radio: si scorrono con il dito, senza far partire una stazione per sbaglio
- Barra laterale SAIC: si nasconde solo nelle app esterne, nelle app SAIC originali resta
- Ingranaggi della tendina e dell'elenco app nel formato comune a tutte le app MG4
- Diagnostica più precisa: retromarcia contata solo per la versione in uso, nessun cambio di stazione segnalato per il solo nome RDS, verifica dell'avvio ripetuta dopo 60 s se Android sta ancora finendo la prima configurazione

#### 1.0.0
Correzioni
- Avvio: tolta la schermata di attesa dei primi secondi. Derivava da MG4Dash e, con entrambe le app installate, può essere la causa del blocco sul logo MG segnalato da due auto. Nei primi secondi ora si vede la schermata di attesa di Android
- Altri launcher: se scegli un altro launcher come home, MG4 Launcher non si rimette al suo posto. Quando ne installi uno nuovo, la domanda di Android su quale usare resta a te. Per tornare a MG4 Launcher: Impostazioni › Sistema › *Usa come home predefinita*
- Accensione con la retromarcia inserita: se il launcher si apre prima che la marcia sia letta, si toglie da davanti alla telecamera
- Avvio sicuro: la schermata della home MG si disattiva solo se Android ha la sua schermata di attesa; altrimenti resta attiva
- Salvavita riscritto: se il launcher si chiude più volte di fila appena aperto, la home MG si riattiva da sola

#### 0.6.5
Novità
- Auto della home rifatta dal modello 3D, con i quattro cerchi (16" nero, Aero 17", Luxury 18", XPower 18") già nell'immagine. Il cerchio scelto cambia subito l'immagine e viene comunicato alle altre app MG4
- Animazione di ricarica per ogni cerchio: si scarica il pacchetto del colore e del cerchio scelti (in Wi-Fi da solo, con i dati dell'auto dopo una conferma). Finché non c'è, si usa quello con il cerchio Aero 17" se è già presente
- Android Auto nel riquadro mappe tramite MG4 Link: con MG4 Link installata e un telefono Android Auto collegato la mappa compare nel riquadro. Voce in Impostazioni › Media e navigazione, accesa di serie. Con CarPlay, senza MG4 Link o se MG4 Link non risponde, il riquadro mostra la musica
- Nuova sezione Suoni: click dei comandi e suono di blocco e sblocco, entrambi spenti di serie. Il blocco delle porte viene solo letto e la voce compare solo se l'auto ne espone lo stato; nessun suono in chiamata, il blocco e lo sblocco suonano solo ad auto ferma (contributo di lukeet332, PR #73)
- Gesti più fluidi: le pagine e la tendina dall'alto seguono il dito (contributo di lukeet332, PR #72)
- MG4 Store dentro il launcher sempre aggiornato all'ultima versione disponibile

Correzioni
- Profili di guida: un profilo automatico (accensione o telefono) non cambia ACC e TJA in marcia; il cambio arriva alla prima sosta in P, se il profilo è ancora quello attivo. Dai profili scelti a mano e dal pulsante del gruppo Guida resta immediato, mai in retromarcia
- Tasto 360: apre solo la telecamera scelta in Impostazioni › Auto › Telecamera. Se l'app scelta non si apre compare un avviso, senza aprire la telecamera originale al suo posto
- Retromarcia: i codici di marcia fuori da P, R, N e D non vengono più presi per una marcia; una retromarcia inserita subito dopo un'altra viene gestita come nuova; la telecamera chiusa dall'auto dopo la retromarcia non viene più contata alla retromarcia successiva
- Sicurezza della telecamera: la riparazione «una volta per accensione» segue la vera accensione dell'auto e non si ripete se il launcher si riavvia

#### 0.6.4
Novità
- Android Auto e CarPlay: con il telefono collegato il riquadro di destra mostra la musica (copertina, titolo, avanzamento, comandi); a tutto schermo si aprono dall'icona nella barra o dalla scheda in alto. La visualizzazione di Android Auto e CarPlay dentro il riquadro mappe è sospesa in questa versione
- Assistenza alla guida: ACC e TJA si possono cambiare anche in marcia, dal pulsante e dai profili di guida; mai in retromarcia. Si cambia solo la modalità, il valore viene riletto dopo il comando
- Icona dell'app in due versioni, scura e chiara, per il tema notte e il tema giorno

Correzioni
- Telecamera: una retromarcia vale come riuscita se compare una telecamera qualsiasi, anche come finestra sopra le altre app (MG4 Camera Mod, MG4 Vista) o con l'avviso «telecamere aperte» dell'auto. Il passaggio automatico a Originale avviene solo se per due retromarce di fila non compare nessuna telecamera. Se un'app 360 spegne di nuovo la telecamera originale, il launcher non la riaccende più e mostra un avviso; si riprova cambiando la scelta in Impostazioni › Auto. Chi aveva Originale scelta dal controllo della 0.6.3 torna ad Automatica
- Retromarcia: quando l'auto chiude la telecamera, il launcher che torna davanti non viene più tolto né segnalato come errore (la home originale MG non resta più davanti dopo la retromarcia)
- Musica: con Android Auto la barra del brano avanza correttamente invece di restare tra 0:00 e 0:02
- Tema giorno/notte: al massimo un cambio al minuto; galleria con meno di 10 lux per 20 s, uscita dopo 5 s di luce. Niente più notte in pieno giorno nei parcheggi coperti
- Stabilità: ricostruzione della home più sicura all'aggiornamento dell'ora e al cambio del tema delle feste

#### 0.6.3
Sicurezza
- Retromarcia: il launcher non apre e non forza mai una telecamera. In R la gestisce l'auto con la retrocamera originale oppure l'app esterna scelta (MG4 Vista, MG4 Camera Mod, DriveHub). In R, nei 3 s dopo e finché è davanti una telecamera il launcher non si mette davanti e non apre app; fuori dalla R il tasto Home porta sempre al launcher. Tolta la vecchia rete di sicurezza che riapriva la telecamera
- Telecamera: una sola scelta per la retromarcia e il tasto 360 in Impostazioni › Auto (Automatica di serie, Originale, app esterne installate; «Altra app…» e «Nascosto» solo per il tasto 360). Con Originale la telecamera originale viene riattivata anche se è installata un'app esterna
- Sicurezza della telecamera: all'accensione e in P, a veicolo fermo, controlla che la telecamera sia pronta. Riattiva le parti spente dell'originale o ne riavvia il servizio, una volta per accensione; se l'app esterna non compare per due retromarce di fila passa a Originale con un avviso. Interruttore «Ripara la telecamera da sola», stato e ultime riparazioni in Impostazioni › Auto, voce nel Controllo funzioni
- Tasto ★ «Telecamera»: non apre niente in R né nei 3 s dopo

Novità
- Temi delle feste, ognuno nel suo periodo e con il suo interruttore: Natale, Capodanno (fuochi d'artificio e anno nuovo), San Valentino, Carnevale, Pasqua (data calcolata), Halloween e festa nazionale del paese del sistema. Impostazioni › Aspetto e lingua › Temi delle feste, con «Prova» per 10 s e «Animazione che scende». Le scelte della 0.6.2 restano (spento resta spento, neve spenta resta spenta)
- Finestra delle novità con testi più brevi e un tono professionale

Correzioni
- CarPlay e Android Auto nel riquadro: nessuna banda vuota lilla o nera sopra la mappa. La parte utile si cerca dentro il video di sistema, una misura nuova vale solo se due letture di fila coincidono e al cambio CarPlay ↔ Android Auto o di telefono la misura riparte. «Solo la mappa» non cambia più la parte utile
- Impostazioni: le righe senza titolo o spiegazione non possono più chiudere il launcher

#### 0.6.2
Sicurezza
- Retromarcia: la rete di sicurezza non si arrende più dopo 3 tentativi. Finché la leva è in R e davanti non c'è una telecamera, la telecamera si rimette davanti ogni mezzo secondo, anche se Android rimette davanti il launcher (all'accensione) o un'altra app (CarPlay, Android Auto, home MG). Il launcher che torna davanti in R si toglie subito. La telecamera delle frecce si chiude appena arriva la R e non si apre in R
- Aggiornamenti: l'APK scaricato deve avere lo sha256 scritto in latest.json, altrimenti non si installa

Novità
- CarPlay e Android Auto nel riquadro mappe prendono la forma dell'immagine: la mappa sta in alto, intera, senza bande, tagli né deformazioni; sotto c'è una striscia con la musica (copertina o logo, titolo, indietro / play / avanti) e l'interruttore Mappa/Media. Se l'immagine è meno larga, la mappa usa tutta l'altezza con bande ai lati. Le app di navigazione restano a riquadro intero
- La parte utile si misura meglio: dal video di sistema e, se non torna, dai pixel (la fascia vuota in alto non si vede più). Finché non è misurata compare «Collegamento…», mai la fascia vuota. MG4Link riconosciuto e misura passata a MG4Link
- La voce si chiama «Android Auto / CarPlay nel riquadro mappe»; tolta la scelta Riempi / Intera / Allarga (non serve più)
- Tema delle feste (Impostazioni → Aspetto e lingua): Automatico di serie, dall'8 dicembre al 6 gennaio. Lucine sui pannelli, neve che scende (si ferma in marcia sopra i 5 km/h, in chiamata e in retromarcia), neve sul tetto dell'auto, alberello, barra della batteria a righe, bordo dorato, «Buone feste»
- Gesti: «Scorrimento dall'alto al centro» può aprire il clima (MG4 Clima o l'originale); ai lati resta la tendina. Vale anche sopra CarPlay e Android Auto a tutto schermo

Correzioni
- Tendina dall'alto: il riquadro Wi-Fi non sparisce più se il comando non riesce (si aprono le impostazioni Wi-Fi). Nessun riquadro sparisce per un errore
- Tendina dall'alto che a volte non scendeva: zona di partenza più alta sulla home, scorrimento breve accettato, gesto rimesso dopo un pannello di sistema
- Barra laterale SAIC: con «Nascondi sempre il dock di sistema» resta nel launcher originale (com.saicmotor.launcher); il valore scritto da altre app si conserva
- Tema giorno/notte: segue i fari in circa 5 s (prima più di un minuto), un solo passaggio all'alba e al tramonto, all'avvio parte dal tema dell'ultimo viaggio senza lampeggi, e se l'auto cambia il tema da sola il launcher non lo ribalta
- Diagnostica: permessi spiegati quando il launcher è installato come app normale, telecamera spenta da MG4 Camera Mod non più segnata come errore, errori 502 del ponte dei log non più segnati come errore
- Studio in sola lettura del quadro strumenti (schermi, zona libera, pagina, servizi dell'auto e di AllGo): solo log, niente disegnato sul quadro
- Log più puliti (permesso dei sensori delle gomme negato scritto una volta sola); compilazione: il CLAUDE.md dice da dove prendere MG4 Store; nuova cartella tests/ con prove veloci (testi, latest.json e sha256)

#### 0.6.1
Sicurezza
- Il launcher non si mette più sopra la telecamera della retromarcia. Prima, all'accensione, poteva aprirsi sopra la retrocamera originale o MG4 Vista. Ora non viene davanti e non apre nessuna app mentre la leva è in R, nei 3 s dopo, o con una telecamera davanti (solo i comandi toccati dall'utente funzionano fuori dalla R). Un solo elenco delle telecamere per tutto il launcher
- Rete di sicurezza: se la retrocamera aperta resta sotto il launcher, il launcher si toglie da davanti e la riapre (al massimo 3 volte). Con MG4 Vista installata aspetta 1,5 s in più, così non si aprono due telecamere una sopra l'altra
- Nuovo controllo «Telecamera mai coperta dal launcher» nella diagnostica

Novità
- Riquadro mappe: CarPlay e Android Auto lo riempiono senza bande (modo «Riempi», di serie; si taglia a destra, la colonna di sinistra resta intera). In Media e navigazione → «Adattamento nel riquadro» si può scegliere anche «Intera» (si vede tutto, con bande) o «Allarga». Regolazioni da remoto con releases/riquadro.json
- Il profilo all'accensione (o del telefono) si applica anche in marcia, per le voci che l'app originale permette in marcia. Le altre (Custom, ACC/TJA) partono da sole alla prima sosta in P. Piccolo avviso in alto
- Home: «Temperatura delle gomme» sotto la pressione, nuova voce spenta di serie

Correzioni
- CarPlay: la barra del brano non torna più a zero (Spotify)
- Menu SAIC che scende dall'alto: si chiude con il comando giusto (prima poteva riaprirsi)
- Diagnostica: aggiornamento letto all'ultimo tentativo riuscito, dock nascosto anche con il valore di un'altra app, ritorni nella home senza contare la ripresa all'accensione (che non cambia più la stazione se la radio è già in onda), DELETE_PACKAGES facoltativo con la spiegazione, app rapide non apribili segnalate nelle impostazioni
- Riavvii: una sola riga per il motivo dell'avvio e il riassunto dei programmi chiusi negli ultimi 10 minuti

#### 0.6.0
Correzioni
- Android Auto e CarPlay nel riquadro mappe: niente più fascia vuota in alto né zona nera, il video riempie il riquadro e i tocchi arrivano al punto giusto
- Il riquadro di CarPlay o Android Auto parte anche quando il telefono si collega prima che la home sia pronta
- Il pulsante «a tutto schermo» del riquadro sta in basso a destra, non più sotto la fila Bluetooth/Wi-Fi

Novità
- L'icona della ricarica wireless compare da sola accanto a Bluetooth e Wi-Fi (anche nella tendina dall'alto) quando il telefono si carica o c'è un avviso; niente più interruttore
- Nuova opzione, spenta di serie: nel riquadro solo la mappa, senza la barra di CarPlay
- Navigatore predefinito: in «Altra app…» anche le app CarPlay / Android Auto (come MG4CPlay) e «Mostra tutte le app»
- Nuova voce «Debug ADB» in Impostazioni → Sistema (serve l'app MG4 ADB)
- Retromarcia: la telecamera originale di riserva arriva dopo 1,5 secondi invece di 3
- Icone con lo stesso tratto ovunque, X e ingranaggio sul modello comune delle app MG4

#### 0.5.9
Correzioni
- Android Auto nel riquadro mappe: il launcher misura dove arriva davvero il video e lo rimette al suo posto
- CarPlay o Android Auto partiti nel riquadro al collegamento non vengono più chiusi dopo 6 secondi
- Il menu rapido della barra di sistema non si richiude più per colpa del launcher

Novità
- Gesti accesi per tutti (bordo basso anche sopra Android Auto e CarPlay, tendina dall'alto, menu rapido); si spengono da Impostazioni → Gesti
- Retromarcia: se dopo 3 secondi non compare nessuna telecamera, il launcher apre quella originale
- Nuova opzione, spenta di serie: icona della ricarica wireless del telefono, solo sulle auto con il caricatore

#### 0.5.8
Correzioni
- CarPlay e Android Auto nel riquadro mappe interi, senza tagli; «Apri a tutto schermo» non lascia più lo schermo nero
- Le app aperte restano davanti: Indietro e gesti non spariscono più sopra le app
- Riavvii in marcia: il rapporto dice anche cosa ha salvato Android e quando era stata scritta l'ultima riga dell'auto

Novità
- Nuova opzione: CarPlay o Android Auto nel riquadro mappe quando colleghi il telefono (spenta di serie)
- Tasto 360: scegli quale app apre (Automatica, 360 originale, MG4 Vista e le altre app 360)
- Studio della barra di sistema, del clima e dei finestrini sulle auto vere (solo letture, si spegne da solo dopo 14 giorni)

#### 0.5.7
Correzioni
- Elenco delle stazioni e ricerca FM sistemati

#### 0.5.6
Correzioni
- Il tasto Home non cambia più la stazione: corretto l'apprendimento dei tasti al volante

#### 0.5.5
Correzioni
- Il tasto Home non cambia più la stazione radio

Novità
- Icona nuova
- Luci e gomme sulla figura dell'auto (da accendere in Impostazioni)

#### 0.5.4
Correzioni
- Il dock di sistema non compare più quando apri la tendina
- Riavvii segnalati solo quando succedono davvero
- Telecamera delle frecce anche con MG4 Vista
- Meno chiamate alla radio, più stabilità
- Android Auto e CarPlay nel riquadro mappe senza deformazioni né tagli

#### 0.5.3
- Loghi, preferiti ed elenco DAB in una cartella comune con MG4 Radio
- Il tasto Radio apre MG4 Radio quando è attiva

#### 0.5.2
Correzioni
- La tendina non apre più il menu laterale di sistema
- Aggiornamenti e pacchetti: subito in Wi-Fi, con i dati dell'auto chiede prima

#### 0.5.1
Correzioni
- Meteo più affidabile: chiede la posizione approssimata quando serve
- Scatola nera senza falsi allarmi a auto ferma

#### 0.5.0
Correzioni
- **Scatola nera**: niente più falsi "riavvii inattesi". La "fine normale" vale anche se dopo ci sono altre righe; il log
  automatico parte solo con un indizio vero (crash di system_server o auto accesa nell'ultima riga). Le chiamate alla
  radio entrano solo quando cambia qualcosa, più un riassunto ogni minuto. Niente più caratteri nulli nel log. In cima al
  log del riavvio: auto accesa o spenta, marcia, velocità e READY.
- **Controllo funzioni**: niente ✗ per errori di altri (crash della versione di prima, app 360 senza anteprima, internet
  assente, app rapide disinstallate, tasti non premuti).

Novità
- **Tendina dall'alto nuova** in stile Android: ora, data, meteo, icone di stato, luminosità grande e 8 riquadri (Wi-Fi,
  Bluetooth, dati, hotspot, tema notte, gesto dal bordo, voce del navigatore, spegni schermo). Si scelgono in
  Impostazioni → Gesti.
- **Meteo accanto alla temperatura** esterna, con 11 icone e una parola ("poco nuvoloso", "rischio ghiaccio"…). Fonte
  Open-Meteo, con la posizione arrotondata a circa 10 km, mai salvata né scritta nei log. Si spegne in Impostazioni → Home.
- **Menu Clima a 8 tasti**: AUTO, A/C, ricircolo, direzione dell'aria, parabrezza, lunotto, sbrinamento rapido e apri il
  clima (issue SWI68 #36).
- **Voci da nascondere** (issue SWI68 #37): pulsanti sotto l'auto e voci del gruppo Guida con interruttore e ordine
  trascinabile. Nascosti tutti, l'auto prende lo spazio.
- MG4 Diagnostica (ritirata): se è installata, una riga nella diagnostica.

#### 0.4.2
Correzioni
- Il launcher non va più in crash all'accensione, prima dello sblocco (succedeva tre volte a ogni avvio dalla 0.3.9).
- **Scatola nera**: il launcher tiene gli ultimi eventi in una piccola memoria (al massimo 128 kB). Dopo un riavvio
  inatteso dell'infotainment manda da solo cosa è successo prima (solo con "Invio automatico dei log" acceso). Nella
  diagnostica c'è la nuova sezione "Avvio precedente".
- I crash di prima di un riavvio restano nel log (il buffer dei crash si legge per tempo, non più per numero di righe).
- La voce **Navigatore predefinito** è di nuovo proporzionata (pulsanti sotto il testo). Lo stesso per "Il tasto 360
  apre", "Riquadro accanto al clima" e "Modalità officina".
- Diagnostica senza falsi errori nei permessi: quelli di app non installate o facoltativi non contano.

#### 0.4.1
- **Riscaldamento intelligente della batteria anche in marcia**, come nell'app originale (issue SWI68 #37, grazie a
  **confor1max**). Stato riletto prima del comando e dopo 2 s; se l'auto non lo accetta, il messaggio lo dice. Quando è
  acceso il pulsante è tutto **rosso** (barra di ricarica, gruppo Guida, menu rapido) e sul pulsante Guida c'è un
  puntino rosso. Nuovo tasto nel **menu rapido**.
- **Telecamera degli indicatori nel riquadro auto** (PR #56 di **lukeet332**, grazie!): con la freccia il riquadro
  dell'auto sfuma nella telecamera laterale dell'app 360 e poi torna. Spenta di serie (Impostazioni → Home); la voce
  compare solo se c'è l'app 360 con l'anteprima (MG4 360 di **jamakr4**, solo per interoperabilità: nessun codice
  copiato). La telecamera originale non viene mai toccata. Nuova riga nel Controllo funzioni.
- **Gesto dal bordo basso**: chi l'aveva spento a mano lo trova spento (la 0.4.0 lo riaccendeva a tutti); resta acceso
  di serie per chi non l'aveva mai scelto, come sulle altre versioni.
- Modulo nel quadro: la voce non compare più (qui l'app del quadro non c'è). Controllo funzioni: riga "Tasti ★ del
  volante (esclusi)".

#### 0.4.0
- **Gesto dal bordo basso acceso per tutti**, anche per chi aggiorna, con un avviso nelle novità che dice come
  spegnerlo (Impostazioni → Gesti). Con MG4 Swipe attiva resta spento da solo.
- Il popup delle novità mostra quelle di questa versione.
- **Tasti ★ del volante** tolti per ora: i tasti fanno quello che decide l'auto.
- **Riscaldamento della batteria** di nuovo solo ad auto ferma, come sulle altre versioni.

#### 0.3.9
Correzioni
- **Radio con l'auto spenta**: se l'infotainment si sveglia da solo con l'auto spenta (per esempio in carica) non parte
  più niente. La sorgente salvata riparte solo con l'auto accesa davvero, **una volta per viaggio**, mai sopra CarPlay o
  Android Auto; il tasto Home non tocca la sorgente; se l'auto si spegne, quello che aveva avviato il launcher si ferma.
  Nuova opzione "Riprendi l'audio all'accensione" (Media e navigazione).
- Il chip **CarPlay/Android Auto** tra le sorgenti passa solo l'audio, senza aprire la schermata.
- **App nel riquadro mappe** (ABRP, Waze…): i tocchi comandano l'app, un pulsante la apre a tutto schermo (opzione
  "Tocco nel riquadro"), l'app resta viva e se salta a tutto schermo il riquadro si chiude.
- Retromarcia: la telecamera ha 6 s per aprirsi; DriveHub Kamera conta come app 360; dopo la retromarcia torna davanti
  la finestra che c'era, mai un altro launcher o una finestra di sistema.
- Controllo funzioni: la riga "Log" guarda l'ultimo invio vero.

Novità
- **Sezione Guida** e gruppo Guida: modalità di guida e recupero (anche in marcia), voci Custom, risposta del pedale
  del freno (prima "Pedale freno").
- **Profili di guida** (fino a 5): all'accensione, col telefono o a mano; esporta/importa su file.
- **App rapide** accanto a Mappa/Media: da 0 a 3.
- **Riscaldamento della batteria** anche nel gruppo Guida (facoltativo, nel colore caldo quando è acceso).
- **Gesto dal bordo basso** come MG4 Swipe, sopra qualunque app, anche senza il servizio di accessibilità; acceso di
  serie sulle nuove installazioni.
- Idee prese da [MG4 Control](https://github.com/SliDeeN/MG4Control) di **SliDeeN** e da
  [MG4 Swipe](https://github.com/Tommasov/MG4_Swipe) di **Tommasov**.

#### 0.3.8
- **Riscaldamento intelligente della batteria**: prima il launcher lo mostrava al contrario (risultava attivo quando era
  spento). Ora si legge come l'app di ricarica originale e lo stato è giusto. Il launcher non lo accende mai da solo:
  solo quando lo chiedi tu, ad auto ferma. Nuovo pulsante "Riscald. batteria" tra i pulsanti di ricarica della home.
- **Tema automatico deciso dal sole**: di giorno resta chiaro anche con i fari accesi; col sole basso i fari accesi
  anticipano la notte; dopo il tramonto è scuro. In galleria diventa scuro e torna chiaro all'uscita.
- **Android Auto nel riquadro mappe** (Media e navigazione): Spento, dal launcher, oppure con **MG4Link** (grazie a
  **lukeet332**). Un tocco lo apre a tutto schermo; mai durante una chiamata o in retromarcia.
- **Tendina dall'alto**: Wi-Fi, Bluetooth, hotspot, dati mobili e volume della voce del navigatore, se l'auto li lascia comandare.
- **Telecamera 360**: se c'è un'altra app 360 (MG4 360, MG4 Camera Mod) il launcher non tocca più la telecamera originale.
- **Navigatore in finestra**: se esce dal riquadro e va a tutto schermo da solo, il launcher lo spegne per quell'app e lo dice.
- **Controllo funzioni**: temperatura interna e fari che l'auto non fornisce, e l'assenza di internet, non contano più come errori.
- Barra del tempo che avanza anche con **Spotify**; **MG4Link** nell'elenco delle app quando è installato; invio dei log
  più paziente con la connessione lenta; radio all'accensione che aspetta davvero il sintonizzatore pronto.

#### 0.3.7
- Impostazioni in 8 sezioni (Auto, Home, Barra in basso, Ricarica, Media e navigazione, Gesti, Aspetto e lingua, Sistema), con Prove e diagnostica in un menu a parte; gesti dal bordo, tendina con la luminosità dello schermo e menu rapido dal bordo sinistro (spenti di serie); LKA e One Pedal si cambiano anche in marcia, come nell'app originale; riscaldamento intelligente della batteria acceso e spento dalle impostazioni (solo ad auto ferma); il tema del launcher vale anche per il sistema e torna da solo se un'altra app lo cambia; niente più domanda "Sempre / Solo questa volta" dopo l'installazione di altre app; all'accensione con Android Auto o CarPlay si aspetta il telefono invece di far partire la radio; nuova sorgente App in riproduzione; barra di avanzamento di Android Auto che scorre da sola; animazione di ricarica con il flusso solo quando passa corrente e "Ricarica programmata alle hh:mm"; frecce della temperatura colorate; nomi RDS illeggibili sistemati; la telecamera 360 originale torna sempre disponibile se un'altra app l'aveva spenta.

#### 0.3.6
- Invio dei log più sicuro (tramite server ponte); Diagnostica completa in Impostazioni → Sistema, anche automatica dopo ogni aggiornamento; Controllo funzioni che aspetta rete e servizi dopo l'accensione; barre di sistema ferme durante le chiamate (grazie a lukeet332); copertina con CarPlay cercata anche nelle altre sessioni; consumo istantaneo accanto alla batteria (a scelta).

#### 0.3.5
- Android Auto, chiavetta USB e radio regolari all'accensione (il riavvio del dongle interviene solo con un dongle vero); Spegni la vettura dalle impostazioni (solo in P, ricontrollata prima del comando); riquadro auto allineato alla SWI68; navigatore in finestra nel pannello mappe (sperimentale, se il navigatore lo permette); animazione di ricarica: pulsante Simula ricarica, preparazione molto più veloce e log inviato da solo alla prima ricarica; Android Auto e CarPlay tra le sorgenti quando il telefono è collegato, con titolo e artista (e copertina, se trovata); testi del brano e della stazione più grandi; Scorri in su per tornare (facoltativo); tendina dall'alto a schermo intero (facoltativa); scegli i 5 pulsanti della barra di ricarica; tema scuro quando i fari sono accesi (a scelta); tema scelto a mano che non torna più indietro; tasti avanti/indietro al volante; direzione dell'aria, sbrinamento e lunotto nel menu Clima (grazie a sommistica); niente più falsi errori delle stazioni e dei fari.

#### 0.3.4
- **Animazione di ricarica**: ora parte anche con lo schermo acceso e l'auto ferma in P. Prima la 0.3.3 scambiava il
  quadro acceso per READY e la teneva sempre ferma. READY ora si legge dal suo segnale vero (SENSOR_EPTRDY):
  l'animazione si ferma solo in READY, in movimento o con una marcia diversa da P, e parte solo con il riquadro auto
  visibile.
- **Cavo inserito**: se la presa dice "staccato" ma lo stato di ricarica dice "cavo attaccato", vale il cavo
  attaccato (il disaccordo finisce nel log).
- Controllo funzioni: nuova prova "READY letto". Testi controllati in tutte le 8 lingue (tradotti anche quelli
  rimasti in inglese).

#### 0.3.3
- **Disinstallazione sicura**: "Disinstalla" riaccende la home originale MG, controlla che sia davvero attiva e solo
  dopo toglie il launcher; mentre la conferma è a schermo il launcher non la rispegne più. Anche aprendo le impostazioni
  di Android la home MG si riaccende in anticipo. Per chi è già rimasto su "Smartphone starting" c'è la piccola app
  **MG4 Ripristino Home** (link in cima a questa pagina), valida per tutte le versioni.
- **Nuova home**, uguale alla versione SWI68: FM/DAB in cima alla colonna di sinistra con l'elenco delle stazioni alla
  stessa altezza, Mappa/Media in basso prima dei preferiti, pulsanti delle sorgenti più grandi e sempre con la scritta;
  CarPlay e Android Auto solo nella barra in basso con la loro icona originale.
- **Riquadro auto a scelta** (Impostazioni → Home): Mostra (come ora) o Nascondi; al suo posto orologio e data grandi,
  Mappa, Media o Preferiti del telefono.
- **Auto disegnata dal modello 3D** e **animazione di ricarica** quando colleghi il cavo (aggancio, in carica, carica
  finita, sgancio). Il pacchetto del colore scelto si scarica da solo; si può disattivare nelle impostazioni.
- **Tema giorno/notte di tutto il sistema**: lo decide il launcher (scelta manuale, fari, alba/tramonto) e lo scrive
  nel sistema come le app MG (SKIN_THEME_CONFIG): Clima, app MG e tendina seguono da sole.
- **MG4 Store incluso**: alla prima accensione si installa da solo se manca.
- **Tasti al volante con la USB 2**: avanti/indietro della levetta arrivano alla USB 2 anche quando il sistema li
  manderebbe alla USB 1.
- **Elenco delle stazioni**: si costruisce con le stazioni FM e DAB ascoltate e con le ricerche; se è vuoto si vedono i
  preferiti.
- **Radio all'accensione** più affidabile: aspetta che il sintonizzatore sia pronto (fino a circa un minuto).
- **App di navigazione a scelta** e **sorgenti audio a scelta**; **disinstallare le app**: pressione lunga sull'icona
  di un'app installata da te → "Disinstalla".
- **Impostazioni**: cambiando un'opzione la pagina resta dov'era, anche dopo una pausa lunga.
- **Animazione di ricarica**: se il pacchetto cambia su GitHub, si riscarica da solo (controllo ogni 12 ore).
- Controllo funzioni con le prove "tema di sistema", "fari" e "animazione di ricarica"; l'opzione "Ordine in alto"
  della 0.3.2 non serve più ed è stata tolta.

#### 0.3.2
- **Seconda porta USB**: USB 1 e USB 2 sono sorgenti separate (la scelta compare con una chiavetta nella USB 2). Con
  la USB 2 la levetta al volante cambia brano anche se la musica era partita dal launcher originale.
- **Riquadro accanto al clima a scelta** (Impostazioni → Barra): *Media* (come prima, predefinito), *Preferiti
  telefono* (fino a 6 contatti della rubrica Bluetooth, chiamata con un tocco; "Collega il telefono" se non c'è) o
  *Scorciatoie app*.
- **Ordine dei comandi in alto** (Impostazioni → Home): "Sorgenti, poi Mappa/Media" (come prima) o "Mappa/Media, poi
  Sorgenti". Le icone Bluetooth/Wi-Fi/4G restano a destra, l'angolo della spia fendinebbia resta libero.
- **FM/DAB** di nuovo accanto ai comandi, più grande (come nella SWI68).
- **Controllo funzioni** (Impostazioni → Sistema): prova, solo leggendo, servizi, temperature, tema, USB, Bluetooth,
  stazioni, tasti al volante, spia fendinebbia, sedili e volante, invio dei log e aggiornamenti; ✓ / ✗ / — con una
  frase semplice e pulsante *Invia log*. Le funzioni assenti non offrono più "Automatico".
- **Tema giorno/notte**: ignorato anche il valore di sistema fermo su "notte" quando c'è il sole.
- **Temperatura interna**: Automatico / Mostra / Nascondi; l'opzione sparisce se l'auto non la fornisce.
- **Bluetooth all'accensione**: la musica riparte quando il telefono è collegato davvero (al massimo 30 secondi).
- **Elenco stazioni**: si aggiorna tornando dall'app Radio e dopo le ricerche; se è vuoto si vedono i preferiti.
- **Invio dei log** più affidabile anche nei viaggi brevi (nuovi tentativi, coda rimandata all'accensione).
- **Correzione**: chiusura improvvisa con un'app scelta senza attività principale; se l'app del pulsante in alto a
  destra non c'è più torna CarPlay/Android Auto.

#### 0.3.1
- **Tema giorno/notte automatico**: ora scatta davvero. Il sistema dell'auto non cambia mai giorno/notte, quindi il
  launcher usa l'alba e il tramonto calcolati dalla posizione (senza internet) e, intorno al tramonto e all'alba, i fari
  dell'auto. Il cambio avviene dopo un minuto di valore stabile; la scelta manuale ha sempre la precedenza.
- **Fari sull'auto disegnata**: con anabbaglianti o luci di posizione accesi, sul disegno si accendono i fari.
- **Ritorno dopo la retromarcia**: chiuse le telecamere, si torna all'app di prima (CarPlay, Android Auto, anche da box,
  o navigatore). Nuova opzione "Dopo la retromarcia torna all'app di prima", attiva di default.
- **Sorgente audio all'accensione**: riparte l'ultima sorgente usata davvero (Bluetooth, radio, USB, CarPlay/Android
  Auto); se il telefono non è collegato si passa alla radio. La radio parte davvero anche col tasto Play.
- **Radio non pronta**: il launcher riprova da solo dopo 1, 2 e 4 secondi.
- **Bluetooth**: passaggio alla sorgente più affidabile (nuovi tentativi prima di aprire l'app Media) e copertina del
  brano nella card media, se il telefono la manda.
- **Banda FM/DAB sotto la Radio**: più piccola e collegata al pulsante Radio, si vede solo con la radio. I comandi
  play/avanti/indietro hanno più spazio.
- **Pulsante in alto a destra**: si sceglie nelle impostazioni (Android Auto/CarPlay, un'app, nessuno). Con "Nessuno"
  le sorgenti media restano sempre con la loro scritta.
- **Temperature**: quella esterna è più compatta, a sinistra, solo numero e unità. Quella interna (opzione) mostra "--"
  se l'auto non la fornisce, mai l'esterna al suo posto.
- **Pressione gomme** senza le scritte Anteriori/Posteriori e con numeri più grandi.
- **"360°"** al posto dell'icona della telecamera, ovunque compaia; Video USB ha ora l'icona della pellicola.
- **Riscaldamento sedili e volante**: nuova scelta Automatico/Mostra/Nascondi. Ogni comando viene riletto dall'auto
  dopo un secondo e, se non ha avuto effetto, il pulsante torna allo stato reale.
- **Limite di ricarica**: nuova scelta Automatico/Mostra/Nascondi (Automatico = solo se l'auto lo supporta).
- **Ricarica programmata**: nuovo pulsante tra quelli di ricarica, solo se l'auto la supporta (attiva/spegne; gli orari
  si cambiano nell'app Energia).
- **Animazione** più fluida tra la home e la schermata App.
- **Aggiornamenti**: controllo automatico all'accensione e ogni 6 ore, pulsante Aggiorna anche nella home, avvisi
  importanti da remoto e aggiornamento urgente solo ad auto ferma.
- **Spia luci di sistema**: se la spia compare sopra il launcher, la home le lascia sempre libero l'angolo.

#### 0.3.0
- **Sblocca presa di ricarica**: nuovo pulsante sempre visibile nella barra di ricarica (con conferma; mostra
  Bloccata/Sbloccata e, se l'auto non l'ha ancora comunicato o la presa è già sbloccata, spiega il motivo).
- **Tasto Home dell'auto (da verificare in auto)**: il tasto Home toccato dalle impostazioni dell'auto riporta alla home.
- **Unità di distanza**: nuova opzione "Unità distanza" (Automatica/km/miglia); con l'auto in miglia, autonomia e
  distanze si convertono automaticamente.
- **Tasto Home fisico**: con il launcher in primo piano chiude ora tutti i popup aperti (Clima, Comfort, app, impostazioni...).
- **Tema giorno/notte**: il cambio automatico segue il segnale dell'auto; se avviene mentre il launcher non è in
  primo piano, viene recuperato al ritorno.
- **Loghi radio (RDS/DAB)**: nuovo ordine di scelta: RDS/DAB → lingua e regione d'accordo → fuso orario → regione
  da sola (poi lingua, poi IT); la scelta manuale resta sempre prioritaria.
- **Android Auto/CarPlay**: pulsante "Apri" molto più grande, e tutto il riquadro è ora toccabile per avviare la
  proiezione.
- **Tasto 360**: nuova opzione "Il tasto 360 apre" (360 originale / MG4 360 / un'altra app / nascosto); sulla SWI132
  il predefinito è nascosto.
- **Senza internet**: pausa crescente tra i tentativi (log, aggiornamenti, loghi) e una sola riga "offline" nella diagnostica.
- **Icone del clima** nuove in stile ISO nella barra e nei popup Clima e Comfort, con lo stato reale del ricircolo.
- **Impostazioni** riorganizzate in 7 sezioni, con il menu scorrevole e il riquadro aggiornamenti sempre visibile.

#### 0.2.8
- **Riavvio del dongle CarPlay/AA**: non resetta più i telefoni collegati col cavo (iPhone, Android Auto). Interviene
  solo sui dongle wireless riconosciuti dal nome (es. smartlinkBox, OKBox, AAWireless, SmartBox, AutoKit) o già visti
  in una sessione con il nome del dongle; i dongle CarPlay che si presentano come iPhone vengono riconosciuti dopo la
  prima sessione. Con un telefono collegato la porta USB non si tocca. Nel log c'è il motivo di ogni esclusione.
- **Velocità**: il launcher si concede il permesso della velocità; se l'auto non lo concede non la rilegge più e lo
  scrive una sola volta nel log.
- **Certificati**: aggiunte le radici USERTrust ECC e Sectigo R46/E46 (oltre a USERTrust RSA) per loghi, aggiornamenti
  e invio dei log; nel log c'è la causa precisa degli errori di connessione.
- **Prima configurazione di Android**: se la home risulta la procedura di prima configurazione, il launcher la
  riconosce, scrive nel log lo stato della configurazione e non la tratta come la home MG.
- **Log**: nessun invio da telefoni, emulatori o firmware non riconosciuti.

#### 0.2.7
- **Schermata App**: dimensione separata per icone e testo (più grandi), da scegliere nelle impostazioni.
- **Dongle**: il log registra se il dongle ricompare dopo il reset.
- **Certificati**: aggiunta la radice di sicurezza USERTrust RSA (Sectigo) per le connessioni a GitHub.
- **Pulsante 360°** tolto: non c'è su questa auto.

#### 0.2.6
- **Avvio sicuro**: il launcher diventa la home del sistema e parte sempre all'accensione e col tasto Home. Si disattiva
  solo la schermata principale della home MG (il resto dell'app MG resta attivo), che torna da sola con l'officina,
  l'interruttore spento, "Disinstalla", l'apertura apposta della home MG o se il launcher si chiude 3 volte in 3
  minuti. Si spegne in Impostazioni › Sistema.
- **Avvio più affidabile**: la home MG aperta apposta non blocca più l'accensione successiva; se la home MG non
  compare il launcher si apre lo stesso; se un'altra app gli toglie l'accessibilità se la rimette; avviso se è
  installato un altro launcher.
- **Loghi radio**: Australia e Sud America (pacchetti scaricabili), e il paese si può scrivere a mano (pulsante Codice).
- **CarPlay / Android Auto**: si apre con un solo tocco e ha la sua icona nella barra finché il telefono è collegato.
- **Impostazioni**: tolto lo spazio vuoto tra Riquadro auto e Barra in basso.

<details>
<summary><b>Versioni precedenti</b></summary>

#### 0.2.5
- **Gruppo Guida** nella barra (icona dell'auto tra le linee della corsia): LKA, One Pedal, **assistente di guida**
  (Spento / ACC / TJA) e **sensibilità del pedale del freno** (Comfort / Medium / Sport) in un unico riquadro, solo i
  comandi che l'auto ha. Assistente e pedale si cambiano solo ad auto ferma.
- **Ricircolo a 3 stati** come l'app clima originale: Interno → Esterno → Auto, con l'icona che cambia.
- **Temperatura interna tolta**: l'auto non la manda allo schermo (il valore "ambient" era la temperatura esterna).
  Nelle impostazioni c'è la spiegazione.
- **Pagina App**: con **Modifica** si possono nascondere anche le app dell'auto, non solo quelle installate.
- **Tasto Home**: ora riporta sempre al launcher. Nel firmware la home MG ha la precedenza e Android la sceglieva
  sempre, anche con il launcher come home predefinita (succedeva su quasi tutte le auto).
- **Temperatura esterna**: niente più 0° falso quando l'auto non ha ancora il dato.

#### 0.2.4
- **Ventola su OFF**: l'auto non accetta la ventola a 0 e dopo un attimo la rimetteva a 1. Come nell'app originale,
  la ventola va da 1 in su e OFF ora spegne davvero il clima.

#### 0.2.3
- **Cerchi a scelta** nelle impostazioni (Auto, sotto il colore): 16″ copricerchi neri, 17″ Aero bicolore (di serie),
  18″ Luxury / Trophy e 18″ XPOWER. Si vedono sull'auto della home e nell'anteprima.
- **Temperatura esterna più affidabile**: il launcher controlla il flag di validità del firmware, come il pannello
  originale, e non mostra più valori non validi come -40°.
- **Temperatura interna nascosta**: l'auto non la fornisce con le proprietà standard. Quella chiamata "ambient" è la
  temperatura esterna, che prima con l'opzione accesa si vedeva come interna. Il launcher ora la cerca tra tutte le
  proprietà dell'auto e scrive nei log i valori trovati, per poterla aggiungere in una prossima versione.
- **Dongle CarPlay / Android Auto**: riconosciuti anche quelli che si presentano come un iPhone o un telefono Android
  (es. SmartBox). Se dopo il ritardo non parte nessuna sessione, il dispositivo viene riavviato.
- **Popup delle novità a ogni versione**, con le novità di quella versione.

#### 0.2.2
- **Tasto del clima**: se è installato [MG4 Clima](https://github.com/ernestomicco2026-cell/HVAC-Clima-MG4) apre
  direttamente quello (la nuova schermata del clima in stile Tesla), senza far vedere per un istante il clima originale.
  Senza MG4 Clima tutto resta come prima.

#### 0.2.1
- **La home si apre da sola all'accensione**: dai log di questa versione la home MG arriva spesso *dopo* il launcher
  (da 13 a 52 secondi dopo), quando il controllo dell'avvio era già finito. Ora, finché la home MG non è comparsa, il launcher la
  aspetta (al massimo 3 minuti) e poi torna davanti; anche *Premi Home da solo* riprova invece di fare un solo
  tentativo. Retrocamera, CarPlay/Android Auto, chiamate e la home MG aperta apposta restano come prima.
- **Niente più crash all'accensione**: prima dello sblocco del sistema le impostazioni del launcher non sono leggibili;
  ora il launcher aspetta lo sblocco invece di chiudersi a ogni avvio.
- **Percentuale batteria in grande** (Impostazioni → Home): inverte km e percentuale.
- **Temperatura interna/esterna e percentuale della batteria più grandi** e più chiare, leggibili durante la guida.
- **Disinstallazione dall'auto**: Impostazioni → Sistema → *Disinstalla MG4 Launcher*. Rimette la home MG originale
  come predefinita e toglie il launcher, senza computer.

#### 0.2.0
Stesse novità della versione SWI69 0.3.2 (e SWI68 0.8.2 e 0.8.3), con i servizi della SWI132, verificati sul firmware
`SWI132-29958-1100R43`.
- **Pulsanti raggruppati** nella barra: **Clima** (A/C, AUTO, ricircolo) e **Comfort** (sedili e volante riscaldati).
  Un tocco apre sopra la barra un riquadro con le caselle grandi (si chiude toccando fuori o da solo dopo pochi
  secondi); pressione lunga: A/C e sedile guida. Funzionano anche con la barra grande, che ora ha di nuovo il mini
  player. Si possono spegnere nelle impostazioni (*Pulsanti raggruppati*). Il gruppo **Comfort** mostra solo i comandi
  che l'auto ha (come l'app Clima originale della SWI132); se non ce n'è nessuno, non compare.
- **LKA** (mantenimento corsia) e **OPD** (One Pedal Drive) nella barra, con lo stato reale dell'auto e gli stessi
  comandi dell'app Impostazioni veicolo: solo comando manuale, nessun automatismo all'avvio. Compaiono solo se l'auto li
  ha; si possono nascondere.
- **Pacchetti dei loghi radio per paese**, per FM e DAB: si scaricano una volta da questo repository (con controllo
  dell'integrità) e poi funzionano senza internet; paese automatico (dal **fuso orario** dell'auto, poi dalla lingua del
  launcher, confermato dalle stazioni DAB) o scelta di uno o più paesi, *Aggiorna* ed *Elimina* nelle impostazioni,
  installazione da chiavetta. I nomi DAB con `#` davanti e le varianti di una stazione (es. RTL 102.5) trovano il logo.
- **Nome delle stazioni sempre visibile**: nella lista delle stazioni e nei preferiti ci sono sempre logo, nome e
  frequenza (o DAB+). Solo nella copertina grande il logo resta da solo, con il nome accanto.
- **Riavvio del dongle CarPlay/Android Auto** che non si collega: solo con un dongle wireless riconosciuto (mai con un
  telefono via cavo o una chiavetta), al massimo 2 tentativi per accensione, mai durante una chiamata. Attesa
  regolabile e pulsante *Riavvia CarPlay/AA* nelle impostazioni.
- Launcher più leggero: log senza le righe di sistema ripetitive, tolti testi e icone non più usati, immagini dell'auto
  più leggere (identiche), i loghi non sono più dentro l'app.

#### 0.1.0
Prima versione per il software **SWI132 (MG4 MY24)**, **sperimentale**: non provata in auto, aspetto i vostri log.

**Novità**
- Stessa grafica, stesse opzioni, stessi testi e stesse lingue della versione **SWI69 0.3.1**.
- Servizi dell'auto verificati sul firmware `SWI132-29958-1100R43`: app originali, servizio veicolo, comandi di
  clima, ricarica, batteria, luci e fendinebbia, proprietà del sistema auto, radio, media, CarPlay e Android Auto
  sono identici alla SWI69. Cambiano solo i nomi delle cartelle di sistema delle app.
- **Navigatore MG** (Nav, presente sulla SWI132): compare nella pagina App e, senza telefono collegato, si apre
  toccando la barra della scheda Mappa.
- **Riconoscimento del software**: all'avvio il launcher legge il software dell'auto e distingue SWI68, SWI69,
  SWI132 e SWI133. Se è installato sull'auto sbagliata mostra un avviso con il link alla versione giusta e non tenta
  collegamenti.
- Aggiornamenti dall'app solo da questo repository; se era salvato il repository di un'altra versione, si passa da
  soli a questo.
- I log diagnostici vanno nella cartella **SWI132** del repository dei log.

</details>

<details>
<summary><b>Per sviluppatori: compilare, come comunica con l'auto, note</b></summary>

#### Compilare

Il launcher si compila con lo script `build.sh` incluso, senza Gradle; alcuni strumenti Android necessari non sono
nel repository e vanno aggiunti in `tools/`. La versione è in `version.properties`, i testi delle 8 lingue in
`tools/i18n.py` (polacco in `tools/i18n_pl.py`). Gli APK pubblicati sono nella cartella `releases/`.

#### Come comunica con l'auto

Il launcher usa gli stessi servizi di sistema della home originale **SWI132**: veicolo e batteria, clima,
luci, media, radio e CarPlay / Android Auto. Legge i dati e invia all'auto solo i comandi che tocchi tu (clima,
fendinebbia, sorgenti e brani); non modifica nulla del sistema.

La mappa di CarPlay / Android Auto non può essere mostrata dentro il launcher:
il pannello Mappa mostra le indicazioni del telefono e apre CarPlay / Android Auto a schermo intero.

#### Note

- L'immagine dell'auto deriva da una foto ufficiale MG; marchi e immagini appartengono ai rispettivi proprietari.
- I loghi delle stazioni FM vengono da [radio-browser.info](https://www.radio-browser.info), database pubblico e gratuito.

</details>

## English

#### 1.0.4
Fixes
- Right steering-wheel stalk: the volume wheel no longer changes station or track, and the next and previous arrows work again (in 1.0.3 the volume codes were read as next and previous). Volume codes learned by mistake in the Function check are cleared automatically
- Headlights are shown again on the car picture when «Lights and tyres» is on (the car only reports "lights on", without telling side lights from low beams)
- Tyre temperature, when enabled, now also updates while driving: every 10 seconds, only with the home screen in front, never in reverse
- The consumption chart no longer breaks off at low speed (it is now drawn from about 2 km/h). Fixed by rocchellid
- USB music: track covers when the car provides them (from the USB media session, never from the files on the stick), and Turkish titles written with the Turkish encoding shown correctly when the language is Turkish

#### 1.0.3
New
- Consumption chart (contributed by rocchellid), in Settings › Home, off by default: a "Consumption" tab next to Map and Media, in the car panel instead of the car picture, or in the Media panel below the music. Fixed scale from −10 to 30 kWh/100 km, regenerative braking below zero in green, average since switch-on; it restarts from zero at every switch-on and reads the power only while it is on
- Link with MG4 Radio (from 0.1.9): when it is installed, the home screen and the app show the same station, text, favourites and logos, and the launcher buttons control MG4 Radio. Without MG4 Radio the launcher works on its own as before
- List of the USB stick tracks in the right panel, with the playing track highlighted: tap one to play it (up to 500 tracks)
- "Music in the bottom bar: Always / Only if not already on the home screen" option in Bottom bar, "Always" by default: with the second choice, while the Media panel is open the climate buttons use the whole bar
- Service mode shared by all MG4 apps, in Settings › System: one switch for 1, 3 or 7 days that any MG4 app or the Store can turn on and end. If the launcher's old service mode was on, it moves to the shared one
- The day/night theme chosen by the launcher is also available to the other MG4 apps

Fixes
- Right steering-wheel stalk: next, previous and press (play/pause) work again with radio, USB, USB 2, Bluetooth and apps playing. If the car does not react within half a second, the launcher sends the command; never in reverse, during calls or with Android Auto/CarPlay. With favourites, the radio moves between favourites
- Radio logos: generic words ("radio", "FM", "the", "die"…) are no longer enough to match a logo; the "#" in front of DAB names no longer blocks the logo ("#RTL 102.5"); a logo broadcast over DAB is saved only when it arrives twice, identical, for the same station
- Logo "Update" also clears the DAB logos saved in the shared folder (MG4 Radio downloads them again)
- Climate menu: a tap on the steering wheel or seats that comes right after a tap on another of these buttons is ignored (before, a quick tap on the seat could switch off the steering wheel)
- Function check: no more false errors for the station name and the buttons right after switch-on; if the check cannot run within 2 minutes, the line says "not checked"
- Fixed a launcher crash when previewing the Halloween theme.

#### 1.0.2
New
- Brake light on the car figure while the car regenerates more than 2 kW (cosmetic only, with "Lights and tyres" on)
- FM station search by holding the forward and back buttons in the radio panel for half a second, through the car's radio service; a short tap still skips as before. DAB and favourites are unchanged
- "Single player when the large panel is busy" option in Media and navigation, off by default: with a map in the large panel, music stays only in the bottom bar and the map uses all the space
- "Windscreen only" in the airflow direction cycle (hidden if the car does not accept it)
- Right stalk press = play/pause for the launcher's USB 2 (the car already handles the other sources)
- "Stalk: favourite stations only" option, off by default, only where the steering wheel keys reach the launcher: on the SWI132 the car handles them, so the option stays hidden
- Workshop mode shared by all MG4 apps: if another app turns it on, the launcher steps aside until it ends
- New recirculation icons (designed by rocchellid) on the home screen and in the Climate menu
- "When the phone connects: Map" option in Media and navigation, off by default and only with MG4 Link: when Android Auto connects the right panel switches to the map (idea by rocchellid)

Fixes
- Lights on the car figure: the "Lights and tyres" option worked the wrong way round. Now on = lights, indicators and tyre temperature shown, off = hidden
- The "National Day" theme takes the country of the radio logos (manual or automatic choice) instead of the system region alone: with the "it-CH" region it showed Switzerland
- Radio logos: Portugal aliases rebuilt (RDS names such as "OBSRVDOR" and "COMRCIAL", main station names) and wrong matches removed, in Portugal and in other countries. With only the frequency the station cannot be identified and stays without a logo
- Temperature arrows always coloured (blue to lower, orange to raise), by day and by night
- Large radio panel: the station name (RDS or DAB) is always shown, from the same source as the bottom panel; without a name, the frequency
- Consumption bar with "Both": now shown right at start-up
- Reverse at ignition: an R read for a moment at start-up counts only if confirmed; the Home button always brings back the launcher, except in R with the camera in front
- Tyre temperatures: while driving the last valid value stays, for up to 10 minutes
- Radio logos: a logo "by start of name" is used only with one safe candidate, no logo inherited from the previous station, and "Update" also clears the logo memory
- Resume at ignition: if the source was paused when the car was switched off, it resumes paused
- App in the map panel (e.g. ABRP) freezing: while driving, with the picture frozen for over 20 s, the launcher wakes it up without reopening it
- Steering wheel keys and gear buttons: no more false errors in the Function check for screens that are not open
- Android first-setup fallback home left active: the launcher becomes the default home again, never leaving the car without a home

#### 1.0.1
New
- "Reduced margins" option in Settings › Appearance and language, off by default: less space around the panels, so the home screen makes better use of the display
- With the Radio playing, a tap on the media panel (outside the buttons) opens MG4 Radio, if installed. Station and source do not change
- MG4 Energia opens directly from the car panel and the app list when it replaces the original Energy app, without the SAIC screen that used to flash briefly
- "License" item in Settings › System: GNU GPL-3.0 or later, source code address, third-party parts and the full license text, readable even offline

Fixes
- Icons: MG4 apps show their light icon with the light theme and their dark icon with the dark theme; shortcuts to external apps in the bottom bar have the same size as the other icons
- Large bar: the Radio and Settings shortcuts stay, as in the normal bar
- Radio favourites: they scroll with your finger, without starting a station by mistake
- SAIC side bar: hidden only in external apps, it stays in the original SAIC apps
- Gear buttons of the quick panel and of the app list in the format shared by all MG4 apps
- More accurate diagnostics: reverse counted only for the version in use, no station change reported for a new RDS name alone, start-up check repeated after 60 s if Android is still finishing its first setup

#### 1.0.0
Fixes
- Start-up: the waiting screen of the first seconds has been removed. It was derived from MG4Dash and, with both apps installed, it may be the cause of the freeze on the MG logo reported on two cars. Android's own waiting screen is now shown during the first seconds
- Other launchers: if you choose another launcher as home, MG4 Launcher does not take its place back. When you install a new one, Android's question about which one to use is left to you. To go back to MG4 Launcher: Settings › System › *Use as default home*
- Starting with reverse engaged: if the launcher opens before the gear is read, it moves away from in front of the camera
- Reliable start: the MG home screen is turned off only if Android has its own waiting screen; otherwise it stays on
- Crash safeguard rewritten: if the launcher closes several times in a row right after opening, the MG home turns back on by itself

#### 0.6.5
New
- Home screen car redrawn from the 3D model, with the four wheel designs (black 16", Aero 17", Luxury 18", XPower 18") built into the image. The chosen wheel changes the image at once and is shared with the other MG4 apps
- Charging animation for each wheel design: the package for the chosen colour and wheel is downloaded (automatically on Wi-Fi, after confirmation on the car's mobile data). Until it is available, the Aero 17" package is used if already present
- Android Auto in the map panel via MG4 Link: with MG4 Link installed and an Android Auto phone connected the map appears in the panel. Option in Settings › Media and navigation, on by default. With CarPlay, without MG4 Link or if MG4 Link does not respond, the panel shows the music
- New Sounds section: control clicks and lock/unlock sound, both off by default. The door lock is only read and the option appears only if the car exposes its state; no sounds during calls, lock and unlock play only with the car stationary (contribution by lukeet332, PR #73)
- Smoother gestures: pages and the top panel follow your finger (contribution by lukeet332, PR #72)
- MG4 Store built into the launcher always at the latest available version

Fixes
- Driving profiles: an automatic profile (ignition or phone) does not change ACC and TJA while driving; the change is applied at the first stop in P, if that profile is still active. From manually selected profiles and the Drive group button it stays immediate, never in reverse
- 360 button: opens only the camera chosen in Settings › Car › Camera. If the chosen app does not open a notice appears, without opening the original camera instead
- Reverse: gear codes other than P, R, N and D are no longer taken as a gear; a reverse engaged right after another is handled as a new one; a camera closed by the car after reversing is no longer counted for the next reverse
- Camera safety: the "once per ignition" repair follows the car's real ignition and is not repeated if the launcher restarts

#### 0.6.4
New
- Android Auto and CarPlay: with the phone connected the right panel shows the music (cover, title, progress, controls); they open full screen from the bar icon or the tab at the top. Android Auto and CarPlay inside the map panel are suspended in this version
- Driver assistance: ACC and TJA can also be changed while driving, from the button and from the driving profiles; never in reverse. Only the mode changes, and the value is read back after the command
- App icon in two versions, dark and light, for the night and day theme

Fixes
- Camera: a reverse counts as answered if any camera appears, also as a window above the other apps (MG4 Camera Mod, MG4 Vista) or with the car's «cameras open» notice. The automatic switch to Original only happens if no camera appears for two reverses in a row. If a 360 app turns the original camera off again, the launcher no longer re-enables it and shows a notice; it tries again when the choice is changed in Settings › Car. Users with Original chosen by the 0.6.3 check go back to Automatic
- Reverse: when the car closes the camera, the launcher coming back to the front is no longer moved away or reported as an error (the original MG home no longer stays in front after reversing)
- Music: with Android Auto the track bar now moves forward instead of staying between 0:00 and 0:02
- Day/night theme: at most one change per minute; tunnel below 10 lux for 20 s, exit after 5 s of light. No more night theme in broad daylight in covered car parks
- Stability: safer home rebuild when the time is updated and when the holiday theme changes

#### 0.6.3
Safety
- Reverse: the launcher never opens or forces a camera. In R the camera is handled by the car with the original rear camera or by the chosen external app (MG4 Vista, MG4 Camera Mod, DriveHub). In R, in the 3 s after it and while a camera is in front, the launcher does not come to the front and does not open apps; outside R the Home key always goes to the launcher. The old safety net that reopened the camera is gone
- Camera: a single choice for reverse and the 360 key in Settings › Car (Automatic by default, Original, installed external apps; «Other app…» and «Hidden» only for the 360 key). With Original the original camera is re-enabled even when an external app is installed
- Camera safety: at start-up and in P, with the car stopped, it checks that the camera is ready. It re-enables disabled parts of the original camera or restarts its service, once per start-up; if the external app does not appear for two reverses in a row it switches to Original with a notice. «Repair the camera automatically» switch, status and latest repairs in Settings › Car, item in the function check
- ★ key «Camera»: opens nothing in R or in the 3 s after it

New
- Holiday themes, each in its own period and with its own switch: Christmas, New Year (fireworks and the new year), Valentine's Day, Carnival, Easter (calculated date), Halloween and the national day of the system country. Settings › Look and language › Holiday themes, with a 10 s «Try» and «Falling animation». 0.6.2 choices are kept (off stays off, snow off stays off)
- What's new window with shorter texts and a professional tone

Fixes
- CarPlay and Android Auto in the panel: no empty lilac or black band above the map. The useful area is searched inside the system video, a new measure only counts if two readings in a row agree, and switching CarPlay ↔ Android Auto or phone starts the measure again. «Only the map» no longer changes the useful area
- Settings: rows without a title or description can no longer close the launcher

#### 0.6.2
Safety
- Reverse: the safety net no longer gives up after 3 attempts. While the lever is in R and no camera is in front, the camera is brought back every half second, even if Android brings back the launcher (at start-up) or another app (CarPlay, Android Auto, MG home). A launcher that comes back in front in R leaves right away. The turn-signal camera closes as soon as R arrives and never opens in R
- Updates: the downloaded APK must match the sha256 written in latest.json, otherwise it is not installed

New
- CarPlay and Android Auto in the map panel take the shape of the picture: the map sits on top, whole, with no bands, cuts or stretching; below there is a strip with the music (cover or logo, title, previous / play / next) and the Map/Media switch. If the picture is narrower, the map uses the full height with side bands. Navigation apps keep the whole panel
- The useful area is measured better: from the system video and, if that does not add up, from the pixels (the empty band on top is gone). Until it is measured «Connecting…» is shown, never the empty band. MG4Link recognised and given the panel size
- The option is now called «Android Auto / CarPlay in the map panel»; the Fill / Whole / Stretch choice is gone (no longer needed)
- Holiday theme (Settings → Look and language): Automatic by default, from 8 December to 6 January. Lights on the panels, falling snow (stops when driving above 5 km/h, during calls and in reverse), snow on the car roof, a small tree, striped battery bar, golden border, «Happy holidays»
- Gestures: «Swipe down from the top centre» can open the climate (MG4 Clima or the original); the sides keep the quick panel. Works over full-screen CarPlay and Android Auto too

Fixes
- Quick panel: the Wi-Fi tile no longer disappears when the command fails (the Wi-Fi settings open). No tile disappears because of an error
- Quick panel that sometimes did not come down: taller start area on the home, short swipes accepted, gesture restored after a system panel
- SAIC side bar: with «Always hide the system dock» it stays in the original launcher; values written by other apps are kept
- Day/night theme: follows the headlights in about 5 s (before, over a minute), a single switch at dawn and dusk, starts with the theme of the last trip without flashing, and no longer reverses a change made by the car
- Diagnostics: permissions explained when the launcher is installed as a normal app, camera turned off by MG4 Camera Mod no longer marked as an error, log relay 502 errors no longer marked as errors
- Read-only study of the instrument cluster (screens, free area, page, car and AllGo services): log only, nothing drawn on the cluster
- Cleaner logs (denied tyre sensor permission written only once); build: CLAUDE.md says where to get MG4 Store; new tests/ folder with quick checks (texts, latest.json and sha256)

#### 0.6.1
Safety
- The launcher no longer covers the reversing camera. Before, at start-up it could open over the original rear camera or MG4 Vista. Now it does not come to the front or open any app while the lever is in R, in the 3 s after, or with a camera in front (only commands tapped by the user work outside R). One single camera list for the whole launcher
- Safety net: if the rear camera it opened stays under the launcher, the launcher steps back and reopens it (at most 3 times). With MG4 Vista installed it waits 1.5 s more, so two cameras never open on top of each other
- New check «Camera never covered by the launcher» in the diagnostics

New
- Map panel: CarPlay and Android Auto fill it with no bands («Fill» mode, default; the cut is on the right, the left column stays whole). In Media and navigation → «Fit in the panel» you can also choose «Whole» (everything visible, with bands) or «Stretch». Remote tuning with releases/riquadro.json
- The start-up (or phone) profile is applied while driving too, for the settings the original app allows while driving. The others (Custom, ACC/TJA) are applied by themselves at the first stop in P. Small notice at the top
- Home: «Tyre temperature» below the pressure, new option, off by default

Fixes
- CarPlay: the track bar no longer jumps back to zero (Spotify)
- SAIC menu sliding from the top: closed with the right command (before it could reopen)
- Diagnostics: update read at the last successful try, dock hidden also with another app's value, home returns without counting the start-up resume (which no longer changes the station if the radio is already playing), DELETE_PACKAGES optional with an explanation, quick apps that cannot be opened flagged in the settings
- Reboots: one line for the boot reason and a summary of the programs closed in the last 10 minutes

#### 0.6.0
Fixes
- Android Auto and CarPlay in the map tile: no more empty band at the top or black area, the video fills the tile and touches land in the right place
- The CarPlay or Android Auto tile also starts when the phone connects before the home screen is ready
- The tile's «full screen» button is now bottom right, no longer under the Bluetooth/Wi-Fi row

New
- The wireless charging icon appears by itself next to Bluetooth and Wi-Fi (also in the top shade) when the phone is charging or there is a warning; no more switch
- New option, off by default: only the map in the tile, without the CarPlay bar
- Default navigator: «Other app…» also lists CarPlay / Android Auto apps (like MG4CPlay) and «Show all apps»
- New «ADB debugging» item in Settings → System (needs the MG4 ADB app)
- Reverse: the original backup camera comes after 1.5 seconds instead of 3
- Icons with the same stroke everywhere, X and gear on the common model of the MG4 apps

#### 0.5.9
Fixes
- Android Auto in the map tile: the launcher measures where the video really is and puts it back in place
- CarPlay or Android Auto started in the tile on connection are no longer closed after 6 seconds
- The system bar quick menu no longer closes because of the launcher

New
- Gestures on for everyone (bottom edge also over Android Auto and CarPlay, top shade, quick menu); turn them off in Settings → Gestures
- Reverse: if no camera appears after 3 seconds, the launcher opens the original one
- New option, off by default: phone wireless charging icon, only on cars with the charger

#### 0.5.8
Fixes
- CarPlay and Android Auto in the map tile are shown whole, nothing cut off; «Open full screen» no longer leaves a black screen
- Opened apps stay in front: Back and gestures no longer disappear over apps
- Restarts while driving: the report also shows what Android saved and when the last car line was written

New
- New option: CarPlay or Android Auto in the map tile when you connect the phone (off by default)
- 360 key: choose which app it opens (Automatic, original 360, MG4 Vista and the other 360 apps)
- Study of the system bar, climate and windows on real cars (read-only, turns itself off after 14 days)

#### 0.5.7
Fixes
- Station list and FM search fixed

#### 0.5.6
Fixes
- The Home key no longer changes the station: steering wheel button learning fixed

#### 0.5.5
Fixes
- The Home key no longer changes the radio station

New
- New icon
- Lights and tyres on the car picture (turn it on in Settings)

#### 0.5.4
Fixes
- The system dock no longer shows when you open the top panel
- Restarts reported only when they really happen
- Turn signal camera also with MG4 Vista
- Fewer calls to the radio, more stability
- Android Auto and CarPlay in the map tile without distortion or cropping

#### 0.5.3
- Logos, favourites and DAB list in a folder shared with MG4 Radio
- The Radio button opens MG4 Radio when it is active

#### 0.5.2
Fixes
- The top panel no longer opens the system side menu
- Updates and packs: right away on Wi-Fi, on the car's data it asks first

#### 0.5.1
Fixes
- More reliable weather: asks for the approximate location when needed
- Black box without false alarms when the car is stopped

#### 0.5.0
Fixes
- **Black box**: no more false "unexpected restarts". The "normal end" counts even with lines after it; the automatic log
  is sent only with real evidence (system_server crash or car on in the last line). Radio calls are written only when
  something changes, plus a summary every minute. No more null characters in the log. At the top of the restart log:
  car on or off, gear, speed and READY.
- **Function check**: no ✗ for other people's errors (crashes of the previous version, 360 app without preview, no
  internet, quick apps uninstalled, keys not pressed).

New
- **New top panel**, Android style: clock, date, weather, status icons, big brightness bar and 8 tiles (Wi-Fi,
  Bluetooth, data, hotspot, night theme, edge gesture, navigation voice, screen off). Choose them in Settings → Gestures.
- **Weather next to the outside temperature**, with 11 icons and one word ("partly cloudy", "ice risk"…). Source
  Open-Meteo, with the position rounded to about 10 km, never saved or logged. Turn it off in Settings → Home.
- **8-key climate menu**: AUTO, A/C, recirculation, airflow, windscreen, rear window, quick defrost and open the climate
  app (SWI68 issue #36).
- **Items you can hide** (SWI68 issue #37): buttons under the car and Drive group items with a switch and drag to
  reorder. With all hidden, the car takes the space.
- MG4 Diagnostics (retired): if installed, one line in the diagnostics.

#### 0.4.2
Fixes
- The launcher no longer crashes at start-up before unlock (it happened three times at every boot since 0.3.9).
- **Black box**: the launcher keeps the latest events in a small memory (at most 128 kB). After an unexpected restart of
  the infotainment it sends by itself what happened before (only with "Send logs automatically" on). The diagnostics
  have a new "Previous start" section.
- Crashes from before a restart stay in the log (the crash buffer is read by time, no longer by number of lines).
- The **Default navigator** setting is back in proportion (buttons under the text). The same for "The 360 button
  opens", "Panel next to the climate" and "Service mode".
- Diagnostics without false permission errors: those of apps that are not installed, or optional ones, do not count.

#### 0.4.1
- **Intelligent battery heating while driving too**, as in the original app (issue SWI68 #37, thanks to **confor1max**).
  State re-read before the command and after 2 s; if the car does not accept it, the message says so. When on, the
  button is all **red** (charging bar, Driving group, quick menu) and the Driving button shows a red dot. New key in
  the **quick menu**.
- **Indicator camera in the car card** (PR #56 by **lukeet332**, thank you!): with the turn signal on, the car card fades
  into the 360 app side camera and then back. Off by default (Settings → Home); the setting appears only if the 360 app
  with the preview is installed (MG4 360 by **jamakr4**, for interoperability only: no code copied). The original
  camera is never touched. New line in the Function check.
- **Bottom-edge gesture**: if you had turned it off by hand it stays off (0.4.0 turned it back on for everyone); it is
  still on by default for those who never chose, as on the other versions.
- Cluster module: the setting no longer appears (this car has no cluster app). Function check: line "Steering wheel ★
  keys (excluded)".

#### 0.4.0
- **Bottom-edge gesture on for everyone**, also when updating, with a notice in the news popup that says how to turn it
  off (Settings → Gestures). With MG4 Swipe active it stays off by itself.
- The news popup shows this version's news.
- **Steering wheel ★ keys** removed for now: the keys do what the car decides.
- **Battery heating** again only with the car stopped, as on the other versions.

#### 0.3.9
Fixes
- **Radio with the car off**: if the infotainment wakes up by itself with the car off (for example while charging),
  nothing starts any more. The saved source resumes only when the car is really on, **once per trip**, never over
  CarPlay or Android Auto; the Home key does not touch the source; when the car turns off, what the launcher started
  stops. New option "Resume audio at start-up" (Media and navigation).
- The **CarPlay/Android Auto** chip among the sources switches only the audio, without opening the screen.
- **Apps in the map panel** (ABRP, Waze…): taps control the app, a button opens it full screen ("Tap in the panel"
  option), the app stays alive and if it jumps to full screen the panel closes.
- Reverse: the camera gets 6 s to open; DriveHub Kamera counts as a 360 app; after reversing the window that was open
  comes back, never another launcher or a system window.
- Function check: the "Log" line looks at the last real upload.

What's new
- **Driving section** and Driving group: drive mode and regeneration (also while driving), Custom settings, brake pedal
  response (before "Brake pedal").
- **Driving profiles** (up to 5): at start-up, with the phone or by hand; export/import to a file.
- **Quick apps** next to Map/Media: from 0 to 3.
- **Battery heating** also in the Driving group (optional, in the warm colour when on).
- **Bottom-edge swipe** like MG4 Swipe, over any app, even without the accessibility service; on by default on new
  installations.
- Ideas taken from [MG4 Control](https://github.com/SliDeeN/MG4Control) by **SliDeeN** and from
  [MG4 Swipe](https://github.com/Tommasov/MG4_Swipe) by **Tommasov**.

#### 0.3.8
- **Intelligent battery heating**: before, the launcher showed it the wrong way round (it looked on when it was off).
  It is now read like the original charging app and the state is right. The launcher never turns it on by itself: only
  when you ask, with the car stopped. New "Battery heating" button among the home charging buttons.
- **Automatic theme decided by the sun**: in daytime it stays light even with the headlights on; with the sun low the
  headlights bring the night forward; after sunset it is dark. In a tunnel it turns dark and goes back to light at the exit.
- **Android Auto in the map panel** (Media and navigation): Off, from the launcher, or with **MG4Link** (thanks to
  **lukeet332**). One tap opens it full screen; never during a call or in reverse.
- **Panel from the top**: Wi-Fi, Bluetooth, hotspot, mobile data and navigation voice volume, if the car lets them be controlled.
- **360 camera**: if another 360 app is installed (MG4 360, MG4 Camera Mod) the launcher no longer touches the original camera.
- **Navigator in a window**: if it leaves the panel and goes full screen by itself, the launcher turns it off for that app and tells you.
- **Function check**: inside temperature and headlights that the car does not provide, and no internet, no longer count as errors.
- Progress bar that moves with **Spotify** too; **MG4Link** in the app list when it is installed; more patient log
  upload on a slow connection; radio at start-up that really waits for the tuner to be ready.

#### 0.3.7
- Settings in 8 sections (Car, Home, Bottom bar, Charging, Media and navigation, Gestures, Look and language, System), with Tests and diagnostics in a separate menu; edge gestures, a quick panel with screen brightness and a quick menu from the left edge (off by default); LKA and One Pedal can be changed while driving too, as in the original app; intelligent battery heating switched on and off from the settings (car stopped only); the launcher theme also applies to the system and comes back by itself if another app changes it; no more "Always / Just once" question after installing other apps; at start-up with Android Auto or CarPlay the phone is awaited instead of starting the radio; new Playing app source; Android Auto progress bar that moves by itself; charging animation with the flow only when current is really flowing and "Charging scheduled at hh:mm"; coloured temperature arrows; unreadable RDS names fixed; the original 360 camera is always restored if another app had disabled it.

#### 0.3.6
- Safer log upload (through a relay server); Full diagnostics in Settings → System, also automatic after each update; the function check waits for network and services after start-up; system bars stay still during calls (thanks to lukeet332); CarPlay cover also looked for in the other sessions; instant consumption next to the battery (optional).

#### 0.3.5
- Android Auto, USB stick and radio work normally at start-up (the dongle restart only acts with a real dongle); Turn off the car from the settings (only in P, checked again before the command); car panel aligned with the SWI68; navigation in a window inside the map panel (experimental, if the navigation app allows it); charging animation: Simulate charging button, much faster preparation and a log sent automatically on the first charge; Android Auto and CarPlay among the sources while the phone is connected, with title and artist (and cover, if found); bigger song and station text; Swipe up to go back (optional); swipe down from the top in full screen (optional); choose the 5 buttons of the charging bar; dark theme when the headlights are on (optional); a manually chosen theme no longer switches back; steering-wheel next/previous buttons; air direction, front demist and rear-window heating in the Climate menu (thanks to sommistica); no more false station and headlight errors.

#### 0.3.4
- **Charging animation**: it now also starts with the screen on and the car parked in P. Version 0.3.3 mistook
  ignition-on for READY and kept it always stopped. READY is now read from its real signal (SENSOR_EPTRDY): the
  animation stops only in READY, while moving or in a gear other than P, and starts only with the car panel visible.
- **Cable plugged in**: if the socket says "unplugged" but the charging state says "cable attached", the cable counts
  as attached (the disagreement goes to the log).
- Feature check: new "READY read" test. Texts checked in all 8 languages (the ones left in English are now
  translated too).

#### 0.3.3
- **Safe uninstall**: "Uninstall" turns the original MG home back on, checks that it is really active and only then
  removes the launcher; while the confirmation is on screen the launcher no longer switches it off again. Opening the
  Android settings also turns the MG home back on in advance. If you are already stuck on "Smartphone starting", the
  small **MG4 Ripristino Home** app (link at the top of this page) works on every version.
- **New home**, the same as the SWI68 version: FM/DAB at the top of the left column with the station list at the same
  height, Map/Media at the bottom before the favourites, bigger source buttons always with their label; CarPlay and
  Android Auto only in the bottom bar with their original icon.
- **Car panel your way** (Settings → Home): Show (as now) or Hide; in its place a big clock and date, Map, Media or
  Phone favourites.
- **Car drawn from the 3D model** and **charging animation** when you plug in the cable (plugging in, charging, charge
  complete, unplugging). The package for the chosen colour downloads by itself; it can be turned off in the settings.
- **System-wide day/night theme**: the launcher decides it (manual choice, headlights, sunrise/sunset) and writes it to
  the system the way the MG apps do (SKIN_THEME_CONFIG), so Climate, MG apps and the pull-down panel follow by themselves.
- **MG4 Store included**: on the first start it installs itself if missing.
- **Steering wheel buttons with USB 2**: next/previous on the lever reach USB 2 even when the system would send them
  to USB 1.
- **Station list**: built from the FM and DAB stations you listen to and from searches; if it is empty the favourites
  are shown.
- **Radio at start-up** more reliable: it waits for the tuner to be ready (up to about a minute).
- **Navigation app of your choice** and **audio sources of your choice**; **uninstall apps**: long-press the icon of an
  app you installed → "Uninstall".
- **Settings**: changing an option keeps the page where it was, even after a long pause.
- **Charging animation**: if the package changes on GitHub, it downloads again by itself (checked every 12 hours).
- Feature check with the "system theme", "headlights" and "charging animation" tests; the "Order at the top" option of
  0.3.2 is no longer needed and has been removed.

#### 0.3.2
- **Second USB port**: USB 1 and USB 2 are separate sources (the choice appears with a stick in USB 2). With USB 2
  the steering wheel lever changes track even if the music was started from the original launcher.
- **Panel next to the climate of your choice** (Settings → Bar): *Media* (as before, default), *Phone favourites*
  (up to 6 contacts from the Bluetooth phonebook, one-tap call; "Connect the phone" when none is connected) or
  *App shortcuts*.
- **Order of the top controls** (Settings → Home): "Sources, then Map/Media" (as before) or "Map/Media, then
  Sources". The Bluetooth/Wi-Fi/4G icons stay on the right, the fog-lamp corner stays free.
- **FM/DAB** back beside the controls, bigger (as on the SWI68).
- **Feature check** (Settings → System): tests, by reading only, services, temperatures, theme, USB, Bluetooth,
  stations, steering wheel buttons, fog lamp, seats and wheel, log upload and updates; ✓ / ✗ / — with a plain
  sentence and a *Send log* button. Missing features no longer offer "Automatic".
- **Day/night theme**: the system value is also ignored when it stays on "night" while the sun is up.
- **Inside temperature**: Automatic / Show / Hide; the option disappears if the car doesn't provide it.
- **Bluetooth at start-up**: music restarts once the phone is really connected (30 seconds at most).
- **Station list**: refreshed when coming back from the Radio app and after scans; if empty, favourites are shown.
- **Log upload** more reliable on short trips too (new attempts, queue sent again at the next start).
- **Fix**: crash with a chosen app that has no main activity; if the top-right app is gone, CarPlay/Android Auto
  comes back.

#### 0.3.1
- **Automatic day/night theme**: it now really switches. The car's system never changes day/night, so the launcher
  uses sunrise and sunset worked out from your position (no internet needed) and, around sunset and sunrise, the car's
  headlights. The switch happens after one minute of a stable value; a manual choice always wins.
- **Headlights on the drawn car**: with dipped beams or side lights on, the drawing shows the headlights on.
- **Back after reversing**: when the cameras close you go back to the previous app (CarPlay, Android Auto, also via a
  box, or the navigator). New option "After reversing, go back to the previous app", on by default.
- **Audio source at start-up**: the last source really used comes back (Bluetooth, radio, USB, CarPlay/Android Auto);
  if the phone isn't connected it falls back to the radio. The radio really starts with the Play button too.
- **Radio not ready**: the launcher retries by itself after 1, 2 and 4 seconds.
- **Bluetooth**: more reliable switch to the source (new attempts before opening the Media app) and track artwork in the
  media card, if the phone sends it.
- **FM/DAB band under Radio**: smaller and attached to the Radio button, shown only with the radio. Play/next/previous
  get more room.
- **Top-right button**: chosen in the settings (Android Auto/CarPlay, an app, none). With "None" the media sources
  always keep their label.
- **Temperatures**: the outside one is more compact, on the left, number and unit only. The inside one (option) shows
  "--" if the car doesn't provide it, never the outside value instead.
- **Tyre pressures** without the Front/Rear labels and with bigger numbers.
- **"360°"** instead of the camera icon wherever it appears; USB video now has a film strip icon.
- **Seat and steering wheel heating**: new Automatic/Show/Hide choice. Every command is read back from the car after a
  second and, if it had no effect, the button returns to the real state.
- **Charge limit**: new Automatic/Show/Hide choice (Automatic = only if the car supports it).
- **Scheduled charging**: new button among the charging ones, only if the car supports it (on/off; the times are
  changed in the Energy app).
- **Smoother animation** between the home and the Apps screen.
- **Updates**: automatic check at start-up and every 6 hours, Update button on the home too, important remote notices
  and urgent updates only while the car is stopped.
- **System light indicator**: if the indicator appears over the launcher, the home always keeps its corner free.

#### 0.3.0
- **Unlock charging socket**: new always-visible button in the charging bar (with confirmation; shows
  Locked/Unlocked and explains why if the car hasn't reported the state yet or the socket is already unlocked).
- **Car Home button (to verify in the car)**: the Home button touched from the car's settings returns to the home.
- **Distance unit**: new "Distance unit" option (Automatic/km/miles); with the car set to miles, range and
  distances are converted automatically.
- **Physical Home button**: with the launcher in the foreground it now closes every open popup (Climate, Comfort, apps,
  settings...).
- **Day/night theme**: the automatic switch follows the car's own signal; if it happens while the launcher isn't in
  the foreground, it's picked up again on return.
- **Radio logos (RDS/DAB)**: new choice order: RDS/DAB → language and region in agreement → timezone → region
  alone (then language, then IT); a manual choice always stays on top.
- **Android Auto/CarPlay**: much bigger "Open" button, and the whole card is now touchable to start the projection.
- **360 button**: new "The 360 button opens" option (original 360 / MG4 360 / another app / hidden); on SWI132 the
  default is hidden.
- **No internet**: growing pause between retries (logs, updates, logos) and a single "offline" line in the diagnostics.
- **Climate icons**: new ISO-style icons in the bar and in the Climate and Comfort popups, with the real recirculation state.
- **Settings** reorganized into 7 sections, with a scrollable menu and an always-visible updates box.

#### 0.2.8
- **CarPlay/AA dongle restart**: phones connected with a cable (iPhone, Android Auto) are no longer reset. It only acts
  on wireless dongles recognized by name (e.g. smartlinkBox, OKBox, AAWireless, SmartBox, AutoKit) or already seen in a
  session with the dongle's name; CarPlay dongles that show up as an iPhone are recognized after the first session.
  With a phone connected the USB port is left alone. The log shows why each device was excluded.
- **Speed**: the launcher grants itself the speed permission; if the car doesn't allow it, speed is no longer read
  and this is written to the log only once.
- **Certificates**: added the USERTrust ECC and Sectigo R46/E46 roots (besides USERTrust RSA) for logos, updates and
  log upload; the log shows the exact cause of connection errors.
- **Android first-time setup**: if the home turns out to be Android's first-time setup, the launcher recognizes it,
  writes the setup state to the log and doesn't treat it as the MG home.
- **Logs**: nothing is sent from phones, emulators or unrecognized firmware.

#### 0.2.7
- **App screen**: separate size for icons and text (larger), chosen in settings.
- **Dongle**: the log records whether the dongle reappears after the reset.
- **Certificates**: added the USERTrust RSA (Sectigo) security root for connections to GitHub.
- **360° button** removed: this car doesn't have it.

#### 0.2.6
- **Reliable start**: the launcher becomes the system home and always starts when the car turns on and with the Home
  button. Only the main screen of the MG home is turned off (the rest of the MG app keeps working); it comes back by
  itself with workshop mode, the switch turned off, "Uninstall", opening the MG home on purpose, or if the launcher
  closes 3 times in 3 minutes. It can be turned off in Settings › System.
- **More reliable start**: opening the MG home on purpose no longer blocks the next start; if the MG home doesn't
  show up the launcher opens anyway; if another app removes its accessibility service it puts it back; warning if
  another launcher is installed.
- **Radio logos**: Australia and South America (downloadable packs), and the country can be typed by hand (Code button).
- **CarPlay / Android Auto**: opens with a single tap and has its own icon in the bar while the phone is connected.
- **Settings**: removed the blank space between Car panel and Bottom bar.

<details>
<summary><b>Older versions</b></summary>

#### 0.2.5
- **Driving group** in the bar (car icon between the lane lines): LKA, One Pedal, **driving assistant** (Off / ACC / TJA)
  and **brake pedal feel** (Comfort / Medium / Sport) in a single panel, only the controls the car has. Assistant and
  pedal can only be changed with the car stopped.
- **3-state recirculation** like the original climate app: Inside → Outside → Auto, with a changing icon.
- **Inside temperature removed**: the car does not send it to the screen (the "ambient" value was the outside
  temperature). The settings explain why.
- **Apps page**: with **Modifica** (Edit) you can now hide the car apps too, not only the installed ones.
- **Home button**: now always brings back the launcher. In the firmware the MG home takes precedence and Android always
  picked it, even with the launcher set as default home (it happened on almost every car).
- **Outside temperature**: no more false 0° when the car does not have the reading yet.

#### 0.2.4
- **Fan set to OFF**: the car doesn't accept the fan at 0 and put it back to 1 after a moment. Like the original app,
  the fan goes from 1 up and OFF now really turns the climate off.

#### 0.2.3
- **Choose your wheels** in the settings (Car, under the colour): 16″ black covers, 17″ Aero two-tone (standard),
  18″ Luxury / Trophy and 18″ XPOWER. They show on the car in the home and in the preview.
- **More reliable outside temperature**: the launcher checks the firmware validity flag, like the original panel, and
  no longer shows invalid values such as -40°.
- **Inside temperature hidden**: the car doesn't provide it through the standard properties. The one called "ambient"
  is the outside temperature, which used to show as inside with the option on. The launcher now looks for it among all
  the car properties and writes what it finds in the logs, so it can be added in a future version.
- **CarPlay / Android Auto dongles**: those that show up as an iPhone or an Android phone (e.g. SmartBox) are now
  recognised too. If no session starts after the delay, the device is restarted.
- **What's new popup for every version**, with that version's news.

#### 0.2.2
- **Climate button**: if [MG4 Clima](https://github.com/ernestomicco2026-cell/HVAC-Clima-MG4) is installed it opens it
  directly (the new Tesla-style climate screen), without briefly showing the original climate. Without MG4 Clima
  everything stays as before.

#### 0.2.1
- **The home opens by itself at start-up**: the logs of this version show the MG home often arriving *after* the
  launcher (13 to 52 seconds later), when the start-up check had already ended. Now, until the MG home has appeared,
  the launcher waits for it (up to 3 minutes) and then comes back to the front; *Press Home automatically* also
  retries instead of trying once. Rear camera, CarPlay/Android Auto, calls and an MG home opened on purpose are left alone.
- **No more crashes at start-up**: before the system is unlocked the launcher settings can't be read; the launcher now
  waits for the unlock instead of closing at every start.
- **Large battery percentage** (Settings → Home): swaps km and percentage.
- **Bigger, brighter inside/outside temperature and battery percentage**, easy to read while driving.
- **Uninstall from the car**: Settings → System → *Uninstall MG4 Launcher*. It restores the original MG home as
  default and removes the launcher, no computer needed.

#### 0.2.0
Same changes as the SWI69 version 0.3.2 (and SWI68 0.8.2 and 0.8.3), with the SWI132 services, checked on the
`SWI132-29958-1100R43` firmware.
- **Grouped buttons** in the bar: **Climate** (A/C, AUTO, recirculation) and **Comfort** (heated seats and steering
  wheel). One tap opens a panel with big tiles above the bar (it closes when you tap outside or by itself after a few
  seconds); long press: A/C and driver seat. They also work with the large bar, which now has the mini player again.
  They can be turned off in settings (*Grouped buttons*). The **Comfort** group only shows the controls your car has
  (like the original SWI132 Climate app); if there are none, it does not appear.
- **LKA** (lane keeping) and **OPD** (One Pedal Drive) in the bar, with the car's real state and the same commands as the
  Vehicle settings app: manual command only, nothing automatic at start-up. They only appear if the car has them; they
  can be hidden.
- **Radio logo packs per country**, for FM and DAB: downloaded once from this repository (with an integrity check) and
  then they work offline; automatic country (from the car's **time zone**, then the launcher language, confirmed by DAB
  stations) or one or more countries of your choice, *Update* and *Delete* in settings, install from a USB stick. DAB
  names starting with `#` and station variants (e.g. RTL 102.5) find their logo.
- **Station names always shown**: the station list and the favourites always show logo, name and frequency (or DAB+).
  Only the large cover keeps the logo on its own, with the name next to it.
- **Restart of a CarPlay/Android Auto dongle** that does not connect: only with a recognised wireless dongle (never with a
  wired phone or a USB stick), at most 2 attempts per start, never during a call. Adjustable wait and a *Restart
  CarPlay/AA* button in settings.
- Lighter launcher: logs without repetitive system lines, unused texts and icons removed, lighter car images (identical),
  logos no longer inside the app.

#### 0.1.0
First version for **SWI132 (MG4 MY24)** software, **experimental**: not tested in a car, waiting for your logs.

**New**
- Same design, options, texts and languages as **SWI69 version 0.3.1**.
- Car services checked on the `SWI132-29958-1100R43` firmware: original apps, vehicle service, climate, charging,
  battery, light and fog-light commands, car system properties, radio, media, CarPlay and Android Auto are identical
  to SWI69. Only the system folder names of the apps change.
- **MG navigator** (Nav, present on SWI132): shown on the Apps page and, with no phone connected, opened by tapping
  the bar on the Map card.
- **Software recognition**: at start the launcher reads the car software and tells SWI68, SWI69, SWI132 and SWI133
  apart. Installed on the wrong car it shows a notice with a link to the right version and does not try to connect.
- In-app updates only from this repository; if another version's repository was saved, it switches to this one by
  itself.
- Diagnostic logs go to the **SWI132** folder of the log repository.

</details>

<details>
<summary><b>For developers: building, how it talks to the car, notes</b></summary>

#### Building

The launcher is built with the included `build.sh` script, without Gradle; some required Android tools are not in
the repository and must be added to `tools/`. The version is in `version.properties`, the texts of the 8 languages in
`tools/i18n.py` (Polish in `tools/i18n_pl.py`). The published APKs are in the `releases/` folder.

#### How it talks to the car

The launcher uses the same system services as the original **SWI132** home: vehicle and battery, climate,
lights, media, radio and CarPlay / Android Auto. It reads the data and sends the car only the commands you touch
(climate, fog lights, sources and tracks); it doesn't change anything in the system.

The CarPlay / Android Auto map can't be shown inside the launcher:
the Map panel shows the phone's directions and opens CarPlay / Android Auto full screen.

#### Notes

- The car image is derived from an official MG photo; trademarks and images belong to their respective owners.
- FM station logos come from [radio-browser.info](https://www.radio-browser.info), a free public database.

</details>

---

> Progetto amatoriale e **non ufficiale**: non è affiliato né approvato da MG Motor o SAIC Motor.
> I nomi MG / MG4 servono solo a indicare l'auto compatibile (infotainment SWI132 - MY24). Installalo e usalo a tuo rischio.
>
> Hobby project, **not official**: not affiliated with or endorsed by MG Motor or SAIC Motor.
> The MG / MG4 names only identify the compatible car (SWI132 infotainment). Install and use it at your own risk.
