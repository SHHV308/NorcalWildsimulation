package wildfire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WindTest {

    @Test
    void eastWindFavorsSpreadToTheEastAndOpposesWestward() {
        Wind east = new Wind(90, 1.0);
        assertEquals(2.0, east.spreadMultiplier(0, 1, 1.0), 1e-9);
        assertEquals(0.0, east.spreadMultiplier(0, -1, 1.0), 1e-9);
        assertEquals(1.0, east.spreadMultiplier(-1, 0, 1.0), 1e-9); // north: crosswind
    }

    @Test
    void northWindFavorsDecreasingRow() {
        Wind north = new Wind(0, 1.0);
        assertTrue(north.spreadMultiplier(-1, 0, 1.0) > 1.9);
        assertTrue(north.spreadMultiplier(1, 0, 1.0) < 0.1);
    }

    @Test
    void zeroStrengthMeansNoEffect() {
        Wind calm = new Wind(123, 0.0);
        assertEquals(1.0, calm.spreadMultiplier(1, 1, 1.0), 1e-9);
    }

    @Test
    void rejectsInvalidValuesAndNormalizesDirection() {
        assertThrows(IllegalArgumentException.class, () -> new Wind(0, 1.5));
        assertThrows(IllegalArgumentException.class, () -> new Wind(0, -0.1));
        assertEquals(350.0, new Wind(-10, 0).getDirectionDegrees(), 1e-9);
        assertEquals(10.0, new Wind(370, 0).getDirectionDegrees(), 1e-9);
    }
}
