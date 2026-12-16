package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SimulationControllerTest {

    private SimulationController newController(long seed) {
        return new SimulationController(10, 10, new SimulationConfig(), seed);
    }

    @Test
    void initialIgnitionCountIsConfigurable() {
        for (int count : new int[] {1, 2, 5}) {
            SimulationController controller = newController(11);
            controller.randomizeIgnitions(count);
            assertEquals(count, controller.getIgnitionCells().size());
            Set<Cell> distinct = new HashSet<>(controller.getIgnitionCells());
            assertEquals(count, distinct.size());
            controller.start();
            assertEquals(count, controller.getStatistics().getTotalIgnitions());
            assertEquals(count, controller.getStatistics().getBurning());
        }
    }

    @Test
    void manualIgnitionRejectsDuplicatesAndFuellessCells() {
        SimulationController controller = newController(5);
        controller.paintCell(0, 0, MaterialType.WATER);
        controller.paintCell(1, 1, MaterialType.DRY_FOREST);
        assertThrows(IllegalArgumentException.class, () -> controller.addIgnition(0, 0));
        controller.addIgnition(1, 1);
        assertThrows(IllegalArgumentException.class, () -> controller.addIgnition(1, 1));
        assertThrows(IllegalArgumentException.class, () -> controller.addIgnition(-1, 4));
        assertEquals(1, controller.getIgnitionCells().size());
    }

    @Test
    void cannotStartWithoutIgnitionPoint() {
        SimulationController controller = newController(5);
        assertThrows(IllegalStateException.class, controller::start);
    }

    @Test
    void cannotRequestMoreRandomFiresThanFuelledCells() {
        SimulationController controller = newController(5);
        assertThrows(IllegalArgumentException.class, () -> controller.randomizeIgnitions(10_000));
        assertThrows(IllegalArgumentException.class, () -> controller.randomizeIgnitions(0));
    }

    @Test
    void resetRestoresInitialState() {
        SimulationController controller = newController(42);
        controller.randomizeIgnitions(3);
        int[] fuelBefore = snapshotFuel(controller.getGrid());
        controller.start();
        for (int i = 0; i < 15 && controller.step(); i++) {
            // advance a few steps
        }
        assertTrue(controller.getStatistics().getStep() > 0);
        controller.reset();

        assertEquals(SimulationController.Status.IDLE, controller.getStatus());
        assertEquals(0, controller.getStatistics().getStep());
        assertEquals(0, controller.getStatistics().getTotalIgnitions());
        assertEquals(0, controller.getStatistics().getBurning());
        assertEquals(0, controller.getStatistics().getBurnedOut());
        assertEquals(controller.getGrid().getTotalCells(), controller.getStatistics().getUnburned());
        assertEquals(3, controller.getIgnitionCells().size());
        controller.getGrid().forEachCell(cell -> {
            assertEquals(FireState.UNBURNED, cell.getState());
            assertEquals(cell.getFuelValue(), cell.getRemainingFuel(), 1e-9);
            assertEquals(0, cell.getFireDuration());
            assertEquals(-1, cell.getIgnitionTime());
        });
        int[] fuelAfter = snapshotFuel(controller.getGrid());
        assertEquals(java.util.Arrays.toString(fuelBefore), java.util.Arrays.toString(fuelAfter));
    }

    @Test
    void sameSeedAfterResetGivesSameOutcome() {
        SimulationController controller = newController(99);
        controller.randomizeIgnitions(2);
        controller.getWind().setDirectionDegrees(90);
        controller.getWind().setStrength(0.7);
        int first = runToEnd(controller);
        controller.reset();
        int second = runToEnd(controller);
        assertEquals(first, second);
    }

    @Test
    void simulationTerminatesWhenNoFurtherSpreadIsPossible() {
        SimulationController controller = new SimulationController(5, 5, new SimulationConfig(), 1);
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 5; c++) {
                controller.paintCell(r, c, MaterialType.WATER);
            }
        }
        controller.paintCell(2, 2, MaterialType.DRY_FOREST); // isolated island of fuel
        controller.addIgnition(2, 2);
        controller.start();
        int steps = 0;
        while (!controller.isFinished() && steps < 100) {
            controller.step();
            steps++;
        }
        assertTrue(controller.isFinished());
        // one fuel unit is consumed per step, so it burns for exactly its fuel value in steps
        assertEquals(MaterialType.DRY_FOREST.defaultFuel(), controller.getStatistics().getStep());
        assertEquals(1, controller.getStatistics().getBurnedOut());
        assertEquals(0, controller.getStatistics().getBurning());
        assertEquals(false, controller.step()); // nothing more to do
    }

    @Test
    void randomLandscapeAlwaysTerminatesBeforeStepCap() {
        for (long seed = 1; seed <= 20; seed++) {
            SimulationController controller = newController(seed);
            controller.randomizeIgnitions(2);
            controller.getWind().setDirectionDegrees(seed * 37 % 360);
            controller.getWind().setStrength(1.0);
            runToEnd(controller);
            assertTrue(controller.isFinished(), "seed " + seed);
            assertEquals(0, controller.getStatistics().getBurning());
            assertTrue(controller.getStatistics().getStep() < controller.getConfig().getMaxSteps());
        }
    }

    @Test
    void statisticsStayConsistent() {
        SimulationController controller = newController(7);
        controller.randomizeIgnitions(2);
        controller.start();
        while (controller.step()) {
            SimulationStatistics s = controller.getStatistics();
            assertEquals(s.getTotalCells(), s.getUnburned() + s.getBurning() + s.getBurnedOut());
            assertEquals(s.getTotalIgnitions(), s.getBurning() + s.getBurnedOut());
        }
    }

    @Test
    void setupIsLockedWhileRunning() {
        SimulationController controller = newController(3);
        controller.randomizeIgnitions(1);
        controller.start();
        assertThrows(IllegalStateException.class, () -> controller.randomizeIgnitions(2));
        assertThrows(IllegalStateException.class, () -> controller.paintCell(0, 0, MaterialType.WATER));
    }

    private static int runToEnd(SimulationController controller) {
        controller.start();
        while (controller.step()) {
            // run until finished
        }
        return controller.getStatistics().getBurnedOut() * 1000 + controller.getStatistics().getStep();
    }

    private static int[] snapshotFuel(Grid grid) {
        List<Cell> cells = grid.allCells();
        int[] fuel = new int[cells.size()];
        for (int i = 0; i < fuel.length; i++) {
            fuel[i] = cells.get(i).getFuelValue();
        }
        return fuel;
    }

    @Test
    void stopEndsTheRunKeepsTheGridAndResetClearsIt() {
        SimulationController controller = newController(4L);
        for (Cell cell : controller.getGrid().allCells()) {
            if (cell.getFuelValue() > 0) {
                controller.paintCell(cell.getRow(), cell.getColumn(), MaterialType.DRY_FOREST);
            }
        }
        controller.randomizeIgnitions(2);
        controller.start();
        controller.step();
        int burningBefore = controller.getStatistics().getBurning();
        assertTrue(burningBefore > 0);

        controller.stop();
        assertEquals(SimulationController.Status.FINISHED, controller.getStatus());
        assertTrue(controller.isStoppedByUser());
        assertEquals(burningBefore, controller.getStatistics().getBurning()); // state kept for inspection
        assertTrue(!controller.step()); // cannot continue after Stop
        controller.resume();
        assertEquals(SimulationController.Status.FINISHED, controller.getStatus());

        controller.reset();
        assertEquals(SimulationController.Status.IDLE, controller.getStatus());
        assertTrue(!controller.isStoppedByUser());
        assertEquals(0, controller.getStatistics().getBurning());
    }
}
