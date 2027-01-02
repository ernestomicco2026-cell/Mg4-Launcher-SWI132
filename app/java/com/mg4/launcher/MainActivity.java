// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mg4.launcher.apps.AppCatalog;
import com.mg4.launcher.apps.IconStyler;
import com.mg4.launcher.svc.Diag;
import com.mg4.launcher.svc.MediaClient;
import com.mg4.launcher.svc.NavClient;
import com.mg4.launcher.svc.Updater;
import com.mg4.launcher.svc.VehicleClient;
import com.mg4.launcher.ui.AppsView;
import com.mg4.launcher.ui.HomeView;
import com.mg4.launcher.ui.Pager;
import com.mg4.launcher.ui.Prefs;
import com.mg4.launcher.ui.SettingsView;
import com.mg4.launcher.ui.Theme;
import com.mg4.launcher.ui.Ui;

/** Home del launcher: costruisce l'interfaccia e collega i servizi dell'auto. */
public final class MainActivity extends Activity implements HomeView.Host, AppsView.Host, SettingsView.Host {

    /** Schermo intero: nasconde barra di stato e dock MG (la SystemUI SAIC segue i flag standard). */
    private static final int IMMERSIVE = View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    private Prefs prefs;
    private AppCatalog catalog;
    private VehicleClient vehicle;
    private MediaClient media;
    private NavClient nav;
    private Updater updater;
    private com.mg4.launcher.svc.LogUploader logs;

    private FrameLayout root;
    private Theme theme;
    private HomeView home;
    private AppsView apps;
    private Pager pager;
    private com.mg4.launcher.svc.ConnClient conn;
    private SettingsView settings;
    private int lastUiMode;

