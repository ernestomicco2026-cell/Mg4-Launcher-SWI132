# MG4 Launcher (SWI132) — regole del progetto

## Come rispondere
- Rispondere sempre in italiano, in modo leggibile, con spiegazioni semplici.
- Se manca qualcosa (un file, un APK da analizzare, uno strumento), fermarsi e chiedere a Ernesto. Non inventare.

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
- Changelog in italiano e in inglese (sezioni "Versioni" e "Changelog").
- Solo numeri di versione, niente date.

## A ogni nuova versione
- Alzare `VERSION_CODE` e `VERSION_NAME` in `version.properties`.
- Aggiornare le immagini e lo screenshot della home se cambia la grafica: dalla 0.6.0 il README usa le immagini in
  `docs/` (es. `docs/home-1.4.3-telefono.png`, `docs/home-1.4.2-temi.png`, uguali alla SWI68); le vecchie restano in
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
- Serve anche `tools/MG4Store.apk` (escluso da git): l'ultimo `MG4Store-<versione>.apk` del repository Store
  (`github.com/ernestomicco2026-cell/Store`, cartella `apk/store/`), con la firma platform del launcher. Senza,
  `build.sh` si ferma e dice da dove prenderlo (una copia è anche in `Occorrente/strumenti/MG4Store.apk`).
- `build.sh` scrive lo sha256 dell'APK accanto all'APK e in `releases/latest.json` (se l'APK indicato è in
  `releases/`): dalla 0.6.2 il launcher rifiuta un aggiornamento senza sha256. Alla pubblicazione: copiare l'APK in
  `releases/`, scrivere latest.json, rilanciare `./build.sh`, poi commit.
- Prove veloci senza Android: `python3 -m unittest discover tests` (testi in 8 lingue, latest.json e sha256; dalla 0.6.3
  anche `tests/javarun.py`, che compila e lancia le prove Java di RetroLogic, CameraGuardLogic, TileMeasure e
  FestiveCalendar; dalla 0.6.4 anche TrackClock e DayNightLogic: deve stampare «TUTTE OK» sei volte).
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
- L'APK esce in `build/MG4Launcher-SWI132-<VERSION_NAME>.apk` (la cartella `build/` è esclusa da git).
  Va copiato in `releases/` solo per una nuova versione, e solo con l'ok di Ernesto.
