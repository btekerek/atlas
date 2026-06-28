package com.atlas.model.route;

import com.atlas.model.map.GameMap;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteServiceTest {

    private GameMap map;
    private RouteService routeService;

    @BeforeEach
    void setUp() {
        map = new GameMap(24, 24);
        routeService = new RouteService(map);
    }

    @Test
    void createRouteWithConnectedStopsSucceeds() {
        // Connect stops with roads
        for (int x = 5; x <= 15; x++) {
            map.setTileType(x, 10, TileType.ROAD);
        }
        Stop a = new Stop(5, 10, "A");
        Stop b = new Stop(15, 10, "B");
        map.setTileType(a.getX(), a.getY(), TileType.STOP);
        map.setTileType(b.getX(), b.getY(), TileType.STOP);

        Route route = routeService.createRoute(List.of(a, b));

        assertNotNull(route);
        assertEquals(2, route.getStopCount());
        assertEquals(1, routeService.getRoutes().size());
        assertEquals("Route 1", route.getName());
    }

    @Test
    void createRouteWithTooFewStopsThrows() {
        Stop a = new Stop(5, 10, "A");
        map.setTileType(a.getX(), a.getY(), TileType.STOP);

        assertThrows(IllegalArgumentException.class,
                () -> routeService.createRoute(List.of(a)));
    }

    @Test
    void createRouteWithUnconnectedStopsThrows() {
        Stop a = new Stop(5, 10, "A");
        Stop b = new Stop(15, 10, "B");
        map.setTileType(a.getX(), a.getY(), TileType.STOP);
        map.setTileType(b.getX(), b.getY(), TileType.STOP);
        // No roads between them — BFS will find no path

        assertThrows(IllegalArgumentException.class,
                () -> routeService.createRoute(List.of(a, b)));
    }

    @Test
    void routeCounterIncrements() {
        // Road from x=5 to x=15 at y=10
        for (int x = 5; x <= 15; x++) {
            map.setTileType(x, 10, TileType.ROAD);
        }
        // Road from x=10 to x=10, y=10 to y=12
        for (int y = 10; y <= 12; y++) {
            map.setTileType(10, y, TileType.ROAD);
        }

        Stop a = new Stop(5, 10, "A");
        Stop b = new Stop(15, 10, "B");
        Stop c = new Stop(10, 12, "C");

        map.setTileType(a.getX(), a.getY(), TileType.STOP);
        map.setTileType(b.getX(), b.getY(), TileType.STOP);
        map.setTileType(c.getX(), c.getY(), TileType.STOP);

        Route r1 = routeService.createRoute(List.of(a, b));
        Route r2 = routeService.createRoute(List.of(b, c));

        assertEquals("Route 1", r1.getName());
        assertEquals("Route 2", r2.getName());
    }

    @Test
    void createRouteAllowsBridgeAndCityTilesInPath() {
        map.setTileType(1, 1, TileType.STOP);
        map.setTileType(2, 1, TileType.BRIDGE);
        map.setTileType(3, 1, TileType.CITY);
        map.setTileType(4, 1, TileType.STOP);

        Stop a = new Stop(1, 1, "A");
        Stop b = new Stop(4, 1, "B");

        Route route = routeService.createRoute(List.of(a, b));

        assertNotNull(route);
        assertEquals(2, route.getStopCount());
    }

    @Test
    void isTileUsedByAnyRouteDetectsIntermediatePathTiles() {
        map.setTileType(1, 1, TileType.STOP);
        map.setTileType(2, 1, TileType.ROAD);
        map.setTileType(3, 1, TileType.STOP);

        Stop a = new Stop(1, 1, "A");
        Stop b = new Stop(3, 1, "B");
        routeService.createRoute(List.of(a, b));

        assertTrue(routeService.isTileUsedByAnyRoute(2, 1));
        assertFalse(routeService.isTileUsedByAnyRoute(2, 2));
        assertFalse(routeService.isTileUsedByAnyRoute(-1, 0));
    }

    @Test
    void registerRouteAddsWithoutValidation() {
        Route loaded = new Route("Loaded");
        loaded.addStop(new Stop(1, 1, "A"));
        loaded.addStop(new Stop(2, 1, "B"));

        routeService.registerRoute(loaded);

        assertEquals(1, routeService.getRoutes().size());
        assertSame(loaded, routeService.getRoutes().get(0));
    }

    @Test
    void routeCounterSetterGetterAndValidation() {
        routeService.setRouteCounter(7);
        assertEquals(7, routeService.getRouteCounter());

        assertThrows(IllegalArgumentException.class, () -> routeService.setRouteCounter(0));
    }
}