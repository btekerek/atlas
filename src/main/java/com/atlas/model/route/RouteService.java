package com.atlas.model.route;

import com.atlas.model.map.GameMap;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages creation and validation of routes.
 */
public class RouteService {

    private final GameMap gameMap;
    private final List<Route> routes;
    private int routeCounter;

    public RouteService(GameMap gameMap) {
        this.gameMap = gameMap;
        this.routes = new ArrayList<>();
        this.routeCounter = 1;
    }

    /**
     * Creates a new route from an ordered list of stops.
     *
     * @throws IllegalArgumentException if fewer than 2 stops are provided
     * @throws IllegalStateException    if stops are not connected by road
     */
    public Route createRoute(List<Stop> stops) {
        if (stops.size() < 2) {
            throw new IllegalArgumentException("A route needs at least 2 stops.");
        }
        for (int i = 0; i < stops.size() - 1; i++) {
            Stop a = stops.get(i);
            Stop b = stops.get(i + 1);
            if (!hasRoadPath(a.getX(), a.getY(), b.getX(), b.getY())) {
                throw new IllegalArgumentException(
                        "No road connection between " + a.getName() + " and " + b.getName() + ".");
            }
        }
        Route route = new Route("Route " + (routes.size() + 1));
        stops.forEach(route::addStop);
        routes.add(route);
        return route;
    }

    private boolean hasRoadPath(int startX, int startY, int endX, int endY) {
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Set<String> visited = new java.util.HashSet<>();
        queue.add(new int[] { startX, startY });
        visited.add(startX + "," + startY);
        int[][] dirs = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == endX && cur[1] == endY)
                return true;
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !visited.contains(key)) {
                    TileType t = gameMap.getTile(nx, ny).getType();
                    if (t == TileType.ROAD || t == TileType.STOP || t == TileType.BRIDGE || t == TileType.CITY) {
                        visited.add(key);
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        return false;
    }

    public List<Route> getRoutes() {
        return Collections.unmodifiableList(routes);
    }

    /**
     * Returns true if tile (x, y) lies on at least one path segment between
     * consecutive stops in any registered route.
     */
    public boolean isTileUsedByAnyRoute(int x, int y) {
        if (!gameMap.isInBounds(x, y)) return false;
        for (Route route : routes) {
            List<Stop> stops = route.getStops();
            for (int i = 0; i < stops.size() - 1; i++) {
                Stop a = stops.get(i);
                Stop b = stops.get(i + 1);
                List<int[]> path = findRoadPath(a.getX(), a.getY(), b.getX(), b.getY());
                for (int[] p : path) {
                    if (p[0] == x && p[1] == y) return true;
                }
            }
        }
        return false;
    }

    private List<int[]> findRoadPath(int startX, int startY, int endX, int endY) {
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Map<String, int[]> cameFrom = new java.util.HashMap<>();
        queue.add(new int[] { startX, startY });
        cameFrom.put(startX + "," + startY, null);
        int[][] dirs = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int cx = cur[0];
            int cy = cur[1];
            if (cx == endX && cy == endY) {
                List<int[]> path = new ArrayList<>();
                int[] step = new int[] { endX, endY };
                while (step != null) {
                    path.add(0, step);
                    step = cameFrom.get(step[0] + "," + step[1]);
                }
                return path;
            }
            for (int[] d : dirs) {
                int nx = cx + d[0];
                int ny = cy + d[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !cameFrom.containsKey(key)) {
                    TileType t = gameMap.getTile(nx, ny).getType();
                    if (t == TileType.ROAD || t == TileType.STOP || t == TileType.BRIDGE || t == TileType.CITY) {
                        cameFrom.put(key, new int[] { cx, cy });
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        return Collections.emptyList();
    }

    /**
     * Registers a pre-built route with the service without running the
     * connectivity validation. Used only by the persistence layer when
     * restoring a saved game — at restore time the road network has just
     * been reconstructed, but the services register in an order where
     * routes may precede vehicle wiring, so we skip the BFS check.
     */
    public void registerRoute(Route route) {
        routes.add(route);
    }

    /**
     * Resets the naming counter so routes created after a restore continue
     * the sequence (e.g. if the save has Route 1..3, next created is Route 4).
     */
    public void setRouteCounter(int counter) {
        if (counter < 1) {
            throw new IllegalArgumentException("Route counter must be >= 1, got " + counter);
        }
        this.routeCounter = counter;
    }

    /**
     * Returns the current route-naming counter. Used by the persistence
     * layer to preserve naming continuity across save/load.
     */
    public int getRouteCounter() {
        return routeCounter;
    }
}