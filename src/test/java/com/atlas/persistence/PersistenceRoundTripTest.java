package com.atlas.persistence;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.TransactionType;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.GarageService;
import com.atlas.model.map.Stop;
import com.atlas.model.map.StopService;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.route.RouteService;
import com.atlas.model.simulation.SimulationClock;
import com.atlas.model.simulation.TimeSpeed;
import com.atlas.model.vehicle.Bus;
import com.atlas.model.vehicle.Minivan;
import com.atlas.model.vehicle.Vehicle;
import com.atlas.model.vehicle.VehicleService;
import com.atlas.model.vehicle.VehicleState;
import com.atlas.model.vehicle.VehicleType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Capture → write → read → restore → compare. Proves the full persistence
 * chain preserves the fields we rely on in-game: money, route topology,
 * vehicle identity and positioning, and the name-counters used for
 * future placements.
 *
 * <p>Uses a {@code @TempDir} so each run starts with a clean saves
 * directory and doesn't pollute {@code ~/.atlas/saves/}.
 */
class PersistenceRoundTripTest {

    // GameMap pre-places cities, a river, forests, and garages at fixed
    // coordinates up to (23, 23), so every test map needs to be at least
    // 24×24 to avoid ArrayIndexOutOfBoundsException in the constructor.
    // Road/stop placements also need to sit outside those hardcoded regions.
    private static final int MAP = 30;

    // Road row chosen to miss cities (y=2..4), garages (y=6..7, 10..11),
    // the river (y=13), and the bottom forests/facilities (y=18+).
    private static final int ROAD_Y = 8;
    private static final int STOP_A_X = 25;
    private static final int STOP_B_X = 29;
    // Parked-vehicle spot — away from anything placeDefaultEntities touches.
    private static final int PARKED_X = 27;
    private static final int PARKED_Y = 9;

