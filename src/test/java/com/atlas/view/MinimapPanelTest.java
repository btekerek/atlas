package com.atlas.view;

import com.atlas.model.map.GameMap;
import com.atlas.model.map.TileType;
import com.atlas.model.vehicle.Bus;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinimapPanelTest {

    @Test
    void minimapPaintAndNavigationWork() {
        GameMap map = new GameMap(100, 55);
        for (int x = 10; x <= 30; x++) {
            map.setTileType(x, 20, TileType.ROAD);
        }

        MapPanel mapPanel = runOnEdt(() -> {
            MapPanel p = new MapPanel(map);
            p.setSize(900, 500);
            return p;
        });
        MinimapPanel minimap = runOnEdt(() -> {
            MinimapPanel m = new MinimapPanel(map, mapPanel);
            m.setSize(240, 180);
            m.setVehicles(List.of(new Bus(20, 20)));
            return m;
        });

        Rectangle before = runOnEdt(mapPanel::getVisibleTileBounds);

        runOnEdt(() -> {
            minimap.dispatchEvent(new MouseEvent(minimap, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 220, 150, 1, false, MouseEvent.BUTTON1));

            BufferedImage img = new BufferedImage(240, 180, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            minimap.paint(g2);
            g2.dispose();
            return null;
        });

        Rectangle after = runOnEdt(mapPanel::getVisibleTileBounds);
        assertNotNull(before);
        assertNotNull(after);
        assertTrue(before.x != after.x || before.y != after.y,
                "Expected minimap interaction to move camera viewport");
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
