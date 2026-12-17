package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CellTest {

    @Test
    void waterCellWithZeroFuelCannotIgnite() {
        Cell water = new Cell(0, 0, MaterialType.WATER, 0);
        assertFalse(water.canIgnite());
        assertThrows(IllegalStateException.class, () -> water.ignite(1, 0.5));
        assertEquals(FireState.UNBURNED, water.getState());
    }

    @Test
    void cellWithNoRemainingFuelCannotIgnite() {
        Cell cell = new Cell(0, 0, MaterialType.SHRUBS, 5);
        cell.ignite(1, 0.8);
        for (int i = 0; i < 5; i++) {
            cell.burn(1.0);
        }
        assertEquals(0.0, cell.getRemainingFuel());
        assertFalse(cell.canIgnite());
    }

    @Test
    void burningCellConsumesFuelAndTracksDuration() {
        Cell cell = new Cell(0, 0, MaterialType.DRY_FOREST, 10);
        cell.ignite(3, 1.0);
        assertEquals(3, cell.getIgnitionTime());
        cell.burn(1.0);
        cell.burn(1.0);
        assertEquals(8.0, cell.getRemainingFuel(), 1e-9);
        assertEquals(2, cell.getFireDuration());
        assertEquals(FireState.BURNING, cell.getState());
        assertEquals(0.8, cell.getFireIntensity(), 1e-9); // peak 1.0 * 8/10
    }

    @Test
    void cellStopsBurningWhenFuelIsExhausted() {
        Cell cell = new Cell(0, 0, MaterialType.SPARSE_GRASS, 2);
        cell.ignite(1, 0.6);
        cell.burn(1.0);
        assertEquals(FireState.BURNING, cell.getState());
        cell.burn(1.0);
        assertEquals(FireState.BURNED_OUT, cell.getState());
        assertEquals(0.0, cell.getFireIntensity());
    }

    @Test
    void burnedOutCellCannotIgniteAgain() {
        Cell cell = new Cell(0, 0, MaterialType.SPARSE_GRASS, 1);
        cell.ignite(1, 0.6);
        cell.burn(1.0);
        assertEquals(FireState.BURNED_OUT, cell.getState());
        assertFalse(cell.canIgnite());
        assertThrows(IllegalStateException.class, () -> cell.ignite(2, 0.6));
    }

    @Test
    void burnDoesNothingUnlessBurning() {
        Cell cell = new Cell(0, 0, MaterialType.SHRUBS, 5);
        cell.burn(1.0);
        assertEquals(5.0, cell.getRemainingFuel());
        assertTrue(cell.canIgnite());
    }
}
