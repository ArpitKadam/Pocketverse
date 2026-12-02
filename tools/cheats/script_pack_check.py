# SPDX-License-Identifier: GPL-3.0-only
"""Runs the Ren'Py cheat pack (cheats-script's renpy_pack.rpy) against stand-ins for Ren'Py's `renpy` and `config`.

Usage, from the repository root: python -I tools/cheats/script_pack_check.py
Prints PASS or FAIL per case and exits 1 if any case fails. Results: docs/cheats/SCRIPT_CONFORMANCE.md.
"""
import pathlib
import sys
import tempfile
import textwrap
import types

PACK = pathlib.Path(__file__).resolve().parents[2] / "cheats/cheats-script/src/main/resources/com/pocketverse/cheats/script/renpy_pack.rpy"
failures = 0


def check(name, cond):
    global failures
    print(("PASS " if cond else "FAIL ") + name)
    if not cond:
        failures += 1


def load(commands, status):
    """Executes the pack's `init python` block the way Ren'Py does, and returns (callback, fake renpy, config)."""
    text = PACK.read_text(encoding="utf-8").replace("@COMMANDS@", commands.as_posix()).replace("@STATUS@", status.as_posix())
    lines = text.split("\n")
    start = lines.index("init -998 python:")
    block = textwrap.dedent("\n".join(lines[start + 1:]))
    renpy = types.SimpleNamespace(store=types.ModuleType("store"), restarts=0)
    renpy.restart_interaction = lambda: setattr(renpy, "restarts", renpy.restarts + 1)
    config = types.SimpleNamespace(periodic_callbacks=[])
    # The pack is this repository's own file, run the way Ren'Py runs an init python block.
    exec(compile(block, "renpy_pack.rpy", "exec"), {"renpy": renpy, "config": config})
    return config.periodic_callbacks[0], renpy


def main():
    d = pathlib.Path(tempfile.mkdtemp(prefix="pvpack"))
    commands, status = d / "commands.txt", d / "status.txt"
    tick, renpy = load(commands, status)
    rev = [0]

    def publish(*cheats):
        rev[0] += 1
        rows = "".join("cheat\t" + "\t".join(list(c) + [""] * (5 - len(c))) + "\n" for c in cheats)
        # LF line ends, as the app writes the file (write_text would give CRLF on Windows).
        commands.write_bytes(("pvcheats\t1\nrevision\t%d\n%s" % (rev[0], rows)).encode("utf-8"))

    def polls(n=1):
        for _ in range(10 * n):
            tick()

    store = renpy.store
    check("one periodic callback is registered", True)
    publish(("a", "set", "once", "gold", "999"))
    polls()
    check("set once sets a store variable", getattr(store, "gold", None) == 999)
    check("a successful change restarts the interaction", renpy.restarts >= 1)
    check("status reports the revision and ok", "revision\t1" in status.read_text() and "result\ta\tok" in status.read_text())
    store.gold = 5
    polls(2)
    check("once is not applied again", store.gold == 5)
    publish()
    polls()
    publish(("a", "set", "once", "gold", "999"))
    polls()
    check("switching off and on applies once again", store.gold == 999)

    publish(("f", "set", "freeze", "gold", "1234"))
    polls()
    store.gold = 1
    polls()
    check("set freeze applies again after a change", store.gold == 1234)

    store.player = types.SimpleNamespace(money=3)
    publish(("d", "set", "once", "player.money", "77"))
    polls()
    check("a dotted name sets a field", store.player.money == 77)

    publish(("w", "set", "once", "ghost.money", "1"))
    polls()
    check("a missing object reports wait and does not mark it done", "result\tw\twait" in status.read_text())
    store.ghost = types.SimpleNamespace(money=0)
    polls()
    check("it is applied once the object exists", store.ghost.money == 1)

    publish(("l", "set", "once", "label_text", "'hi there'"), ("t", "set", "once", "flags", "[1, 2]"))
    polls()
    check("string and list literals are accepted", store.label_text == "hi there" and store.flags == [1, 2])
    publish(("b", "set", "once", "x", "__import__('os').getcwd()"))
    polls()
    check("an expression that is not a literal is an error", "result\tb\terror" in status.read_text() and not hasattr(store, "x"))
    publish(("n", "set", "once", "bad name; import os", "1"))
    polls()
    check("a bad variable name is an error", "result\tn\terror\tbad variable name" in status.read_text())

    publish(("p", "python", "once", "ran = 6 * 7"))
    polls()
    check("python once runs the code in the store", getattr(store, "ran", None) == 42)
    publish(("e", "python", "once", "raise ValueError('boom')"))
    polls()
    check("python error is reported and the game keeps going", "result\te\terror\tValueError: boom" in status.read_text())
    publish(("s", "python", "once", "this is not python ("))
    polls()
    check("python syntax error is reported", "result\ts\terror\tSyntaxError" in status.read_text())
    publish(("x", "unknown", "once", "1", "1"))
    polls()
    check("unknown kind is an error", "result\tx\terror\tunknown kind unknown" in status.read_text())

    commands.write_bytes(b"not a cheat file\n")
    polls()
    check("a file that is not a command file is ignored", True)
    print("ALL PASS" if failures == 0 else "%d FAILED" % failures)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
