package com.atlas.persistence;

import com.atlas.model.economy.Economy;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.GarageService;
import com.atlas.model.map.Stop;
import com.atlas.model.map.StopService;
import com.atlas.model.route.Route;
import com.atlas.model.route.RouteService;
import com.atlas.model.simulation.SimulationClock;
import com.atlas.model.vehicle.VehicleService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GameStateMapperEdgeCaseTest {

    @Test
    void captureFailsWhenRouteReferencesUnregisteredStop() {
        GameMap map = new GameMap(30, 30);
        Economy economy = new Economy();
        SimulationClock clock = new SimulationClock();
        StopService stopService = new StopService(map);
        GarageService garageService = new GarageService(map, economy);
        RouteService routeService = new RouteService(map);
        VehicleService vehicleService = new VehicleService(map, economy);

        try {
            Route route = new Route("R1");
            route.addStop(new Stop(5, 5, "Orphan Stop"));
            route.addStop(new Stop(6, 5, "Orphan Stop 2"));
            routeService.registerRoute(route);

            assertThrows(IllegalStateException.class, () ->
                    GameStateMapper.capture(
                            map, economy, clock,
                            stopService, garageService, routeService, vehicleService,
                            stopService.getStopCounter(), routeService.getRouteCounter()));
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void restoreRejectsMapDimensionMismatch() {
        SaveData save = buildMinimalSave(10, 10);
        GameMap map = new GameMap(30, 30);
        Economy economy = new Economy();
        SimulationClock clock = new SimulationClock();

        try {
            assertThrows(IllegalArgumentException.class, () ->
                    GameStateMapper.restore(
                            save,
                            map,
                            economy,
                            clock,
                            new StopService(map),
                            new GarageService(map, economy),
                            new RouteService(map),
                            new VehicleService(map, economy)));
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void restoreHandlesNullFacilityAndCitySections() {
        SaveData save = new SaveData(
                SaveData.CURRENT_VERSION,
                1L,
                new SaveData.MapData(30, 30, singleTypeGrid(30, 30, "EMPTY"), singleTreeGrid(30, 30, 0)),
                new SaveData.EconomyData(123L, false, List.of()),
                new SaveData.ClockData("PAUSED", 0L),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                1,
                1);

        GameMap map = new GameMap(30, 30);
        Economy economy = new Economy();
        SimulationClock clock = new SimulationClock();

        try {
            GameStateMapper.restore(
                    save,
                    map,
                    economy,
                    clock,
                    new StopService(map),
                    new GarageService(map, economy),
                    new RouteService(map),
                    new VehicleService(map, economy));

            assertEquals(0, map.getFacilities().size());
            assertEquals(0, map.getCities().size());
            assertEquals(123L, economy.getCapital());
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void saveDataRecordsExposeValues() {
        SaveData.VehicleData vehicle = new SaveData.VehicleData("BUS", 1, 2, 3, "MOVING", null, null, 0);
        SaveData.FacilityData facility = new SaveData.FacilityData(1, 2, 3, 4, "MINE", Map.of("IRON_ORE", 6));
        SaveData.CityData city = new SaveData.CityData(1, 2, 3, 4, "A", Map.of("PASSENGERS", 5.0), 7, 8);

        assertEquals("BUS", vehicle.vehicleType());
        assertEquals("MINE", facility.role());
        assertEquals("A", city.name());
        assertEquals(7, city.passengersDelivered());
    }

    private static SaveData buildMinimalSave(int w, int h) {
        return new SaveData(
                SaveData.CURRENT_VERSION,
                1L,
                new SaveData.MapData(w, h, singleTypeGrid(w, h, "EMPTY"), singleTreeGrid(w, h, 0)),
                new SaveData.EconomyData(100L, false, List.of()),
                new SaveData.ClockData("PAUSED", 0L),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                1,
                1);
    }

    private static String[][] singleTypeGrid(int w, int h, String value) {
        String[][] out = new String[w][h];
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                out[x][y] = value;
            }
        }
        return out;
    }

    private static int[][] singleTreeGrid(int w, int h, int value) {
        int[][] out = new int[w][h];
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                out[x][y] = value;
            }
        }
        return out;
    }
}
