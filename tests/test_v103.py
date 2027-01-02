# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.3: levetta, collegamento con MG4 Radio, loghi, controlli rimandati, officina comune, tema, Clima, barra, grafico.
Più i controlli sul repository: niente simulatore (PR #87 solo nel banco), permesso e meta-data del manifest."""
import os
import re
import unittest

from javarun import run, ROOT

SRC = os.path.join(ROOT, "app")


class V103Test(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/svc/LeverRoute.java", "com/mg4/launcher/svc/RadioLinkLogic.java",
                         "com/mg4/launcher/svc/DabLogoGate.java", "com/mg4/launcher/svc/LogoMatch.java",
                         "com/mg4/launcher/svc/CheckGate.java", "com/mg4/launcher/svc/OfficinaLogic.java",
                         "com/mg4/launcher/svc/ThemeKey.java", "com/mg4/launcher/svc/TouchGuard.java",
                         "com/mg4/launcher/svc/BarMusicRule.java", "com/mg4/launcher/svc/ConsumptionLog.java",
                         "com/mg4/launcher/svc/LockedStart.java", "com/mg4/launcher/svc/CrashAge.java",
                         "com/mg4/launcher/ui/FestiveSafe.java",
                         "com/mg4/launcher/svc/V103Check.java"], "com.mg4.launcher.svc.V103Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_niente_simulatore(self):
        """PR #87 (simulatore): nel repository nessuna traccia (solo nel banco di prova, fuori dal repository)."""
        hits = []
        for base, _, files in os.walk(SRC):
            for f in files:
                p = os.path.join(base, f)
                if f.startswith("sim_"):
                    hits.append(p)
                    continue
                if not f.endswith((".java", ".xml")):
                    continue
                with open(p, encoding="utf-8", errors="ignore") as fh:
                    t = fh.read()
                if "SimCar" in t or "SimPanel" in t or re.search(r"\bR\.(drawable|string)\.sim_", t) or 'name="sim_' in t:
                    hits.append(p)
        self.assertEqual(hits, [], hits)

    def test_manifest(self):
        m = open(os.path.join(SRC, "AndroidManifest.xml"), encoding="utf-8").read()
        self.assertIn('android:name="com.mg4.radio.permission.COLLEGAMENTO"', m)
        self.assertIn('android:name="mg4.officina_comune" android:value="1"', m)
        self.assertIn('android:name="mg4.tema_fonte" android:value="1"', m)

    def test_studi_sola_lettura(self):
        # aggiunta finale, punti 4 e 5: nessun comando (set…, apnAllowedRequest 6, setDataEnabled 3, setTetheringEnabled 4)
        t = open(os.path.join(SRC, "java/com/mg4/launcher/svc/StudioAuto.java"), encoding="utf-8").read()
        body = t.split("public final class StudioAuto", 1)[1]
        self.assertNotRegex(body, r"\bset[A-Z]\w*Property\(")
        self.assertNotRegex(body, r"read\w+\(tbox, TBOX, 6\)")
        self.assertNotRegex(body, r"DATA_DESC, 3\)|HOT_DESC, 4\)")
        # 1.0.5: lo studio dei dati 4G è in StudioDati (prove in test_v105_dati.py)
        self.assertIn("StudioDati.start(app)", body)
        self.assertIn('"studio.fineViaggio"', body)
        self.assertIn("StartGuard.unlocked(app)", body)

    def test_feste_protette(self):
        f = open(os.path.join(SRC, "java/com/mg4/launcher/ui/Festive.java"), encoding="utf-8").read()
        self.assertEqual(f.count("new RadialGradient"), 3)   # alone delle zucche, lucine, pipistrelli: tutti protetti
        for cls in ("class Bats", "class Fireworks"):
            seg = f.split(cls, 1)[1].split("void draw(", 1)[1][:400]
            self.assertIn("FestiveSafe.ok(rad, d)", seg)
        hv = open(os.path.join(SRC, "java/com/mg4/launcher/ui/HomeView.java"), encoding="utf-8").read()
        self.assertIn('"tema.errore"', hv)
        self.assertIn("festiveBroken = true", hv)


if __name__ == "__main__":
    unittest.main()
