"""Offline model only. No library loading or native calls. GPL-3.0-only."""
from pathlib import Path
import hashlib
import json
import re

ROOT = Path(__file__).resolve().parent
LAB = ROOT.parent / "dsp-lab-002"
PIN = "c7cc31260000b1f2d22176bae0b61c01c22eff127c8d6e1a3cd9cab1b465d786"
IDS = {1:"felucca", 2:"x0x.bass303", 3:"melodee.prophet", 4:"melodee.cz1", 5:"sloop.drum_synth"}


def registry():
    return json.loads((ROOT / "providers.json").read_text())


def validate(r):
    if (r["schema"] != 1 or r["active"] is not None or
            r["future_class"] == r["legacy_class"] or
            r["legacy_class"] != "org.mwave.seqtik.nativeprobe.NativeSynth"):
        raise ValueError("invalid or active registry")
    entries = r["providers"]
    if len(entries) != len(IDS) or {e["key"]:e["id"] for e in entries} != IDS:
        raise ValueError("changed identity")
    if len(set(e["symbol"] for e in entries)) != len(entries):
        raise ValueError("C collision")
    for e in entries:
        k = e["key"]
        if type(k) is not int or not re.fullmatch("sq_[a-z0-9]+", e["symbol"]):
            raise ValueError("namespace")
        if e["mode"] != ("legacy" if k <= 2 else "plan"):
            raise ValueError("not a registered mode")
        if e["state"] != {1:"BASELINE_ONLY", 2:"ARM64_BUILT"}.get(k,"HOLD"):
            raise ValueError("unapproved state")
        if k == 2 and (e["revision"], e["engine"], e["preset"], e["sha256"]) != ("1.1.0",303,0,PIN):
            raise ValueError("wrong pilot")
    if hashlib.sha256((LAB / "evidence/libns_bass303.so").read_bytes()).hexdigest() != PIN:
        raise ValueError("artifact drift")


class Rehearsal:
    """Simulate the exclusive F05 lease. Never authorize a real process."""
    def __init__(self, r):
        validate(r)
        self.token = None
        self.terminal = False

    def claim(self, key, owner, loaded, digest):
        if (self.terminal or self.token is not None or loaded != [] or type(key) is not int
                or key != 2 or not owner or digest != PIN):
            raise ValueError("denied")
        self.token = object()
        self.owner = owner
        return self.token

    def check(self, token, owner):
        if self.token is None or token is not self.token or owner != self.owner:
            raise ValueError("wrong lease")

    def close(self, token, owner):
        self.check(token, owner)
        self.terminal = True
        self.token = None


if __name__ == "__main__":
    validate(registry())
    print("Registry consistent, active=null. F04 ELF hash matches. No admission.")
