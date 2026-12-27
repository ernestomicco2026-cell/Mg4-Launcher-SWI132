# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.2: Festa del Paese, abbinamento dei loghi e alias del PT, interruttore delle luci; indice dei pacchetti coerente."""
import hashlib
import json
import os
import unittest
import zipfile

from javarun import run, ROOT


class V102Test(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/svc/PaeseAuto.java", "com/mg4/launcher/svc/LogoMatch.java",
                         "com/mg4/launcher/ui/LuciFigura.java", "com/mg4/launcher/ui/RadioNome.java", "com/mg4/launcher/ui/TileFit.java",
                         "com/mg4/launcher/ui/ClimaGiro.java", "com/mg4/launcher/svc/FavCycle.java", "com/mg4/launcher/svc/RetroLogic.java",
                         "com/mg4/launcher/svc/TyreTempHold.java", "com/mg4/launcher/ui/TileFreeze.java", "com/mg4/launcher/svc/HomeRule.java", "com/mg4/launcher/svc/HoldMap.java", "com/mg4/launcher/svc/V102Check.java"],
                        "com.mg4.launcher.svc.V102Check", [os.path.join(ROOT, "loghi", "PT.zip")])
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_indice_pacchetti(self):
        """Ogni voce di loghi/indice.json ha dimensione, sha256 e numero di alias del suo zip."""
        idx = json.load(open(os.path.join(ROOT, "loghi", "indice.json"), encoding="utf-8"))
        for e in idx["paesi"]:
            p = os.path.join(ROOT, "loghi", e["file"])
            if not os.path.exists(p):
                continue
            data = open(p, "rb").read()
            self.assertEqual(e["dimensione"], len(data), e["codice"])
            self.assertEqual(e["sha256"], hashlib.sha256(data).hexdigest(), e["codice"])
            with zipfile.ZipFile(p) as z:
                if "alias.txt" in z.namelist():
                    n = sum(1 for l in z.read("alias.txt").decode("utf-8").splitlines() if "=" in l and not l.startswith("#"))
                    self.assertEqual(e.get("alias", n), n, e["codice"])
        pt = [e for e in idx["paesi"] if e["codice"] == "PT"][0]
        self.assertGreaterEqual(pt["versione"], 2)


if __name__ == "__main__":
    unittest.main()
