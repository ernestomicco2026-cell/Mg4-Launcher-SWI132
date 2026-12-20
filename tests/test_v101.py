# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.1: tasti del menu Guida, margini ridotti, retroAvvio per versione, stazioni di homeRadio (senza Android)."""
import unittest

from javarun import run


class V101Test(unittest.TestCase):
    def test_regole(self):
        code, out = run(["com/mg4/launcher/ui/GuidaKeys.java", "com/mg4/launcher/ui/HomeMargins.java",
                         "com/mg4/launcher/svc/RetroAvvioCount.java", "com/mg4/launcher/svc/StationCompare.java",
                         "com/mg4/launcher/svc/V101Check.java"], "com.mg4.launcher.svc.V101Check")
        print(out)
        self.assertEqual(code, 0, out)
        self.assertIn("TUTTE OK", out)


if __name__ == "__main__":
    unittest.main()
