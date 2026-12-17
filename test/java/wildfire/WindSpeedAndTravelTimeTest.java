package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class WindSpeedAndTravelTimeTest {

    @Test
    void beaufortForceMatchesPublishedMphRanges() {
        assertEquals(BeaufortScale.CALM, BeaufortScale.of(0));
        assertEquals(BeaufortScale.CALM, BeaufortScale.of(0.9));
        assertEquals(BeaufortScale.LIGHT_AIR, BeaufortScale.of(1));
        assertEquals(BeaufortScale.LIGHT_AIR, BeaufortScale.of(3));
        assertEquals(BeaufortScale.LIGHT_BREEZE, BeaufortScale.of(4));
        assertEquals(BeaufortScale.GENTLE_BREEZE, BeaufortScale.of(12));
        assertEquals(BeaufortScale.MODERATE_BREEZE, BeaufortScale.of(13));
        assertEquals(BeaufortScale.MODERATE_BREEZE, BeaufortScale.of(18));
        assertEquals(BeaufortScale.FRESH_BREEZE, BeaufortScale.of(24));
        assertEquals(BeaufortScale.STRONG_BREEZE, BeaufortScale.of(31));
        assertEquals(BeaufortScale.NEAR_GALE, BeaufortScale.of(38));
        assertEquals(BeaufortScale.GALE, BeaufortScale.of(46));
        assertEquals(BeaufortScale.STRONG_GALE, BeaufortScale.of(54));
        assertEquals(BeaufortScale.STORM, BeaufortScale.of(63));
        assertEquals(BeaufortScale.VIOLENT_STORM, BeaufortScale.of(72));
        assertEquals(BeaufortScale.HURRICANE, BeaufortScale.of(73));
        assertEquals(12, BeaufortScale.of(120).getForce());
    }

    @Test
    void windSpeedInMphSetsModelStrength() {
        Wind wind = Wind.ofMph(90, 0);
        assertEquals(0.0, wind.getStrength());
        wind.setSpeedMph(40);
        assertEquals(0.5, wind.getStrength(), 1e-12);
        assertEquals(BeaufortScale.GALE, wind.getBeaufort());
        wind.setSpeedMph(80);
        assertEquals(1.0, wind.getStrength());
        assertEquals(80.0, wind.getSpeedMph());
        wind.setStrength(0.25);
        assertEquals(0.25 * Wind.MAX_SPEED_MPH, wind.getSpeedMph(), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> wind.setSpeedMph(-1));
        assertThrows(IllegalArgumentException.class, () -> wind.setSpeedMph(81));
    }

    @Test
    void travelTimeIsTargetIgnitionMinusSourceIgnition() {
        SimulationConfig config = new SimulationConfig();
        Grid grid = new Grid(5, 5, MaterialType.DRY_FOREST);
        FireSpreadEngine engine = new FireSpreadEngine(grid, config);
        grid.getCell(2, 2).ignite(0, 1.0);
        Random random = new Random(11);
        Wind wind = Wind.ofMph(90, 25);
        for (int step = 1; step <= 6; step++) {
            engine.step(wind, step, random);
        }
        int spread = 0;
        for (Cell cell : grid.allCells()) {
            if (cell.getIgnitedBy() != null) {
                spread++;
                assertEquals(cell.getIgnitionTime() - cell.getIgnitedBy().getIgnitionTime(), cell.getTravelSteps());
                assertTrue(cell.getTravelSteps() >= 1, "fire needs at least one step to cross a cell boundary");
                assertTrue(cell.getIgnitionWindAlignment() >= -1.0 && cell.getIgnitionWindAlignment() <= 1.0);
            }
        }
        assertTrue(spread > 0);
        assertEquals(-1, grid.getCell(2, 2).getTravelSteps()); // start fire
    }

    @Test
    void timingReportGroupsMovesByVegetationAndWind() {
        SimulationController controller = new SimulationController(10, 10, new SimulationConfig(), 21L);
        controller.getWind().setSpeedMph(30);
        controller.randomizeIgnitions(2);
        controller.start();
        while (controller.step()) {
            // run to the end
        }
        SpreadTimingReport report = SpreadTimingReport.of(controller.getGrid(), false);
        int byMaterial = 0;
        for (MaterialType type : MaterialType.values()) {
            byMaterial += report.forMaterial(type).getCount();
        }
        int byWind = 0;
        for (SpreadTimingReport.WindRelation r : SpreadTimingReport.WindRelation.values()) {
            byWind += report.forWind(r).getCount();
        }
        assertEquals(report.getOverall().getCount(), byMaterial);
        assertEquals(report.getOverall().getCount(), byWind);
        assertEquals(0, report.forMaterial(MaterialType.WATER).getCount());
        assertTrue(report.format(controller.getConfig(), controller.getWind()).contains("mph"));
    }

    @Test
    void stepsAreFormattedAsSimulatedTime() {
        SimulationConfig config = new SimulationConfig();
        assertEquals("3 min", config.formatSteps(3));
        assertEquals("2.5 min", config.formatSteps(2.5));
        assertEquals("1 h 15 min", config.formatSteps(75));
    }
}
