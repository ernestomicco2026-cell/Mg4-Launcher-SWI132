# MG4 Launcher (SWI132) — regole del progetto

## Come rispondere
- Rispondere sempre in italiano, in modo leggibile, con spiegazioni semplici.
- Se manca qualcosa (un file, un APK da analizzare, uno strumento), fermarsi e chiedere a Ernesto. Non inventare.

## Codice di altri
- Mai usare, copiare o tradurre codice di MG4Dash (Skittle6938, GPL-3.0), nemmeno per confronto. Dalla 1.0.0 il
  launcher non contiene più la schermata di avvio (BootSplashActivity) né il salvavita (CrashGuard) che ne derivavano.
  Crediti e cartella `licenses/` restano.
- Licenza: GNU GPL-3.0 o successive (file `LICENSE`, paragrafo nel README, voce Licenza in Sistema, riga SPDX in cima
  ai file di codice): non toglierli. Il codice sorgente resta pubblico.
- Riga SPDX (dalla 1.0.1) in cima a ogni file di codice del progetto (.java, .py, .sh, build.sh, script e prove):
  `SPDX-License-Identifier: GPL-3.0-or-later` e `Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi`
  (mai nome e cognome). La controlla `tests/test_licenza.py`; i file di terzi vanno nell'elenco TERZI della prova.
- Levetta destra e volume (dalla 1.0.4, uguale nei 4 launcher; avviso SAIC `com.saic.keyevent.hardkey.report` /
  KEY_CODE di SystemUI): 297 / 1 volume +, 298 / 2 volume − (mai della levetta, non si imparano: sono in
  `WheelKeys.EXCLUDED`), 299 / 4 indietro, 300 / 5 avanti, 301 / 3 pressione. Nella 1.0.3 297/298 erano letti per errore
  come avanti/indietro: non tornare indietro.
