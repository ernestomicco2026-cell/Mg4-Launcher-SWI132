# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.1 (regola comune «Licenza GPL-3.0 o successive»): ogni file di codice del progetto ha la riga SPDX in cima."""
import os
import subprocess
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPY = "Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi"
# file di terzi (tengono la loro intestazione e la loro licenza): oggi nessuno nel codice del launcher
TERZI = set()


class LicenzaTest(unittest.TestCase):
    def files(self):
        out = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard"], cwd=ROOT,
                             capture_output=True, text=True).stdout.split()
        return [f for f in out if f.endswith((".java", ".kt", ".py", ".sh")) and f not in TERZI and os.path.exists(os.path.join(ROOT, f))]

    def test_spdx(self):
        manca = []
        for f in self.files():
            with open(os.path.join(ROOT, f), encoding="utf-8") as h:
                head = h.read(600)
            if SPDX not in head or COPY not in head:
                manca.append(f)
        self.assertEqual(manca, [], "file senza riga SPDX o copyright")

    def test_licenza(self):
        with open(os.path.join(ROOT, "LICENSE"), encoding="utf-8") as h:
            self.assertIn("GNU GENERAL PUBLIC LICENSE", h.read(200))
        with open(os.path.join(ROOT, "build.sh"), encoding="utf-8") as h:
            self.assertIn('assets/LICENSE', h.read(), "il testo della licenza deve entrare nell'APK")


if __name__ == "__main__":
    unittest.main()
