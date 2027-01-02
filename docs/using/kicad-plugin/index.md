---
menu:
  sort: 10
---
# The KiCad plugin

The plugin routes the board that is open in KiCad's PCB editor and brings the traces back into it, without a
file dialog in sight. It can also place parts. It adds three buttons to the editor's toolbar, also under
**Tools → External Plugins**:

![RubberRouter on the toolbar: the trace routes the board, the chip places parts, the checklist opens the notes of the last routing.](buttons.png)

- **RubberRouter** routes the board.
- **RubberRouter place parts** puts the parts that lie beside the board, or those you selected, [on it](#placing-parts).
- **RubberRouter notes** opens the notes of the last routing again: what is left open, what to check.

It needs Java 25 or later; the router itself comes with it.

!w A young plugin (first version 2026-12-08). It has been used in KiCad 10's editor on Linux, on two-layer
!w boards, and tried outside the editor on large ones; Windows and macOS are not tried yet, nor undoing an
!w import. **Save the board before you route**: reloading the saved board is the sure way back.

[TOC hierarchy]

## Installing

!w Release 0.2.0 is for testing and experimenting only: check what the router lays with KiCad's design rule
!w check before a board is made.

1. Download `rubberrouter-kicad-0.2.0.zip` from [the releases page](https://github.com/fjalvingh/rubberrouter/releases).
2. In KiCad's **Plugin and Content Manager** choose **Install from File…** and pick that zip.

The three buttons appear in the PCB editor. If they do not, choose **Tools → External Plugins → Refresh
Plugins**, or start the editor again.

## Routing a board

Press **RubberRouter**. The plugin asks what to route with:

![The plugin's dialog. The two fields at the bottom are usually left empty: the plugin finds Java by itself and brings its own router.](dialog.png)

| Field | What it means |
|---|---|
| Memory (GB) | the most memory the router may take. A large board with a BGA wants 8 or more |
| Threads | how many cores the router may use |
| More options | anything for the router, as on [the command line](../reference/index.md): `--heat 8`, `-Dwe.tidy=false`. What starts with `-D` or `-X` goes to Java, the rest to the router |
| Teardrops | **KiCad's own**, as short tracks, or none: see [below](#teardrops) |
| Fill the zones | refill every zone once the traces are in (always done with KiCad's own teardrops) |
| Stop when a differential pair cannot be laid | on unless you untick it. The pairs are laid first; with the tick the routing ends there if one of them cannot be, so that you can lay it by hand. Without it the whole board is routed, and such a pair as two loose traces: see [below](#when-routing-stops-after-the-pairs) |
| Vias on pads | what to do on a board with pads that only a via on the pad itself can join: **stop and say so** (as it is set at first), **make them**, or **never**: see [below](#when-the-board-needs-vias-on-pads) |
| Watch the routing in the router's window | on unless you untick it: see below |
| Override Java (optional) | another Java, 25 or later. Empty: `JAVA_HOME`'s, else the one on the path |
| Override router jar (optional) | another build of the router. Empty: the one that came with the plugin |

The plugin remembers your answers (`rubberrouter.json` in KiCad's settings folder). **Route** then:

```plantuml title="What the plugin does when you press Route"
start
:write the board as it is in the editor\n(unsaved changes included) to a folder of its own,\nwith the project and custom rules beside it;
:export it as a Specctra DSN;
if (watch in the router's window?) then (yes)
  :the router's window opens and routes;
  :"Bring the routing back?";
else (no)
  :the router runs unseen,\nits report in the plugin's window;
  :"Import the traces";
endif
:replace every unlocked track and via\nwith the router's;
:have KiCad draw its teardrops (if chosen)\nand fill the zones (if asked);
:open the window of notes;
stop
```

A few things worth knowing about those steps:

- **The board is routed as it is in the editor**, unsaved changes included. The net classes and custom rules
  come from the project as last saved: save the project after you change a class.
- **The export leaves out the rule areas that only name a place for custom rules.** KiCad's export would make
  each of them an area no trace may enter; the router reads them from the board file instead, for the rules
  that name them.
- **Locked tracks and vias stay.** The router routes round them, and the pads a locked track joins count as
  joined: lay the traces you care about by hand first (a differential pair, a clock, a sensitive analog net),
  lock them, and the router does the rest without a second connection between those pads.
- **Everything else is replaced.** An import puts the router's tracks and vias in place of every track and via
  that is not locked.
- **Each via gets the hole the router gave it.** KiCad's own import would leave some of them to the net's
  class; the plugin sets them exactly.

### Teardrops

A Specctra session holds tracks and vias only, so the router can write a teardrop no other way than as a fan of
short tracks. KiCad and its checks take those as they are, but anything that counts tracks or adds up the length of
a net is misled by them. The plugin therefore leaves them out, and lets KiCad draw its own:

- **KiCad's own** (unless you choose otherwise): the teardrops of all pads and vias are turned on and KiCad draws
  them, by its own command *Fill All Zones*; so the zones are filled too. Where some pads of your board have
  teardrops already and others not, the pads stay as you set them. Their shape is the one in *Board Setup*.
- **As short tracks**: the router's own, in the tracks.
- **None**.

KiCad draws a teardrop also where it reaches into a rule area closed to tracks, and its own check then calls it an
item that is not allowed (seen in KiCad 10.0.9). The plugin therefore turns the teardrops off at the pads and vias where that
would happen, or nearly, such as the fingers of a card edge; the window of notes says at which.

The last two turn KiCad's teardrops off on every pad and via. For the board in another program than KiCad, use
[the command line](../reference/index.md) or the [window](../window/index.md): there the short tracks are still what
you get, unless you turn them off.

!i Undo takes the teardrops and the fill away first, as they are a step of their own.

### Watching it in the router's window

With **Watch the routing in the router's window** ticked, the router's [own window](../window/index.md) opens on
your board. It asks whether to route and starts by itself unless you answer **Not now** within five seconds.
You see the traces take shape, how far each variant has got, and an estimate of the time left: on a large board,
that is the difference between waiting and wondering.

![The router's window early in a routing, the traces still rough sketches of their way: the plugin opens it on your board and it starts by itself.](../router-window.png)

When the routing is done (or you **Stop** it), it asks whether to bring the routing back:

- **Bring back and close**: the window closes and the plugin imports the traces at once.
- **Keep the window open**: look first, or press **Improve** to let the router work on it some more; bring it
  back later with **Export SES**, or by closing the window.

Closing the window without bringing the routing back leaves the board as it was. In the window, the threads
and the router's options are the window's own settings; what starts with `-D` or `-X` in **More options**
still goes to Java.

### Routing unseen

Untick the window and the router runs in the background, its report scrolling by in the plugin's own window.
**Stop** ends it, and nothing changes on the board. At the end the plugin gives the router's verdict and offers
**Import the traces**:

![Routing unseen: the export, the router's progress and its report on a small board, six connections left open. "Import the traces" brings what was routed into the editor.](run.png)

- every connection routed and measured clean: import;
- some connections open: import, and finish them by hand (the notes tell you where);
- the result breaks a rule: the button reads **Import anyway**. Look at what the report says first;
- routing stopped after the differential pairs: import, and see [below](#when-routing-stops-after-the-pairs).

## When routing stops after the pairs

The differential pairs are laid first. If one of them cannot be laid, the routing **ends there**, and everything says so:
the router's window, the plugin's, and the notes. What comes back to the board are the pairs that were laid and nothing
else. KiCad counts all connections of the board, so it then reports many more missing ones than there are pairs in the
notes. You have two ways on:

- **Lay the missing pairs by hand**, lock their tracks and vias, and press **RubberRouter** again. The note on each pair says
  what was in its way, with [a picture](../pairs/index.md#when-a-pair-cannot-be-laid).
- **Route the whole board all the same**: press **RubberRouter** again and untick **Stop when a differential pair cannot be
  laid**. Such a pair is then routed as two loose traces, which are not coupled and may differ in length.

## When the board needs vias on pads

A ball in the middle of a fine ball grid, with no room between the balls for a trace and none for a via beside it,
can be joined only by a via on its own pad. Such a via must be **filled and capped** by the board's maker, which is
yours to decide, so the router asks before it routes: the run ends at once, nothing is changed on the board, and the
plugin's window names the pads. Press **RubberRouter** again and set **Vias on pads**:

- **Make them (filled and capped vias)**: each such pad gets a via on its middle, and the notes list every one, so
  that you can tell the board's maker.
- **Never: such pads stay open**: the board is routed without them, and the connections of those pads are in the
  notes as open.

Or change the board and leave the setting as it is: whether a trace can leave a pad is judged by the rules of the
pad's own net, so a supply ball of a wide net class is shut in where a signal's finer class gets through. A finer
class for that net, or a rule area under the part, may be all it takes.

With **Stop and say so** a board that has no such pads is routed as always. The setting is the router's
[`-Dwe.viaInPad`](../../switches/routing/index.md#we-viainpad).

## Placing parts

!w New (2026-12-24), and a first version: it gives an arrangement to go on from, not a finished one.

This is the placing from inside the editor. [Placing parts](../placing/index.md) has the whole of it: which parts
are placed, how they are arranged, what to expect, and the command line.

Press **RubberRouter place parts** on a board of which some parts have their place (the connectors, the mounting
holes) and the others not. The board needs its outline. The plugin asks which parts to place:

![The placing's dialog: the parts outside the board, or the ones selected in the editor.](place-dialog.png)

- **The parts outside the board**: every part that lies wholly outside the outline.
- **The selected parts, wherever they are**: only those, also when they lie on the board already. This is the
  choice offered first when something is selected.

All other parts stay where they are. **A locked part is never moved**, selected or not. A part keeps the side of
the board it is on.

The parts are drawn together by their signal nets, the large ones first, with room left between them for traces.
Power nets do not count: a part with nothing but power pins, such as a decoupling capacitor, goes beside a supply
pin it may belong to, which is a guess. **A chip**, which is a part with thirty or more signal pins, all on its own
side of the board, gets 3 mm free round it also on a full board, and parts with signal nets keep out from under it on
the other side, where its traces come down by vias: both only while there is another place for the parts. A
capacitor of its supply may lie under it, but not on the places where the vias of its signal pins come: under a BGA
it goes below the balls of the supply and not below the rows of signal balls. When all parts have a place they are moved at once; if some have none, the
plugin says which and why, and **Move the parts** moves the others. **Undo** takes the whole placing back in one step.

The two equal parts on a differential pair (its series resistors, its coupling capacitors) are put side by side, the
parts of a pair are turned to face each other where they can, and other parts keep out of its way just before the pads.
A pair is known by its names, `_P` and `_N` or `+` and `-` at the end, as [in the routing](../pairs/index.md). Where the
board has others that only KiCad takes for a pair (`USB_DP` and `USB_DN`, but also `GP0` and `GN0` of plain I/O pins), the
dialog lists them, and **More differential pairs, by name** takes the ones that are: whole names with `*` and `?`,
separated by commas, such as `*SRX*,CLK_P0`. The plugin keeps what you typed for the next time. It is for the placing only: for the routing, give them
to the router ([which nets are pairs](../pairs/index.md#which-nets-are-pairs)).

!i The placing does not look at tracks and does not move them: place first, then route. Fill the zones again
!i (**B**) afterwards, since the old fill does not know where the parts are now.

!w **A board made as small as its parts allow is more than the placing can do well.** It wants room for traces round
!w every part, and aims at parts and room together taking 70 % of the free area. Where even a little room takes
!w more, it says "the board is full" with the figure, and the parts are not moved by themselves: read the note, then
!w press **Move the parts**. Take such a placement as a start only. A board of that kind routed with 23
!w connections open where its designer's placement had 19; four boards with room routed completely, as
!w from their designers' ([what to expect](../placing/index.md#what-to-expect)).

Pads are kept apart, and off text on copper, by the clearance of the *Default* net class, but at least 0.25 mm; from
the edge by the board's own rule. Both come from the project as last saved.

Java, the jar and the memory are those of the routing's dialog.

## The notes

After the import the plugin opens a window with what the router said about its result, one note each:

- **the design rules the result breaks**, with where;
- **each open connection**: its two pads, why it is open in a word or two, and the router's whole explanation;
- **balls of a BGA** left to finish by hand, with the trace out of the array the router laid for them;
- **plane pads and planes** not joined;
- **differential pairs**: how each was laid; for a pair that could not be laid the place of the trouble, what you can do about
  it, and [a picture](../pairs/index.md#when-a-pair-cannot-be-laid) of it beside the text (a click on it, or **Picture...**, opens it large in the browser);
- **remarks** on what the router did that you should know, each on one net, part or place: a net routed
  narrower than its class, or drawn narrower next to small pads (check that the narrow stretch carries its
  current); the traces inside a fine-pitch part necked down; a power net's balls joined from outside their
  array; a pour left to the fill; plane pads joined to their plane by a trace; vias added where a wide trace
  changes layer; ways out and dog-bones laid at a ball array; a custom rule the router does not keep to, or a
  file beside the board it could not read (check those with KiCad).

Where there is nothing to look at, the window says so.

![The notes of a small, very dense board. A USB pair could not be laid as a pair: its note says why, with a picture of the place beside it. What is only to know stands in groups of its own, ticked already.](notes-window.png)

The window stays open beside the editor while you work:

- **Show on board** (or a double click) centres the view on the note's place, pad or part and lights up its
  net. Press it again to go on to the next place: an open connection shows its two ends in turn.
- Tick a note off with its box or **Mark done**; **Next open** goes to the next note not done and shows it.
- What is only to know, a pair laid as asked or a remark, asks for nothing: it stands in groups of its own at the end,
  ticked from the start, and is not counted.
- **Check the board** ticks off every open connection whose two pads are joined on the board now, by a trace you
  laid or by a zone. It does so by itself when the window opens.
- **Hide what is done** keeps the list short; **Save as text...** writes the notes as a list.

The notes are kept beside the board as `BOARD.rubberrouter-notes.json`, with what you ticked off. The
**RubberRouter notes** button opens them again in a later session, to go on where you left off. A new routing
starts a new list: the router lays every unlocked track afresh, so what was ticked off before does not carry
over.

## When something goes wrong

- **"Save the board first"**: the router reads the project file and the custom rules beside the board, so a
  board that was never saved cannot be routed.
- **"No java found"** or **"... is Java 21"**: install Java 25 or later (on the path or in `JAVA_HOME`), or
  name one at **Override Java** in the dialog.
- **"several parts are named REF\*\*"**: a part to be placed needs a reference of its own.
- **"No Python that can load a KiCad board"**: the export runs in a Python of its own that can `import pcbnew`;
  the plugin looks beside KiCad's own program first, then on the path.
- **The router ran out of memory**: give it more in the dialog, or fewer variants at once (`--heat 2` in **More
  options**).

Each routing has a folder of its own in the system's temporary folder (`rubberrouter-…`), with the board copy,
the DSN, the session, the notes and the log (`rubberrouter.log`): everything needed to look into a problem,
or to send with a report.

!w Run KiCad's design rules check after the import, with the zones filled. The router measures its own
!w result, but KiCad's check is the one that counts.