    /** Versione per SWI132 su un altro firmware (es. SWI69, SWI68, SWI133): solo la schermata di avviso, nessun collegamento ai servizi. */
    private boolean wrongFirmware;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // 1.0.0: subito, così conta anche una chiusura in onCreate; mai su un firmware sbagliato
        if (!com.mg4.launcher.svc.Firmware.wrong(this)) com.mg4.launcher.svc.Salvavita.avvia(this);
        prefs = new Prefs(this);
        L.init(this, prefs.language());
        // SWI68 1.3.4: dock di sistema d'accordo con l'opzione anche se il servizio di accessibilità non è attivo
        new Thread(() -> com.mg4.launcher.svc.DockHide.sync(this, "avvio del launcher"), "mg4-dock").start();
        // schermo intero dal primo disegno: niente ridimensionamento della finestra all'avvio
        getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        if (com.mg4.launcher.svc.Firmware.wrong(this)) {
            wrongFirmware = true;
            logs = new com.mg4.launcher.svc.LogUploader(this);
            root = new FrameLayout(this);
            setContentView(root);
            showWrongFirmware();
            logs.start();
            root.postDelayed(saveDiag, 15000);
            return;
        }
        com.mg4.launcher.svc.BlackBox.start(this);   // 1.2.3: scatola nera (se il servizio di accessibilità non l'ha già avviata)
        // 1.4.1 (punto 7): studio del quadro in sola lettura, una volta per avvio (dopo 20 s, a CarService collegato)
        getWindow().getDecorView().postDelayed(() -> com.mg4.launcher.svc.ClusterStudy.atStart(this), 20_000);
        com.mg4.launcher.svc.Weather.start(this);    // 1.3.0 (punto 4): meteo accanto alla temperatura
        catalog = new AppCatalog(this);
        vehicle = new VehicleClient(this);
        conn = new com.mg4.launcher.svc.ConnClient(this);
        conn.setListener(st -> {
            if (home != null) home.onConn(st);
        });
        media = new MediaClient(this);
        media.setVehicle(vehicle);   // 0.3.9: la ripresa dell'audio parte solo con l'auto accesa
        // 1.0.3 (punto 1): la levetta non fa mai niente in retromarcia (telecamera davanti) o durante una chiamata
        final android.content.Context appCtx = getApplicationContext();
        MediaClient.setLeverGuard(new MediaClient.LeverGuard() {
            @Override
            public boolean reverse() {
                return vehicle.last().gear == com.mg4.launcher.svc.VehicleClient.GEAR_R;
            }

            @Override
            public boolean call() {
                try {
                    android.media.AudioManager am = (android.media.AudioManager) appCtx.getSystemService(android.content.Context.AUDIO_SERVICE);
                    int mo = am == null ? 0 : am.getMode();
                    return mo == android.media.AudioManager.MODE_IN_CALL || mo == android.media.AudioManager.MODE_IN_COMMUNICATION
                            || mo == android.media.AudioManager.MODE_RINGTONE;
                } catch (Throwable e) {
                    return false;
                }
            }
        });
        com.mg4.launcher.svc.DriveProfiles.start(this, vehicle);   // 0.3.9 (SWI68 1.2.0): profili di guida
        com.mg4.launcher.svc.BottomSwipe.start(this);   // 0.3.9 (SWI68 1.2.0): striscia del bordo basso, finestra del launcher
        // 0.4.0: modulo nel quadro come la SWI69 (riga quadro.modulo): qui l'app del quadro non c'è
        com.mg4.launcher.svc.Diag.put("quadro.modulo", "non disponibile su questa auto: app del quadro assente");
        com.mg4.launcher.svc.StarKeys.retire(this);   // 0.4.0: tasti ★ esclusi per ora (chi li aveva li ritrova spenti)
        com.mg4.launcher.svc.ReverseReturn.init(this, media);
        nav = new NavClient(this);
        updater = new Updater(this);
        logs = new com.mg4.launcher.svc.LogUploader(this);
        // 0.4.2 (SWI68 1.2.3): rapporto di un riavvio inatteso (scatola nera), quando il ponte dei log è partito
        getWindow().getDecorView().postDelayed(() -> com.mg4.launcher.svc.BlackBox.sendPendingIfAllowed(getApplicationContext()), 45_000);
        // 0.3.2: Controllo funzioni (sola lettura) e controllo automatico 60 s dopo l'avvio di una versione nuova
        com.mg4.launcher.svc.SelfCheck.bind(vehicle, media, logs);
        // 0.3.2: tasti al volante (log media.tastiVolante; avanti/indietro alla USB 2 quando serve)
        com.mg4.launcher.svc.WheelKeys.start(this, media);
        com.mg4.launcher.svc.SelfCheck.scheduleAfterUpdate(this, updater.currentVersion());
        // 1.0.4 (punto F): pacchetto dell'animazione di ricarica del colore scelto (in background, se attiva)
        android.os.Handler later = new android.os.Handler(android.os.Looper.getMainLooper());
        later.postDelayed(() -> {
            if (!isDestroyed() && prefs.chargeAnim())
                new Thread(() -> com.mg4.launcher.svc.ChargePack.ensure(this, Prefs.CAR_COLORS[prefs.carColorIndex()],
                        com.mg4.launcher.ui.CarView.WHEEL_KEYS[prefs.wheelIndex()], false), "mg4-anim-avvio").start();
        }, 45_000);
        // 0.5.0 (SWI68 1.3.0): MG4 Diagnostica ritirata: solo una riga nella diagnostica
        later.postDelayed(this::checkRetiredDiagApp, 50_000);
        // 1.0.4 (punto D): MG4 Store contenuto nel launcher, installato una volta sola se manca o è più vecchio (30 s dopo l'avvio)
        later.postDelayed(() -> {
            if (!isDestroyed()) new Thread(() -> com.mg4.launcher.svc.StoreSetup.onStart(this), "mg4-store-avvio").start();
        }, 30_000);
        lastUiMode = getResources().getConfiguration().uiMode;

        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener(this::applyInsets);
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) v.requestApplyInsets();
        });
        setContentView(root);
        com.mg4.launcher.ui.SoundFx.install(this, prefs);
        getWindow().getDecorView().setOnSystemUiVisibilityChangeListener(vis -> {
            // se il sistema rimostra le barre (es. dopo un popup) le rinasconde
            // 1.0.6 (issue #42): con la tendina dall'alto accesa si lascia più tempo (barra e tendina si chiudono da sole)
            if ((vis & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) hideBarsSoon(prefs.topSwipe() ? 6000 : 2500);
        });
        hideBarsSoon(0);
        build();
        // 1.3.0: aperta dalla rotella della tendina quando il launcher non era in memoria
        Intent start = getIntent();
        if (start != null && start.hasExtra(EXTRA_SETTINGS)) {
            int sec = start.getIntExtra(EXTRA_SETTINGS, -1);
            if (sec >= 0) com.mg4.launcher.ui.SettingsView.openAt(sec);
            openSettings();
        }
        // primo avvio dopo un aggiornamento: popup "Novità" (una sola volta per versione)
        root.postDelayed(this::showNewsIfUpdated, 1500);

        vehicle.setListener(s -> {
            if (home != null) home.onVehicle(s);
            // lato di guida letto dall'auto solo dopo l'avvio del CarService: se cambia, si ricostruisce la home
            if (home != null && Prefs.DRIVE_AUTO.equals(prefs.driveSide())) {
                Boolean known = com.mg4.launcher.svc.CarFeatures.knownRhd(this);
                if (known != null && known != home.isRightHand()) {
                    boolean wasSettings = settings != null;
                    build();
                    if (wasSettings) openSettings();
                }
            }
        });
        media.setListener(s -> {
            if (home != null) {
                home.onMedia(s);
                // SWI69: le indicazioni arrivano solo da CarPlay / Android Auto (dati del telefono nello stato media)
                home.onNav(nav.last());
            }
        });
        nav.setListener(s -> {
            if (home != null) home.onNav(s);
        });
        // collegamento ai servizi dopo il primo disegno: la home compare subito, già nelle dimensioni finali
        root.post(() -> {
            vehicle.start();
            conn.start();
            media.start();
            // SWI69: nessun navigatore MG (si naviga con CarPlay / Android Auto): il servizio di navigazione non si usa
            logs.start();
            com.mg4.launcher.svc.DongleWatch.get(this, media).start();
            com.mg4.launcher.svc.EmbedCheck.log(this);
            // 1.0.7: diagnostica completa automatica, una volta per versione (solo letture)
            com.mg4.launcher.svc.DeepCheck.onPowerOn(this, "avvio del launcher");
        });
        // avvio all'accensione: servizio di accessibilità, scadenza officina, riconferma della home predefinita
        com.mg4.launcher.svc.StartGuard.markProcess();
        com.mg4.launcher.svc.HomeMode.checkExpiry(getApplicationContext());
        com.mg4.launcher.svc.HomeMode.startCommonWatch(getApplicationContext());   // 1.0.2 (aggiunta G)
        com.mg4.launcher.svc.HomeMode.diag(getApplicationContext());
        new Thread(() -> {
            com.mg4.launcher.svc.BootAccessibility.ensureEnabled(getApplicationContext());
            com.mg4.launcher.svc.HomeLock.apply(getApplicationContext(), "avvio launcher");
            com.mg4.launcher.svc.StartGuard.resolvedHome(getApplicationContext());
            com.mg4.launcher.svc.StartGuard.reportKeyApps(getApplicationContext());
        }, "mg4-home").start();
        com.mg4.launcher.svc.BootAccessibility.watchList(this);
        com.mg4.launcher.svc.StudioGuida.start();   // 1.0.1 (punto 4b): solo letture (anche senza accessibilità)
        com.mg4.launcher.svc.StudioAuto.start(this);   // 1.0.3 (aggiunta finale, punti 4 e 5): solo letture
        com.mg4.launcher.svc.ProjectionStudy.start(this);   // 1.0.1 (punto 6): solo letture degli schermi
        com.mg4.launcher.svc.Diag.put("verifica.licenza", com.mg4.launcher.ui.LicenseText.check(this));   // 1.0.1
        // 1.0.9: telecamera 360 originale davvero attiva (riaccesa se un'altra app l'aveva spenta e MG4 360 non c'è)
        com.mg4.launcher.svc.OrigCamera.ensureAsync(this, "avvio del launcher");
        // 1.0.8 (punto 14): colore dell'auto per le altre app MG4 (Settings.Global mg4_car_color), solo se diverso
        com.mg4.launcher.svc.CarColorShare.publish(this, com.mg4.launcher.ui.Prefs.CAR_COLORS[prefs.carColorIndex()]);
        com.mg4.launcher.svc.CarColorShare.publishWheel(this, com.mg4.launcher.ui.CarView.WHEEL_KEYS[prefs.wheelIndex()]);   // 1.4.4
        // 0.9.6: 10 minuti senza crash → il salvavita si azzera (l'avvio sicuro può ripartire alla prossima accensione)
        root.postDelayed(() -> com.mg4.launcher.svc.Salvavita.riparti(getApplicationContext()), 10 * 60_000L);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
        // all'avvio dell'auto le app utente compaiono solo dopo lo sblocco dell'utente Android
        registerReceiver(packages, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        // orologio nel riquadro batteria: ogni minuto e al cambio di ora / fuso
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clockTick, tf);
        root.postDelayed(saveDiag, 15000);
        // 0.3.1 (punto 11): primo controllo aggiornamenti e avvisi 2 minuti dopo l'avvio (sistema stabile), poi ogni 6 ore
        root.postDelayed(autoCheck, 120_000);
        // 0.3.1 (punto 1): giorno/notte ricontrollato ogni 10 s (il cambio si applica dopo 60 s di valore stabile)
        root.postDelayed(dayNightTick, 10_000);
        // 0.3.5: tema rideciso subito (fari leggibili, fonte cambiata): si ricontrolla adesso invece che fra 10 s
        com.mg4.launcher.svc.DayNight.setOnChange(() -> {
            if (root == null) return;
            root.removeCallbacks(dayNightTick);
            root.post(dayNightTick);
        });
        root.postDelayed(this::logoPacksTick, 20_000);
    }

    // ---- modalità officina: aperto il launcher durante l'officina, si chiede se disattivarla ----------

    private boolean officinaAsked;

    private void askOfficina() {
        android.content.Context app = getApplicationContext();
        // 1.0.3 (ALLEGATO 1): officina comune; aprendo il launcher a mano durante l'officina si chiede se terminarla
        if (!com.mg4.launcher.svc.HomeMode.officina(app)) {
            officinaAsked = false;
            return;
        }
        if (officinaAsked) return;
        officinaAsked = true;
        root.post(() -> com.mg4.launcher.ui.Confirm.show(root, theme, L.s(R.string.officina_active_title),
                L.f(R.string.officina_active_msg, com.mg4.launcher.svc.HomeMode.officinaDate(app)),
                L.s(R.string.btn_keep), L.s(R.string.btn_deactivate), () -> {
                    com.mg4.launcher.svc.HomeMode.end(app, "annullata");
                    if (settings != null) {
                        closeSettings();
                        openSettings();
                    }
                }));
    }

    // ---- popup discreto per i nuovi aggiornamenti ----------------------------------------------

    private static final long CHECK_EVERY = 6 * 60 * 60 * 1000L;   // ogni 6 ore
    private static final long POPUP_SHOW = 20_000;                  // poi si nasconde da solo
    private View updPopup;

    private boolean firstAutoCheck = true;
    private Updater.Release autoRelease;

    private final Runnable autoCheck = new Runnable() {
        @Override
        public void run() {
            if (!com.mg4.launcher.svc.HomeMode.officina(getApplicationContext())) {
                boolean newBoot = firstAutoCheck;
                firstAutoCheck = false;
                updater.checkAuto(L.resolve(prefs.language()), (r, notices) -> onAutoCheck(r, notices, newBoot));
            }
            root.postDelayed(this, CHECK_EVERY);
        }
    };

    /** Esito del controllo automatico: avviso discreto, aggiornamento forzato ad auto ferma, avvisi da remoto. */
    private void onAutoCheck(Updater.Release r, java.util.List<Updater.Notice> notices, boolean newBoot) {
        autoRelease = r;
        if (r != null && r.newer && r.apkUrl != null) {
            if (updater.belowMinimum(r) && updater.forcedAttemptsLeft(r)) {
                tryForced();
            } else {
                if (updater.belowMinimum(r)) updater.statusLine("forzato: tentativi esauriti, solo avviso", r);
                if (prefs.updatePopup()) showUpdatePopup(r, false);
            }
        }
        pendingNotices.clear();
        for (Updater.Notice n : notices) if (updater.shouldShow(n, newBoot)) pendingNotices.add(n);
        showNextNotice();
    }

    private final java.util.ArrayDeque<Updater.Notice> pendingNotices = new java.util.ArrayDeque<>();
    private boolean noticeOpen;

    private void showNextNotice() {
        if (noticeOpen || pendingNotices.isEmpty() || isFinishing()) return;
        Updater.Notice n = pendingNotices.poll();
        noticeOpen = true;
        updater.noticeShown(n);
        boolean canUpdate = n.updateButton;
        com.mg4.launcher.ui.Confirm.message(root, theme, L.s(n.important ? R.string.notice_title_important : R.string.notice_title), n.text,
                L.s(R.string.btn_ok), () -> {
                    noticeOpen = false;
                    updater.noticeConfirmed(n);
                    root.postDelayed(this::showNextNotice, 400);
                }, canUpdate ? L.s(R.string.upd_now) : null, () -> {
                    noticeOpen = false;
                    startUpdateFromHome();
                });
    }

    /** Pulsante Aggiorna fuori dalle impostazioni (popup della home e avvisi). */
    private void startUpdateFromHome() {
        Updater.Release r = autoRelease;
        SettingsView.openAt(SettingsView.SEC_SYSTEM);
        closeSettings();
        openSettings();
        if (r != null && r.newer && r.apkUrl != null) updater.install(r, prefs.githubToken());
    }

    /**
     * Aggiornamento forzato (versione installata sotto "minima"): solo ad auto ferma (velocità 0 o in P). Durante la guida
     * si riprova ogni minuto; se velocità e marcia non si leggono non si forza e resta solo l'avviso.
     */
    private final Runnable forcedRetry = this::tryForced;

    private void tryForced() {
        Updater.Release r = autoRelease;
        root.removeCallbacks(forcedRetry);
        if (r == null || !updater.belowMinimum(r) || !updater.forcedAttemptsLeft(r) || updater.isBusy()) return;
        Boolean stopped = stoppedForUpdate();
        if (stopped == null) {
            updater.statusLine("forzato non possibile: velocità e marcia non leggibili, solo avviso", r);
            showUpdatePopup(r, true);
        } else if (!stopped) {
            updater.statusLine("forzato in attesa: auto in movimento", r);
            root.postDelayed(forcedRetry, 60_000);
        } else {
            // 0.5.2 (SWI68 1.3.2): con i dati dell'auto si chiede prima; dopo "Scarica ora" o col Wi-Fi si rifà il
            // controllo "auto ferma"
            updater.installForced(r, forcedRetry);
        }
    }

    /** 0.5.2 (SWI68 1.3.2, punto 2): scaricamento grosso con la connessione dati dell'auto: si chiede prima, col peso vero. */
    private void askDataDownload(String what, long bytes, boolean important, Runnable now, Runnable waitWifi) {
        if (isFinishing() || root == null) {
            waitWifi.run();
            return;
        }
        String size = com.mg4.launcher.svc.NetGate.size(bytes);
        boolean upd = what.startsWith("MG4 Launcher");
        String msg = important ? L.f(R.string.net_ask_important, size) : upd ? L.f(R.string.net_ask_update, size)
                : L.f(R.string.net_ask_pack, what, size);
        com.mg4.launcher.ui.Confirm.message(root, theme, L.s(R.string.net_ask_title), msg,
                L.s(R.string.net_wait), waitWifi, L.s(R.string.net_now), now);
    }

    /** Auto ferma? true velocità 0 o marcia P, false in movimento, null se non si legge nulla. */
    private Boolean stoppedForUpdate() {
        float v = VehicleClient.speedKmh();
        int gear = Integer.MIN_VALUE;
        com.mg4.launcher.svc.CarProps p = VehicleClient.carProps();
        if (p != null && p.ready()) gear = p.getIntQuiet(com.mg4.launcher.svc.CarProps.GEAR_SELECTION);
        boolean park = gear == com.mg4.launcher.svc.CarProps.GEAR_PARK;
        if (park || (!Float.isNaN(v) && v < 1f)) return true;
        if (!Float.isNaN(v)) return false;
        return null;
    }

    /** 0.3.1: giorno/notte ricontrollato ogni 10 s; con il launcher davanti la home si ricostruisce col tema nuovo. */
    private final Runnable dayNightTick = new Runnable() {
        @Override
        public void run() {
            if (theme != null && !wrongFirmware) {
                boolean day = Theme.wouldBeDay(MainActivity.this, prefs);
                Theme.report(MainActivity.this, Prefs.THEME_AUTO.equals(prefs.themeMode()) ? "automatico" : "scelta manuale", theme.day);
                if (day != theme.day && inFront && settings == null && pager != null && pager.page() == 0 && !noticeOpen) {
                    Diag.put("tema.cambio", "home ricostruita col tema " + (day ? "giorno" : "notte"));
                    IconStyler.clearCache();
                    build();
                }
            }
            root.postDelayed(this, 10_000);
        }
    };

    private final Runnable hidePopup = () -> hideUpdatePopup();

    private void showUpdatePopup(Updater.Release r, boolean important) {
        if (r == null || updPopup != null || updater.isBusy()) return;
        if (!important && (!prefs.updatePopup() || r.tag.equals(prefs.dismissedUpdate()))) return;
        Theme t = theme;
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(24), dp(14), dp(14), dp(14));
        android.graphics.drawable.GradientDrawable bgd = Ui.round(t.panel, dp(22));
        bgd.setStroke(dp(1), t.track);
        card.setBackground(bgd);
        card.setElevation(dp(14));
        card.setClickable(true);   // i tocchi sul popup non passano alla home sotto

        LinearLayout txt = Ui.column(this);
        txt.addView(Ui.text(this, L.s(R.string.upd_popup_title), 18, t.text, Ui.MEDIUM));
        txt.addView(Ui.text(this, L.f(R.string.upd_popup_text, r.tag), 15, t.sub, Ui.REGULAR));
        card.addView(txt, Ui.margins(Ui.lp(-2, -2), 0, 0, dp(28), 0));

        card.addView(popupButton(L.s(R.string.upd_later), t.chip, t.text, v -> {
            prefs.setDismissedUpdate(r.tag);
            hideUpdatePopup();
        }), Ui.margins(Ui.lp(-2, dp(48)), 0, 0, dp(10), 0));
        card.addView(popupButton(L.s(R.string.upd_now), t.accent, t.onAccent, v -> {
            hideUpdatePopup();
            autoRelease = r;
            startUpdateFromHome();
        }), Ui.lp(-2, dp(48)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(20);
        root.addView(card, lp);
        updPopup = card;
        card.setAlpha(0f);
        card.setTranslationY(-dp(30));
        card.animate().alpha(1f).translationY(0).setDuration(280).start();
        root.removeCallbacks(hidePopup);
        root.postDelayed(hidePopup, POPUP_SHOW);
    }

    private void hideUpdatePopup() {
        root.removeCallbacks(hidePopup);
        View v = updPopup;
        updPopup = null;
        if (v == null) return;
        v.animate().alpha(0f).translationY(-dp(30)).setDuration(220).withEndAction(() -> root.removeView(v)).start();
    }

    private TextView popupButton(String text, int bg, int fg, View.OnClickListener l) {
        TextView b = Ui.text(this, text, 16, fg, Ui.MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), 0, dp(20), 0);
        b.setBackground(Ui.pressable(this, bg, 14, theme));
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    // ---- firmware sbagliato ------------------------------------------------------------------

    private void showWrongFirmware() {
        theme = Theme.resolve(this, prefs);
        Theme t = theme;
        com.mg4.launcher.ui.TextureSafe.detachAll(root, "firmware sbagliato");
        root.removeAllViews();
        root.setBackgroundColor(t.bg);
        String fw = com.mg4.launcher.svc.Firmware.kind(this);
        String mine = com.mg4.launcher.svc.Firmware.THIS;
        boolean known = !fw.isEmpty();
        LinearLayout card = Ui.column(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.round(t.panel, dp(28)));
        card.setPadding(dp(56), dp(44), dp(56), dp(40));
        card.addView(Ui.icon(this, R.drawable.ic_info, t.text, 56));
        TextView title = Ui.text(this, known ? L.f(R.string.fw_wrong_title, mine) : L.s(R.string.fw_other_title), 36, t.text, Ui.MEDIUM);
        title.setGravity(Gravity.CENTER);
        card.addView(title, Ui.margins(new LinearLayout.LayoutParams(-2, -2), 0, dp(20), 0, 0));
        TextView msg = Ui.text(this, known ? L.f(R.string.fw_wrong_msg, mine, fw) : L.f(R.string.fw_other_msg, mine), 21, t.sub, Ui.REGULAR);
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.2f);
        card.addView(msg, Ui.margins(new LinearLayout.LayoutParams(-1, -2), 0, dp(16), 0, 0));
        TextView link = Ui.text(this, com.mg4.launcher.svc.Firmware.url(fw).replace("https://", ""), 22, t.text, Ui.MEDIUM);
        link.setGravity(Gravity.CENTER);
        link.setPadding(dp(24), dp(14), dp(24), dp(14));
        link.setBackground(Ui.round(t.chip, dp(16)));
        link.setTextIsSelectable(true);
        card.addView(link, Ui.margins(new LinearLayout.LayoutParams(-2, -2), 0, dp(26), 0, 0));
        TextView open = Ui.text(this, L.s(R.string.fw_open_original), 20, t.panel, Ui.MEDIUM);
        open.setGravity(Gravity.CENTER);
        open.setPadding(dp(30), 0, dp(30), 0);
        open.setBackground(Ui.pressable(this, t.text, 16, t));
        open.setClickable(true);
        open.setOnClickListener(v -> openAnyOtherHome());
        card.addView(open, Ui.margins(new LinearLayout.LayoutParams(-2, dp(64)), 0, dp(30), 0, 0));
        root.addView(card, new FrameLayout.LayoutParams(dp(1100), -2, Gravity.CENTER));
    }

    /** Apre la home originale dell'auto (qualunque firmware): la prima home che non è questo launcher. */
    private void openAnyOtherHome() {
        if (!com.mg4.launcher.svc.Front.canTakeFront(this, "home originale", true)) return;   // 1.4.0
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (android.content.pm.ResolveInfo ri : getPackageManager().queryIntentActivities(home, 0)) {
                if (ri.activityInfo == null || getPackageName().equals(ri.activityInfo.packageName)
                        || com.mg4.launcher.svc.HomeDefault.isProvision(ri.activityInfo.packageName)) continue;
                startActivity(new Intent(home).setComponent(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
        } catch (Exception e) {
            Diag.error("home originale", e.toString());
        }
    }

    // ---- popup "Novità" dopo un aggiornamento -------------------------------------------------

    /** Una sola volta per ogni versione (anche le correzioni), nella lingua scelta; non dopo la prima installazione. */
    private void showNewsIfUpdated() {
        String ver = updater.currentVersion();
        if (ver.equals(prefs.newsShownFor())) return;
        // 1.0.3 (ALLEGATO 1): durante l'officina niente finestra Novità; si mostra alla fine
        if (com.mg4.launcher.svc.HomeMode.officina(getApplicationContext())) return;
        boolean updated = false;
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            updated = pi.lastUpdateTime > pi.firstInstallTime + 1000;
        } catch (Exception ignored) {
        }
        prefs.setNewsShownFor(ver);
        if (!updated) return;
        showNews(ver);
    }

    /**
     * 0.6.4: icona scura e chiara (regola di tutte le app MG4). Nel sistema resta la scura (android:icon); la chiara è nel
     * meta-data mg4.icona_giorno per Store e launcher. Il launcher non mostra la sua icona dentro le sue schermate.
     */
    private static Boolean iconLoggedDay;

    private void logIcon() {
        Boolean day = theme != null && theme.day;
        if (day.equals(iconLoggedDay)) return;   // una volta per avvio e a ogni cambio di tema
        iconLoggedDay = day;
        boolean dark = false, light = false;
        try {
            dark = getResources().getDrawable(R.drawable.ic_launcher, null) != null;
            light = getResources().getDrawable(R.drawable.ic_launcher_giorno, null) != null;
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(getPackageName(), android.content.pm.PackageManager.GET_META_DATA);
            light = light && ai.metaData != null && ai.metaData.getInt("mg4.icona_giorno") == R.drawable.ic_launcher_giorno;
        } catch (Throwable ignored) {
        }
        String v = "scura " + (dark ? "✓" : "✗") + " · chiara " + (light ? "✓" : "✗") + " · tema in uso " + (theme != null && theme.day ? "giorno" : "notte")
                + " · mostrata scura (android:icon del sistema; la chiara è nel meta-data per lo Store) · dentro il launcher non compare";
        com.mg4.launcher.svc.Diag.put("verifica.icona", v);
    }

    /** 1.0.1: righe verifica.icone e verifica.margini, a home costruita (le icone si caricano in un thread). */
    private final Runnable checkHome = () -> {
        if (home == null || theme == null) return;
        StringBuilder sb = new StringBuilder();
        String bad = home.barSizes(sb);
        String[] n = com.mg4.launcher.apps.Mg4Icons.count();
        boolean wrong = !n[2].isEmpty();
        com.mg4.launcher.svc.Diag.put("verifica.icone", (bad == null && !wrong ? "✓" : "✗") + " tema " + (theme.day ? "chiaro" : "scuro")
                + " · app MG4 con la variante giusta " + n[0] + (n[1].isEmpty() ? "" : " · senza meta-data: " + n[1])
                + (wrong ? " · variante sbagliata: " + n[2] : "") + " · " + sb + (bad == null ? "" : " · " + bad));
        com.mg4.launcher.svc.Diag.put("verifica.margini", home.marginReport());
        com.mg4.launcher.svc.Diag.put("verifica.frecce", home.arrowsReport());   // 1.0.2 (punto 7)
        com.mg4.launcher.svc.Diag.put("verifica.playerUnico", home.singlePlayerReport());   // 1.0.2 (aggiunta B)
        com.mg4.launcher.svc.Diag.put("verifica.aaMappa", home.aaMapReport());   // 1.0.2 (aggiunta Q)
        com.mg4.launcher.svc.Diag.put("verifica.consumoBarra", home.powerBarReport());   // 1.0.2 (aggiunta D)
        com.mg4.launcher.svc.Diag.put("verifica.grafico", home.chartReport());   // 1.0.3 (punto 5B)
        com.mg4.launcher.svc.Diag.put("verifica.temaFeste", home.festiveReport());   // 1.0.3 (aggiunta finale, punto 1)
        com.mg4.launcher.svc.Diag.put("verifica.titoliUsb", com.mg4.launcher.svc.MediaClient.turkishReport(
                com.mg4.launcher.L.AUTO.equals(prefs.language()), media == null ? -1 : media.last().source));   // 1.0.4 (punto 3)
        if (media != null) com.mg4.launcher.svc.Diag.put("verifica.copertinaUsb", media.usbCoverReport());   // 1.0.4 (punto 7)
        com.mg4.launcher.svc.Diag.put("verifica.barraMusica", home.barMusicReport());   // 1.0.3 (punto 7)
        logGesti();   // 1.0.2 (aggiunta N)
        com.mg4.launcher.svc.Diag.put("verifica.levettaPreferite", com.mg4.launcher.svc.WheelKeys.favAvailability());   // 1.0.2 (aggiunta F)
        String mv = com.mg4.launcher.svc.MediaClient.mediaVerifica();   // 1.0.2 (aggiunta K)
        com.mg4.launcher.svc.Diag.put("verifica.media", mv.isEmpty() ? "✓ nessuna ripresa in questo avvio (la riga media.avvio dice se era in pausa allo spegnimento)" : mv);
        logKeys();
    };

    /**
     * 1.0.2 (aggiunta N, issue SWI133 #6): verifica.gesti. In Impostazioni → Gesti ci sono le voci «Menu rapido» e
     * «Indietro galleggiante», uguali alla SWI68; il tasto del gesto è tra i riquadri della tendina.
     */
    private void logGesti() {
        Prefs p = prefs;
        if (p == null) return;
        boolean swipe = com.mg4.launcher.svc.EdgeGestures.mg4SwipeActive(this);
        boolean tile = p.panelTiles().contains(Prefs.TP_GESTURE);
        com.mg4.launcher.svc.Diag.put("verifica.gesti", "✓ voci presenti in Impostazioni → Gesti: Menu rapido " + (p.quickMenu() ? "acceso" : "spento")
                + ", Indietro galleggiante " + (p.floatingBack() ? "acceso" : "spento")
                + " · tasto del gesto nella tendina: " + (tile ? "tra i riquadri scelti" : "non scelto (si aggiunge in Riquadri della tendina)")
                + (swipe ? " · MG4 Swipe attivo: i nostri gesti restano spenti" : ""));
    }

    /** 1.0.1 (regola «X e ingranaggio»): riga verifica.tasti con i tasti della regola visibili adesso. */
    private void logKeys() {
        String k = com.mg4.launcher.ui.Ui.checkKeys(this);
        // 1.0.3 (punto 2): solo con l'orologio giusto (appena accesa l'auto l'orologio è al 01/01 e la home non è ancora pronta)
        if (k != null) com.mg4.launcher.svc.CheckLater.put("verifica.tasti", com.mg4.launcher.svc.CheckLater.clockOk(), k, "orologio non ancora giusto");
    }

    /** Novità di ogni versione (testi in tutte le lingue in strings.xml). */
    private static int[] newsFor(String ver) {
        switch (ver) {
            case "1.0.5":   // versione correttiva
                return new int[]{R.string.news_v205_1, R.string.news_v205_2, R.string.news_v205_3, R.string.news_v205_4,
                        R.string.news_v205_5};
            case "1.0.4":   // versione correttiva
                return new int[]{R.string.news_v204_1, R.string.news_v204_2, R.string.news_v204_3, R.string.news_v204_4, R.string.news_v204_5};
            case "1.0.3":
                return new int[]{R.string.news_v203_1, R.string.news_v203_2, R.string.news_v203_3, R.string.news_v203_4, R.string.news_v203_5,
                        R.string.news_v203_6, R.string.news_v203_7};
            case "1.0.2":
                return new int[]{R.string.news_v202_1, R.string.news_v202_2, R.string.news_v202_3, R.string.news_v202_4, R.string.news_v202_5};
            case "1.0.1":
                return new int[]{R.string.news_v201_1, R.string.news_v201_2, R.string.news_v201_3, R.string.news_v201_4, R.string.news_v201_5};
            case "1.0.0":
                return new int[]{R.string.news_v200_1, R.string.news_v200_2, R.string.news_v200_3, R.string.news_v200_4};
            case "0.6.5":   // dalla SWI68 1.4.4
                return new int[]{R.string.news_v144_1, R.string.news_v144_2, R.string.news_v144_3, R.string.news_v144_4, R.string.news_v144_5, R.string.news_v144_6};
            case "0.6.4":   // dalla SWI68 1.4.3
                return new int[]{R.string.news_v143_1, R.string.news_v143_2, R.string.news_v143_3, R.string.news_v143_4, R.string.news_v143_5, R.string.news_v143_6};
            case "0.6.3":   // dalla SWI68 1.4.2, nuovo stile
                return new int[]{R.string.news_v142_1, R.string.news_v142_2, R.string.news_v142_3, R.string.news_v142_4, R.string.news_v142_5};
            case "0.6.2":   // dalla SWI68 1.4.1
                return new int[]{R.string.news_v141_6, R.string.news_v141_1, R.string.news_v141_2, R.string.news_v141_3, R.string.news_v141_4, R.string.news_v141_5};
            case "0.6.1":
                return new int[]{R.string.news_v140_1, R.string.news_v140_2, R.string.news_v140_3, R.string.news_v140_4};
            case "0.6.0":
                return new int[]{R.string.news_v139_1, R.string.news_v139_2, R.string.news_v139_3, R.string.news_v139_4};
            case "0.5.9":
                return new int[]{R.string.news_v138_5, R.string.news_v138_6, R.string.news_v138_7, R.string.news_v138_8, R.string.news_v138_9};
            case "0.5.8":
                return new int[]{R.string.news_v138_1, R.string.news_v138_2, R.string.news_v138_3, R.string.news_v138_4};
            case "0.5.7":
                return new int[]{R.string.news_v137_1};
            case "0.5.6":
                return new int[]{R.string.news_v136_1};
            case "0.5.5":
                return new int[]{R.string.news_v135_1, R.string.news_v135_2, R.string.news_v135_3};
            case "0.5.4":
                return new int[]{R.string.news_v134_1, R.string.news_v134_2, R.string.news_v134_3, R.string.news_v134_4, R.string.news_v134_5};
            case "0.5.3":
                return new int[]{R.string.news_v133_1, R.string.news_v133_2};
            case "0.5.2":
                return new int[]{R.string.news_v132_1, R.string.news_v132_2};
            case "0.5.1":
                return new int[]{R.string.news_v131_1, R.string.news_v131_2};
            case "0.5.0":
                return new int[]{R.string.news_v130_1, R.string.news_v130_2, R.string.news_v130_3, R.string.news_v130_4};
            case "0.4.2":
                return new int[]{R.string.news_v123_1, R.string.news_v123_2};
            case "0.4.1":
                return new int[]{R.string.news_v041_1, R.string.news_v041_2, R.string.news_v040b_3};   // + avviso del gesto
            case "0.4.0":
                return new int[]{R.string.news_v040b_1, R.string.news_v040b_2, R.string.news_v040b_3, R.string.news_v040b_4};
            case "0.3.9":
                return new int[]{R.string.news_v039_5, R.string.news_v039_6, R.string.news_v039_1, R.string.news_v039_2, R.string.news_v039_3, R.string.news_v039_4};
            case "0.3.8":
                return new int[]{R.string.news_v038_1, R.string.news_v038_2, R.string.news_v038_3, R.string.news_v038_4};
            case "0.3.7":
                return new int[]{R.string.news_v037_1, R.string.news_v037_2, R.string.news_v037_3, R.string.news_v037_4, R.string.news_v037_5};
            case "0.3.6":
                return new int[]{R.string.news_v036_1, R.string.news_v036_2, R.string.news_v036_3, R.string.news_v036_4};
            case "0.3.5":
                return new int[]{R.string.news_v035_1, R.string.news_v035_2, R.string.news_v035_3, R.string.news_v035_4, R.string.news_v035_5, R.string.news_v035_6};
            case "0.3.4":
                return new int[]{R.string.news_v034_1, R.string.news_v034_2};
            case "0.3.3":
                return new int[]{R.string.news_v033_1, R.string.news_v033_2, R.string.news_v033_3, R.string.news_v033_4, R.string.news_v033_5, R.string.news_v033_6};
            case "0.3.2":
                return new int[]{R.string.news_v032_1, R.string.news_v032_2, R.string.news_v032_3, R.string.news_v032_4, R.string.news_v032_5};
            case "0.3.1":
                return new int[]{R.string.news_v031_1, R.string.news_v031_2, R.string.news_v031_3, R.string.news_v031_4};
            case "0.3.0":
                return new int[]{R.string.news_v040_1, R.string.news_v040_2, R.string.news_v040_3, R.string.news_v040_4};
            case "0.2.8":
                return new int[]{R.string.news_v098_1, R.string.news_v098_2, R.string.news_v098_3};
            case "0.2.7":
                return new int[]{R.string.news_v027_1, R.string.news_v027_2, R.string.news_v027_3, R.string.news_v027_4};
            case "0.2.6":
                return new int[]{R.string.newsh_1, R.string.newsh_2, R.string.newsh_3, R.string.newsh_5, R.string.newsh_6};
            case "0.2.5":
                return new int[]{R.string.newsg_7, R.string.newsg_1, R.string.newsg_2, R.string.newsg_3, R.string.newsg_4, R.string.newsg_5, R.string.newsg_6};
            case "0.2.4":
                return new int[]{R.string.newsf_1};
            case "0.2.3":
                return new int[]{R.string.newsv_1, R.string.newsv_2, R.string.newsv_3, R.string.newsv_4};
            default:
                return new int[]{R.string.news_1, R.string.news_2, R.string.news_3, R.string.news_4, R.string.news_5,
                        R.string.news_6, R.string.news_7};
        }
    }

    private void showNews(String ver) {
        int[] ids = newsFor(ver);
        String[] items = new String[ids.length];
        for (int i = 0; i < ids.length; i++) items[i] = L.s(ids[i]);
        com.mg4.launcher.ui.Confirm.notice(root, theme, L.f(R.string.news_title, ver), L.s(R.string.news_sub2), items,
                L.s(R.string.btn_ok), null);
    }

    /**
     * 0.5.0 (SWI68 1.3.0, punto 8): l'app com.mg4.diag (MG4 Diagnostica) è stata ritirata. Se è installata: solo una riga
     * nella diagnostica (app.mg4diag). Sulla SWI68 le auto con la radio vecchia (R40–R59) vedono anche un avviso; qui il
     * servizio radio è diverso, quindi nessun avviso. Il launcher non la disinstalla mai da solo.
     */
    private void checkRetiredDiagApp() {
        if (isDestroyed() || root == null) return;
        String line = com.mg4.launcher.svc.DeepCheck.mg4DiagLine(this);
        Diag.put("app.mg4diag", line.startsWith("INSTALLATA") ? line + " · nessun avviso (SWI132)" : "non installata");
    }

    /** Ogni 15 s salva la diagnostica su file: adb pull /sdcard/Android/data/com.mg4.launcher/files/diagnostica.txt */
    private final Runnable saveDiag = new Runnable() {
        @Override
        public void run() {
            new Thread(() -> Diag.save(MainActivity.this), "mg4-diag").start();
            root.postDelayed(this, 15000);
        }
    };

    /**
     * Schermo intero: il contenuto occupa sempre tutti i 1920×720 px. Le barre di sistema, se ricompaiono
     * per un attimo (trascinando dal bordo), si sovrappongono senza spostare il layout.
     */
    private WindowInsets applyInsets(View v, WindowInsets in) {
        v.setPadding(0, 0, 0, 0);
        Diag.put("finestra", v.getWidth() + "×" + v.getHeight() + " · margini sistema " + in.getSystemWindowInsetLeft() + ","
                + in.getSystemWindowInsetTop() + "," + in.getSystemWindowInsetRight() + "," + in.getSystemWindowInsetBottom());
        return in.consumeSystemWindowInsets();
    }

    private void goFullscreen() {
        View d = getWindow().getDecorView();
        if (d.getSystemUiVisibility() != IMMERSIVE) d.setSystemUiVisibility(IMMERSIVE);
    }

    /**
     * 1.3.2: barre rimaste visibili con i flag già giusti (barre "temporanee" di Android, che la SystemUI SAIC non
     * rinasconde mai): per un attimo si toglie solo IMMERSIVE_STICKY (le barre restano nascoste, quelle temporanee
     * spariscono) e poi lo si rimette. Nessun lampeggio.
     */
    private void forceFullscreen() {
        if (isFinishing() || isDestroyed() || inCall()) return;
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(IMMERSIVE & ~View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        d.post(() -> d.setSystemUiVisibility(IMMERSIVE));
    }

    // ---- 1.0.7 (PR #44 di lukeet332): barre di sistema durante le chiamate ------------------------------------------
    // La finestra della chiamata SAIC riporta le barre sopra la home: riscrivere i flag immersivi durante la chiamata le
    // fa lampeggiare e non le nasconde. Durante la chiamata i flag non si toccano; a chiamata finita, con il launcher
    // davanti e con il fuoco, si nascondono una volta sola. Senza chiamata tutto come prima (subito, o dopo 2,5 s / 6 s
    // nel listener della visibilità). Settings.Global.policy_control non si tocca, tranne (SWI68 1.3.4) con l'opzione
    // «Nascondi sempre il dock di sistema» (svc/DockHide, che rimette sempre il valore di prima).
    private static final long CALL_POLL_MS = 2000L;
    private final android.os.Handler callBars = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean waitingCall;
    private final Runnable hideBars = new Runnable() {
        @Override
        public void run() {
            if (!inFront || isFinishing() || isDestroyed()) return;
            if (inCall()) {
                if (!waitingCall) {
                    waitingCall = true;
                    com.mg4.launcher.svc.Diag.put("finestra.chiamata", "barre non toccate durante la chiamata");
                }
                callBars.postDelayed(this, CALL_POLL_MS);
                return;
            }
            if (!hasWindowFocus()) return;   // al ritorno del fuoco onWindowFocusChanged richiama hideBarsSoon
            if (waitingCall) {
                waitingCall = false;
                com.mg4.launcher.svc.Diag.put("finestra.chiamata", "chiamata finita: barre nascoste");
            }
            goFullscreen();
        }
    };

    /** Nasconde le barre tra delay ms (0 = subito); durante una chiamata aspetta che finisca. */
    private void hideBarsSoon(long delay) {
        callBars.removeCallbacks(hideBars);
        if (delay <= 0 && !inCall()) {
            // come prima: subito (anche in onCreate, prima del primo disegno)
            if (waitingCall) {
                waitingCall = false;
                com.mg4.launcher.svc.Diag.put("finestra.chiamata", "chiamata finita: barre nascoste");
            }
            goFullscreen();
            return;
        }
        callBars.postDelayed(hideBars, inCall() ? CALL_POLL_MS : delay);
    }

    /** Chiamata in corso o squillo (le chiamate Bluetooth passano da Android Telecom e cambiano il modo audio). */
    private boolean inCall() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return false;
            int m = am.getMode();
            return m == android.media.AudioManager.MODE_IN_CALL || m == android.media.AudioManager.MODE_IN_COMMUNICATION
                    || m == android.media.AudioManager.MODE_RINGTONE;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 0.3.7 (SWI68 1.0.8): launcher davanti (per il menu rapido, che cambia il tema da sopra le altre app). */
    private static java.lang.ref.WeakReference<MainActivity> front;

    /** 0.3.7 (SWI68 1.0.8 punto 7): tema cambiato dal menu rapido con il launcher davanti → la home si ricostruisce subito. */
    public static void rebuildIfFront(String why) {
        java.lang.ref.WeakReference<MainActivity> f = front;
        MainActivity a = f == null ? null : f.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        a.runOnUiThread(() -> {
            if (a.theme != null && com.mg4.launcher.ui.Theme.wouldBeDay(a, a.prefs) != a.theme.day) {
                com.mg4.launcher.svc.Diag.put("tema.ripreso", why);
                IconStyler.clearCache();
                a.build();
            }
        });
    }

    /** 1.4.2 (punto 4): il tema delle feste del giorno è cambiato (o la prova è finita): la home si ricostruisce. */
    public static void rebuildFestive(String why) {
        java.lang.ref.WeakReference<MainActivity> f = front;
        MainActivity a = f == null ? null : f.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        // 1.4.3 (punto 1): mai dentro il ricevitore dell'orologio (TIME_SET): si ricostruisce dopo, sul giro successivo, e
        // solo se il tema delle feste da mostrare è davvero cambiato rispetto a quello della home in uso
        if (a.root == null) return;
        a.root.post(() -> {
            if (a.isFinishing() || a.isDestroyed()) return;
            if (a.settings != null) return;   // con le impostazioni aperte si ricostruisce alla chiusura
            if (a.home != null && a.home.festTheme() == com.mg4.launcher.ui.Festive.current(a, a.prefs)) return;
            com.mg4.launcher.svc.Diag.put("tema.ripreso", why);
            a.build();
        });
    }

    /**
     * 0.6.4 (SWI68 1.4.3, punto 3): il launcher si toglie da davanti, solo dal ricontrollo dopo i 2 s di tolleranza (leva
     * ancora in R). Restituisce true se l'ha chiesto ad Android.
     */
    public static boolean moveBackIfFront() {
        java.lang.ref.WeakReference<MainActivity> f = front;
        MainActivity a = f == null ? null : f.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return false;
        try {
            return a.moveTaskToBack(true);
        } catch (Throwable e) {
            return false;
        }
    }

    /** 1.4.3 (punto 3): il launcher è davanti adesso (tra onResume e onPause). Dal thread principale. */
    public static boolean launcherInFront() {
        java.lang.ref.WeakReference<MainActivity> f = front;
        MainActivity a = f == null ? null : f.get();
        return a != null && a.inFront && !a.isFinishing();
    }

    /** 0.4.0: true mentre il launcher è davanti (onResume..onPause), per sapere se Home arriva "da dentro". */
    private boolean inFront;

    @Override
    protected void onPause() {
        inFront = false;
        if (front != null && front.get() == this) front = null;
        if (home != null) home.syncFrecce();   // 1.0.5 (punto 2): home non davanti, niente ascolto delle frecce
        com.mg4.launcher.svc.RetroNet.launcherHidden();   // 1.4.2: durata del launcher davanti in R
        com.mg4.launcher.svc.SystemPanels.setLauncherFullscreen(null);
        com.mg4.launcher.svc.NetGate.setAsker(null);
        callBars.removeCallbacks(hideBars);
        super.onPause();
    }

    /** 1.0.2 (aggiunta H): ultimo tasto Home permesso (uptime), per non togliersi da davanti subito dopo. */
    private static long homeOkAt = -100_000;

    @Override
    protected void onResume() {
        super.onResume();
        inFront = true;
        front = new java.lang.ref.WeakReference<>(this);
        if (home != null) home.syncFrecce();   // 1.0.5 (punto 2)
        // 1.4.1 (punto 10a) / 1.4.2 (punto 1): con la leva in R il launcher non resta davanti (all'accensione Android lo
        // rimette davanti da solo, è la home): si toglie subito, e basta (la telecamera la apre l'auto)
        boolean homeJustAllowed = android.os.SystemClock.uptimeMillis() - homeOkAt < 2000;
        if (!wrongFirmware && homeJustAllowed && com.mg4.launcher.svc.RetroNet.reverseNow()) {
            // 1.0.2 (aggiunta H): Home premuto e nessuna telecamera visibile: il launcher resta davanti anche se la R è
            // ancora creduta (marcia vecchia o R falsa dell'accensione)
            com.mg4.launcher.svc.Diag.put("retro.home", "Home premuto in R creduta senza telecamera visibile: launcher resta davanti");
        } else if (!wrongFirmware && com.mg4.launcher.svc.RetroNet.reverseNow()) {
            // 1.4.3 (punto 3): se l'auto ha appena chiuso la telecamera (marcia letta in ritardo) non si toglie subito
            if (com.mg4.launcher.svc.RetroNet.shouldLeaveFront()) {
                boolean back;
                try {
                    back = moveTaskToBack(true);
                } catch (Throwable e) {
                    back = false;
                }
                com.mg4.launcher.svc.RetroNet.launcherResumedInReverse(this, back);
            } else {
                com.mg4.launcher.svc.RetroNet.launcherResumedInReverse(this, false, true);
            }
        } else if (!wrongFirmware) {
            com.mg4.launcher.svc.RetroNet.launcherResumedOutsideReverse();   // 1.4.4 (revisione)
        }
        // 1.3.2 (issue #57): se dopo la tendina restano dock o barra di stato, si rimette lo schermo intero
        com.mg4.launcher.svc.SystemPanels.setLauncherFullscreen(() -> runOnUiThread(this::forceFullscreen));
        // 0.5.2 (SWI68 1.3.2, punto 2): domanda "Scarica ora / Aspetta il Wi-Fi" con i dati dell'auto, solo col launcher davanti
        com.mg4.launcher.svc.NetGate.setAsker(this::askDataDownload);
        // 0.3.2 (punto 7): tornando dall'app Radio l'elenco delle stazioni si rilegge subito
        if (media != null) media.refreshRadioLists("ritorno nel launcher");
        // 0.3.2 (punto 8): stato del telefono riletto (riquadro "Preferiti telefono")
        com.mg4.launcher.svc.PhoneClient.get(this).refresh();
        if (wrongFirmware) {
            hideBarsSoon(0);
            return;
        }
        // avvio sicuro: tornati nel launcher dopo aver aperto apposta la home MG → la sua schermata si rispegne
        new Thread(() -> {
            Context app = getApplicationContext();
            if (com.mg4.launcher.svc.HomeLock.option(app) && com.mg4.launcher.svc.HomeMode.active(app)
                    && !com.mg4.launcher.svc.HomeLock.mgDisabled(app)) com.mg4.launcher.svc.HomeLock.apply(app, "ritorno nel launcher");
        }, "mg4-homelock").start();
        askOfficina();
        hideBarsSoon(0);
        // 0.4.0: se giorno/notte è cambiato mentre il launcher era dietro e l'avviso non è arrivato, si ricostruisce qui
        if (theme != null && root != null && com.mg4.launcher.ui.Theme.wouldBeDay(this, prefs) != theme.day) {
            com.mg4.launcher.svc.Diag.put("tema.ripreso", "cambio recuperato al ritorno nel launcher");
            IconStyler.clearCache();
            build();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBarsSoon(0);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        com.mg4.launcher.ui.SoundFx.touchBefore(this, ev);
        boolean handled = super.dispatchTouchEvent(ev);
        com.mg4.launcher.ui.SoundFx.touchAfter(this, ev, handled);
        return handled;
    }

    private void build() {
        theme = Theme.resolve(this, prefs);
        // 0.3.1: scelte che legge il servizio veicolo (riscaldamento sedili/volante, limite di ricarica)
        VehicleClient.comfortMode = prefs.comfortMode();
        VehicleClient.limitMode = prefs.chargeLimitMode();
        Ui.K = prefs.uiScaleFactor();
        root.setBackgroundColor(theme.bg);
        logIcon();
        com.mg4.launcher.apps.Mg4Icons.resetCount();
        // 1.4.3 (punto 1): prima si chiudono i riquadri e si staccano le TextureView, poi si toglie il resto
        com.mg4.launcher.ui.TextureSafe.detachAll(root, "home ricostruita");
        root.removeAllViews();
        root.removeCallbacks(hidePopup);
        updPopup = null;
        int keepPage = pager != null ? pager.page() : 0;
        pager = new Pager(this);
        home = new HomeView(this, theme, prefs, this, vehicle, media, nav);
        apps = new AppsView(this, theme, catalog, prefs, this);
        pager.addView(home);
        pager.addView(apps);
        pager.setListener(p -> {
            if (p == 1) apps.reload();
        });
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));
        settings = null;
        pager.show(keepPage, false);
        home.onVehicle(vehicle.last());
        home.onConn(conn.last());
        com.mg4.launcher.svc.WirelessCharge.setListener(v -> {   // 0.5.8 (SWI69 0.6.9) (come SWI68 1.3.8, punto 4A)
            if (home != null) home.onWireless(v);
        });
        home.onMedia(media.last());
        home.onNav(nav.last());
        getWindow().setStatusBarColor(theme.bg);
        root.requestApplyInsets();
        root.removeCallbacks(checkHome);
        root.postDelayed(checkHome, 4000);   // 1.0.1: verifica.icone e verifica.margini a ogni ricostruzione (tema compreso)
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (wrongFirmware) return;
        // il collegamento ai servizi resta attivo; qui si riprendono solo le letture periodiche
        vehicle.resume();
        conn.resume();
        if (home != null) home.updateClock();
        media.resume();
    }

    @Override
    protected void onStop() {
        if (home != null) home.pauseChargeAnim();   // 1.0.4: animazione ferma con il launcher in secondo piano
        super.onStop();
        if (wrongFirmware) return;
        vehicle.pause();
        conn.pause();
        media.pause();
    }

    @Override
    protected void onDestroy() {
        callBars.removeCallbacks(hideBars);
        super.onDestroy();
        com.mg4.launcher.ui.SoundFx.release();
        root.removeCallbacks(saveDiag);
        logs.stop();
        if (wrongFirmware) return;
        root.removeCallbacks(autoCheck);
        root.removeCallbacks(hidePopup);
        root.removeCallbacks(dayNightTick);
        root.removeCallbacks(forcedRetry);
        vehicle.stop();
        conn.stop();
        try {
            unregisterReceiver(clockTick);
        } catch (Exception ignored) {
        }
        media.stop();
        try {
            unregisterReceiver(packages);
        } catch (Exception ignored) {
        }
    }

    /** 1.3.0 (punto 3): dalla tendina, apri le impostazioni del launcher (valore = sezione, -1 = l'ultima vista). */
    public static final String EXTRA_SETTINGS = "mg4.impostazioni";

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (wrongFirmware) return;
        if (intent != null && intent.hasExtra(EXTRA_SETTINGS)) {
            int sec = intent.getIntExtra(EXTRA_SETTINGS, -1);
            closePopups("impostazioni dalla tendina");
            if (sec >= 0) com.mg4.launcher.ui.SettingsView.openAt(sec);
            if (settings != null) settings.showSectionFromOutside(sec);
            else openSettings();
            return;
        }
        // 1.4.2 (punto 1e): fuori dalla R il tasto Home porta sempre qui, anche sopra una telecamera; la telecamera del
        // tasto 360 non è più protetta dalla regola
        if (intent != null && intent.hasCategory(Intent.CATEGORY_HOME)) {   // 0.6.3: solo il vero Home
            // 1.0.2 (aggiunta H, issue SWI68 #79): Home riporta sempre il launcher, tranne R letta adesso + telecamera visibile
            if (com.mg4.launcher.svc.Front.noteHome()) homeOkAt = android.os.SystemClock.uptimeMillis();
        }
        // tasto Home: torna sempre alla schermata principale
        // 0.4.0 (punto 3): con il launcher già davanti chiude anche ogni popup aperto (Clima, Comfort, Guida,
        // conferme, elenchi, avvisi)
        com.mg4.launcher.svc.ReverseReturn.userPressedHome();
        if (inFront) closePopups("tasto Home");
        noticeOpen = false;
        closeSettings();
        closeApps();
    }

    /** Toglie dalla schermata tutto ciò che non è la home/app o le impostazioni: popup dei gruppi, conferme, avvisi. */
    private void closePopups(String why) {
        int n = 0;
        if (home != null && home.closePopup()) n++;
        if (root != null) {
            for (int i = root.getChildCount() - 1; i >= 0; i--) {
                View v = root.getChildAt(i);
                if (v == pager || v == settings) continue;
                root.removeViewAt(i);
                n++;
            }
        }
        com.mg4.launcher.svc.Diag.put("home.popupChiusi", n + " (" + why + ")");
    }

    @Override
    public void onBackPressed() {
        if (wrongFirmware) return;
        if (settings != null) closeSettings();
        else if (pager != null && pager.page() != 0) closeApps();
        // altrimenti il launcher resta dov'è
    }

    @Override
    public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (wrongFirmware) {
            if (L.init(this, prefs.language())) showWrongFirmware();
            return;
        }
        // lingua di sistema cambiata: con "Automatica" il launcher la segue subito
        if (L.init(this, prefs.language())) {
            catalog.refreshLabels();
            build();
            return;
        }
        if (cfg.uiMode != lastUiMode) {
            lastUiMode = cfg.uiMode;
            if (Prefs.THEME_AUTO.equals(prefs.themeMode())) {
                IconStyler.clearCache();
                build();
            }
        }
    }

    private final BroadcastReceiver clockTick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            // 1.4.3 (punto 1): un errore qui scrive una riga e non chiude il launcher
            try {
                if (home != null) home.updateClock();
            } catch (Throwable e) {
                com.mg4.launcher.svc.Diag.put("home.orologio", "errore all'aggiornamento dell'ora (" + i.getAction() + "): "
                        + e.getClass().getSimpleName() + " · si continua");
            }
            try {
                logoPacksTick();
            } catch (Throwable e) {
                com.mg4.launcher.svc.Diag.put("home.orologio", "errore nei pacchetti loghi: " + e.getClass().getSimpleName());
            }
        }
    };

    // ---- pacchetti loghi radio: download quando arriva la rete, zip su chiavetta da installare ----------

    private int logoTicks;

    private void logoPacksTick() {
        com.mg4.launcher.svc.LogoPacks lp = com.mg4.launcher.svc.LogoPacks.get(this);
        lp.tick();
        if (logoTicks++ % 2 != 0) return;   // la chiavetta si controlla ogni 2 minuti
        new Thread(() -> {
            java.util.List<java.io.File> zips = lp.usbPacksToOffer();
            for (java.io.File f : zips) root.post(() -> offerUsbPack(lp, f));
        }, "mg4-usb-loghi").start();
    }

    private void offerUsbPack(com.mg4.launcher.svc.LogoPacks lp, java.io.File f) {
        if (isFinishing()) return;
        String cc = f.getName().substring(0, 2).toUpperCase(java.util.Locale.ROOT);
        com.mg4.launcher.ui.Confirm.show(root, theme, L.s(R.string.logos_usb_title),
                L.f(R.string.logos_usb_msg, com.mg4.launcher.svc.LogoPacks.countryName(cc), f.getParent()),
                L.s(R.string.btn_cancel), L.s(R.string.btn_install), () -> lp.installUsb(f, true));
        lp.installUsb(f, false);   // proposto una volta sola, anche se si annulla
    }

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            IconStyler.clearCache();
            if (apps != null) apps.reload();
        }
    };

    // --- HomeView.Host ------------------------------------------------------------------------

    @Override
    public void openApps() {
        if (pager != null) pager.show(1, true);
    }

    @Override
    public void openSettings() {
        // 1.2.2 (PR #56): le impostazioni coprono la home: la telecamera del riquadro si stacca e torna alla chiusura
        com.mg4.launcher.ui.IndicatorCam.releaseActive("impostazioni", 3000);
        if (settings == null) {
            settings = new SettingsView(this, theme, prefs, this);
            root.addView(settings, new FrameLayout.LayoutParams(-1, -1));
            root.postDelayed(this::logKeys, 1500);   // 1.0.1: anche la X delle impostazioni
            if (updPopup != null) updPopup.bringToFront();
        }
    }

    @Override
    public void launch(String pkg, String cls) {
        if (!com.mg4.launcher.svc.Front.canTakeFront(this, "app aperta dall'utente (" + pkg + ")", true)) return;   // 1.4.0 (punto 1)
        // 1.2.0: se quell'app è nel riquadro, il riquadro si chiude prima (aperta a tutto schermo dall'utente, non un salto)
        com.mg4.launcher.ui.NavWindow.releaseIfPkg(pkg, "app aperta a tutto schermo dall'utente");
        // 0.5.3 (SWI68 1.3.3, blocco 3): il tasto Radio apre MG4 Radio quando è attiva su quest'auto, altrimenti l'originale
        if (com.mg4.launcher.svc.RadioApp.isOriginal(pkg, cls)) {
            com.mg4.launcher.svc.RadioApp.open(this, () -> catalog.launchComponent(pkg, cls));
            return;
        }
        // 1.0.1 (punto 3a): l'app Energia originale dall'elenco app o da un tasto: MG4 Energia, se la sostituisce
        if (com.mg4.launcher.svc.EnergiaApp.isOriginal(pkg)) {
            com.mg4.launcher.svc.EnergiaApp.open(this, "elenco app o tasto", () -> catalog.launchComponent(pkg, cls));
            return;
        }
        catalog.launchComponent(pkg, cls);
    }

    /** App Energia SWI69 (ricarica, scarica V2L, consumi): non ha schede apribili dall'esterno, si apre la principale. */
    @Override
    public void openEnergy(String module) {
        // 1.0.1 (punto 3a): MG4 Energia direttamente, se sostituisce l'originale (niente schermata SAIC per un attimo)
        com.mg4.launcher.svc.EnergiaApp.open(this, module != null && module.startsWith("Charge") ? "riquadro dell'auto" : "avviso V2L", () -> {
            Intent i = catalog.resolveLaunch(com.mg4.launcher.apps.MgApps.ENERGY_PKG, com.mg4.launcher.apps.MgApps.ENERGY_CLS);
            if (i == null) return;
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                com.mg4.launcher.svc.Diag.error("energia " + module, e.toString());
            }
        });
    }

    /**
     * Telecamere (360° o retrocamera), come il pulsante della home originale SWI69: EvsService con "state" = 1.
     * Se il servizio non c'è si apre la schermata delle telecamere.
     */
    @Override
    public boolean openCamera() {
        try {
            Intent i = new Intent().setComponent(new ComponentName("com.saicmotor.evs", "com.saicmotor.evs.service.EvsService")).putExtra("state", 1);
            if (startService(i) != null) {
                Diag.put("telecamere", "aperte (EvsService)");
                return true;
            }
        } catch (Exception e) {
            Diag.error("telecamere", e.toString());
        }
        return catalog.launchComponent("com.saicmotor.evs", "com.saicmotor.evs.view.EvsActivity");
    }

    @Override
    public boolean canOpenCamera() {
        try {
            getPackageManager().getPackageInfo("com.saicmotor.evs", android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean canLaunch(String pkg, String cls) {
        return catalog.canLaunch(pkg, cls);
    }

    @Override
    public FrameLayout overlay() {
        return root;
    }

    @Override
    public void launchNavigator() {
        launchNavigator(prefs.navApp());
    }

    /** Apre il navigatore scelto: MG, quello del telefono (CarPlay/Android Auto) o un'app installata. */
    @Override
    public void launchNavigator(String which) {
        if (!com.mg4.launcher.svc.Front.canTakeFront(this, "navigatore", true)) return;   // 1.4.0 (punto 1)
        // 1.0.5: il navigatore non deve restare (o finire) nel riquadro mentre lo si apre a tutto schermo
        com.mg4.launcher.ui.NavWindow.releaseActive("navigatore aperto a tutto schermo");
        boolean phone = media.last().deviceType != 0;
        if (Prefs.NAV_PHONE.equals(which) || (Prefs.NAV_AUTO.equals(which) && phone)) {
            if (phone) {
                media.openProjection();
                media.openRemoteNavigation();
                return;
            }
        } else if (!Prefs.NAV_AUTO.equals(which) && !Prefs.NAV_MG.equals(which)) {
            // 0.4.4 (issue #27): app di navigazione scelta; se non c'è più si va avanti come "Automatico", senza crash
            Intent li = null;
            try {
                li = getPackageManager().getLaunchIntentForPackage(which);
            } catch (Exception ignored) {
            }
            if (li != null) {
                try {
                    startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    Diag.put("nav.appScelta", which + " · aperta");
                    return;
                } catch (Exception e) {
                    Diag.error("navigatore.app", e.toString());
                }
            }
            Diag.put("nav.appScelta", which + " · non disponibile: CarPlay/Android Auto o il primo navigatore installato");
        }
        // senza telefono: navigatore MG se c'è (SWI132: Telenav / iGO; la SWI69 non lo ha), altrimenti il primo installato
        if (phone) {
            media.openProjection();
            media.openRemoteNavigation();
            return;
        }
        Intent mgNav = catalog.navIntent("");
        if (mgNav != null) {
            try {
                startActivity(mgNav.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Diag.put("navigatore", "aperto il navigatore MG " + (mgNav.getComponent() != null ? mgNav.getComponent().getPackageName() : ""));
                return;
            } catch (Exception e) {
                Diag.error("navigatore.mg", e.toString());
            }
        }
        java.util.List<AppCatalog.App> others = catalog.otherNavApps("");
        if (!others.isEmpty()) {
            try {
                startActivity(others.get(0).intent());
            } catch (Exception e) {
                Diag.error("navigatore.app", e.toString());
            }
        }
    }

    @Override
    public java.util.List<AppCatalog.App> otherNavApps() {
        return catalog.otherNavApps(nav.last().mapPackage);
    }

    /**
     * 1.0.4 (punto F5): prova dell'animazione di ricarica. Usa il pacchetto del colore scelto se c'è, altrimenti uno zip
     * animazione-<colore>.zip nella cartella principale della chiavetta USB. Si chiudono le impostazioni e la prova
     * gira sull'auto della home: aggancio → loop (3 giri) → finita → sgancio.
     */
    @Override
    public VehicleClient vehicle() {
        return vehicle;
    }

    @Override
    public void simulateCharge() {
        if (settings != null) closeSettings();
        if (home == null || !home.simulateCharge()) {
            android.widget.Toast.makeText(this, L.s(R.string.anim_sim_no_car), android.widget.Toast.LENGTH_LONG).show();
            Diag.put("ricarica.simulazione", "non avviata: riquadro auto nascosto");
        }
    }

    @Override
    public void testChargeAnimation() {
        String color = Prefs.CAR_COLORS[prefs.carColorIndex()];
        new Thread(() -> {
            java.io.File dir;
            String slug;
            if (com.mg4.launcher.svc.ChargePack.complete(this, color)) {
                dir = com.mg4.launcher.svc.ChargePack.dir(this, color);
                slug = com.mg4.launcher.svc.ChargePack.slug(color);
                Diag.put("ricarica.prova", "pacchetto " + color + " installato");
            } else {
                Object[] usb = com.mg4.launcher.svc.ChargePack.loadFromUsb(this);
                if (usb == null) {
                    runOnUiThread(() -> android.widget.Toast.makeText(this, L.s(R.string.anim_test_missing), android.widget.Toast.LENGTH_LONG).show());
                    Diag.put("ricarica.prova", "nessun pacchetto: né scaricato né zip animazione-<colore>.zip sulla chiavetta");
                    return;
                }
                dir = (java.io.File) usb[0];
                slug = (String) usb[1];
            }
            // 1.0.4: la prima volta i fotogrammi si preparano dalle clip (circa 20–40 s), poi la prova parte subito
            java.io.File probe = com.mg4.launcher.svc.ChargePack.clipIn(dir, slug, true, "loop");
            if (probe != null && com.mg4.launcher.svc.ChargeFrames.frames(probe) == null) {
                runOnUiThread(() -> android.widget.Toast.makeText(this, L.s(R.string.anim_preparing), android.widget.Toast.LENGTH_LONG).show());
                String err = com.mg4.launcher.svc.ChargePack.buildFramesIn(dir, slug);
                if (err != null) {
                    Diag.put("ricarica.prova", "fotogrammi non preparati: " + err);
                    runOnUiThread(() -> android.widget.Toast.makeText(this, L.f(R.string.anim_prepare_failed, err), android.widget.Toast.LENGTH_LONG).show());
                    return;
                }
            }
            runOnUiThread(() -> {
                if (settings != null) closeSettings();
                if (home != null) home.testChargeAnim(dir, slug, () -> Diag.put("ricarica.prova", "finita · " + slug));
            });
        }, "mg4-prova-animazione").start();
    }

    @Override
    public java.util.List<AppCatalog.App> navCandidateApps() {
        return catalog.navCandidateApps(nav.last().mapPackage);
    }

    // --- AppsView.Host ------------------------------------------------------------------------

    @Override
    public FrameLayout overlayRoot() {
        return root;
    }

    @Override
    public void closeApps() {
        if (pager != null) pager.show(0, true);
    }

    @Override
    public String navPackageHint() {
        return nav.last().mapPackage;
    }

    // --- SettingsView.Host --------------------------------------------------------------------

    @Override
    public void closeSettings() {
        if (settings != null) {
            root.removeView(settings);
            settings = null;
        }
    }

    private int previewToken;

    /**
     * 1.4.2 (punto 4): «Prova» di un tema delle feste: chiude le impostazioni, mostra il tema sulla home per 10 s e poi
     * torna com'era. Solo da fermi (chi chiama lo controlla).
     */
    @Override
    public void previewFestive(int theme) {
        final int token = ++previewToken;   // una seconda «Prova» entro 10 s: vale solo l'ultimo timer
        com.mg4.launcher.ui.Festive.startPreview(theme);
        closeSettings();
        IconStyler.clearCache();
        build();
        root.postDelayed(() -> {
            if (token != previewToken) return;
            com.mg4.launcher.ui.Festive.endPreview();
            com.mg4.launcher.svc.Diag.put("tema.feste", "prova finita");
            if (!isFinishing() && !isDestroyed()) {
                if (settings != null) closeSettings();
                build();
            }
        }, 10_000);
    }

    @Override
    public void settingsChanged(boolean rebuild) {
        if (rebuild) {
            IconStyler.clearCache();
            build();
            openSettings();
        } else if (home != null) {
            home.applyCarLook();
            home.refreshNav();
            home.onVehicle(vehicle.last());
        }
    }

    @Override
    public void languageChanged() {
        L.init(this, prefs.language());
        catalog.refreshLabels();
        IconStyler.clearCache();
        build();
        openSettings();
    }

    @Override
    public Updater updater() {
        return updater;
    }

    @Override
    public com.mg4.launcher.svc.LogUploader logs() {
        return logs;
    }

    @Override
    public java.util.List<AppCatalog.App> allLaunchableApps() {
        return catalog.userApps();
    }

    @Override
    public void openOriginalHome() {
        try {
            com.mg4.launcher.svc.HomeLock.release(this, "home MG aperta apposta");
            // aperta apposta: il controllo all'accensione per un po' non deve riportare il nostro launcher
            com.mg4.launcher.svc.BootWatcher.userOpenedOriginal(this);
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName(com.mg4.launcher.apps.MgApps.HOME_PKG, com.mg4.launcher.apps.MgApps.HOME_CLS))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Diag.error("home originale", e.toString());
        }
    }
}
