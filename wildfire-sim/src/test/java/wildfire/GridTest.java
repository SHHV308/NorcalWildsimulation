package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class GridTest {

    @Test
    void supportsAnyRowsByColumnsShape() {
        int[][] shapes = {{3, 3}, {5, 40}, {40, 5}, {25, 60}, {Grid.MAX_DIMENSION, Grid.MAX_DIMENSION}};
        for (int[] shape : shapes) {
            Grid grid = new Grid(shape[0], shape[1], MaterialType.SHRUBS);
            assertEquals(shape[0], grid.getRows());
            assertEquals(shape[1], grid.getColumns());
            assertEquals(shape[0] * shape[1], grid.getTotalCells());
            Cell corner = grid.getCell(shape[0] - 1, shape[1] - 1);
            assertEquals(shape[0] - 1, corner.getRow());
            assertEquals(shape[1] - 1, corner.getColumn());
        }
    }

    @Test
    void rejectsDimensionsOutsideTheAllowedRange() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(Grid.MIN_DIMENSION - 1, 10, MaterialType.SHRUBS));
        assertThrows(IllegalArgumentException.class, () -> new Grid(10, Grid.MAX_DIMENSION + 1, MaterialType.SHRUBS));
    }

    @Test
    void nonSquareGridRunsToCompletion() {
        SimulationController controller = new SimulationController(12, 45, new SimulationConfig(), 3L);
        controller.randomizeIgnitions(3);
        controller.start();
        while (controller.step()) {
            // run until no cell is burning
        }
        assertTrue(controller.isFinished());
        assertEquals(0, controller.getStatistics().getBurning());
    }

    @Test
    void resizeKeepsOverlappingLayoutAndFirePoints() {
        SimulationController controller = new SimulationController(10, 10, new SimulationConfig(), 5L);
        Grid before = controller.getGrid();
        before.paint(2, 3, MaterialType.WATER);
        before.paint(8, 8, MaterialType.DRY_FOREST);
        before.paint(1, 1, MaterialType.SHRUBS);
        controller.addIgnition(1, 1);   // still inside after resize
        controller.addIgnition(8, 8);   // cut off when shrinking to 6 rows

        assertTrue(controller.resizeGrid(6, 25, true));
        Grid after = controller.getGrid();
        assertEquals(6, after.getRows());
        assertEquals(25, after.getColumns());
        assertEquals(MaterialType.WATER, after.getCell(2, 3).getMaterialType());
        assertEquals(before.getCell(5, 9).getFuelValue(), after.getCell(5, 9).getFuelValue());
        assertEquals(1, controller.getIgnitionCells().size());
        assertTrue(controller.getIgnitionCells().get(0) == after.getCell(1, 1));
        assertEquals(150, controller.getStatistics().getTotalCells());
    }

    @Test
    void resizeToSameSizeIsANoOpAndIsBlockedWhileRunning() {
        SimulationController controller = new SimulationController(8, 8, new SimulationConfig(), 9L);
        Grid original = controller.getGrid();
        assertFalse(controller.resizeGrid(8, 8, true));
        assertTrue(original == controller.getGrid());
        controller.randomizeIgnitions(1);
        controller.start();
        assertThrows(IllegalStateException.class, () -> controller.resizeGrid(12, 12, true));
    }

    @Test
    void neighboursStayInsideNonSquareGrid() {
        Grid grid = new Grid(4, 30, MaterialType.SHRUBS);
        grid.assignRandomFuel(new Random(1));
        NeighborManager neighbors = new NeighborManager(grid, true);
        assertEquals(3, neighbors.neighborsOf(grid.getCell(0, 29)).size());
        assertEquals(5, neighbors.neighborsOf(grid.getCell(3, 15)).size());
        assertEquals(8, neighbors.neighborsOf(grid.getCell(2, 15)).size());
    }
}
