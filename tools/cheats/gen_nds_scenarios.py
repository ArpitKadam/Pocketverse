"""Generates Action Replay DS scenarios (hand-written and seeded random) for the melonDS conformance test.

Writes cheats/cheats-nds/src/test/resources/com/pocketverse/cheats/nds/nds-scenarios.txt. Feed it to the harness
(tools/cheats/build_melonds_ar_ref.sh, then ar_ref.exe < scenarios) to get nds-expected.txt, which the Kotlin test
compares against. Run from the repository root: python tools/cheats/gen_nds_scenarios.py
"""
import random
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "cheats/cheats-nds/src/test/resources/com/pocketverse/cheats/nds/nds-scenarios.txt"
rng = random.Random(0xA4D5)
RAM = 0x02000000


def line(a, b):
    return "%08X %08X" % (a & 0xFFFFFFFF, b & 0xFFFFFFFF)


def addr(width=4, low=0x40, span=0x180):
    return RAM + low + (rng.randrange(0, span) // width) * width


def small():
    return rng.choice([0, 1, 2, 3, 5, 0x78, 0xFF, 0x1234, 0xDEADBEEF, rng.randrange(0, 1 << 32)])


def item():
    kind = rng.choices(
        ["w32", "w16", "w8", "if32", "ifm", "boff", "loop", "c5", "c6", "endif", "d3", "d4", "d5", "d678", "d9ab", "dc",
         "copyin", "copymem", "bad"],
        weights=[10, 8, 8, 10, 10, 3, 5, 2, 2, 8, 3, 4, 4, 6, 6, 3, 4, 3, 1])[0]
    if kind == "w32":
        return [line(addr(4), small())]
    if kind == "w16":
        return [line(0x10000000 + addr(2), small())]
    if kind == "w8":
        return [line(0x20000000 + addr(1), small())]
    if kind == "if32":
        return [line((rng.choice([3, 4, 5, 6]) << 28) + addr(4), rng.choice([0, 1, 2, 5, small()]))]
    if kind == "ifm":
        return [line((rng.choice([7, 8, 9, 0xA]) << 28) + addr(2), (rng.choice([0, 0xFF, 0xF0, 0xFFFF]) << 16) | rng.choice([0, 1, 2, 5, 0x78]))]
    if kind == "boff":
        return [line(0xB0000000 + RAM + 4 * rng.randrange(0, 16), 0)]
    if kind == "loop":
        body = []
        for _ in range(rng.randrange(1, 4)):
            body.append(line(addr(4), small()))
            if rng.random() < 0.5:
                body.append(line(0xDC000000, 4 * rng.randrange(0, 3)))
        return [line(0xC0000000, rng.randrange(0, 4))] + body + [line(rng.choice([0xD1000000, 0xD2000000]), 0)]
    if kind == "c5":
        return [line(0xC5000000, (rng.choice([0, 1, 2]) << 16) | rng.choice([1, 3]))]
    if kind == "c6":
        return [line(0xC6000000, addr(4))]
    if kind == "endif":
        return [line(0xD0000000, 0)]
    if kind == "d3":
        return [line(0xD3000000, 4 * rng.randrange(0, 8))]
    if kind == "d4":
        return [line(0xD4000000, small())]
    if kind == "d5":
        return [line(0xD5000000, small())]
    if kind == "d678":
        t = rng.choice([6, 7, 8])
        return [line((0xD0 + t) << 24, addr({6: 4, 7: 2, 8: 1}[t]))]
    if kind == "d9ab":
        t = rng.choice([9, 0xA, 0xB])
        return [line((0xD0 + t) << 24, addr({9: 4, 0xA: 2, 0xB: 1}[t]))]
    if kind == "dc":
        return [line(0xDC000000, 4 * rng.randrange(0, 4))]
    if kind == "copyin":
        n = rng.randrange(1, 21)
        out = [line(0xE0000000 + addr(1), n)]
        for _ in range((n + 7) // 8):
            out.append(line(rng.randrange(0, 1 << 32), rng.randrange(0, 1 << 32)))
        return out
    if kind == "copymem":
        return [line(0xF0000000 + addr(1, 0x100, 0x80), rng.randrange(0, 12))]
    return [line(rng.choice([0xC1000000, 0xC4000000, 0xDD000000, 0xC7000000]), 0)]


def scenario(name, lines, init=None):
    cells = b"".join((RAM + 0x40 + 4 * rng.randrange(0, 16)).to_bytes(4, "little") for _ in range(16))
    data = bytes(rng.choice([0, 0, 1, 2, 5, 0x78, 0xFF]) for _ in range(0x1A0))
    mem = init if init is not None else cells + data
    out = ["scenario " + name, "init 02000000 " + mem.hex().upper()]
    out += ["line " + text for text in lines]
    out += ["dump 02000000 512", "end"]
    return out


def hand():
    base = bytes(0x40) + (5).to_bytes(4, "little") + bytes(0x1BC)
    out = []
    out += scenario("hand-write32", [line(0x02000050, 0xDEADBEEF)], base)
    out += scenario("hand-write16-8", [line(0x12000050, 0x1234), line(0x22000052, 0x56)], base)
    out += scenario("hand-if-eq-true", [line(0x52000040, 5), line(0x02000050, 0x11), line(0xD0000000, 0), line(0x02000054, 0x22)], base)
    out += scenario("hand-if-eq-false", [line(0x52000040, 6), line(0x02000050, 0x11), line(0xD0000000, 0), line(0x02000054, 0x22)], base)
    out += scenario("hand-if-gt", [line(0x32000040, 6), line(0x02000050, 0x11), line(0xD0000000, 0)], base)
    out += scenario("hand-if-lt", [line(0x42000040, 6), line(0x02000050, 0x11), line(0xD0000000, 0)], base)
    out += scenario("hand-nested-if-false-outer", [line(0x52000040, 6), line(0x52000040, 5), line(0x02000050, 0x11), line(0xD0000000, 0), line(0x02000054, 0x22), line(0xD0000000, 0), line(0x02000058, 0x33)], base)
    out += scenario("hand-loop", [line(0xC0000000, 3), line(0xD6000000, 0x02000060), line(0xD1000000, 0)], base)
    out += scenario("hand-data", [line(0xD5000000, 0x1234), line(0xD4000000, 0x1), line(0xD6000000, 0x02000050), line(0xD8000000, 0x02000058)], base)
    out += scenario("hand-offset", [line(0xD3000000, 0x10), line(0x02000040, 0xAABBCCDD), line(0xDC000000, 4), line(0x02000040, 0x11223344)], base)
    out += scenario("hand-copyin", [line(0xE2000060, 11), line(0x04030201, 0x08070605), line(0x0C0B0A09, 0)], base)
    out += scenario("hand-copymem", [line(0xD3000000, 0x02000040), line(0xF2000060, 6)], base)
    out += scenario("hand-bad-opcode-stops", [line(0x02000050, 1), line(0xC4000000, 0), line(0x02000054, 2)], base)
    out += scenario("hand-c5", [line(0xC5000000, 0x00000001), line(0x02000050, 1), line(0xD0000000, 0)], base)
    return out


def main():
    out = hand()
    for i in range(400):
        lines = []
        for _ in range(rng.randrange(1, 9)):
            lines += item()
        out += scenario("ar-%03d" % i, lines[:64])
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    print("wrote", OUT, sum(1 for x in out if x.startswith("scenario ")), "scenarios")


main()
