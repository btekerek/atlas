package com.atlas.view;

import com.atlas.model.map.GameMap;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.vehicle.Bus;
import com.atlas.model.vehicle.FreightTruck;
import com.atlas.model.vehicle.Truck;
import com.atlas.model.vehicle.Vehicle;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapPanelTest {

    @Test
    void paintAndInteractionPathsExecuteWithoutErrors() {
        GameMap map = new GameMap(100, 55);
        MapPanel panel = runOnEdt(() -> {
            MapPanel p = new MapPanel(map);
            p.setSize(960, 540);
            return p;
        });

        // Prepare traversable corridor and stops for route/path rendering.
        for (int x = 80; x <= 90; x++) {
            map.setTileType(x, 8, TileType.ROAD);
        }
        map.setTileType(80, 8, TileType.STOP);
        map.setTileType(90, 8, TileType.STOP);
        Stop a = new Stop(80, 8, "A");
        Stop b = new Stop(90, 8, "B");
        Route route = new Route("R");
        route.addStop(a);
        route.addStop(b);

        List<Vehicle> vehicles = new ArrayList<>();
        vehicles.add(new Bus(80, 8));
        vehicles.add(new Truck(85, 8));
        vehicles.add(new FreightTruck(90, 8));

        runOnEdt(() -> {
            panel.setRoutes(List.of(route));
            panel.setPreviewStops(List.of(a, b));
            panel.setVehicles(vehicles);
            panel.setSelectedVehicle(vehicles.get(1));
            panel.setSelectedRoute(route);
            panel.setHoverEvaluator((x, y) -> new MapPanel.HoverInfo(false, "Blocked"));
            panel.showToast("Toast message", Color.ORANGE);
            return null;
        });

        AtomicReference<String> lastHover = new AtomicReference<>("none");
        AtomicReference<String> lastClick = new AtomicReference<>("none");
        AtomicReference<String> lastDrag = new AtomicReference<>("none");

        runOnEdt(() -> {
            panel.setTileHoverListener((x, y) -> lastHover.set(x + "," + y));
            panel.setTileClickListener((x, y) -> lastClick.set(x + "," + y));
            panel.setTileDragListener((x, y) -> lastDrag.set(x + "," + y));
            panel.setLeftDragPans(false);
            return null;
        });

        int ts = runOnEdt(panel::tileSize);
        int px = 80 * ts + ts / 2;
        int py = 8 * ts + ts / 2;

        runOnEdt(() -> {
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, px, py, 0, false));
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, px, py, 1, false, MouseEvent.BUTTON1));
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_DRAGGED,
                    System.currentTimeMillis(), 0, px + ts, py, 1, false, MouseEvent.BUTTON1));
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_RELEASED,
                    System.currentTimeMillis(), 0, px + ts, py, 1, false, MouseEvent.BUTTON1));
            panel.dispatchEvent(new MouseWheelEvent(panel, MouseEvent.MOUSE_WHEEL,
                    System.currentTimeMillis(), 0, px, py, 0, false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, -5, -5, 0, false));
            return null;
        });

        assertTrue(lastClick.get().contains(","));
        assertTrue(lastDrag.get().contains(","));

        // Pan/center and visible bounds helpers.
        runOnEdt(() -> {
            panel.centerOnTile(88, 8);
            return null;
        });
        Rectangle visible = runOnEdt(panel::getVisibleTileBounds);
        assertNotNull(visible);
        assertTrue(visible.width > 0);
        assertTrue(visible.height > 0);

        // Connectivity helper branches.
        assertTrue(runOnEdt(() -> panel.isRoadConnected(80, 8, 90, 8)));
        assertFalse(runOnEdt(() -> panel.isRoadConnected(0, 0, 99, 54)));

        // Paint full panel to exercise rendering branches.
        runOnEdt(() -> {
            BufferedImage img = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            panel.paint(g2);
            g2.dispose();
            return null;
        });

        // Smoke small accessors.
        assertNotNull(runOnEdt(() -> panel.getVisibleTileBounds()));
        assertEquals(960, runOnEdt(panel::getWidth));
    }

    @Test
    void setGameMapRebuildsAndPaints() {
        GameMap map1 = new GameMap(100, 55);
        GameMap map2 = new GameMap(100, 55);
        MapPanel panel = runOnEdt(() -> {
            MapPanel p = new MapPanel(map1);
            p.setSize(720, 420);
            return p;
        });

        runOnEdt(() -> {
            panel.setGameMap(map2);
            panel.suppressHoverForTile(10, 10);
            panel.setHoverEvaluator((x, y) -> new MapPanel.HoverInfo(true, "OK"));
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, 10 * panel.tileSize(), 10 * panel.tileSize(), 0, false));
            BufferedImage img = new BufferedImage(720, 420, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            panel.paint(g2);
            g2.dispose();
            return null;
        });
    }

    private static <T> T runOnEdt(ThrowingSupplier<T> action) {
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    value.set(action.get());
                } catch (Throwable t) {
                    error.set(t);
                }
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        if (error.get() != null) {
            throw new RuntimeException(error.get());
        }
        return value.get();
    }

    @FunctionalInterface
    private interface ThrowingSupplier<T> {
        T get() throws Exception;
    }
}
