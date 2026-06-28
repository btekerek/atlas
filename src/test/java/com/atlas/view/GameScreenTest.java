package com.atlas.view;

import com.atlas.model.economy.Economy;
import com.atlas.model.map.CityService;
import com.atlas.model.map.FacilityService;
import com.atlas.model.map.ForestGrowthService;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.GarageService;
import com.atlas.model.map.RoadService;
import com.atlas.model.map.StopService;
import com.atlas.model.route.RouteService;
import com.atlas.model.simulation.SimulationClock;
import com.atlas.model.simulation.TimeSpeed;
import com.atlas.model.vehicle.VehicleService;
import com.atlas.persistence.GameStateMapper;
import com.atlas.persistence.SaveData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameScreenTest {

    @AfterEach
    void cleanupFrames() {
        runOnEdt(() -> {
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                w.dispose();
            }
            return null;
        });
    }

    @Test
    void gameScreenNewGameConstructorAndControlsSmoke() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires non-headless AWT");

        GameScreen screen = runOnEdt(GameScreen::new);
        assertNotNull(screen);

        // Exercise key controls wired in constructor.
        JButton pauseBtn = getField(screen, "pauseBtn", JButton.class);
        JButton roadBtn = getField(screen, "roadBtn", JButton.class);
        JButton selectBtn = getField(screen, "selectBtn", JButton.class);
        JComboBox<?> speedCombo = getField(screen, "speedCombo", JComboBox.class);

        runOnEdt(() -> {
            roadBtn.doClick();
            selectBtn.doClick();
            speedCombo.setSelectedItem(TimeSpeed.FAST);
            pauseBtn.doClick();
            pauseBtn.doClick();
            return null;
        });

        Object mapPanel = getField(screen, "mapPanel", Object.class);
        assertNotNull(mapPanel);

        // Touch private helpers to broaden branch/instruction coverage.
        String speedLabel = invoke(screen, "labelForSpeed",
                new Class<?>[] { TimeSpeed.class }, TimeSpeed.VERY_FAST, String.class);
        assertEquals("4x", speedLabel);

        Object hoverInfo = invoke(screen, "evaluateHover",
                new Class<?>[] { int.class, int.class }, 12, 12, Object.class);
        assertNotNull(hoverInfo);

        Long capital = getField(screen, "lastCapital", Long.class);
        assertTrue(capital >= 0);

        shutdownClock(screen);
        runOnEdt(() -> {
            screen.dispose();
            return null;
        });
    }

    @Test
    void gameScreenLoadPathConstructorSmoke() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires non-headless AWT");

        SaveData save = createSnapshotFromLiveScreen();
        GameScreen screen = runOnEdt(() -> new GameScreen(save));
        assertNotNull(screen);

        Object minimap = getField(screen, "minimapPanel", Object.class);
        assertNotNull(minimap);

        shutdownClock(screen);
        runOnEdt(() -> {
            screen.dispose();
            return null;
        });
    }

    private SaveData createSnapshotFromLiveScreen() {
        GameScreen seed = runOnEdt(GameScreen::new);
        try {
            GameMap map = getField(seed, "gameMap", GameMap.class);
            Economy economy = getField(seed, "economy", Economy.class);
            SimulationClock clock = getField(seed, "clock", SimulationClock.class);
            StopService stopService = getField(seed, "stopService", StopService.class);
            GarageService garageService = getField(seed, "garageService", GarageService.class);
            RouteService routeService = getField(seed, "routeService", RouteService.class);
            VehicleService vehicleService = getField(seed, "vehicleService", VehicleService.class);

            return GameStateMapper.capture(
                    map,
                    economy,
                    clock,
                    stopService,
                    garageService,
                    routeService,
                    vehicleService,
                    stopService.getStopCounter(),
                    routeService.getRouteCounter());
        } finally {
            shutdownClock(seed);
            runOnEdt(() -> {
                seed.dispose();
                return null;
            });
        }
    }

    private void shutdownClock(GameScreen screen) {
        SimulationClock clock = getField(screen, "clock", SimulationClock.class);
        clock.shutdown();
    }

    private static <T> T getField(Object target, String name, Class<T> type) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return type.cast(f.get(target));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static <T> T invoke(Object target, String methodName, Class<?>[] argTypes, Object arg, Class<T> type) {
        try {
            Method m = target.getClass().getDeclaredMethod(methodName, argTypes);
            m.setAccessible(true);
            return type.cast(m.invoke(target, arg));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static <T> T invoke(Object target, String methodName, Class<?>[] argTypes, Object arg1, Object arg2, Class<T> type) {
        try {
            Method m = target.getClass().getDeclaredMethod(methodName, argTypes);
            m.setAccessible(true);
            return type.cast(m.invoke(target, arg1, arg2));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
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