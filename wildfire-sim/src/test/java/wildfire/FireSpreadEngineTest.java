package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FireSpreadEngineTest {

    private SimulationConfig config;
    private Grid grid;
    private FireSpreadEngine engine;

    @BeforeEach
    void setUp() {
        config = new SimulationConfig();
        grid = new Grid(5, 5, MaterialType.SHRUBS);
        engine = new FireSpreadEngine(grid, config);
    }

    private Cell target() {
        return grid.getCell(2, 2);
    }

    private void burnAt(int row, int col) {
        Cell c = grid.getCell(row, col);
        c.ignite(0, 1.0);
    }

    @Test
    void zeroFuelTargetHasZeroProbability() {
        grid.paint(2, 2, MaterialType.WATER);
        burnAt(2, 1);
        assertEquals(0.0, engine.calculateIgnitionProbability(target(), new Wind(90, 1.0)));
    }

    @Test
    void multipleBurningNeighborsIncreaseInfluence() {
        Wind calm = Wind.calm();
        burnAt(2, 1);
        double one = engine.calculateIgnitionProbability(target(), calm);
        burnAt(1, 2);
        double two = engine.calculateIgnitionProbability(target(), calm);
        burnAt(3, 2);
        double three = engine.calculateIgnitionProbability(target(), calm);
        assertTrue(one > 0);
        assertTrue(two > one);
        assertTrue(three > two);
    }

    @Test
    void strongerNeighborIntensityIncreasesProbability() {
        grid.getCell(2, 1).ignite(0, 0.4);
        double weak = engine.calculateIgnitionProbability(target(), Wind.calm());
        grid.resetFire();
        grid.getCell(2, 1).ignite(0, 1.0);
        double strong = engine.calculateIgnitionProbability(target(), Wind.calm());
        assertTrue(strong > weak);
    }

    @Test
    void higherFuelTargetIsMoreLikelyToIgnite() {
        burnAt(2, 1);
        grid.paint(2, 2, MaterialType.SPARSE_GRASS, 1);
        double low = engine.calculateIgnitionProbability(target(), Wind.calm());
        grid.paint(2, 2, MaterialType.DRY_FOREST, 10);
        double high = engine.calculateIgnitionProbability(target(), Wind.calm());
        assertTrue(high > low);
    }

    @Test
    void favorableWindBeatsOpposingWindAndCrosswindIsBetween() {
        burnAt(2, 1); // fire is west of the target, so wind toward the east (90) is favourable
        double favorable = engine.calculateIgnitionProbability(target(), new Wind(90, 0.6));
        double crosswind = engine.calculateIgnitionProbability(target(), new Wind(0, 0.6));
        double opposing = engine.calculateIgnitionProbability(target(), new Wind(270, 0.6));
        double calm = engine.calculateIgnitionProbability(target(), Wind.calm());
        assertTrue(favorable > crosswind, "favorable > crosswind");
        assertTrue(crosswind > opposing, "crosswind > opposing");
        assertEquals(calm, crosswind, 1e-9);
        assertTrue(favorable > opposing);
    }

    @Test
    void windAloneNeverIgnitesWithoutBurningNeighbors() {
        Random random = new Random(1);
        Wind gale = new Wind(90, 1.0);
        assertEquals(0.0, engine.calculateIgnitionProbability(target(), gale));
        for (int i = 0; i < 200; i++) {
            FireSpreadEngine.StepResult result = engine.step(gale, i + 1, random);
            assertEquals(0, result.getNewIgnitions());
        }
        grid.forEachCell(c -> assertEquals(FireState.UNBURNED, c.getState()));
    }

    @Test
    void probabilityAlwaysWithinZeroAndOne() {
        // saturate: every neighbour burning at full intensity, strongest favourable wind
        grid.forEachCell(c -> {
            if (c != target()) {
                c.setFuel(MaterialType.DRY_FOREST, 10);
                c.ignite(0, 1.0);
            }
        });
        config.setSpreadCoefficient(50.0);
        grid.paint(2, 2, MaterialType.DRY_FOREST, 10);
        for (int dir = 0; dir < 360; dir += 15) {
            for (double s = 0; s <= 1.0; s += 0.25) {
                double p = engine.calculateIgnitionProbability(target(), new Wind(dir, s));
                assertTrue(p >= 0.0 && p <= 1.0, "p=" + p);
            }
        }
        double none = engine.calculateIgnitionProbability(grid.getCell(0, 0), Wind.calm());
        assertEquals(0.0, none); // burning cell itself cannot ignite
    }

    @Test
    void burnedOutCellHasZeroProbabilityEvenNextToFire() {
        Cell neighbor = grid.getCell(2, 1);
        neighbor.ignite(0, 1.0);
        Cell victim = target();
        victim.ignite(0, 1.0);
        for (int i = 0; i < 10; i++) {
            victim.burn(1.0);
        }
        assertEquals(FireState.BURNED_OUT, victim.getState());
        assertEquals(0.0, engine.calculateIgnitionProbability(victim, Wind.calm()));
    }

    @Test
    void stepAppliesIgnitionsFromStartOfStepStateOnly() {
        // 1x-wide corridor effect: with a fire at the left edge of a long strip, one step can
        // only ignite cells adjacent to it, never two cells away (no processing-order cascade).
        Grid strip = new Grid(3, 10, MaterialType.DRY_FOREST);
        SimulationConfig cfg = new SimulationConfig();
        cfg.setSpreadCoefficient(100.0);
        cfg.setMinFuelFactor(1.0); // probability is exactly 1 for adjacent cells
        FireSpreadEngine strongEngine = new FireSpreadEngine(strip, cfg);
        strip.getCell(1, 0).ignite(0, 1.0);
        strongEngine.step(Wind.calm(), 1, new Random(3));
        for (int r = 0; r < 3; r++) {
            for (int c = 2; c < 10; c++) {
                assertEquals(FireState.UNBURNED, strip.getCell(r, c).getState(), "cell " + r + "," + c);
            }
        }
        assertEquals(FireState.BURNING, strip.getCell(1, 1).getState());
    }

    @Test
    void newlyIgnitedCellDoesNotBurnInTheSameStep() {
        SimulationConfig cfg = new SimulationConfig();
        cfg.setSpreadCoefficient(100.0);
        cfg.setMinFuelFactor(1.0); // probability becomes exactly 1 for adjacent cells
        Grid g = new Grid(3, 3, MaterialType.DRY_FOREST);
        FireSpreadEngine e = new FireSpreadEngine(g, cfg);
        g.getCell(1, 1).ignite(0, 1.0);
        e.step(Wind.calm(), 1, new Random(1));
        Cell next = g.getCell(1, 2);
        assertEquals(FireState.BURNING, next.getState());
        assertEquals((double) next.getFuelValue(), next.getRemainingFuel());
        assertEquals(0, next.getFireDuration());
        assertFalse(g.getCell(1, 1).getRemainingFuel() >= 10.0);
    }

    @Test
    void breakdownMatchesFormulaTermByTerm() {
        Wind wind = new Wind(90, 0.5); // toward east
        burnAt(2, 1); // west of target: signal travels east, with the wind
        burnAt(1, 1); // north-west: diagonal signal travelling south-east
        IgnitionBreakdown b = engine.explainIgnition(target(), wind);
        assertEquals(2, b.getSignals().size());
        double product = 1.0;
        for (IgnitionBreakdown.Signal s : b.getSignals()) {
            double expected = Math.min(1.0, config.getSpreadCoefficient() * s.getSourceIntensity()
                    * s.getDistanceWeight() * s.getWindMultiplier());
            assertEquals(expected, s.getContribution(), 1e-12);
            product *= 1.0 - s.getContribution();
        }
        assertEquals(1.0 - product, b.getFireInfluence(), 1e-12);
        assertEquals(b.getFireInfluence() * b.getFuelFactor(), b.getProbability(), 1e-12);
        assertEquals(engine.calculateIgnitionProbability(target(), wind), b.getProbability(), 0.0);
        assertEquals("E", b.getSignals().get(0).getDirectionName());
        assertEquals("SE", b.getSignals().get(1).getDirectionName());
    }

    @Test
    void stepTraceRecordsEveryTestAndWhoPassedTheFireOn() {
        Wind wind = new Wind(45, 0.7);
        burnAt(2, 2);
        Random random = new Random(7);
        for (int step = 1; step <= 4; step++) {
            engine.step(wind, step, random);
            StepTrace trace = engine.getLastTrace();
            assertEquals(step, trace.getStep());
            for (StepTrace.Evaluation e : trace.getEvaluations()) {
                assertTrue(e.getProbability() > 0.0);
                assertEquals(e.getRoll() < e.getProbability(), e.isIgnited());
                if (e.isIgnited()) {
                    Cell source = e.getTarget().getIgnitedBy();
                    assertEquals(e.getBreakdown().getStrongestSignal().getSource(), source);
                    assertTrue(Math.abs(source.getRow() - e.getTarget().getRow()) <= 1
                            && Math.abs(source.getColumn() - e.getTarget().getColumn()) <= 1);
                }
            }
        }
    }
}
