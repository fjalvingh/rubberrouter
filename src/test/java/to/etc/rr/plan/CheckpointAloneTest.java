package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What each connection takes alone ({@link Ripup#alone}) is worked out once, on the map as it is when
 * first asked; a run that goes on from a checkpoint has it from the checkpoint, not worked out again on
 * the map as it is then (on the mainboard that routed otherwise: 1215/1244 against 1217/1243).
 */
class CheckpointAloneTest {

  @Test
  void aCheckpointCarriesWhatEachConnectionTakesAlone(@TempDir Path tmp) {
    Context ctx = ContextTest.routed(PlanBoards.crossingBoard(6));
    Map<Integer, Double> alone = new LinkedHashMap<>(Ripup.alone(ctx));
    assertFalse(alone.isEmpty());
    // (a value no map would give, so that only the checkpoint can bring it back)
    int first = alone.keySet().iterator().next();
    ctx.alone.put(first, 1234.5);
    alone.put(first, 1234.5);
    ctx.checkpoint = new Checkpoint.Run(tmp, 1, null, true, "", "board").next(List.of("maps"));
    Checkpoint.write(ctx, new Checkpoint.Loop());

    Context again = ContextTest.routed(PlanBoards.crossingBoard(6));
    again.checkpoint = new Checkpoint.Run(null, 1, tmp, true, "", "board").next(List.of("maps"));
    assertNotNull(Checkpoint.load(again));
    assertEquals(alone, again.alone);
  }
}
