# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.5: studio dei dati 4G (sola lettura) e protezione dei log."""
import glob
import os
import re
import unittest

from javarun import run, ROOT

JAVA = os.path.join(ROOT, "app", "java")
SVC = os.path.join(JAVA, "com", "mg4", "launcher", "svc")


def leggi(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def codice(t):
    """Il sorgente senza commenti (le stringhe restano)."""
    return re.sub(r"(?m)(?<!:)//.*$", "", re.sub(r"/\*.*?\*/", "", t, flags=re.S))


TUTTI = {os.path.relpath(p, JAVA): codice(leggi(p)) for p in glob.glob(JAVA + "/**/*.java", recursive=True)}


class DatiTest(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/svc/Riservati.java", "com/mg4/launcher/svc/TrafficoRete.java",
                         "com/mg4/launcher/svc/StudioDatiRegola.java", "com/mg4/launcher/svc/V105DatiCheck.java"],
                        "com.mg4.launcher.svc.V105DatiCheck", [os.path.join(ROOT, "tests", "dati", "righe-log.txt")])
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_niente_vietato(self):
        # comandi e letture vietate: nessuna classe li nomina (nei commenti sì)
        nomi = ("setDataEnabled|switchAPN2|apnAllowedRequest|isAgree|resetTbox|setModemLog|getIMSI|queryCurIMSI|queryAllInfo|"
                "queryTboxDetailInfo|getAesKey|decryptMessage|aesClipe|queryCurBSInfo|libtbox_jni|com\\.yfve\\.tbox|"
                "getMobileNetworkInfoBean|com\\.saicvehicleservice\\.service")
        for n, t in TUTTI.items():
            if n.endswith("NetToggles.java"):
                # tasto dei dati mobili della tendina (già nella 1.0.4): parte solo col tocco ed è di Android, non della T-Box
                self.assertEqual(t.count("setDataEnabled"), 2)
                t = t.replace("tm.setDataEnabled(on)", "").replace("TelephonyManager.setDataEnabled(", "")
            self.assertNotRegex(t, nomi, n)

    def test_tbox_solo_letture(self):
        # il servizio della T-Box (16) e il suo descrittore solo in StudioDati, e si chiede solo da «chiedi»
        for n, t in TUTTI.items():
            if n.endswith("GetterTable.java"):   # diagnostica completa: le stesse 4 letture
                self.assertEqual(sorted(re.findall(r'ITboxService", "(\d+)"', t)), ["3", "4", "8", "9"])
                continue
            if "ITboxService" in t or "IVehicleTboxService" in t or "IDataUsageService" in t:
                self.assertTrue(n.endswith("StudioDati.java"), n)
            self.assertNotRegex(t, r"subService\(\s*16\s*\)", n)
        s = TUTTI[os.path.join("com", "mg4", "launcher", "svc", "StudioDati.java")]
        self.assertEqual(len(re.findall(r"\bRpc\.", s)), 1)
        self.assertNotIn("transact(", s)
        self.assertIn("if (!StudioDatiRegola.permesso(codice))", s.split("static int chiedi(", 1)[1].split("Rpc.", 1)[0])
        self.assertIn("getInterfaceDescriptor()", s.split("static String leggi(", 1)[1].split("chiedi(", 1)[0])
        self.assertNotRegex(s, r"\bbindService|BIND_AUTO_CREATE|\bset[A-Z]\w*Enabled")
        # niente indirizzi, nomi delle reti Wi-Fi, APN
        self.assertNotRegex(s, r"getHardwareAddress|getInetAddresses|getInterfaceAddresses|getLinkAddresses|getRoutes|getDnsServers|"
                               r"getSSID|getBSSID|WifiInfo|WifiManager|TelephonyManager|getExtraInfo|[Aa]pn")
        # prima di tutto lo sblocco
        self.assertRegex(s, r"static void lavoro\(\) \{\s*if \(!StartGuard\.unlocked\(app\)\) return;")

    def test_logcat_solo_del_launcher(self):
        usi = []
        for n, t in TUTTI.items():
            for m in re.finditer(r'"logcat"[^;]*;', t):
                usi.append((os.path.basename(n), re.sub(r"\s+", " ", m.group(0))))
        self.assertEqual(len(usi), 3, usi)
        for n, u in usi:
            self.assertTrue('"--pid=" + android.os.Process.myPid()' in u or '"-b", "crash"' in u or '"-s", "RadioFix:*"' in u, (n, u))

    def test_tutto_passa_dalla_protezione(self):
        d = TUTTI[os.path.join("com", "mg4", "launcher", "svc", "Diag.java")]
        self.assertEqual(d.count("Riservati.pulisci("), 5)
        b = d.split("String buildLog(", 1)[1].split("\n    }\n", 1)[0]
        self.assertRegex(b, r"return Riservati\.pulisci\(sb\.toString\(\)\);\s*$")
        u = TUTTI[os.path.join("com", "mg4", "launcher", "svc", "LogUploader.java")]
        p = u.split("private int put(", 1)[1]
        self.assertLess(p.index("data = Riservati.pulisci(data);"), p.index("Base64.encodeToString("))
        self.assertEqual(u.count("Base64.encodeToString("), 1)


if __name__ == "__main__":
    unittest.main()
