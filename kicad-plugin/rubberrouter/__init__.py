"""RubberRouter for KiCad's PCB editor: registers the action plugins (`plugin.py`): the routing, and the
window of the last routing's notes (`notes.py`). Outside KiCad (no wx or
no pcbnew, as when `core.py` is used by itself) nothing is registered."""
try:
    import pcbnew  # noqa: F401
    import wx  # noqa: F401

    _in_kicad = True
except ImportError:
    _in_kicad = False

if _in_kicad:
    from .plugin import RubberRouterNotesPlugin, RubberRouterPlugin

    try:
        RubberRouterPlugin().register()
        RubberRouterNotesPlugin().register()
    except SystemError:
        pass  # (pcbnew and wx importable, but no editor to register with: a Python of its own)
