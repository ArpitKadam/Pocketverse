"""Generates GBA cheat scenarios (hand-written and seeded random) for the mGBA conformance test.

Writes cheats/cheats-gba/src/test/resources/com/pocketverse/cheats/gba/gba-scenarios.txt. Run the file through the
mGBA harness (tools/cheats/build_mgba_ref.sh, then ref.exe < scenarios) to get gba-expected.txt, which the Kotlin test
compares against. Run from the repository root: python tools/cheats/gen_gba_scenarios.py
"""
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gba_cipher_reference import encrypt, read_table, reseed  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "cheats/cheats-gba/src/test/resources/com/pocketverse/cheats/gba/gba-scenarios.txt"
rng = random.Random(0xC0DE)
SEEDS = {
    "v1": [0x09F4FBBD, 0x9681884A, 0x352027E9, 0xF3DEE5A7],
    "v3": [0x7AA9648F, 0x7FAE6994, 0xC0EFAAD5, 0x42712C57],
}
TABLES = {
    "v1": (read_table("src/gba/cheats/gameshark.c", "_gsa1T1"), read_table("src/gba/cheats/gameshark.c", "_gsa1T2")),
    "v3": (read_table("src/gba/cheats/parv3.c", "_par3T1"), read_table("src/gba/cheats/parv3.c", "_par3T2")),
}


def line(a, b):
    return "%08X %08X" % (a & 0xFFFFFFFF, b & 0xFFFFFFFF)


def par_addr(a):
    """Inverse of the PAR address field: low 20 bits stay, bits 27..24 move down to 23..20."""
    return (a & 0xFFFFF) | (((a >> 24) & 0xF) << 20)


