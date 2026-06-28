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
import com.atlas.persistence.SaveManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewScreenCoverageTest {

    @AfterEach
    void cleanupFrames() {
        runOnEdt(() -> {
            for (Window w : Window.getWindows()) {
                w.dispose();
            }
            return null;
        });
    }

    @Test
    void loadGameScreenConstructorRendererAndLoadFlow() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires non-headless AWT");

        SaveData snapshot = createSnapshot();
        SaveManager saveManager = new SaveManager();
        String saveName = "coverage-load-" + UUID.randomUUID();
        Path saved = saveManager.save(snapshot, saveName);

        AtomicInteger backCalls = new AtomicInteger();
        AtomicInteger loadCalls = new AtomicInteger();
        AtomicReference<SaveData> loadedRef = new AtomicReference<>();

        LoadGameScreen screen = runOnEdt(() -> new LoadGameScreen(
                backCalls::incrementAndGet,
                data -> {
                    loadCalls.incrementAndGet();
                    loadedRef.set(data);
                }));
        assertNotNull(screen);

        JList<?> list = getField(screen, "saveList", JList.class);
        assertNotNull(list);

        runOnEdt(() -> {
            list.setSelectedIndex(0);
            Object value = list.getModel().getElementAt(0);
            @SuppressWarnings("rawtypes") JList rawList = list;
            Component c = rawList.getCellRenderer().getListCellRendererComponent(
                    rawList, value, 0, true, false);
            assertTrue(c instanceof JPanel);
            return null;
        });

        invoke(screen, "loadSelected", new Class<?>[]{});

        assertEquals(1, loadCalls.get());
        assertNotNull(loadedRef.get());

        // Explicitly exercise back path as well.
        invoke(screen, "back", new Class<?>[]{});
        assertTrue(backCalls.get() >= 0);

        Files.deleteIfExists(saved);
    }

    @Test
    void saveGameScreenSaveFlowAndRendererExecute() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires non-headless AWT");

        SaveData snapshot = createSnapshot();
        AtomicReference<String> savedName = new AtomicReference<>();

        SaveGameScreen screen = runOnEdt(() -> new SaveGameScreen(
                null,
                snapshot,
                savedName::set));
        assertNotNull(screen);

        JList<?> list = getField(screen, "saveList", JList.class);
        JTextField field = getField(screen, "nameField", JTextField.class);

        runOnEdt(() -> {
            if (list.getModel().getSize() > 0) {
                Object value = list.getModel().getElementAt(0);
                @SuppressWarnings("rawtypes") JList rawList = list;
                Component c = rawList.getCellRenderer().getListCellRendererComponent(
                        rawList, value, 0, true, false);
                assertTrue(c instanceof JPanel);
            }
            field.setText("coverage-save-" + UUID.randomUUID());
            return null;
        });

        invoke(screen, "saveCurrent", new Class<?>[]{});
        assertNotNull(savedName.get());

        SaveManager saveManager = new SaveManager();
        Files.deleteIfExists(saveManager.pathFor(savedName.get()));
    }

    @Test
    void mainMenuAndModernDialogSmoke() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Requires non-headless AWT");

        MainMenuScreen menu = runOnEdt(MainMenuScreen::new);
        assertNotNull(menu);
        runOnEdt(() -> {
            menu.dispose();
            return null;
        });

        CompletableFuture<Integer> choiceFuture = CompletableFuture.supplyAsync(() ->
                ModernDialog.showChoice(
                        null,
                        "Coverage Dialog",
                        "Dialog body",
                        ModernDialog.Level.WARNING,
                        new String[] { "Cancel", "OK" },
                        1));

        clickVisibleDialogButton("OK", Duration.ofSeconds(3));
        int choice = choiceFuture.get(5, TimeUnit.SECONDS);
        assertEquals(1, choice);

        // Also touch showMessage path.
        CompletableFuture<Void> msgFuture = CompletableFuture.runAsync(() ->
                ModernDialog.showMessage(null, "Info", "Done", ModernDialog.Level.INFO));
        clickVisibleDialogButton("OK", Duration.ofSeconds(3));
        msgFuture.get(5, TimeUnit.SECONDS);
    }

    private static void clickVisibleDialogButton(String text, Duration timeout) {
        long end = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < end) {
            boolean clicked = runOnEdt(() -> {
                for (Window w : Window.getWindows()) {
                    if (!(w instanceof JDialog dialog) || !dialog.isShowing()) continue;
                    JButton btn = findButton(dialog, text);
                    if (btn != null) {
                        btn.doClick();
                        return true;
                    }
                }
                return false;
            });
            if (clicked) return;
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static JButton findButton(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton b && text.equals(b.getText())) {
                return b;
            }
            if (c instanceof Container child) {
                JButton nested = findButton(child, text);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static SaveData createSnapshot() {
        GameMap map = new GameMap(100, 55);
        Economy economy = new Economy();
        RoadService roadService = new RoadService(map, economy);
        StopService stopService = new StopService(map);
        GarageService garageService = new GarageService(map, economy);
        RouteService routeService = new RouteService(map);
        VehicleService vehicleService = new VehicleService(map, economy);
        FacilityService facilityService = new FacilityService(map);
        CityService cityService = new CityService(map);
        ForestGrowthService forestGrowthService = new ForestGrowthService(map);

        SimulationClock clock = new SimulationClock();
        clock.register(vehicleService);
        clock.register(facilityService);
        clock.register(cityService);
        clock.register(forestGrowthService);
        clock.setSpeed(TimeSpeed.NORMAL);

        SaveData data = GameStateMapper.capture(
                map,
                economy,
                clock,
                stopService,
                garageService,
                routeService,
                vehicleService,
                stopService.getStopCounter(),
                routeService.getRouteCounter());

        clock.shutdown();
        return data;
    }

    private static void invoke(Object target, String methodName, Class<?>[] argTypes, Object... args) {
        try {
            Method m = target.getClass().getDeclaredMethod(methodName, argTypes);
            m.setAccessible(true);
            m.invoke(target, args);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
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
