package com.atlas.model.map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameMapTest {

    private GameMap map;

    @BeforeEach
    void setUp() {
        map = new GameMap(100, 55);
    }

    @AfterEach
    void tearDown() {
        map = null;
    }

    @Test
    void emptyTileIsEmpty() {
        assertEquals(TileType.EMPTY, map.getTile(0, 0).getType());
    }

    @Test
    void cityTilesAreCorrectlyPlaced() {
        for (int x = 2; x < 5; x++) {
            for (int y = 2; y < 5; y++) {
                assertEquals(TileType.CITY, map.getTile(x, y).getType(),
                    "Expected CITY at (" + x + "," + y + ")");
            }
        }
    }

    @Test
    void facilityTilesAreCorrectlyPlaced() {
        // First MINE facility is placed at (4, 25) with width=4, height=3.
        for (int x = 4; x < 8; x++) {
            for (int y = 25; y < 28; y++) {
                assertEquals(TileType.FACILITY, map.getTile(x, y).getType(),
                    "Expected FACILITY at (" + x + "," + y + ")");
            }
        }
    }

    @Test
    void setTileTypeChangesType() {
        map.setTileType(0, 0, TileType.ROAD);
        assertEquals(TileType.ROAD, map.getTile(0, 0).getType());
    }

    @Test
    void outOfBoundsThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> map.getTile(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> map.getTile(0, -1));
        assertThrows(IllegalArgumentException.class, () -> map.getTile(100, 0));
        assertThrows(IllegalArgumentException.class, () -> map.getTile(0, 55));
    }

    @Test
    void isInBoundsReturnsTrueForValidCoords() {
        assertTrue(map.isInBounds(0, 0));
        assertTrue(map.isInBounds(23, 23));
        assertTrue(map.isInBounds(12, 12));
    }

    @Test
    void isInBoundsReturnsFalseForInvalidCoords() {
        assertFalse(map.isInBounds(-1, 0));
        assertFalse(map.isInBounds(0, 55));
        assertFalse(map.isInBounds(100, 55));
    }

    @Test
    void tileTreeCountDefaultsToZero() {
        assertEquals(0, map.getTile(0, 0).getTreeCount());
    }

    @Test
    void tileTreeCountValidRange() {
        Tile tile = map.getTile(0, 0);
        tile.setTreeCount(4);
        assertEquals(4, tile.getTreeCount());
    }

    @Test
    void tileTreeCountInvalidRangeThrows() {
        Tile tile = map.getTile(0, 0);
        assertThrows(IllegalArgumentException.class, () -> tile.setTreeCount(5));
        assertThrows(IllegalArgumentException.class, () -> tile.setTreeCount(-1));
    }

    @Test
    void facilitiesAndCitiesListsAreUnmodifiable() {
        assertThrows(UnsupportedOperationException.class,
                () -> map.getFacilities().add(new Facility(1, 1, 1, 1, FacilityRole.MINE)));
        assertThrows(UnsupportedOperationException.class,
                () -> map.getCities().add(new City(1, 1, 1, 1, "X")));
    }

    @Test
    void getFacilityAndCityAtReturnNullWhenNoEntityContainsTile() {
        assertNull(map.getFacilityAt(0, 0));
        assertNull(map.getCityAt(0, 0));
    }

    @Test
    void adjacentLookupFindsNearbyFacilityAndCity() {
        Facility facility = map.getFacilityAt(4, 25);
        assertNotNull(facility);
        Facility adjacentFacility = map.getAdjacentFacility(3, 25);
        assertSame(facility, adjacentFacility);

        City city = map.getCityAt(2, 2);
        assertNotNull(city);
        City adjacentCity = map.getAdjacentCity(1, 2);
        assertSame(city, adjacentCity);
    }

    @Test
    void restoreFacilitiesAndCitiesReplacesRegistries() {
        List<Facility> facilities = List.of(new Facility(20, 20, 2, 2, FacilityRole.PAPER_MILL));
        List<City> cities = List.of(new City(30, 30, 3, 3, "Z"));

        map.restoreFacilitiesAndCities(facilities, cities);

        assertEquals(1, map.getFacilities().size());
        assertEquals(FacilityRole.PAPER_MILL, map.getFacilities().get(0).getRole());
        assertEquals(1, map.getCities().size());
        assertEquals("Z", map.getCities().get(0).getName());
    }

    @Test
    void restoreFacilitiesAndCitiesHandlesNullInputsAsEmpty() {
        map.restoreFacilitiesAndCities(null, null);

        assertTrue(map.getFacilities().isEmpty());
        assertTrue(map.getCities().isEmpty());
    }
}