def iwram(width):
    return 0x03000040 + (rng.randrange(0, 0xC0) // width) * width


def ewram(width):
    return 0x02000000 + (rng.randrange(0, 0x40) // width) * width


def any_ram(width):
    return iwram(width) if rng.random() < 0.8 else ewram(width)


def value(width):
    return rng.choice([0, 1, 2, 5, 0x78, 0xFF, 0x1234, 0xFFFF, 0xDEADBEEF, rng.randrange(0, 1 << (8 * width))]) & ((1 << (8 * width)) - 1)


# ---- Pro Action Replay v3 -------------------------------------------------------------------------------------

def par_item():
    kind = rng.choices(
        ["assign", "indirect", "add", "cond", "endif", "else", "fill", "button", "end"],
        weights=[22, 8, 10, 24, 8, 5, 8, 5, 1])[0]
    w = rng.choice([0, 1, 2])
    width = 1 << w
    if kind == "assign":
        rep = rng.choice([0, 0, 0, 1, 2, 3]) if w < 2 else 0
        return [line((w << 25) | par_addr(any_ram(width)), value(width) | (rep << (8 * width) if w < 2 else 0))]
    if kind == "indirect":
        off = rng.randrange(0, 3) if w < 2 else 0
        cell = 0x03000000 + 4 * rng.randrange(0, 16)
        return [line(0x40000000 | (w << 25) | par_addr(cell), value(width) | (off << (8 * width) if w < 2 else 0))]
    if kind == "add":
        return [line(0x80000000 | (w << 25) | par_addr(any_ram(width)), value(width))]
    if kind == "cond":
        cond = rng.randrange(1, 8) << 27
        wf = rng.choice([0, 1, 2, 2, 0, 1, 3])
        action = rng.choice([0, 0x40000000, 0x80000000, 0x80000000])
        return [line(action | cond | (wf << 25) | par_addr(iwram(1 << min(wf, 2)) if wf < 3 else iwram(1)),
                     rng.choice([0, 1, 2, 5, 0x78, 0xFF]))]
    if kind == "endif":
        return [line(0, 0x40000000)]
    if kind == "else":
        return [line(0, 0x60000000)]
    if kind == "end":
        return [line(0, 0)]
    if kind == "fill":
        count, astep, vstep = rng.randrange(0, 5), rng.randrange(0, 4), rng.randrange(0, 4)
        return [line(0, 0x80000000 | (w << 25) | par_addr(iwram(width))),
                line(value(width), (vstep << 24) | (count << 16) | astep)]
    if kind == "button":
        return [line(0, (0x10000000 + (w << 25)) | par_addr(iwram(width))), line(value(width), 0)]


def par_lines():
    lines = []
    for _ in range(rng.randrange(1, 8)):
        lines += par_item()
    # Most blocks get closed so that else/endif behaviour is compared, not just refused.
    is_open = False
    for text in lines:
        op1, op2 = int(text[:8], 16), int(text[9:], 16)
        if op1 == 0 and op2 == 0x40000000:
            is_open = False
        elif op1 & 0x38000000 and (op1 & 0xC0000000) == 0x80000000:
            is_open = True
    if is_open and rng.random() < 0.9:
        lines.append(line(0, 0x40000000))
    return lines


# ---- GameShark v1 ---------------------------------------------------------------------------------------------

def gs_item():
    kind = rng.choices(["w0", "w1", "w2", "group", "if", "range", "button"], weights=[16, 12, 12, 6, 14, 8, 6])[0]
    if kind in ("w0", "w1", "w2"):
        t = int(kind[1])
        width = 1 << t
        return [line((t << 28) | any_ram(width), rng.choice([value(width), rng.randrange(0, 1 << 32)]))]
    if kind == "group":
        n = rng.randrange(2, 6)
        out = [line(0x30000000 | n, iwram(4))]
        left = n - 1
        while left > 0:
            out.append(line(iwram(4), iwram(4)))
            left -= 2
        return out
    if kind == "if":
        return [line(0xD0000000 | iwram(2), (rng.randrange(0, 4) << 20) | rng.choice([0, 1, 2, 5, 0x78]))]
    if kind == "range":
        return [line(0xE0000000 | (rng.randrange(0, 4) << 16) | rng.choice([0, 1, 2, 5, 0x78]), iwram(2))]
    if kind == "button":
        t = rng.choice([1, 2])
        a = iwram(t)
        return [line(0x80000000 | (((a >> 24) & 0xF) << 24) | (t << 20) | (a & 0xFFFFF), value(t))]


def gs_lines():
    lines = []
    for _ in range(rng.randrange(1, 7)):
        lines += gs_item()
    return lines


def vba_lines():
    out = []
    for _ in range(rng.randrange(1, 4)):
        width = rng.choice([1, 2, 4])
        out.append("%08X:%0*X" % (any_ram(width), width * 2, value(width)))
    return out


# ---- Code Breaker ---------------------------------------------------------------------------------------------

def cb(a, b):
    return "%08X %04X" % (a & 0xFFFFFFFF, b & 0xFFFF)


def cb_item():
    kind = rng.choices(["or", "a1", "a2", "and", "add", "if", "keys", "fill", "super", "id"],
                       weights=[8, 12, 14, 8, 8, 18, 6, 8, 8, 2])[0]
    if kind in ("or", "a2", "and", "add"):
        t = {"or": 2, "a2": 8, "and": 6, "add": 0xE}[kind]
        return [cb((t << 28) | iwram(2), value(2))]
    if kind == "a1":
        return [cb((3 << 28) | any_ram(1), value(2))]
    if kind == "if":
        t = rng.choice([7, 0xA, 0xB, 0xC, 0xF])
        return [cb((t << 28) | iwram(2), rng.choice([0, 1, 2, 5, 0x78, 0xFF]))]
    if kind == "keys":
        return [cb(0xD0000020, rng.choice([0, 1, 0x3FF, 0x0F, 0x200]))]
    if kind == "fill":
        return [cb((4 << 28) | iwram(2), value(2)), cb((rng.randrange(0, 4) << 16) | rng.randrange(0, 5), 2 * rng.randrange(0, 4))]
    if kind == "super":
        n = rng.randrange(1, 8)
        out = [cb((5 << 28) | iwram(2), n)]
        left = n
        while left > 0:
            out.append(cb(rng.randrange(0, 1 << 32), rng.randrange(0, 1 << 16)))
            left -= 3
        return out
    return [cb(rng.randrange(0, 1 << 16), rng.randrange(0, 16))]


def cb_lines(first=None):
    lines = []
    if first:
        lines.append(first)
    for _ in range(rng.randrange(1, 7)):
        lines += cb_item()
    # Master codes (1xxxxxxx) are left out: mGBA installs a breakpoint for them and crashes without a ROM loaded.
    return lines


def cb_seed():
    return cb(0x90000000 | rng.randrange(1, 1 << 28), rng.randrange(0, 1 << 16))


# ---- format detection --------------------------------------------------------------------------------------------

def detect_cases():
    out = []
    n = 0
    for truth in ("gs1raw", "par3raw", "gs1", "par3"):
        for _ in range(40):
            lines = gs_lines() if truth.startswith("gs1") else par_lines()
            family = {"gs1": "v1", "par3": "v3"}.get(truth)
            if family and rng.random() < 0.5:
                lines.insert(rng.randrange(0, len(lines) + 1), line(0xDEADFACE, rng.randrange(0, 0x10000)))
            out += scenario("auto-%s-%03d" % (truth, n), "auto", lines, encrypt_family=family)
            n += 1
    for i in range(20):
        out += scenario("auto-noise-%03d" % i, "auto", [line(rng.randrange(0, 1 << 32), rng.randrange(0, 1 << 32)) for _ in range(rng.randrange(1, 4))])
    return out


# ---- scenario output --------------------------------------------------------------------------------------------

def memory_init():
    cells = b"".join((0x03000040 + 4 * rng.randrange(0, 16)).to_bytes(4, "little") for _ in range(16))
    data = bytes(rng.choice([0, 0, 1, 2, 5, 0x78, 0xFF]) for _ in range(0xC0))
    return cells + data


def scenario(name, fmt, lines, button=0, init=None, encrypt_family=None):
    out = ["scenario " + name, "format " + fmt, "button %d" % button]
    out.append("init 03000000 " + (init if init is not None else memory_init()).hex().upper())
    out.append("init 02000000 " + bytes(rng.choice([0, 1, 2, 5]) for _ in range(0x40)).hex().upper())
    if encrypt_family:
        seeds = list(SEEDS[encrypt_family])
        coded = []
        for text in lines:
            a, b = int(text[:8], 16), int(text[9:], 16)
            c = encrypt(a, b, seeds)
            coded.append(line(*c))
            if a == 0xDEADFACE:
                seeds = reseed(seeds, b & 0xFFFF, *TABLES[encrypt_family])
        lines = coded
    out += ["line " + text for text in lines]
    out += ["dump 03000000 256", "dump 02000000 64", "end"]
    return out


def hand():
    base = bytes(64) + bytes([5]) + bytes(0xC0 - 1)  # byte 5 at 0x03000040
    out = []
    block = ["88300040 00000000", "00300050 00000011", "00000000 60000000", "00300051 00000022", "00000000 40000000"]
    for name, operand in (("hand-block-else-true", 5), ("hand-block-else-false", 6)):
        lines = list(block)
        lines[0] = "88300040 %08X" % operand
        out += scenario(name, "par3raw", lines, init=base)
    out += scenario("hand-block-no-else-true", "par3raw", ["88300040 00000005", "00300050 00000011", "00300051 00000022", "00000000 40000000", "00300052 00000033"], init=base)
    out += scenario("hand-block-no-else-false", "par3raw", ["88300040 00000006", "00300050 00000011", "00300051 00000022", "00000000 40000000", "00300052 00000033"], init=base)
    out += scenario("hand-two-blocks", "par3raw", ["88300040 00000006", "00300050 00000011", "88300040 00000005", "00300051 00000022", "00000000 40000000"], init=base)
    out += scenario("hand-next-two", "par3raw", ["48300040 00000000", "00300050 00000011", "00300051 00000022", "00300052 00000033"], init=base)
    out += scenario("hand-never", "par3raw", ["0E300040 00000000", "00300050 00000011", "00300051 00000022"], init=base)
    out += scenario("hand-slide", "par3raw", ["00000000 80300050", "00000001 01030002"], init=base)
    out += scenario("hand-button-down", "par3raw", ["00000000 10300050", "00000033 00000000"], button=1, init=base)
    out += scenario("hand-button-up", "par3raw", ["00000000 10300050", "00000033 00000000"], button=0, init=base)
    out += scenario("hand-indirect", "par3raw", ["40300000 00000077"], init=(0x03000044).to_bytes(4, "little") + bytes(0xBC + 0x40 - 0x40))
    out += scenario("hand-add", "par3raw", ["80300040 00000003", "82300042 00000100"], init=base)
    out += scenario("hand-reject-disable", "par3raw", ["C8300040 00000000"], init=base)
    out += scenario("hand-reject-endif", "par3raw", ["00000000 40000000"], init=base)
    out += scenario("hand-reject-bit24", "par3raw", ["01300040 00000001"], init=base)
    out += scenario("hand-reject-slowdown", "par3raw", ["00000000 08000000"], init=base)
    out += scenario("dev-unclosed-block", "par3raw", ["88300040 00000006", "00300050 00000011"], init=base)
    out += scenario("dev-unknown-special", "par3raw", ["00000000 50000000"], init=base)
    out += scenario("hand-gs-write", "gs1raw", ["03000050 000000FF", "13000052 0000ABCD", "23000054 DEADBEEF"], init=base)
    out += scenario("hand-gs-if-eq-true", "gs1raw", ["D3000040 00000005", "03000050 00000011", "03000051 00000022"], init=base)
    out += scenario("hand-gs-if-eq-false", "gs1raw", ["D3000040 00000006", "03000050 00000011", "03000051 00000022"], init=base)
    out += scenario("hand-gs-group", "gs1raw", ["30000004 03000050", "03000060 03000064", "03000068 0300006C"], init=base)
    out += scenario("hand-gs-button", "gs1raw", ["83100050 00000033"], button=1, init=base)
    out += scenario("hand-gs-reject-unknown", "gs1raw", ["43000050 00000001"], init=base)
    out += scenario("hand-gs-reject-slowdown", "gs1raw", ["80F00000 00000010"], init=base)
    out += scenario("hand-cb-plain", "cb", ["83000050 1234", "33000053 00AB", "20000050 000F"], init=base)
    out += scenario("hand-cb-enc", "cbenc", ["90000001 0000", "83000050 1234", "73000040 0005", "33000053 00AB"], init=base)
    out += scenario("hand-cb-keys-reject", "cb", ["D0000010 0001"], init=base)
    out += scenario("dev-cb-super-zero", "cb", ["50000050 0000"], init=base)
    out += scenario("hand-vba", "vba", ["03000050:FF", "03000052:ABCD", "03000054:DEADBEEF"], init=base)
    return out


def main():
    out = hand()
    for i in range(220):
        out += scenario("par3raw-%03d" % i, "par3raw", par_lines(), button=rng.randrange(2))
    for i in range(60):
        out += scenario("gs1raw-%03d" % i, "gs1raw", gs_lines(), button=rng.randrange(2))
    for i in range(30):
        lines = par_lines()
        lines.insert(rng.randrange(0, len(lines) + 1), line(0xDEADFACE, rng.randrange(0, 0x10000)))
        out += scenario("par3-%03d" % i, "par3", lines, button=rng.randrange(2), encrypt_family="v3")
    for i in range(30):
        lines = gs_lines()
        lines.insert(rng.randrange(0, len(lines) + 1), line(0xDEADFACE, rng.randrange(0, 0x10000)))
        out += scenario("gs1-%03d" % i, "gs1", lines, button=rng.randrange(2), encrypt_family="v1")
    for i in range(20):
        out += scenario("vba-%03d" % i, "vba", vba_lines())
    for i in range(40):
        out += scenario("cb-%03d" % i, "cb", cb_lines())
    for i in range(60):
        out += scenario("cbenc-%03d" % i, "cbenc", cb_lines(first=cb_seed()), button=rng.randrange(2))
    out += detect_cases()
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    print("wrote", OUT, sum(1 for x in out if x.startswith("scenario ")), "scenarios")


main()
