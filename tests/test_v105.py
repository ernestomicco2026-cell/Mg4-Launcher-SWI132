# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.5: levetta con la radio, frecce sulla figura in marcia, riscaldamento nella Guida, «Spegni» nella tendina, arresti."""
import os
import unittest

from javarun import run, ROOT

SVC = os.path.join(ROOT, "app", "java", "com", "mg4", "launcher", "svc")


class V105Test(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/svc/LeverRoute.java", "com/mg4/launcher/svc/FavCycle.java",
                         "com/mg4/launcher/svc/FrecceRegola.java", "com/mg4/launcher/svc/CrashAge.java",
                         "com/mg4/launcher/ui/GuidaKeys.java",
                         "com/mg4/launcher/svc/V105Check.java"], "com.mg4.launcher.svc.V105Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_levetta_senza_opzione(self):
        with open(os.path.join(SVC, "MediaClient.java"), encoding="utf-8") as f:
            t = f.read()
        lever = t.split("private String leverRadio(", 1)[1].split("\n    }\n", 1)[0]
        # il comando della levetta non dipende dall'opzione né dai tasti multimediali
        self.assertNotIn("favAvailable", lever)
        self.assertNotIn("levettaPreferite", lever)
        self.assertIn("tuneNow(st)", lever)
        check = t.split("private void leverCheck(", 1)[1].split("\n    }\n", 1)[0]
        self.assertNotIn("onWheelFav", check)
        self.assertIn("leverRadio(", check)

    def test_spegni_nella_tendina(self):
        ui = os.path.join(os.path.dirname(SVC), "ui")
        with open(os.path.join(ui, "Prefs.java"), encoding="utf-8") as f:
            p = f.read()
        ids = [x.strip() for x in p.split("TP_ALL = {", 1)[1].split("}", 1)[0].split(",")]
        # di serie valgono i primi 8: devono restare quelli di prima, il nuovo è in fondo
        self.assertEqual(ids[:8], ["TP_WIFI", "TP_BT", "TP_DATA", "TP_HOTSPOT", "TP_NIGHT", "TP_GESTURE", "TP_NAVVOICE", "TP_SCREEN"])
        self.assertEqual(ids[8:], ["TP_AUTOBRIGHT", "TP_POWER"])
        self.assertIn("TP_MAX = 8", p)
        # un solo posto per il comando: la finestra della tendina usa la conferma di sempre
        with open(os.path.join(ui, "PowerAsk.java"), encoding="utf-8") as f:
            a = f.read()
        self.assertIn("PowerOff.ask(r, t, v)", a)
        self.assertNotIn("powerOff(", a)

    def test_frecce_niente_comandi(self):
        for n in ("LevaFrecce.java", "FrecceFigura.java", "FrecceRegola.java"):
            with open(os.path.join(SVC, n), encoding="utf-8") as f:
                t = f.read()
            self.assertNotRegex(t, r"\bset\w*Property|IndicatorCam\.", n)


if __name__ == "__main__":
    unittest.main()
