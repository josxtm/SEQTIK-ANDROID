# SPDX-License-Identifier: GPL-3.0-only
import csv
import sys
import unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from plan import PIN, Rehearsal, registry, validate, ROOT
from performance import FIELDS, CASES, assess


class RegistryTests(unittest.TestCase):
    def test_inactive(self):
        r = registry()
        validate(r)
        r["active"] = 2
        self.assertRaises(ValueError, validate, r)

    def test_collisions(self):
        for attr in ("id","symbol","key"):
            r = registry()
            r["providers"][1][attr] = r["providers"][0][attr]
            self.assertRaises(ValueError, validate, r)
        r = registry()
        r["future_class"] = r["legacy_class"]
        self.assertRaises(ValueError, validate, r)

    def test_exclusive(self):
        m = Rehearsal(registry())
        for key in [0,1,3,4,5,6]:
            self.assertRaises(ValueError,m.claim,key,"A",[],PIN)
        self.assertRaises(ValueError,m.claim,2,"A",["felucca"],PIN)
        self.assertRaises(ValueError,m.claim,2,"A",None,PIN)
        self.assertRaises(ValueError,m.claim,2,"A",[],"wrong")
        token = m.claim(2,"A",[],PIN)
        self.assertRaises(ValueError,m.claim,2,"B",[],PIN)
        self.assertRaises(ValueError,m.check,token,"B")
        self.assertRaises(ValueError,m.close,object(),"A")
        m.close(token,"A")
        self.assertRaises(ValueError,m.check,token,"A")
        self.assertRaises(ValueError,m.claim,2,"A",[],PIN)

    def test_no_loader(self):
        source = (ROOT / "art/ArtControls.java").read_text()
        for bad in ["System.load", "NativeSynth.render", "AudioTrack", "public static void main"]:
            self.assertNotIn(bad,source)


class PolicyTests(unittest.TestCase):
    # Synthetic integer fixtures for validator tests only. Never written as measurements.
    def rows(self):
        for f,p,r in CASES:
            row = dict.fromkeys(FIELDS,"0")
            row.update(frames=str(f),parts=str(p),repeat=str(r),elapsed_ms="600001",
                       blocks=str((600*44100+f-1)//f),dsp_p99_ns="1",
                       total_p99_ns=str(f*10**9//88200),max_ns=str(f*10**9//44100),
                       pss_start_kib="1",pss_end_kib="1")
            yield row

    def test_missing(self):
        with (ROOT / "performance-template.csv").open() as f:
            self.assertRaises(ValueError,assess,csv.DictReader(f))
        rows = list(self.rows())
        for subset in [[],rows[:-1],rows+[rows[0]]]:
            self.assertRaises(ValueError,assess,subset)

    def test_thresholds(self):
        self.assertFalse(any(assess(self.rows()).values()))
        for i in [0,6]:
            for field in ("total_p99_ns","max_ns","underruns","misses","stuck","clips"):
                rows = list(self.rows())
                rows[i][field] = str(int(rows[i][field])+1)
                self.assertTrue(assess(rows)[CASES[i]])

    def test_invalid(self):
        for field,value in [("elapsed_ms","2"),("blocks","1"),("misses","-1"),
                            ("pss_start_kib","0"),("max_ns","1"),("thermal_max","NaN")]:
            rows = list(self.rows())
            rows[0][field] = value
            self.assertRaises(ValueError,assess,rows)


if __name__ == "__main__":
    unittest.main(verbosity=2)
