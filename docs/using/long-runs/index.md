---
menu:
  sort: 70
---
# Large boards: time, memory and checkpoints

A small board routes in seconds. A large one, with a big BGA, a thousand connections and four layers, takes an
hour or more and several GB of memory. This page says where that time and memory go, how to spend them, and how
to stop a long run and go on with it later.

[TOC hierarchy]

## Variants, raced

The router does not route a board once. Each pass is routed in **several variants at once**, each with another
search weighting, another growth of the price of congestion and its own random picks, and the best is kept:
the one with the fewest connections open, then the fewest broken rules, then the fewest vias, then the least
copper. On a hard board the variants end far apart, so racing them is worth
much more than routing one variant longer.

| Option | What it does |
|---|---|
| `--portfolio N` | how many variants are raced per pass (default 8; 1 = one variant) |
| `--heat N` | how many variants route at once (default 4). Each holds a routing of the whole board, so a larger heat is faster on a machine with cores to spare and takes that much more memory |
| `--workers N` | threads (default: all cores). Never more variants run at once than there are workers: `--workers 4 --heat 8` runs a heat's eight four at a time |
| `--fast` | quicker and less thorough: at most 2 variants raced (unless `--portfolio` says otherwise), a plainer repair. More connections may stay open |
| `--seed N` | the seed of the router's random picks; each variant takes the seed plus its number |

**The routing is the same with any number of workers**: fewer only take longer. The router is deterministic,
with no cut-offs that depend on time: the same board, settings and seed give the same session, byte for byte,
on any machine. A different seed gives a different routing, sometimes a better one: on a hard board, try two or
three.

!i A board the first heat connects completely ends there. On such a board a larger heat lets more variants
!i compete before that happens, and the result can differ.

## Memory

On a large board each variant routing at once takes about **2 GB of heap**. The four-layer mainboard (3400 pads,
1243 connections) routes with `--heat 4` under `-Xmx8g` in about 3 h 45 min, or with `--workers 8 --heat 8`
under `-Xmx16g` in about half that. Set the heap with `RR_OPTS=-Xmx16g` for the start script, `-Xmx16g` for
`java -jar`, or **Memory** in the plugin.

When the memory runs out the run ends with the error. Give it more, or route fewer variants at once (`--heat 2`).

!w A raced variant that fails inside the router is left out of the race: the others go on and the best of them is
!w kept. The output then has a line starting `WARNING: variant 3 of 8 failed and is left out:` with what it
!w failed on. The routing is as good as the other variants made it, but such a line is a fault of the router:
!w please report it with the board.

<a id="checkpoints"></a>
## A long run stopped and gone on

The machine is needed, the power goes, the memory runs out: with `--checkpoints DIR` a long run can be picked up
where it stood. Each raced variant writes where it stands to a file of its own in DIR, every `--checkpoint-every
N` rounds of the negotiation (default 10), at the start of each round of the repair after the drawing, and after
the last. Each checkpoint replaces that variant's last. When the run stops, the same command with `--go-on`
added goes on from them:

```
rr board.dsn -o board.ses --checkpoints board.ck
rr board.dsn -o board.ses --checkpoints board.ck --go-on
```

The run that goes on does again what comes before the first round (reading the board, the dog-bones, building the
maps: minutes, not hours). Then each variant with a checkpoint takes it up and goes on from that round; one
without starts from the beginning. **The result is the one the run that was not stopped would have given**, byte
for byte.

A board with differential pairs has its pairs laid alone first, in several small routings of their own (on a large
board ten minutes and more). When they are laid the run writes them to DIR once, as `pairs.ckpt`: the copper kept
and what became of each pair. A run that goes on takes that up and lays no pairs again.

!i The checkpoint is refused, with a message, if anything that decides the routing differs: the program (the
!i jar), the board's file and its KiCad project, the options (except `-o`, `--workers` and the checkpoints' own),
!i and every `-Dwe.*` switch. `--workers` may differ, since the routing is the same with any number: stop a run
!i on a busy machine and go on with it on a bigger one.