    @Test
    void captureWriteReadRestore_preservesAllState(@TempDir Path tmp) throws Exception {
        // ----- Build a live game ---------------------------------------
        GameMap map = new GameMap(MAP, MAP);
        Economy economy = new Economy(50_000L);
        SimulationClock clock = new SimulationClock();
        StopService stopService = new StopService(map);
        GarageService garageService = new GarageService(map, economy);
        RouteService routeService = new RouteService(map);
        VehicleService vehicleService = new VehicleService(map, economy);

        try {
            // Straight road with two stops at the ends.
            for (int x = STOP_A_X; x <= STOP_B_X; x++) {
                map.setTileType(x, ROAD_Y, TileType.ROAD);
            }
            map.setTileType(STOP_A_X, ROAD_Y, TileType.STOP);
            map.setTileType(STOP_B_X, ROAD_Y, TileType.STOP);

            Stop a = new Stop(STOP_A_X, ROAD_Y, "Stop A");
            Stop b = new Stop(STOP_B_X, ROAD_Y, "Stop B");
            stopService.registerStop(a);
            stopService.registerStop(b);
            Route route = routeService.createRoute(List.of(a, b));

            Bus bus = new Bus(STOP_A_X, ROAD_Y);
            vehicleService.addVehicle(bus);
            vehicleService.assignRoute(bus, route);
            bus.setAge(7);
            bus.setState(VehicleState.MOVING);

            Minivan parked = new Minivan(PARKED_X, PARKED_Y);
            vehicleService.addVehicle(parked);

            economy.earn(2_500L, TransactionType.FREIGHT_DELIVERY);
            economy.deduct(1_200L, TransactionType.ROAD_BUILD);
            clock.setSpeed(TimeSpeed.FAST);

            // ----- Capture + write + read + restore --------------------
            SaveData captured = GameStateMapper.capture(
                    map, economy, clock,
                    stopService, garageService, routeService, vehicleService,
                    stopService.getStopCounter(), routeService.getRouteCounter());

            SaveManager mgr = new SaveManager(tmp);
            Path written = mgr.save(captured, "roundtrip");
            assertTrue(java.nio.file.Files.exists(written));

            SaveData loaded = mgr.load(written);
            assertEquals(captured.version(), loaded.version());

            // Fresh side with empty services — the shape of a restore.
            GameMap map2 = new GameMap(MAP, MAP);
            Economy economy2 = new Economy();
            SimulationClock clock2 = new SimulationClock();
            StopService stops2 = new StopService(map2);
            GarageService garages2 = new GarageService(map2, economy2);
            RouteService routes2 = new RouteService(map2);
            VehicleService vehicles2 = new VehicleService(map2, economy2);
            try {
                GameStateMapper.restore(loaded, map2, economy2, clock2,
                        stops2, garages2, routes2, vehicles2);

                // ----- Money + clock --------------------------------------
                assertEquals(economy.getCapital(), economy2.getCapital(),
                        "capital preserved");
                assertEquals(economy.isBankrupt(), economy2.isBankrupt());
                assertEquals(economy.getTransactions().size(),
                        economy2.getTransactions().size(),
                        "transaction history preserved");
                assertEquals(TimeSpeed.FAST, clock2.getSpeed(), "clock speed preserved");

                // ----- Topology -------------------------------------------
                assertEquals(2, stops2.getAllStops().size());
                Stop restoredA = stops2.getAllStops().get(0);
                assertEquals("Stop A", restoredA.getName());
                assertEquals(STOP_A_X, restoredA.getX());
                assertEquals(ROAD_Y, restoredA.getY());

                assertEquals(1, routes2.getRoutes().size());
                Route restoredRoute = routes2.getRoutes().get(0);
                assertEquals(route.getName(), restoredRoute.getName());
                assertEquals(2, restoredRoute.getStops().size());
                // Referential integrity: the route's stops must be the SAME
                // live Stop instances registered with the StopService, not
                // fresh copies — otherwise vehicle targeting breaks.
                assertSame(restoredA, restoredRoute.getStops().get(0),
                        "route stops share identity with StopService entries");

                // ----- Vehicles -------------------------------------------
                List<Vehicle> vs = vehicles2.getVehicles();
                assertEquals(2, vs.size());
                Vehicle restoredBus = vs.stream()
                        .filter(v -> v.getType() == VehicleType.BUS)
                        .findFirst().orElseThrow();
                assertEquals(7, restoredBus.getAge());
                assertEquals(VehicleState.MOVING, restoredBus.getState());
                assertSame(restoredRoute, restoredBus.getRoute(),
                        "bus's route reference points at the restored route");

                Vehicle restoredMinivan = vs.stream()
                        .filter(v -> v.getType() == VehicleType.MINIVAN)
                        .findFirst().orElseThrow();
                assertNull(restoredMinivan.getRoute(),
                        "unassigned vehicle stays unassigned through a round trip");

                // ----- Map tiles ------------------------------------------
                // VehicleService#addVehicle flips the bus's starting tile
                // to ROAD, so Stop A's tile rounds-trips as ROAD — Stop B
                // has no vehicle on it and keeps its STOP type.
                assertEquals(TileType.ROAD, map2.getTile(STOP_A_X + 1, ROAD_Y).getType());
                assertEquals(TileType.STOP, map2.getTile(STOP_B_X, ROAD_Y).getType());
                assertEquals(map.getTile(STOP_A_X, ROAD_Y).getType(),
                        map2.getTile(STOP_A_X, ROAD_Y).getType(),
                        "Stop A tile round-trips to the same type it had at capture");

                // ----- Counters -------------------------------------------
                // Nothing new placed after restore — counters should carry
                // whatever the original side had.
                assertEquals(stopService.getStopCounter(), stops2.getStopCounter(),
                        "stop counter preserved");
            } finally {
                clock2.shutdown();
            }
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void load_rejectsUnknownVersion(@TempDir Path tmp) throws Exception {
        SaveManager mgr = new SaveManager(tmp);
        // Write a file with an obviously-wrong version number.
        Path target = mgr.pathFor("junk");
        java.nio.file.Files.writeString(target,
                "{\"version\":9999,\"savedAtMillis\":0,\"map\":null,\"economy\":null,"
                + "\"clock\":null,\"stops\":[],\"garages\":[],\"routes\":[],"
                + "\"vehicles\":[],\"stopCounter\":1,\"routeCounter\":1}");

        SaveData garbage = mgr.load(target);
        GameMap map = new GameMap(MAP, MAP);
        Economy economy = new Economy();
        SimulationClock clock = new SimulationClock();
        try {
            assertThrows(IllegalArgumentException.class, () ->
                    GameStateMapper.restore(garbage, map, economy, clock,
                            new StopService(map),
                            new GarageService(map, economy),
                            new RouteService(map),
                            new VehicleService(map, economy)));
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void listSaves_returnsNewestFirst(@TempDir Path tmp) throws Exception {
        SaveManager mgr = new SaveManager(tmp);
        GameMap map = new GameMap(MAP, MAP);
        Economy economy = new Economy();
        SimulationClock clock = new SimulationClock();
        try {
            StopService ss = new StopService(map);
            GarageService gs = new GarageService(map, economy);
            RouteService rs = new RouteService(map);
            VehicleService vs = new VehicleService(map, economy);

            SaveData first = GameStateMapper.capture(
                    map, economy, clock, ss, gs, rs, vs,
                    ss.getStopCounter(), rs.getRouteCounter());
            mgr.save(first, "first");

            Thread.sleep(15); // distinct savedAtMillis
            SaveData second = GameStateMapper.capture(
                    map, economy, clock, ss, gs, rs, vs,
                    ss.getStopCounter(), rs.getRouteCounter());
            mgr.save(second, "second");

            List<SaveManager.SaveInfo> saves = mgr.listSaves();
            assertEquals(2, saves.size());
            assertEquals("second", saves.get(0).name(), "newest first");
            assertEquals("first", saves.get(1).name());
        } finally {
            clock.shutdown();
        }
    }
}