- Levetta con la radio (dalla 1.0.5): `MediaClient.leverRadio` passa alla preferita senza guardare l'opzione «Levetta: solo
  stazioni preferite» né `WheelKeys.favAvailable()`, che valgono solo per i tasti multimediali (`onWheelFav`). Prove:
  `tests/test_v105.py` e, nel banco, `LevettaRadioTest` (dall'avviso SAIC alla stazione chiesta al servizio radio).
- Frecce sulla figura (dalla 1.0.5): `LevaFrecce` (avviso della leva, CarLampManager, più ascoltatori e un solo
  collegamento), `FrecceFigura` (solo con la voce accesa, la home davanti e l'utente sbloccato), regola in `FrecceRegola`
  (in P anche la lettura di sempre; in marcia l'AVM solo se l'avviso non arriva). Log `verifica.frecceFigura`.
- «Spegni la vettura» nella tendina (dalla 1.0.5): `Prefs.TP_POWER`, sempre in fondo a `TP_ALL` (i primi 8 sono quelli di
  serie). `PowerAsk` apre solo la finestra: conferma e comando restano in `PowerOff.ask` / `VehicleClient.powerOff`.
- Protezione dei log (dalla 1.0.5): `Riservati.pulisci` è l'unica funzione che nasconde i dati riservati; la usano `Diag`
  (put, error, save, buildLog) e `LogUploader.put` (tutto quello che parte). Il logcat si legge solo del proprio processo
  (`--pid`), il registro dei crash e il tag RadioFix: la prova `tests/test_v105_dati.py` blocca letture nuove.
- Studio dei dati 4G (dalla 1.0.5, sola lettura): `StudioDati`, `StudioDatiRegola` (codici T-Box permessi 3, 4, 8, 9),
  `TrafficoRete` (MB per interfaccia, 40 giorni). Nel firmware R43 getCSQ e getWANStatus rispondono sempre 0 per
  costruzione. GB dal server MG e operatore: non previsti su questa variante.
- Prove dalla 1.0.4: anche `tests/test_v104.py` (V104Check: levetta e volume, punti del grafico da 0,001 km con la
  media separata a 0,01 km, titoli turchi USB `TurkishFix`, gomme in marcia `TyreTempPoll`, fari sulla figura livello 2
  `LuciFigura`, regole delle copertine USB `UsbCover`).
- Prove dalla 1.0.2: anche `tests/test_v102.py` (paese della «Festa del Paese» = paese dei loghi, abbinamento dei loghi
  e alias del PT, interruttore delle luci sulla figura, indice dei pacchetti loghi coerente con gli zip; aggiunta: nome della stazione
  nel riquadro radio grande con `RadioNome`, opzione «Un solo player» senza striscia sotto la mappa; seconda aggiunta:
  giro dell'aria con «Solo parabrezza» `ClimaGiro`, levetta sui preferiti `FavCycle`, R all'accensione da confermare e
  regola del tasto Home in `RetroLogic` (finestra aperta da `StartGuard.openWindow("accensione…")`), temperature gomme
  `TyreTempHold`, loghi per inizio parola e logo ereditato in `LogoMatch`, app del riquadro bloccata `TileFreeze`, home
  di riserva com.android.provision `HomeRule.provisionBlock`). I pacchetti dei
  loghi (`loghi/` e `indice.json`) sono identici nei 4 launcher: si copiano dalla SWI68 così come sono (allineamento
  del 24/12, li legge anche MG4 Radio), niente pulizie proprie; `alias_fix.py` non si usa più.
- Prove dalla 1.0.1: anche `tests/test_v101.py` (tasti del menu Guida, margini ridotti, retroAvvio per versione,
  stazioni di homeRadio). Prove dalla 1.0.0: anche HomeRule e ViteBrevi, e il controllo che nel manifest ci sia una sola home non attiva prima
  dello sblocco (`tests/test_home.py`).

## Git e GitHub
- Niente va su GitHub (codice, APK, README, `releases/latest.json`) senza l'ok esplicito di Ernesto.
  Prima si consegna l'APK da provare, poi, solo dopo l'ok, si fa commit e push.
- Messaggio di commit sempre generico: `Aggiornamento`.
  Autore: `ernestomicco2026-cell <ernesto.micco@gmail.com>`.
  I dettagli delle modifiche vanno solo nel changelog del README.
- Non toccare gli APK vecchi in `releases/` né le Release di GitHub: restano tutti.
  La Release su GitHub la crea da sola l'azione "Release automatica" (`.github/workflows/release-automatica.yml`)
  quando si pubblica `releases/latest.json`, cioè dopo l'ok di Ernesto: non crearla a mano.

## File segreti ed esclusi da git
- `tools/android.jar`, `tools/d8.jar`, `tools/apksig.jar`, `tools/log-token.txt` e ogni token sono esclusi da git
  (vedi `.gitignore`): mai committarli, mai stamparli, mai scriverli in file del repository.
- Il token dei log si prende da `tools/log-token.txt` oppure dalla variabile d'ambiente `MG4_LOG_TOKEN`.

## README
- Il README resta corto: in "Versioni" e "Changelog" c'è solo l'ultima versione. A ogni nuova versione la sezione precedente
  si sposta in cima a `CHANGELOG.md` (italiano e inglese), poi si scrive quella nuova.
- I README dei quattro launcher hanno lo stesso testo: cambiano solo software, immagini e dettagli dell'auto. La sezione
  "Ringraziamenti / Thanks" è uguale per tutti e non si toglie.
- Changelog in italiano e in inglese (sezioni "Versioni" e "Changelog").
- Solo numeri di versione, niente date.

## A ogni nuova versione
- Alzare `VERSION_CODE` e `VERSION_NAME` in `version.properties`.
- Aggiornare le immagini e lo screenshot della home se cambia la grafica: dalla 0.6.0 il README usa le immagini in
  `docs/` (es. `docs/home-1.4.4-cerchi.png`, `docs/home-1.4.3-telefono.png`, uguali alla SWI68); le vecchie restano in
  `screenshots/`.
- Aggiornare il changelog del README (IT + EN).

## Varianti
- Questa è la **SWI132** (MG4 MY24), derivata dalla SWI69. È una versione sperimentale:
  per migliorarla dipende dai log inviati dagli utenti.
- La grafica di riferimento è quella della SWI68.
- La grafica deve restare identica tra le versioni SWI68, SWI69, SWI132 e SWI133.
- Le correzioni vanno fatte uguali in tutte le varianti, dove possibile.
- Il launcher deve restare compatibile con l'app clima originale e con MG4 Clima.

## Come compilare
```bash
./build.sh
```
- Serve Java (JDK 17 o più recente), `python3`, `zip`, `unzip`, `curl`.
- MG4 Store dentro l'APK, sempre l'ultimo (dalla 0.6.5, come la SWI68 1.4.4): `build.sh` legge `apps.json` del repository
  Store (`https://raw.githubusercontent.com/ernestomicco2026-cell/Store/main/apps.json`, voce `"store"`: versione, file,
  dimensione, sha256) e scarica in `tools/MG4Store.apk` (escluso da git) solo se manca o è diverso; poi controlla
  dimensione, sha256 e firma platform del launcher. Senza rete o con un controllo fallito usa la copia in `tools/` e avvisa
  con la sua versione; senza copia si ferma (una copia è anche in `Occorrente/strumenti/MG4Store.apk`). Stampa
  «MG4 Store incluso: <versione>». `STORE_NO_UPDATE=1` salta il controllo; `STORE_APK=<percorso>` usa un altro APK.
  Nel launcher la riga `store.incluso` dice la versione dentro l'APK.
- `build.sh` scrive lo sha256 dell'APK accanto all'APK e in `releases/latest.json` (se l'APK indicato è in
  `releases/`): dalla 0.6.2 il launcher rifiuta un aggiornamento senza sha256. Alla pubblicazione: copiare l'APK in
  `releases/`, scrivere latest.json, rilanciare `./build.sh`, poi commit.
- Prove veloci senza Android: `python3 -m unittest discover tests` (testi in 8 lingue, latest.json e sha256; dalla 0.6.3
  anche `tests/javarun.py`, che compila e lancia le prove Java di RetroLogic, CameraGuardLogic, TileMeasure e
  FestiveCalendar; dalla 0.6.4 anche TrackClock e DayNightLogic; dalla 0.6.5 anche IgnitionCycle, ProfileAccLogic,
  AaTileLogic, ChargePackLogic, TextureRule, SwipeLogic, SoundSynth e DoorLockLogic: ogni prova deve stampare «TUTTE OK»).
- Auto della home (dalla 0.6.5): `car_<colore>_<cerchio>.webp` (8 colori × 4 cerchi, uguali alla SWI68) in
  `app/res/drawable-nodpi/`. Il modello 3D e i file Blender non vanno mai nel repository. Pacchetti dell'animazione di
  ricarica in `animazioni/` (per colore, e dalla 0.6.5 per colore e cerchio) e in `releases/animazioni.json` (versione 2,
  voce `"cerchi"`).
- Icona: scura `app/res/drawable/ic_launcher.xml`, chiara `ic_launcher_giorno.xml` generata da
  `python3 tools/icona_giorno_vettoriale.py` (metodo di `tools/icone_giorno.py` dello Store 0.4.5). Se cambia la scura,
  rigenerare la chiara.
- La versione viene letta da `version.properties`.
- Se mancano `tools/android.jar` o `tools/d8.jar`, `build.sh` li scarica da dl.google.com
  (piattaforma Android API 28 `platform-28_r06` e R8/D8 8.5.35 da Google Maven) e controlla l'hash SHA-256.
  Se d8.jar non contiene la libreria di firma, scarica anche `tools/apksig.jar` (apksig 8.5.2, Google Maven).
  Se lo scaricamento non riesce, si ferma e dice quale file allegare.
- Se manca il token (né `tools/log-token.txt` né `MG4_LOG_TOKEN`), compila lo stesso ma avvisa
  che l'APK non invierà i log.
- Passaggi: aapt2 (risorse) → javac (bytecode 8) → D8 → firma v1+v2 con `keys/platform.p12`.
- `keys/platform.p12` **NON sta nel repository** (decisione di Ernesto del 16/12, vale per tutti i progetti MG4): sta solo
  nell'Occorrente. Per compilare si copia da `ProgettiMG4/Launcher/SWI68/Occorrente/segreti/platform.p12` in `keys/`
  (esclusa da git). Mai committarla, mai generarne una nuova: con una firma diversa l'app non si aggiorna più.
- L'APK esce in `build/MG4Launcher-SWI132-<VERSION_NAME>.apk` (la cartella `build/` è esclusa da git).
  Va copiato in `releases/` solo per una nuova versione, e solo con l'ok di Ernesto.
