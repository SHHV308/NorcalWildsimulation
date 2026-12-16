package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExperimentRunnerTest {

    private ExperimentRunner runner() {
        return new ExperimentRunner(10, 10, new SimulationConfig(), 1000L);
    }

    @Test
    void sweepProducesOneRowPerFireCountWithValidPercentages() {
        List<ExperimentRunner.Row> rows = runner().sweepInitialFires(4, 30, Wind.calm());
        assertEquals(4, rows.size());
        for (ExperimentRunner.Row row : rows) {
            assertEquals(30, row.getRuns());
            assertTrue(row.getMinPercentOfBurnable() >= 0.0);
            assertTrue(row.getMaxPercentOfBurnable() <= 100.0);
            assertTrue(row.getAveragePercentOfBurnable() >= row.getMinPercentOfBurnable());
            assertTrue(row.getAveragePercentOfBurnable() <= row.getMaxPercentOfBurnable());
        }
    }

    @Test
    void moreInitialFiresBurnMoreOnAverage() {
        List<ExperimentRunner.Row> rows = runner().sweepInitialFires(5, 100, Wind.calm());
        assertTrue(rows.get(4).getAveragePercentOfBurnable() > rows.get(0).getAveragePercentOfBurnable());
    }

    @Test
    void sameSeedGivesIdenticalResults() {
        double a = runner().sweepInitialFires(2, 20, new Wind(90, 0.5)).get(1).getAveragePercentOfBurnable();
        double b = runner().sweepInitialFires(2, 20, new Wind(90, 0.5)).get(1).getAveragePercentOfBurnable();
        assertEquals(a, b);
    }

    @Test
    void windSweepCoversFiveSpeeds() {
        assertEquals(5, runner().sweepWindSpeed(1, 10, 90).size());
    }
}
