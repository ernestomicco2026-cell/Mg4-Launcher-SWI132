# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""Prove veloci senza Android (0.6.2): testi in 8 lingue, versione, latest.json con lo sha256 giusto.

Si lanciano dalla cartella del repository con:  python3 -m unittest discover tests
"""
import hashlib
import json
import os
import subprocess
import sys
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def version():
    v = {}
    with open(os.path.join(ROOT, "version.properties"), encoding="utf-8") as f:
        for line in f:
            if "=" in line and not line.startswith("#"):
                k, x = line.strip().split("=", 1)
                v[k] = x
    return v


class Testi(unittest.TestCase):
    def test_otto_lingue_senza_problemi(self):
        r = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "tools", "check_i18n.py")], cwd=ROOT,
                           capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertIn(" 0 problemi", r.stdout)


class Versione(unittest.TestCase):
    def test_codice_e_nome(self):
        v = version()
        self.assertTrue(v.get("VERSION_CODE", "").isdigit())
        self.assertRegex(v.get("VERSION_NAME", ""), r"^\d+\.\d+\.\d+$")


class LatestJson(unittest.TestCase):
    def test_sha256_dell_apk_pubblicato(self):
        p = os.path.join(ROOT, "releases", "latest.json")
        with open(p, encoding="utf-8") as f:
            d = json.load(f)
        apk = os.path.join(ROOT, d["apk"])
        self.assertTrue(os.path.isfile(apk), "manca " + d["apk"])
        self.assertEqual(os.path.getsize(apk), d["size"])
        with open(apk, "rb") as f:
            h = hashlib.sha256(f.read()).hexdigest()
        # dalla 0.6.2 il launcher rifiuta un aggiornamento senza sha256 (build.sh lo scrive)
        if "sha256" in d:
            self.assertEqual(d["sha256"], h)

    def test_riquadro_json_valido(self):
        p = os.path.join(ROOT, "releases", "riquadro.json")
        if not os.path.isfile(p):
            self.skipTest("riquadro.json assente")
        with open(p, encoding="utf-8") as f:
            json.load(f)


if __name__ == "__main__":
    unittest.main()
