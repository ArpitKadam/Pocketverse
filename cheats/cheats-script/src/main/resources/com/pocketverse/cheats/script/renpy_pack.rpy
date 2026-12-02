# Pocketverse cheat pack for Ren'Py games. Generated; see docs/architecture/SCRIPT_CHEATS.md.
# Reads the command file the app writes and applies the cheats from Ren'Py's periodic callback.
init -998 python:
    import ast as _pv_ast
    import os as _pv_os
    import re as _pv_re

    class _PvCheats(object):
        COMMANDS = '@COMMANDS@'
        STATUS = '@STATUS@'
        POLL_CALLS = 10
        NAME = _pv_re.compile(r"^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*$")

        def __init__(self):
            self.calls = 0
            self.revision = -1
            self.cheats = []
            self.done = set()
            self.results = {}
            self.dirty = True

        @staticmethod
        def unescape(s):
            return s.replace("%09", "\t").replace("%0A", "\n").replace("%0D", "\r").replace("%25", "%")

        def tick(self):
            # Never lets an error reach the game.
            try:
                self.calls += 1
                if self.calls % self.POLL_CALLS:
                    return
                self.reload()
                self.apply()
                if self.dirty:
                    self.write_status()
            except Exception as e:
                self.last_error = repr(e)

        def reload(self):
            if not _pv_os.path.isfile(self.COMMANDS):
                return
            with open(self.COMMANDS, "rb") as f:
                lines = f.read().decode("utf-8").split("\n")
            if not lines or lines[0] != "pvcheats\t1":
                return
            rev = None
            found = []
            for line in lines:
                f = line.split("\t")
                if f[0] == "revision":
                    rev = int(f[1])
                elif f[0] == "cheat" and len(f) >= 6:
                    found.append(dict(id=self.unescape(f[1]), kind=f[2], mode=f[3], a=self.unescape(f[4]), b=self.unescape(f[5])))
            if rev is None or rev == self.revision:
                return
            self.revision = rev
            self.cheats = found
            ids = set(c["id"] for c in found)
            self.done &= ids
            self.results = dict((k, v) for k, v in self.results.items() if k in ids)
            self.dirty = True

        def apply(self):
            changed = False
            for c in self.cheats:
                if c["mode"] == "once" and c["id"] in self.done:
                    continue
                state, message = self.run(c)
                if state == "ok":
                    changed = True
                    if c["mode"] == "once":
                        self.done.add(c["id"])
                if self.results.get(c["id"]) != (state, message):
                    self.results[c["id"]] = (state, message)
                    self.dirty = True
            if changed:
                try:
                    renpy.restart_interaction()
                except Exception:
                    pass

        def run(self, c):
            try:
                if c["kind"] == "set":
                    if not self.NAME.match(c["a"]):
                        return ("error", "bad variable name")
                    value = _pv_ast.literal_eval(c["b"])
                    parts = c["a"].split(".")
                    target = renpy.store
                    for p in parts[:-1]:
                        target = getattr(target, p)
                    setattr(target, parts[-1], value)
                elif c["kind"] == "python":
                    # Deliberate: this cheat kind runs Python the player typed for their own game on their own device.
                    # The command file sits in the game's app-private folder, written only by the app.
                    exec(c["a"], renpy.store.__dict__)
                else:
                    return ("error", "unknown kind " + c["kind"])
            except AttributeError as e:
                return ("wait", "not defined yet: " + str(e)[:120])
            except Exception as e:
                return ("error", (type(e).__name__ + ": " + str(e)).replace("\t", " ").replace("\n", " ")[:200])
            return ("ok", "")

        def write_status(self):
            out = "revision\t%d\n" % self.revision
            for k, (state, message) in sorted(self.results.items()):
                out += "result\t%s\t%s\t%s\n" % (k.replace("%", "%25").replace("\t", "%09"), state, message.replace("%", "%25"))
            try:
                with open(self.STATUS, "wb") as f:
                    f.write(out.encode("utf-8"))
            except Exception:
                pass
            self.dirty = False

    _pv_cheats = _PvCheats()
    config.periodic_callbacks.append(_pv_cheats.tick)
