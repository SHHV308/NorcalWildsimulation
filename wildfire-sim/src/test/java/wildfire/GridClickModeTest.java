package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GridClickModeTest {

    private static SimulationController controller() {
        SimulationController c = new SimulationController(6, 6, new SimulationConfig(), 1L);
        for (Cell cell : c.getGrid().allCells()) {
            c.paintCell(cell.getRow(), cell.getColumn(), MaterialType.SHRUBS); // known, burnable layout
        }
        return c;
    }

    @Test
    void defaultIsManualIgnitionWithToggleAction() {
        GridClickMode mode = new GridClickMode();
        assertFalse(mode.isManualFuel());
        assertTrue(mode.isManualIgnition());
        assertEquals(GridClickMode.Action.TOGGLE_IGNITION, mode.getAction());
    }

    @Test
    void paintingChangesOnlyMaterialAndNeverTogglesIgnition() {
        SimulationController c = controller();
        c.addIgnition(1, 1);
        GridClickMode mode = new GridClickMode();
        mode.setManualFuel(true);
        assertEquals(GridClickMode.Action.PAINT_MATERIAL, mode.getAction());

        mode.apply(c, 2, 2, MaterialType.DRY_FOREST); // not an ignition point
        assertEquals(MaterialType.DRY_FOREST, c.getGrid().getCell(2, 2).getMaterialType());
        assertEquals(MaterialType.DRY_FOREST.defaultFuel(), c.getGrid().getCell(2, 2).getFuelValue());
        assertEquals(1, c.getIgnitionCells().size()); // no ignition added

        mode.apply(c, 1, 1, MaterialType.DENSE_GRASS); // repaint the ignition cell with burnable fuel
        assertEquals(MaterialType.DENSE_GRASS, c.getGrid().getCell(1, 1).getMaterialType());
        assertEquals(1, c.getIgnitionCells().size()); // ignition point kept, not toggled off
    }

    @Test
    void paintingWaterOnAnIgnitionPointRemovesItBecauseWaterCannotBurn() {
        SimulationController c = controller();
        c.addIgnition(3, 3);
        GridClickMode mode = new GridClickMode();
        mode.setManualFuel(true);
        String message = mode.apply(c, 3, 3, MaterialType.WATER);
        assertEquals(0, c.getIgnitionCells().size());
        assertTrue(message.contains("removed"));
    }

    @Test
    void togglingAddsAndRemovesIgnitionWithoutChangingMaterial() {
        SimulationController c = controller();
        GridClickMode mode = new GridClickMode();
        mode.apply(c, 4, 2, MaterialType.WATER); // material argument must be ignored in toggle mode
        assertEquals(1, c.getIgnitionCells().size());
        assertEquals(MaterialType.SHRUBS, c.getGrid().getCell(4, 2).getMaterialType());
        mode.apply(c, 4, 2, MaterialType.WATER);
        assertEquals(0, c.getIgnitionCells().size());
        assertEquals(MaterialType.SHRUBS, c.getGrid().getCell(4, 2).getMaterialType());
    }

    @Test
    void waterCellCannotBecomeAnIgnitionPoint() {
        SimulationController c = controller();
        c.paintCell(0, 0, MaterialType.WATER);
        GridClickMode mode = new GridClickMode();
        assertThrows(IllegalArgumentException.class, () -> mode.apply(c, 0, 0, MaterialType.SHRUBS));
        assertEquals(0, c.getIgnitionCells().size());
    }

    @Test
    void switchingManualModesSwitchesTheSingleActiveAction() {
        GridClickMode mode = new GridClickMode();
        mode.setManualFuel(true);
        assertEquals(GridClickMode.Action.PAINT_MATERIAL, mode.getAction());
        mode.select(GridClickMode.Action.TOGGLE_IGNITION);
        assertEquals(GridClickMode.Action.TOGGLE_IGNITION, mode.getAction());
        mode.setManualIgnition(false); // Random placement: toggling no longer allowed
        assertEquals(GridClickMode.Action.PAINT_MATERIAL, mode.getAction());
        mode.setManualFuel(false); // Random fuel too: nothing left to do with a click
        assertEquals(GridClickMode.Action.NONE, mode.getAction());
        mode.setManualIgnition(true);
        assertEquals(GridClickMode.Action.TOGGLE_IGNITION, mode.getAction());
    }

    @Test
    void cannotSelectAnActionWhoseManualModeIsOff() {
        GridClickMode mode = new GridClickMode(); // random fuel
        assertThrows(IllegalArgumentException.class, () -> mode.select(GridClickMode.Action.PAINT_MATERIAL));
        mode.setManualIgnition(false);
        assertThrows(IllegalArgumentException.class, () -> mode.select(GridClickMode.Action.TOGGLE_IGNITION));
    }

    @Test
    void inspectOnlyModeChangesNothing() {
        SimulationController c = controller();
        GridClickMode mode = new GridClickMode();
        mode.setManualIgnition(false);
        assertEquals(GridClickMode.Action.NONE, mode.getAction());
        mode.apply(c, 2, 2, MaterialType.WATER);
        assertEquals(MaterialType.SHRUBS, c.getGrid().getCell(2, 2).getMaterialType());
        assertEquals(0, c.getIgnitionCells().size());
    }

    @Test
    void editingIsRejectedOnceTheRunHasStarted() {
        SimulationController c = controller();
        GridClickMode mode = new GridClickMode();
        mode.apply(c, 1, 1, null);
        c.start();
        assertThrows(IllegalStateException.class, () -> mode.apply(c, 2, 2, null));
        mode.setManualFuel(true);
        assertThrows(IllegalStateException.class, () -> mode.apply(c, 2, 2, MaterialType.WATER));
    }

    @Test
    void startRequiresAtLeastOneIgnitionPoint() {
        SimulationController c = controller();
        assertThrows(IllegalStateException.class, c::start);
    }
}
