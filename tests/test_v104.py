# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.4 (correttiva): levetta e volume, grafico a bassa velocità, titoli turchi USB, gomme in marcia."""
import os
import re
import unittest

from javarun import run, ROOT

SRC = os.path.join(ROOT, "app", "java", "com", "mg4", "launcher")


def read(rel):
    with open(os.path.join(SRC, rel), encoding="utf-8") as f:
        return f.read()


class V104Test(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/svc/LeverRoute.java", "com/mg4/launcher/svc/ConsumptionLog.java",
                         "com/mg4/launcher/svc/TurkishFix.java", "com/mg4/launcher/svc/TyreTempHold.java",
                         "com/mg4/launcher/svc/TyreTempPoll.java", "com/mg4/launcher/ui/LuciFigura.java",
                         "com/mg4/launcher/svc/UsbCover.java",
                         "com/mg4/launcher/svc/V104Check.java"], "com.mg4.launcher.svc.V104Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)

    def test_tabella_levetta(self):
        lr = read("svc/LeverRoute.java")
        self.assertIn("SAIC_NEXT = 300, SAIC_PREV = 299, SAIC_PRESS = 301", lr)
        self.assertIn("SAIC_VOL_UP = 297, SAIC_VOL_DOWN = 298", lr)
        wk = read("svc/WheelKeys.java")
        # 297/298 nell'elenco dei tasti di sistema: il passo guidato li rifiuta e repair() li cancella
        self.assertIn("EXCLUDED.put(LeverRoute.SAIC_VOL_UP", wk)
        self.assertIn("EXCLUDED.put(LeverRoute.SAIC_VOL_DOWN", wk)
        # nessun commento o testo che dica ancora 297/298 = avanti/indietro
        for rel in ("svc/LeverRoute.java", "svc/WheelKeys.java", "svc/MediaClient.java", "svc/SelfCheck.java"):
            t = read(rel)
            self.assertNotRegex(t, r"avanti 297|indietro 298|297 avanti|298 indietro|297/298/301", rel)

    def test_gomme_sola_lettura(self):
        v = read("svc/VehicleClient.java")
        seg = v.split("private void readFigure(State s)", 1)[1].split("\n    }\n", 1)[0]
        self.assertNotRegex(seg, r"\bset\w*Property\(")
        self.assertIn("MainActivity.launcherInFront()", seg)
        self.assertIn("Front.reverse()", seg)
        self.assertIn("temperaturaGommeHome", seg)

    def test_titoli_solo_usb(self):
        m = read("svc/MediaClient.java")
        self.assertIn("if (src == SRC_USB || src == SRC_USB2) {   // 1.0.4 (punto 3)", m)
        self.assertIn("tr.title = turkish(tr.title);", m)
        # il brano si avvia con l'id, mai con il titolo
        self.assertRegex(m, r"playUsbTrack\(long")


if __name__ == "__main__":
    unittest.main()
