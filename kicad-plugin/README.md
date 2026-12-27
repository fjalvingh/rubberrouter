# RubberRouter for KiCad

The KiCad plugin: routes the board open in the PCB editor with RubberRouter and imports the traces. How to
install and use it: `docs/using/kicad-plugin/index.md` (also on the website); how to build it, or to run it from
this folder: "Building" in the repository's `README.md`.

- `rubberrouter/`: the plugin as KiCad loads it. `plugin.py` (the two action plugins, routing and notes, and
  the routing's dialogs, inside the editor), `notes.py` (the window of notes: the router's notes on its
  result, kept beside the board, to work through and tick off), `core.py` (settings, finding Java, the jar
  and a Python, the commands, the notes file), `prepare.py` (the DSN export, run in a Python of its own),
  `jar/` (the router's jar, when installed; not in git).
- Trying the windows outside KiCad: on an offscreen display (`xvfb-run -a python3 ...`), with the package's
  modules loaded without its `__init__.py` (which registers the plugins, and fails outside the editor).
- `metadata.json`, `resources/`: what KiCad's Plugin and Content Manager reads (`notes.svg`: the source of
  the notes button's icon, `rubberrouter/notes_24x24.png`).
- `package.py`: builds the manager's zip with the router's jar inside: `python3 kicad-plugin/package.py`.
