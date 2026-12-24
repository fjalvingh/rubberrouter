package to.etc.rr.place;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.BadInput;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.Part;

/**
 * Which parts of a board stay where they are, and which are to be placed (the user, 2026-12-24): a
 * locked part stays, always; one named to be moved is placed; one that touches the board stays (a
 * connector may stand over the edge); one wholly outside it is placed.
 *
 * <p>A part without pads (a logo) is never placed: nothing says where it should go.
 */
public final class InitialSet {
  /** Why a part stays or is placed. */
  public enum Why {
    LOCKED(false),
    ON_BOARD(false),
    NO_PADS(false),
    /** To be placed by the rule, but not among those asked for. */
    LEFT(false),
    NAMED(true),
    OUTSIDE(true);

    /** The part is to be placed. */
    public final boolean place;

    Why(boolean place) {
      this.place = place;
    }
  }

  public record Entry(Part part, Why why) {}

  /** Every part, in the file's order. */
  public final List<Entry> entries = new ArrayList<>();

  /** Named to be moved, but locked: they stay. */
  public final List<Part> namedLocked = new ArrayList<>();

  /** On the board and staying, not locked, and partly past its edge: meant so, or not quite put aside. */
  public final List<Part> overEdge = new ArrayList<>();

  private InitialSet() {}

  /**
   * The set of {@code board}; {@code move} names parts to place although they are on the board, by
   * reference, {@code *} standing for any characters.
   */
  public static InitialSet of(KicadParts board, List<String> move) {
    return of(board, move, List.of());
  }

  /** As {@link #of(KicadParts, List)}; of the parts to place only those {@code only} names (empty: all). */
  public static InitialSet of(KicadParts board, List<String> move, List<String> only) {
    InitialSet out = new InitialSet();
    List<Pattern> named = patterns(board, move);
    List<Pattern> wanted = patterns(board, only);
    for (Part part : board.parts) {
      boolean asked = named.stream().anyMatch(p -> p.matcher(part.reference()).matches());
      Geometry body = part.body();
      Why why;
      if (part.locked()) {
        why = Why.LOCKED;
        if (asked) {
          out.namedLocked.add(part);
        }
      } else if (part.pads() == 0) {
        why = Why.NO_PADS;
      } else if (asked) {
        why = Why.NAMED;
      } else if (body.intersects(board.outline)) {
        why = Why.ON_BOARD;
        if (!board.outline.covers(body)) {
          out.overEdge.add(part);
        }
      } else {
        why = Why.OUTSIDE;
      }
      if (why.place && !only.isEmpty() && wanted.stream().noneMatch(p -> p.matcher(part.reference()).matches())) {
        why = body.intersects(board.outline) ? Why.ON_BOARD : Why.LEFT;
      }
      out.entries.add(new Entry(part, why));
    }
    out.checkNames();
    return out;
  }

  private static List<Pattern> patterns(KicadParts board, List<String> names) {
    List<Pattern> out = new ArrayList<>();
    for (String m : names) {
      Pattern p = Pattern.compile(Pattern.quote(m).replace("*", "\\E.*\\Q"));
      if (board.parts.stream().noneMatch(x -> p.matcher(x.reference()).matches())) {
        throw new BadInput("no part of the board is named " + m);
      }
      out.add(p);
    }
    return out;
  }

  /** The session file names a part by its reference: each one to place needs its own. */
  private void checkNames() {
    Set<String> seen = new LinkedHashSet<>();
    Set<String> twice = new LinkedHashSet<>();
    for (Entry e : entries) {
      if (!seen.add(e.part.reference())) {
        twice.add(e.part.reference());
      }
    }
    for (Entry e : entries) {
      String ref = e.part.reference();
      if (e.why.place && ref.isEmpty()) {
        throw new BadInput("a part to place (" + e.part.footprint() + ") has no reference");
      }
      if (e.why.place && twice.contains(ref)) {
        throw new BadInput("several parts are named " + ref + ", and one of them is to be placed: give each its own reference");
      }
    }
  }

  public List<Part> of(Why why) {
    return entries.stream().filter(e -> e.why == why).map(Entry::part).toList();
  }

  public List<Part> toPlace() {
    return entries.stream().filter(e -> e.why.place).map(Entry::part).toList();
  }
}