!w What comes after the repair (dropping what still breaks a rule, the last settle, the plane stubs) writes no
!w checkpoint of its own: a run stopped there goes on from after the repair. A run that goes on from an earlier
!w routing (the window's **Improve**) writes none either.

A checkpoint is as large as what the variant holds: on a large board some hundreds of MB to a few GB each.
Writing it takes next to no memory beyond the routing itself.

### Trying a change from where a run stood

`--go-on-from DIR` takes up **another run's** checkpoints on purpose, with this run's settings or another version
of the program. A change to the negotiation can then be tried from round 30 of a run instead of from the start.
Only the board must be the same (and the maps the run builds from it). The routing so far, the price of
congestion reached and what the negotiation carries from round to round come from the checkpoint; the settings
and the rest of the costs are this run's. What differs is said in the variant's stages and on the error stream.
The run's own checkpoints go to `--checkpoints`, if given; DIR is only read:

```
RR_OPTS=-Dwe.some.switch=true rr board.dsn -o try.ses --go-on-from board.ck --checkpoints try.ck
```

!w A result gone on from another run's checkpoints is that run's routing up to the checkpoint and this run's
!w after: it is not the routing this run would give from the start. Compare it with a run gone on from the same
!w checkpoints with its own settings, not with a run from the start.

<a id="keep-repair"></a>
With `--checkpoint-keep-repair` a run also **keeps each variant's checkpoint from where its repairs begin**: the
routing as first drawn, before the first round of the repair. They go to `DIR/at-repair`, one a variant, with
`pairs.ckpt` beside them, and are not replaced by the later ones. A change to the repair or to what follows it is
then tried from there, every variant from the very state the other run had, and without the negotiation before
it, which on a large board is half the run:

```
rr board.dsn -o board.ses --checkpoints board.ck --checkpoint-keep-repair
RR_OPTS=-Dwe.some.switch=true rr board.dsn -o try.ses --go-on-from board.ck/at-repair
```

The same command as the first with `--go-on-from board.ck/at-repair` and no change gives the first run's result,
byte for byte: the reference a trial is read against.

<a id="keep-settle"></a>
With `--checkpoint-keep-settle` a run **keeps each variant's state one stage earlier, as its negotiation left it**:
before the settling, the drawing and the repairs. They go to `DIR/at-settle`, one a variant, with `pairs.ckpt`
beside them. A change to the settling or the drawing is tried from there in the same way
(`--go-on-from board.ck/at-settle`), every variant from the very negotiation the other run had. The two options
go together: one run can keep both.

!i These are not the run's own checkpoints: a stopped run goes on (`--go-on`) from `DIR` itself, never from
!i `DIR/at-settle`.

<a id="pairs-from"></a>
### The pairs of another run, the rest from the start

`--pairs-from DIR` takes only the pairs as another run laid them, from that run's `pairs.ckpt` in DIR, and routes
everything else from the start with this run's settings and program. It is for comparing settings that leave the
pairs as they were: each run of the comparison would lay the same pairs again, and now only the first does.

```
rr board.dsn -o base.ses --checkpoints base.ck
RR_OPTS=-Dwe.some.switch=true rr board.dsn -o try.ses --pairs-from base.ck
```

**With the same settings the result is the one of the run that laid the pairs itself**, byte for byte. Only the
board must be the same; what else differs (the program, a switch, the seed) is said on the error stream, and the
report says that the pairs were taken from a checkpoint. `--checkpoints` and `--go-on` can be given beside it: the
run then writes its own checkpoints and goes on from them, with the pairs from DIR each time.

!w The router cannot know whether a changed setting would have laid the pairs otherwise: with `--pairs-from` they
!w are the other run's whatever the settings. Use it for a change to what comes after the pairs. A change to the
!w pairs themselves, or another seed, needs a run that lays them.
