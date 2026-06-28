package com.atlas.view;

import com.atlas.model.map.BridgeService;
import com.atlas.model.map.BridgeType;
import com.atlas.model.map.InvalidBridgePlacementException;
import com.atlas.model.economy.Economy;
import com.atlas.model.economy.EconomyListener;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.map.City;
import com.atlas.model.map.CityService;
import com.atlas.model.map.Facility;
import com.atlas.model.map.FacilityService;
import com.atlas.model.map.ForestGrowthService;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.GarageService;
import com.atlas.model.map.InvalidRoadConnectionException;
import com.atlas.model.map.InvalidTilePlacementException;
import com.atlas.model.map.RoadService;
import com.atlas.model.map.Stop;
import com.atlas.model.map.StopService;
import com.atlas.model.map.Tile;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.route.RouteService;
import com.atlas.model.simulation.SimulationClock;
import com.atlas.model.simulation.TimeSpeed;
import com.atlas.model.vehicle.Bus;
import com.atlas.model.vehicle.FreightTruck;
import com.atlas.model.vehicle.Minivan;
import com.atlas.model.vehicle.Truck;
import com.atlas.model.vehicle.Vehicle;
import com.atlas.model.vehicle.VehicleService;
import com.atlas.model.vehicle.VehicleType;
import com.atlas.persistence.GameStateMapper;
import com.atlas.persistence.SaveData;
import com.atlas.persistence.SaveManager;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ImageIcon;

public class GameScreen extends JFrame {

    private static final long LOW_CAPITAL_THRESHOLD = 20_000;

    private static final Color TOAST_WARN = new Color(245, 175, 70);
    private static final Color TOAST_INFO = new Color(90, 170, 230);

    private static final int ICON_SIZE = 14;
    private static final int MIN_MAP_WIDTH = 54;
    private static final int MIN_MAP_HEIGHT = 35;
    private static final int ESTIMATED_INSPECTOR_WIDTH = 260;
    private static final int ESTIMATED_HUD_HEIGHT = 52;
    private static final int MAP_VIEW_MARGIN = 24;

    private JLabel capitalLabel;
    private JLabel moneyDeltaLabel;
    private Timer moneyDeltaTimer;
    private long pendingDelta = 0L;
    private long deltaShownAt = 0L;
    private long lastCapital = 0L;
    private boolean fullscreen = false;
    private boolean gameOver = false;
    private TimeSpeed lastActiveSpeed = TimeSpeed.NORMAL;

    private final SimulationClock clock;
    private MapPanel mapPanel;
    private MinimapPanel minimapPanel;
    private boolean roadToolActive = false;
    private boolean stopToolActive = false;
    private boolean routeToolActive = false;
    private boolean garageToolActive = false;
    private boolean selectToolActive = false;

    private boolean bridgeToolActive = false;
    private BridgeService bridgeService;
    private JButton bridgeBtn;
    private JComboBox<BridgeType> bridgeTypeCombo;

    private JPanel inspectorBody;
    private JButton inspectorUnpinBtn;
    private Integer hoverInspectorX;
    private Integer hoverInspectorY;

    private final List<Stop> selectedStops = new ArrayList<>();

    private RoadService roadService;
    private Economy economy;
    private GameMap gameMap;
    private RouteService routeService;
    private VehicleService vehicleService;
    private StopService stopService;
    private GarageService garageService;
    private FacilityService facilityService;
    private CityService cityService;
    private ForestGrowthService forestGrowthService;

    private JButton roadBtn;
    private JButton stopBtn;
    private JButton routeBtn;
    private JButton selectBtn;
    private JButton garageBtn;
    private JButton confirmRouteBtn;
    private JButton pauseBtn;
    private JComboBox<TimeSpeed> speedCombo;
    private JButton assignBtn;

    private boolean inspectorPinned = false;

    private final DefaultComboBoxModel<Vehicle> vehicleComboModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<Route> routeComboModel = new DefaultComboBoxModel<>();

    private final SaveManager saveManager = new SaveManager();

    public GameScreen() {
        this(null);
    }

    public GameScreen(SaveData save) {
        setTitle("Atlas");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        GameMap map = createResponsiveMap();
        this.gameMap = map;
        this.economy = new Economy();
        this.roadService = new RoadService(map, economy);
        this.bridgeService = new BridgeService(map, economy);
        stopService = new StopService(map);
        garageService = new GarageService(map, economy);
        // Register garages that GameMap pre-places as tiles (top-left corner = no GARAGE above or to the left)
        for (int gx = 0; gx < map.getWidth(); gx++) {
            for (int gy = 0; gy < map.getHeight(); gy++) {
                if (map.getTile(gx, gy).getType() == TileType.GARAGE) {
                    boolean noN = !map.isInBounds(gx, gy - 1)
                            || map.getTile(gx, gy - 1).getType() != TileType.GARAGE;
                    boolean noW = !map.isInBounds(gx - 1, gy)
                            || map.getTile(gx - 1, gy).getType() != TileType.GARAGE;
                    if (noN && noW) {
                        garageService.registerGarage(new com.atlas.model.map.Garage(gx, gy));
                    }
                }
            }
        }
        routeService = new RouteService(map);
        vehicleService = new VehicleService(map, economy);
        facilityService = new FacilityService(map);
        cityService = new CityService(map);
        forestGrowthService = new ForestGrowthService(map);

        mapPanel = new MapPanel(map);
        minimapPanel = new MinimapPanel(map, mapPanel);
        mapPanel.setVehicles(vehicleService.getVehicles());
        mapPanel.setRoutes(routeService.getRoutes());
        minimapPanel.setVehicles(vehicleService.getVehicles());
        add(mapPanel, BorderLayout.CENTER);

        clock = new SimulationClock();
        clock.register(vehicleService);
        clock.register(facilityService);
        clock.register(cityService);
        clock.register(forestGrowthService);
        clock.register(tickNumber -> SwingUtilities.invokeLater(mapPanel::repaint));

        if (save == null) {
            initializeStarterNetworkAndFleet(map);
            clock.setSpeed(TimeSpeed.NORMAL);
        } else {
            GameStateMapper.restore(save, map, economy, clock,
                    stopService, garageService, routeService, vehicleService);
            if (clock.getSpeed() != TimeSpeed.PAUSED) {
                lastActiveSpeed = clock.getSpeed();
            }
        }
        this.lastCapital = economy.getCapital();

        JPanel hud = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        hud.setBackground(new Color(30, 40, 55));

        capitalLabel = new JLabel();
        updateCapitalLabel(economy.getCapital());

        moneyDeltaLabel = new JLabel(" ");
        moneyDeltaLabel.setFont(capitalLabel.getFont().deriveFont(java.awt.Font.BOLD, 13f));
        moneyDeltaLabel.setForeground(new Color(0, 0, 0, 0));
        moneyDeltaLabel.setPreferredSize(new Dimension(110, 18));

        speedCombo = new JComboBox<>(new DefaultComboBoxModel<>(new TimeSpeed[] {
                TimeSpeed.NORMAL, TimeSpeed.FAST, TimeSpeed.VERY_FAST
        }));
        speedCombo.setBackground(new Color(60, 80, 100));
        speedCombo.setForeground(Color.WHITE);
        speedCombo.setPreferredSize(new Dimension(64, 28));
        speedCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                if (value instanceof TimeSpeed ts) {
                    setText(labelForSpeed(ts));
                }
                return this;
            }
        });
        TimeSpeed initialSpeed = clock.getSpeed() == TimeSpeed.PAUSED
                ? lastActiveSpeed : clock.getSpeed();
        speedCombo.setSelectedItem(initialSpeed);
        speedCombo.addActionListener(e -> {
            TimeSpeed s = (TimeSpeed) speedCombo.getSelectedItem();
            if (s == null) return;
            lastActiveSpeed = s;
            clock.setSpeed(s);
            syncPauseBtn();
        });

        pauseBtn = createHudButton("");
        pauseBtn.setPreferredSize(new Dimension(40, 28));
        pauseBtn.addActionListener(e -> {
            if (clock.getSpeed() == TimeSpeed.PAUSED) {
                TimeSpeed s = (TimeSpeed) speedCombo.getSelectedItem();
                if (s == null) s = lastActiveSpeed;
                lastActiveSpeed = s;
                clock.setSpeed(s);
            } else {
                clock.setSpeed(TimeSpeed.PAUSED);
            }
            syncPauseBtn();
        });
        syncPauseBtn();

        JButton saveBtn = createHudButton("Save (Ctrl+S)");
        saveBtn.setToolTipText("Save with a chosen name");
        saveBtn.addActionListener(e -> saveAs());

        JButton quickSaveBtn = createHudButton("Quick Save (F5)");
        quickSaveBtn.setToolTipText("Quick save to the single quick-save slot");
        quickSaveBtn.addActionListener(e -> quickSave());

        JButton loadBtn = createHudButton("Load (Ctrl+L)");
        loadBtn.setToolTipText("Open load screen (F9 reloads the quick save directly)");
        loadBtn.addActionListener(e -> openLoadScreen());

        roadBtn = createToolButton("Road");
        stopBtn = createToolButton("Stop");
        routeBtn = createToolButton("Route");
        garageBtn = createToolButton("Garage");
        confirmRouteBtn = createToolButton("Confirm Route");
        selectBtn = createToolButton("Select");
        bridgeBtn = createToolButton("Bridge");

        bridgeBtn.addActionListener(e -> {
            setActiveTool();
            bridgeToolActive = true;
            bridgeBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(false);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
            mapPanel.showToast("Click water between road banks to build a bridge.", TOAST_INFO);
        });

        garageBtn.addActionListener(e -> {
            setActiveTool();
            garageToolActive = true;
            garageBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(false);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
        });

        confirmRouteBtn.setVisible(false);

        roadBtn.addActionListener(e -> {
            setActiveTool();
            roadToolActive = true;
            roadBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(false);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
            mapPanel.setLeftDragPans(false);
        });

        stopBtn.addActionListener(e -> {
            setActiveTool();
            stopToolActive = true;
            stopBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(false);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
        });

        routeBtn.addActionListener(e -> {
            setActiveTool();
            routeToolActive = true;
            routeBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(true);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
            mapPanel.showToast("Click stops to build a route.", TOAST_INFO);
        });

        selectBtn.addActionListener(e -> {
            setActiveTool();
            selectToolActive = true;
            selectBtn.setBackground(new Color(140, 140, 40));
            confirmRouteBtn.setVisible(false);
            selectedStops.clear();
            mapPanel.setPreviewStops(selectedStops);
            refreshInspector();
        });

        confirmRouteBtn.addActionListener(e -> {
            if (selectedStops.size() < 2) {
                mapPanel.showToast("A route needs at least 2 stops.", TOAST_WARN);
                return;
            }
            try {
                routeService.createRoute(new ArrayList<>(selectedStops));
                selectedStops.clear();
                mapPanel.setPreviewStops(selectedStops);
                setActiveTool();
                confirmRouteBtn.setVisible(false);
                refreshAssignmentModels();
                mapPanel.showToast("Route created.", TOAST_INFO);
            } catch (Exception ex) {
                mapPanel.showToast(ex.getMessage(), TOAST_WARN);
            }
        });

        JComboBox<Vehicle> vehicleCombo = createComboBox(vehicleComboModel);
        JComboBox<Route> routeCombo = createComboBox(routeComboModel);
        vehicleCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                if (value instanceof Vehicle v) {
                    setText(vehicleShortLabel(v));
                }
                return this;
            }
        });
        routeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                if (value instanceof Route r) {
                    setText(r.getName());
                }
                return this;
            }
        });

        bridgeTypeCombo = createComboBox(new DefaultComboBoxModel<>(BridgeType.values()));
        bridgeTypeCombo.setPreferredSize(new Dimension(210, 28));
        bridgeTypeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean isSelected,
                    boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

                if (value instanceof BridgeType b) {
                    setText(b.getDisplayName() + " €"
                            + String.format("%,d", b.getCostPerTile())
                            + "/t max " + b.getMaxDistance()
                            + " spd " + b.getSpeedLimit());
                }

                return this;
            }
        });
        vehicleCombo.setPreferredSize(new Dimension(90, 28));
        routeCombo.setPreferredSize(new Dimension(90, 28));

        vehicleCombo.addActionListener(e ->
                mapPanel.setSelectedVehicle((Vehicle) vehicleCombo.getSelectedItem()));
        routeCombo.addActionListener(e ->
                mapPanel.setSelectedRoute((Route) routeCombo.getSelectedItem()));

        refreshAssignmentModels();
        mapPanel.setSelectedVehicle((Vehicle) vehicleCombo.getSelectedItem());
        mapPanel.setSelectedRoute((Route) routeCombo.getSelectedItem());

        assignBtn = createToolButton("Assign");
        assignBtn.addActionListener(e -> {
            Vehicle selectedVehicle = (Vehicle) vehicleCombo.getSelectedItem();
            Route selectedRoute = (Route) routeCombo.getSelectedItem();

            if (selectedVehicle == null || selectedRoute == null) {
                mapPanel.showToast("Select both a vehicle and a route.", TOAST_WARN);
                return;
            }

            vehicleService.assignRoute(selectedVehicle, selectedRoute);
            mapPanel.repaint();

            mapPanel.showToast("Assigned " + selectedVehicle.getType()
                    + " to " + selectedRoute.getName() + ".", TOAST_INFO);
        });

        JButton refreshBtn = createToolButton("");
        refreshBtn.setIcon(refreshIcon(ICON_SIZE));
        refreshBtn.setToolTipText("Refresh vehicle/route lists");
        refreshBtn.setPreferredSize(new Dimension(36, 28));
        refreshBtn.addActionListener(e -> refreshAssignmentModels());

        hud.add(capitalLabel);
        hud.add(moneyDeltaLabel);
        hud.add(speedCombo);
        hud.add(pauseBtn);
        hud.add(Box.createHorizontalStrut(8));
        hud.add(selectBtn);
        hud.add(roadBtn);
        hud.add(bridgeBtn);
        hud.add(bridgeTypeCombo);
        hud.add(stopBtn);
        hud.add(routeBtn);
        hud.add(confirmRouteBtn);
        hud.add(garageBtn);
        hud.add(Box.createHorizontalStrut(8));
        hud.add(vehicleCombo);
        hud.add(routeCombo);
        hud.add(assignBtn);
        hud.add(refreshBtn);
        hud.add(Box.createHorizontalStrut(8));
        hud.add(saveBtn);
        hud.add(quickSaveBtn);
        hud.add(loadBtn);
        add(hud, BorderLayout.NORTH);

        add(buildInspectorSidebar(), BorderLayout.EAST);

        mapPanel.setTileClickListener((tileX, tileY) -> {
            if (gameOver)
                return;
            if (roadToolActive) {
                TileType type = gameMap.getTile(tileX, tileY).getType();
                if (type != TileType.EMPTY && type != TileType.FOREST) {
                    mapPanel.showToast("Can't build here", TOAST_WARN);
                    return;
                }
                try {
                    roadService.buildRoad(tileX, tileY);
                    mapPanel.suppressHoverForTile(tileX, tileY);
                    mapPanel.repaint();
                } catch (InvalidTilePlacementException ex) {
                    mapPanel.showToast(ex.getMessage(), TOAST_WARN);
                } catch (InvalidRoadConnectionException ex) {
                    mapPanel.showToast(ex.getMessage(), TOAST_WARN);
                } catch (InsufficientFundsException ex) {
                    mapPanel.showToast("Insufficient funds to build a road.", TOAST_WARN);
                }
            } else if (bridgeToolActive) {
            BridgeType selectedType = selectedBridgeType();

            try {
                BridgeService.BridgeBuildResult result =
                        bridgeService.buildBridge(tileX, tileY, selectedType);

                mapPanel.suppressHoverForTile(tileX, tileY);
                mapPanel.repaint();

                mapPanel.showToast(
                        result.bridgeType().getDisplayName()
                                + " bridge built (" + result.distance() + " tiles, -"
                                + formatMoney(result.totalCost()) + ").",
                        TOAST_INFO
                );
            } catch (InvalidBridgePlacementException ex) {
                mapPanel.showToast(ex.getMessage(), TOAST_WARN);
            } catch (InsufficientFundsException ex) {
                mapPanel.showToast("Insufficient funds to build this bridge.", TOAST_WARN);
            }
            } else if (stopToolActive) {
                try {
                    stopService.placeStop(tileX, tileY);
                    mapPanel.suppressHoverForTile(tileX, tileY);
                    mapPanel.repaint();
                } catch (InvalidTilePlacementException ex) {
                    mapPanel.showToast(ex.getMessage(), TOAST_WARN);
                }
            } else if (routeToolActive) {
                Stop existing = stopService.getStopAt(tileX, tileY);
                if (existing == null) {
                    mapPanel.showToast("Click a yellow stop tile to add it.", TOAST_WARN);
                } else if (selectedStops.contains(existing)) {
                    selectedStops.remove(existing);
                    mapPanel.setPreviewStops(selectedStops);
                    mapPanel.showToast("Removed " + existing.getName() + " from route.",
                            TOAST_INFO);
                } else if (selectedStops.isEmpty()) {
                    selectedStops.add(existing);
                    mapPanel.setPreviewStops(selectedStops);
                } else {
                    Stop last = selectedStops.get(selectedStops.size() - 1);
                    boolean reachable = mapPanel.isRoadConnected(
                            last.getX(), last.getY(),
                            existing.getX(), existing.getY());
                    if (reachable) {
                        selectedStops.add(existing);
                        mapPanel.setPreviewStops(selectedStops);
                    } else {
                        mapPanel.showToast(
                                "No road connects " + last.getName()
                                        + " to " + existing.getName() + ".",
                                TOAST_WARN);
                    }
                }
            } else if (garageToolActive) {
                // Clicking an existing garage while in build mode opens the purchase dialog
                if (gameMap.getTile(tileX, tileY).getType() == TileType.GARAGE) {
                    showGaragePurchaseDialog(tileX, tileY);
                } else {
                    try {
                        garageService.buildGarage(tileX, tileY);
                        mapPanel.suppressHoverForTile(tileX, tileY);
                        mapPanel.repaint();
                    } catch (InvalidTilePlacementException ex) {
                        mapPanel.showToast(ex.getMessage(), TOAST_WARN);
                    } catch (InsufficientFundsException ex) {
                        mapPanel.showToast("Insufficient funds to build a garage (\u20AC5,000).",
                                TOAST_WARN);
                    }
                }
            } else if (selectToolActive) {
                inspectorPinned = true;
                hoverInspectorX = tileX;
                hoverInspectorY = tileY;
                mapPanel.setPinnedTile(tileX, tileY);
                refreshInspector();
            }
        });

        mapPanel.setTileDragListener((tileX, tileY) -> {
            if (gameOver)
                return;
            if (!roadToolActive)
                return;
            TileType type = gameMap.getTile(tileX, tileY).getType();
            if (type != TileType.EMPTY && type != TileType.FOREST) {
                return;
            }
            try {
                roadService.buildRoad(tileX, tileY);
                mapPanel.suppressHoverForTile(tileX, tileY);
                mapPanel.repaint();
            } catch (InvalidTilePlacementException | InvalidRoadConnectionException | InsufficientFundsException ignored) {
            }
        });

        mapPanel.setHoverEvaluator((tileX, tileY) -> evaluateHover(tileX, tileY));

        mapPanel.setTileHoverListener((tx, ty) -> {
            if (inspectorPinned) return;
            hoverInspectorX = tx;
            hoverInspectorY = ty;
            refreshInspector();
        });

        economy.addListener(new EconomyListener() {
            @Override
            public void onCapitalChanged(long newCapital) {
                SwingUtilities.invokeLater(() -> {
                    long delta = newCapital - lastCapital;
                    lastCapital = newCapital;
                    updateCapitalLabel(newCapital);
                    if (delta != 0) {
                        showMoneyDelta(delta);
                    }
                });
            }

            @Override
            public void onBankruptcy() {
                SwingUtilities.invokeLater(() -> triggerGameOver());
            }
        });

        JComponent root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleFullscreen");
        root.getActionMap().put("toggleFullscreen", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleFullscreen();
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "exitFullscreen");
        root.getActionMap().put("exitFullscreen", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (fullscreen)
                    toggleFullscreen();
            }
        });

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "quickSave");
        root.getActionMap().put("quickSave", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                quickSave();
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "quickLoad");
        root.getActionMap().put("quickLoad", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                quickLoad();
            }
        });

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK),
                        "saveAs");
        root.getActionMap().put("saveAs", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveAs();
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK),
                        "loadBrowser");
        root.getActionMap().put("loadBrowser", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openLoadScreen();
            }
        });

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                clock.shutdown();
            }
        });

        selectToolActive = true;
        selectBtn.setBackground(new Color(140, 140, 40));
        refreshInspector();

        setVisible(true);
    }

        private GameMap createResponsiveMap() {
        Rectangle usableBounds = GraphicsEnvironment
            .getLocalGraphicsEnvironment()
            .getMaximumWindowBounds();

        int usableMapWidthPx = Math.max(400,
            usableBounds.width - ESTIMATED_INSPECTOR_WIDTH - MAP_VIEW_MARGIN);
        int usableMapHeightPx = Math.max(300,
            usableBounds.height - ESTIMATED_HUD_HEIGHT - MAP_VIEW_MARGIN);

        int widthInTiles = Math.max(MIN_MAP_WIDTH, usableMapWidthPx / MapPanel.MIN_TILE_SIZE);
        int heightInTiles = Math.max(MIN_MAP_HEIGHT, usableMapHeightPx / MapPanel.MIN_TILE_SIZE);

        // Keep the full world larger than the viewport so camera panning is always meaningful.
        widthInTiles = Math.max(100, (int) Math.ceil(widthInTiles * 1.6));
        heightInTiles = Math.max(55, (int) Math.ceil(heightInTiles * 1.6));

        return new GameMap(widthInTiles, heightInTiles);
        }

    private String labelForSpeed(TimeSpeed speed) {
        return switch (speed) {
            case NORMAL -> "1x";
            case FAST -> "2x";
            case VERY_FAST -> "4x";
            case PAUSED -> "\u2014";
        };
    }


    private static Icon playIcon(final int size) {
        return new Icon() {
            @Override public int getIconWidth()  { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                int pad = Math.max(1, size / 6);
                int[] xs = { x + pad,        x + size - pad, x + pad };
                int[] ys = { y + pad,        y + size / 2,   y + size - pad };
                g2.fillPolygon(xs, ys, 3);
                g2.dispose();
            }
        };
    }

    private static Icon pauseIcon(final int size) {
        return new Icon() {
            @Override public int getIconWidth()  { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(Color.WHITE);
                int pad  = Math.max(1, size / 6);
                int barW = Math.max(2, size / 4);
                int gap  = Math.max(2, size / 5);
                int barH = size - pad * 2;
                int firstX = x + (size - (barW * 2 + gap)) / 2;
                g2.fillRect(firstX,            y + pad, barW, barH);
                g2.fillRect(firstX + barW + gap, y + pad, barW, barH);
                g2.dispose();
            }
        };
    }

    private static Icon refreshIcon(final int size) {
        return new Icon() {
            @Override public int getIconWidth()  { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(Math.max(1.4f, size / 7f),
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int pad = Math.max(2, size / 5);
                int d   = size - pad * 2;
                g2.drawArc(x + pad, y + pad, d, d, 135, -270);
                int cx = x + size / 2;
                int cy = y + size / 2;
                double r = d / 2.0;
                double theta = Math.toRadians(45);
                int ex = (int) Math.round(cx + r * Math.cos(theta));
                int ey = (int) Math.round(cy - r * Math.sin(theta));
                int t = Math.max(2, size / 3);
                int[] xs = { ex - t, ex + t / 2, ex };
                int[] ys = { ey - t / 2, ey - t / 2, ey + t - 1 };
                g2.fillPolygon(xs, ys, 3);
                g2.dispose();
            }
        };
    }

    private void syncPauseBtn() {
        if (pauseBtn == null) return;
        if (clock.getSpeed() == TimeSpeed.PAUSED) {
            pauseBtn.setIcon(playIcon(ICON_SIZE));
            pauseBtn.setToolTipText("Resume");
        } else {
            pauseBtn.setIcon(pauseIcon(ICON_SIZE));
            pauseBtn.setToolTipText("Pause");
        }
    }

    private String vehicleShortLabel(Vehicle v) {
        int n = 0;
        for (Vehicle x : vehicleService.getVehicles()) {
            if (x.getType() == v.getType()) {
                n++;
                if (x == v) break;
            }
        }
        String type = v.getType().toString();
        String pretty = type.isEmpty()
                ? type
                : type.charAt(0) + type.substring(1).toLowerCase();
        return pretty + " " + n;
    }


    private void setActiveTool() {
        roadToolActive = false;
        stopToolActive = false;
        routeToolActive = false;
        garageToolActive = false;
        selectToolActive = false;
        inspectorPinned = false;
        bridgeToolActive = false;
        roadBtn.setBackground(new Color(60, 80, 100));
        stopBtn.setBackground(new Color(60, 80, 100));
        routeBtn.setBackground(new Color(60, 80, 100));
        selectBtn.setBackground(new Color(60, 80, 100));
        garageBtn.setBackground(new Color(60, 80, 100));
        bridgeBtn.setBackground(new Color(60, 80, 100));
        if (mapPanel != null) {
            mapPanel.setLeftDragPans(true);
            mapPanel.setPinnedTile(null, null);
            mapPanel.repaint();
        }
        refreshInspector();
    }

    private void triggerGameOver() {
        if (gameOver)
            return;
        gameOver = true;
        clock.setSpeed(TimeSpeed.PAUSED);

        capitalLabel.setText("BANKRUPT \u2014 GAME OVER");
        capitalLabel.setForeground(new Color(255, 90, 90));

        JButton[] toDisable = { roadBtn, bridgeBtn, stopBtn, routeBtn, selectBtn, garageBtn,
                confirmRouteBtn, pauseBtn };
        for (JButton btn : toDisable) {
            if (btn != null)
                btn.setEnabled(false);
        }
        if (speedCombo != null)
            speedCombo.setEnabled(false);
        if (assignBtn != null)
            assignBtn.setEnabled(false);

        setActiveTool();

        int choice = ModernDialog.showChoice(this,
                "Game Over",
                "You are bankrupt!",
                ModernDialog.Level.GAME_OVER,
                new String[] { "Exit", "Play Again" },
                1);

        if (choice == 1) {
            playAgain();
        }
    }

    /**
     * Builds the starter road network and assigns one vehicle to each of four
     * routes so that all 6 cities and all 8 facilities are covered on day 1.
     *
     * Route layout (all roads run along the map's flat y-corridors):
     *   Route 1 (Bus)         — Cities A→B via top corridor y=1
     *   Route 2 (Minivan)     — Cities D→C→E2 via mid corridor y=35
     *   Route 3 (Truck)       — Mine1→ForestCamp2→ForestCamp1→Mine2 via y=12
     *   Route 4 (FreightTruck)— SteelMill2→PaperMill1→PaperMill2→SteelMill1 + City E1
     */
    private void initializeStarterNetworkAndFleet(GameMap map) {
        // ── Route 1: Bus — City A (2,2,10×5) ↔ City B (81,12,7×9) ──────────
        // Corridor: y=1 from x=12 to x=88, verticals down to city edges
        buildHRoad(map, 12, 88, 1);
        buildVRoad(map, 12, 1, 7);
        buildVRoad(map, 88, 1, 12);
        Stop sA1 = makeStop(map, 12, 7, "City A North");
        sA1.linkTo(map.getCities().get(0));
        Stop sB1 = makeStop(map, 88, 12, "City B East");
        sB1.linkTo(map.getCities().get(1));
        Route route1 = routeService.createRoute(List.of(sA1, sB1));
        Bus bus = new Bus(12, 7);
        vehicleService.addVehicle(bus);
        vehicleService.assignRoute(bus, route1);

        // ── Route 2: Minivan — City D ↔ City E2 ↔ City C ───────────────────
        // Corridor y=38
        buildHRoad(map, 19, 80, 38);
        buildVRoad(map, 19, 37, 38);
        buildVRoad(map, 53, 35, 38);
        buildVRoad(map, 48, 38, 51);
        Stop sD = makeStop(map, 19, 37, "City D South");
        sD.linkTo(map.getCities().get(3));
        Stop sE2 = makeStop(map, 53, 35, "City E2 South");
        sE2.linkTo(map.getCities().get(5));
        Stop sC = makeStop(map, 48, 51, "City C North");
        sC.linkTo(map.getCities().get(2));
        Route route2 = routeService.createRoute(List.of(sD, sE2, sC));
        Minivan minivan = new Minivan(19, 37);
        vehicleService.addVehicle(minivan);
        vehicleService.assignRoute(minivan, route2);

        // ── Route 3: Truck — Mine1 ↔ ForestCamp2 ↔ ForestCamp1 ↔ Mine2 ─────
        // Corridor y=12
        buildHRoad(map, 8, 80, 12);
        buildVRoad(map, 8, 12, 25);
        buildVRoad(map, 29, 8, 12);
        buildVRoad(map, 40, 12, 17);
        buildVRoad(map, 69, 10, 12);
        Stop sMine1 = makeStop(map, 8, 25, "Mine 1 Stop");
        sMine1.linkTo(map.getFacilities().get(0));
        Stop sForest2 = makeStop(map, 29, 11, "Forest Camp 2 Stop");
        sForest2.linkTo(map.getFacilities().get(3));
        Stop sForest1 = makeStop(map, 40, 17, "Forest Camp 1 Stop");
        sForest1.linkTo(map.getFacilities().get(2));
        Stop sMine2 = makeStop(map, 69, 12, "Mine 2 Stop");
        sMine2.linkTo(map.getFacilities().get(1));
        Route route3 = routeService.createRoute(List.of(sMine1, sForest2, sForest1, sMine2));
        Truck truck = new Truck(8, 25);
        vehicleService.addVehicle(truck);
        vehicleService.assignRoute(truck, route3);

        // ── Route 4: FreightTruck — SteelMill2 ↔ PaperMill1 ↔ PaperMill2 ↔ SteelMill1 ↔ City E1 ──
        buildHRoad(map, 3, 79, 7);
        // Bypass Garage 2 (tiles x=14-16, y=6-7): connect the two halves of y=7 via y=5 above it
        buildHRoad(map, 12, 17, 5);
        buildVRoad(map, 17, 5, 7);
        buildVRoad(map, 79, 3, 7);
        buildVRoad(map, 52, 2, 7);
        buildVRoad(map, 3, 7, 48);
        buildVRoad(map, 83, 2, 52);
        buildVRoad(map, 80, 46, 52);
        buildHRoad(map, 80, 83, 52);
        Stop sSteelMill2 = makeStop(map, 79, 7, "Steel Mill 2 Stop");
        sSteelMill2.linkTo(map.getFacilities().get(5));
        Stop sPaperMill1 = makeStop(map, 52, 7, "Paper Mill 1 Stop");
        sPaperMill1.linkTo(map.getFacilities().get(6));
        Stop sPaperMill2 = makeStop(map, 3, 48, "Paper Mill 2 Stop");
        sPaperMill2.linkTo(map.getFacilities().get(7));
        Stop sSteelMill1 = makeStop(map, 80, 52, "Steel Mill 1 Stop");
        sSteelMill1.linkTo(map.getFacilities().get(4));
        Stop sCityE1 = makeStop(map, 83, 33, "City E1 Stop");
        sCityE1.linkTo(map.getCities().get(4));
        Route route4 = routeService.createRoute(List.of(sSteelMill2, sPaperMill1, sPaperMill2, sSteelMill1, sCityE1));
        FreightTruck freightTruck = new FreightTruck(79, 7);
        vehicleService.addVehicle(freightTruck);
        vehicleService.assignRoute(freightTruck, route4);
    }

    private void buildHRoad(GameMap map, int x0, int x1, int y) {
    int lo = Math.min(x0, x1);
    int hi = Math.max(x0, x1);

    for (int x = lo; x <= hi; x++) {
        if (!map.isInBounds(x, y)) {
            continue;
        }

        TileType type = map.getTile(x, y).getType();

        if (type == TileType.EMPTY || type == TileType.FOREST) {
            map.setTileType(x, y, TileType.ROAD);
        } else if (type == TileType.WATER) {
            map.setBridge(x, y, BridgeType.STEEL);
        }
    }
}

private void buildVRoad(GameMap map, int x, int y0, int y1) {
    int lo = Math.min(y0, y1);
    int hi = Math.max(y0, y1);

    for (int y = lo; y <= hi; y++) {
        if (!map.isInBounds(x, y)) {
            continue;
        }

        TileType type = map.getTile(x, y).getType();

        if (type == TileType.EMPTY || type == TileType.FOREST) {
            map.setTileType(x, y, TileType.ROAD);
        } else if (type == TileType.WATER) {
            map.setBridge(x, y, BridgeType.STEEL);
        }
    }
}

    private Stop makeStop(GameMap map, int x, int y, String name) {
        map.setTileType(x, y, TileType.STOP);
        Stop s = new Stop(x, y, name);
        stopService.registerStop(s);
        return s;
    }

    private void playAgain() {
        clock.shutdown();
        dispose();
        SwingUtilities.invokeLater(GameScreen::new);
    }

    private void quickSave() {
        if (gameOver) {
            mapPanel.showToast("Game over \u2014 nothing to save.", TOAST_WARN);
            return;
        }
        try {
            SaveData snapshot = GameStateMapper.capture(
                    gameMap, economy, clock,
                    stopService, garageService, routeService, vehicleService,
                    stopService.getStopCounter(), routeService.getRouteCounter());
            saveManager.quickSave(snapshot);
            mapPanel.showToast("Quick saved.", TOAST_INFO);
        } catch (Exception ex) {
            mapPanel.showToast("Quick save failed: " + ex.getMessage(), TOAST_WARN);
        }
    }

    private void saveAs() {
        if (gameOver) {
            mapPanel.showToast("Game over, nothing to save.", TOAST_WARN);
            return;
        }
        String suggested = SaveManager.timestampedName();
        String name = JOptionPane.showInputDialog(this,
                "Save name:", suggested);
        if (name == null || name.isBlank()) return;
        try {
            SaveData snapshot = GameStateMapper.capture(
                    gameMap, economy, clock,
                    stopService, garageService, routeService, vehicleService,
                    stopService.getStopCounter(), routeService.getRouteCounter());
            saveManager.save(snapshot, name);
            mapPanel.showToast("Saved as '" + name + "'.", TOAST_INFO);
        } catch (Exception ex) {
            mapPanel.showToast("Save failed: " + ex.getMessage(), TOAST_WARN);
        }
    }

    private void openLoadScreen() {
        clock.shutdown();
        dispose();
        SwingUtilities.invokeLater(LoadGameScreen::new);
    }

    private void quickLoad() {
        java.nio.file.Path path = saveManager.pathFor(SaveManager.QUICK_SAVE_NAME);
        if (!java.nio.file.Files.exists(path)) {
            mapPanel.showToast("No quick save found.", TOAST_WARN);
            return;
        }
        SaveData snapshot;
        try {
            snapshot = saveManager.load(path);
        } catch (Exception ex) {
            mapPanel.showToast("Quick load failed: " + ex.getMessage(), TOAST_WARN);
            return;
        }
        clock.shutdown();
        dispose();
        final SaveData loaded = snapshot;
        SwingUtilities.invokeLater(() -> new GameScreen(loaded));
    }

    private void toggleFullscreen() {
        GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (!fullscreen) {
            dispose();
            setUndecorated(true);
            setVisible(true);
            if (gd.isFullScreenSupported()) {
                gd.setFullScreenWindow(this);
            } else {
                setExtendedState(JFrame.MAXIMIZED_BOTH);
            }
            fullscreen = true;
        } else {
            gd.setFullScreenWindow(null);
            dispose();
            setUndecorated(false);
            setVisible(true);
            setExtendedState(JFrame.MAXIMIZED_BOTH);
            fullscreen = false;
        }
    }

    private MapPanel.HoverInfo evaluateHover(int tileX, int tileY) {
        if (!gameMap.isInBounds(tileX, tileY))
            return null;
        TileType type = gameMap.getTile(tileX, tileY).getType();

        if (roadToolActive) {
            return switch (type) {
                case CITY, FACILITY, WATER, ROAD, STOP, BRIDGE, GARAGE ->
                    new MapPanel.HoverInfo(false, "Can't build here");
                case FOREST -> {
                    long cost = RoadService.FOREST_CLEARING_COST;
                    boolean afford = economy.getCapital() >= cost;
                    yield new MapPanel.HoverInfo(afford, (afford ? "-" : "Need ") + formatMoney(cost) + " (forest)");
                }
                case EMPTY -> {
                    long cost = RoadService.ROAD_COST;
                    boolean afford = economy.getCapital() >= cost;
                    yield new MapPanel.HoverInfo(afford, (afford ? "-" : "Need ") + formatMoney(cost));
                }
            };
        }
        if (garageToolActive) {
            for (int dx = 0; dx < GarageService.GARAGE_WIDTH; dx++) {
                for (int dy = 0; dy < GarageService.GARAGE_HEIGHT; dy++) {
                    int nx = tileX + dx;
                    int ny = tileY + dy;
                    if (!gameMap.isInBounds(nx, ny)
                            || gameMap.getTile(nx, ny).getType() != TileType.EMPTY) {
                        return new MapPanel.HoverInfo(false, "Needs 3\u00D72 empty");
                    }
                }
            }
            long cost = GarageService.GARAGE_COST;
            boolean afford = economy.getCapital() >= cost;
            return new MapPanel.HoverInfo(afford, (afford ? "-" : "Need ") + formatMoney(cost));
        }
        if (stopToolActive) {
            if (type == TileType.STOP) {
                return new MapPanel.HoverInfo(false, "Stop already exists");
            }
            boolean ok = type == TileType.ROAD || type == TileType.BRIDGE;
            return new MapPanel.HoverInfo(ok, ok ? "Place stop" : "Needs a road tile");
        }
        if (routeToolActive) {
            boolean ok = type == TileType.STOP;
            return new MapPanel.HoverInfo(ok, ok ? "Add stop to route" : "Click a yellow stop");
        }
        return new MapPanel.HoverInfo(true, null);
    }

    private static String formatMoney(long amount) {
        return "\u20AC" + String.format("%,d", amount);
    }

    private BridgeType selectedBridgeType() {
    Object selected = bridgeTypeCombo == null ? null : bridgeTypeCombo.getSelectedItem();
    return selected instanceof BridgeType type ? type : BridgeType.WOODEN;
    }

    private void showMoneyDelta(long delta) {
        long now = System.currentTimeMillis();
        if (now - deltaShownAt < 1800) {
            pendingDelta += delta;
        } else {
            pendingDelta = delta;
        }
        deltaShownAt = now;

        String sign = pendingDelta >= 0 ? "+" : "-";
        String text = sign + formatMoney(Math.abs(pendingDelta));
        moneyDeltaLabel.setText(text);
        Color base = pendingDelta >= 0 ? new Color(120, 220, 120) : new Color(240, 110, 110);
        moneyDeltaLabel.setForeground(base);

        if (moneyDeltaTimer != null && moneyDeltaTimer.isRunning()) {
            moneyDeltaTimer.stop();
        }
        final long holdUntil = now + 900;
        final long hideAt = now + 1500;
        final Color baseColor = base;
        moneyDeltaTimer = new Timer(40, null);
        moneyDeltaTimer.addActionListener(ev -> {
            long t = System.currentTimeMillis();
            if (t < holdUntil)
                return;
            if (t >= hideAt) {
                moneyDeltaLabel.setText(" ");
                moneyDeltaLabel.setForeground(new Color(0, 0, 0, 0));
                pendingDelta = 0;
                moneyDeltaTimer.stop();
                return;
            }
            int alpha = (int) (255L * (hideAt - t) / (hideAt - holdUntil));
            alpha = Math.max(0, Math.min(255, alpha));
            moneyDeltaLabel.setForeground(new Color(
                    baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha));
        });
        moneyDeltaTimer.start();
    }

    private void refreshAssignmentModels() {
        vehicleComboModel.removeAllElements();
        for (Vehicle vehicle : vehicleService.getVehicles()) {
            vehicleComboModel.addElement(vehicle);
        }
        routeComboModel.removeAllElements();
        for (Route route : routeService.getRoutes()) {
            routeComboModel.addElement(route);
        }
        mapPanel.setRoutes(routeService.getRoutes());
        mapPanel.setSelectedVehicle((Vehicle) vehicleComboModel.getSelectedItem());
        mapPanel.setSelectedRoute((Route) routeComboModel.getSelectedItem());
        mapPanel.repaint();
    }

    private void updateCapitalLabel(long capital) {
        capitalLabel.setText("Capital: \u20AC" + String.format("%,d", capital));
        if (capital < 0) {
            capitalLabel.setForeground(new Color(210, 70, 70));
        } else if (capital < LOW_CAPITAL_THRESHOLD) {
            capitalLabel.setForeground(new Color(240, 170, 70));
        } else {
            capitalLabel.setForeground(new Color(240, 200, 80));
        }
    }

    private JButton createHudButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(new Color(60, 80, 100));
        btn.setForeground(Color.WHITE);
        btn.setOpaque(true);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        return btn;
    }

    private JButton createToolButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(new Color(60, 80, 100));
        btn.setForeground(Color.WHITE);
        btn.setOpaque(true);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        return btn;
    }

    private <T> JComboBox<T> createComboBox(DefaultComboBoxModel<T> model) {
        JComboBox<T> combo = new JComboBox<>(model);
        combo.setBackground(new Color(60, 80, 100));
        combo.setForeground(Color.WHITE);
        return combo;
    }


    private static final Color INSPECTOR_BG = new Color(40, 50, 65);
    private static final Color INSPECTOR_HEADING = new Color(240, 200, 80);
    private static final Color INSPECTOR_MUTED = new Color(180, 190, 200);

    private JPanel buildInspectorSidebar() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setPreferredSize(new Dimension(260, 0));
        wrapper.setBackground(INSPECTOR_BG);
        wrapper.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(INSPECTOR_BG);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        JLabel heading = new JLabel("Inspector");
        heading.setFont(new Font("Arial", Font.BOLD, 15));
        heading.setForeground(INSPECTOR_HEADING);
        header.add(heading, BorderLayout.WEST);

        inspectorUnpinBtn = new JButton("\u00D7");
        inspectorUnpinBtn.setToolTipText("Unpin inspector (resume following the cursor)");
        inspectorUnpinBtn.setFont(new Font("Arial", Font.BOLD, 18));
        inspectorUnpinBtn.setForeground(Color.WHITE);
        inspectorUnpinBtn.setBackground(INSPECTOR_BG);
        inspectorUnpinBtn.setFocusPainted(false);
        inspectorUnpinBtn.setBorderPainted(false);
        inspectorUnpinBtn.setMargin(new java.awt.Insets(0, 6, 0, 6));
        inspectorUnpinBtn.setVisible(false);
        inspectorUnpinBtn.addActionListener(e -> {
            inspectorPinned = false;
            mapPanel.setPinnedTile(null, null);
            refreshInspector();
        });
        header.add(inspectorUnpinBtn, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);

        inspectorBody = new JPanel();
        inspectorBody.setLayout(new BoxLayout(inspectorBody, BoxLayout.Y_AXIS));
        inspectorBody.setBackground(INSPECTOR_BG);
        wrapper.add(inspectorBody, BorderLayout.CENTER);

        JPanel minimapWrapper = new JPanel(new BorderLayout());
        minimapWrapper.setBackground(INSPECTOR_BG);
        minimapWrapper.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel minimapLabel = new JLabel("Minimap");
        minimapLabel.setFont(new Font("Arial", Font.BOLD, 13));
        minimapLabel.setForeground(INSPECTOR_HEADING);
        minimapLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        minimapWrapper.add(minimapLabel, BorderLayout.NORTH);

        if (minimapPanel != null) {
            minimapPanel.setBorder(BorderFactory.createLineBorder(new Color(95, 110, 130), 1));
            minimapPanel.setToolTipText("Click or drag to move the camera");
            minimapWrapper.add(minimapPanel, BorderLayout.CENTER);
        }
        wrapper.add(minimapWrapper, BorderLayout.SOUTH);

        refreshInspector();
        return wrapper;
    }

    private void refreshInspector() {
        if (inspectorBody == null) return;
        inspectorBody.removeAll();
        if (inspectorUnpinBtn != null) {
            inspectorUnpinBtn.setVisible(inspectorPinned);
        }

        if (hoverInspectorX == null || hoverInspectorY == null
                || !gameMap.isInBounds(hoverInspectorX, hoverInspectorY)) {
            inspectorBody.add(inspectorText("Hover a tile to inspect it.",
                    INSPECTOR_MUTED, false));
            if (!selectToolActive) {
                inspectorBody.add(Box.createVerticalStrut(6));
                inspectorBody.add(inspectorText(
                        "Tip: the Select tool lets you click a tile to pin it.",
                        INSPECTOR_MUTED, false));
            }
            inspectorBody.revalidate();
            inspectorBody.repaint();
            return;
        }

        int tx = hoverInspectorX;
        int ty = hoverInspectorY;
        Tile tile = gameMap.getTile(tx, ty);
        TileType type = tile.getType();

        JLabel title = new JLabel(prettyTileType(type));
        title.setFont(new Font("Arial", Font.BOLD, 18));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        inspectorBody.add(title);

        String coordText = String.format("(%d, %d)", tx, ty)
                + (inspectorPinned ? " pinned" : "");
        JLabel coords = new JLabel(coordText);
        coords.setFont(new Font("Arial", Font.PLAIN, 12));
        coords.setForeground(INSPECTOR_MUTED);
        coords.setAlignmentX(Component.LEFT_ALIGNMENT);
        inspectorBody.add(coords);

        inspectorBody.add(Box.createVerticalStrut(10));

        appendTileDetails(tile, type, tx, ty);
        appendOccupants(tx, ty, type);
        appendActions(type, tx, ty);

        inspectorBody.revalidate();
        inspectorBody.repaint();
    }

    private void appendTileDetails(Tile tile, TileType type, int tx, int ty) {
        switch (type) {
            case EMPTY -> inspectorBody.add(inspectorText(
                        "Open ground. Build a road here (-\u20AC"
                            + String.format("%,d", RoadService.ROAD_COST) + ").",
                    Color.WHITE, true));
            case ROAD -> inspectorBody.add(inspectorText(
                    "Road tile. Vehicles travel along connected roads.",
                    Color.WHITE, true));
            case BRIDGE -> {
                BridgeType bridgeType = gameMap.getBridgeTypeAt(tx, ty);

                String details = bridgeType == null
                    ? "Bridge. Lets vehicles cross water like a road."
                    : bridgeType.getDisplayName() + " bridge. Cost €"
                            + String.format("%,d", bridgeType.getCostPerTile())
                            + "/tile, max span " + bridgeType.getMaxDistance()
                            + ", speed limit " + bridgeType.getSpeedLimit() + ".";

                inspectorBody.add(inspectorText(details, Color.WHITE, true));
            }
            case STOP -> {
                Stop stop = stopService.getStopAt(tx, ty);
                inspectorBody.add(inspectorText(
                        "Stop" + (stop != null ? ": " + stop.getName() : ""),
                        Color.WHITE, true));
                if (stop != null) {
                    long routeCount = routeService.getRoutes().stream()
                            .filter(r -> r.getStops().contains(stop))
                            .count();
                    inspectorBody.add(inspectorText(
                            "Serves " + routeCount + " route"
                                    + (routeCount == 1 ? "" : "s") + ".",
                            INSPECTOR_MUTED, true));
                    if (stop.getLinkedFacility() != null) {
                        Facility f = stop.getLinkedFacility();
                        inspectorBody.add(inspectorText(
                                "Linked to " + f.getRole().getDisplayName()
                                        + " at (" + f.getX() + "," + f.getY() + ").",
                                INSPECTOR_MUTED, true));
                    } else if (stop.getLinkedCity() != null) {
                        City c = stop.getLinkedCity();
                        inspectorBody.add(inspectorText(
                                "Linked to " + c.getName()
                                        + " at (" + c.getX() + "," + c.getY() + ").",
                                INSPECTOR_MUTED, true));
                    } else {
                        inspectorBody.add(inspectorText(
                                "Waypoint only \u2014 not adjacent to a city or facility.",
                                INSPECTOR_MUTED, true));
                    }
                }
            }
            case GARAGE -> inspectorBody.add(inspectorText(
                    "Garage. Vehicles can be parked here.",
                    Color.WHITE, true));
            case CITY -> appendCityDetails(tx, ty);
            case FACILITY -> appendFacilityDetails(tx, ty);
            case FOREST -> inspectorBody.add(inspectorText(
                    "Forest (" + tile.getTreeCount() + " trees). "
                                + "Roads here cost an extra \u20AC"
                            + String.format("%,d",
                            RoadService.FOREST_CLEARING_COST - RoadService.ROAD_COST)
                            + " to clear.",
                    Color.WHITE, true));
            case WATER -> inspectorBody.add(inspectorText(
                    "Water. Impassable except where a bridge has been placed.",
                    Color.WHITE, true));
        }
    }

    private void appendCityDetails(int tx, int ty) {
        City city = gameMap.getCityAt(tx, ty);
        if (city == null) {
            inspectorBody.add(inspectorText(
                    "City tile. Demand source for passenger routes.",
                    Color.WHITE, true));
            return;
        }
        inspectorBody.add(inspectorText(
                city.getName(), Color.WHITE, true));
        inspectorBody.add(inspectorText(
                "Demand (units wanted):", INSPECTOR_MUTED, true));
        java.util.Map<com.atlas.model.cargo.CargoType, Double> demand = city.getDemandSnapshot();
        if (demand.isEmpty()) {
            inspectorBody.add(inspectorText(
                    "\u2022 none right now", INSPECTOR_MUTED, true));
        } else {
            for (java.util.Map.Entry<com.atlas.model.cargo.CargoType, Double> e : demand.entrySet()) {
                inspectorBody.add(inspectorText(
                        "\u2022 " + e.getKey().getDisplayName()
                            + " \u2014 " + String.format("%.1f", e.getValue()),
                        Color.WHITE, true));
            }
        }
        inspectorBody.add(inspectorText(
                "Delivered to date: " + city.getPassengersDelivered()
                        + " passengers, " + city.getFreightDelivered() + " freight",
                INSPECTOR_MUTED, true));
    }

    private void appendFacilityDetails(int tx, int ty) {
        Facility facility = gameMap.getFacilityAt(tx, ty);
        if (facility == null) {
            inspectorBody.add(inspectorText(
                    "Facility. Produces cargo for freight routes.",
                    Color.WHITE, true));
            return;
        }
        inspectorBody.add(inspectorText(
                facility.getRole().getDisplayName(), Color.WHITE, true));

        java.util.Set<com.atlas.model.cargo.CargoType> produces = facility.getRole().getProduces();
        java.util.Set<com.atlas.model.cargo.CargoType> consumes = facility.getRole().getConsumes();

        if (!consumes.isEmpty()) {
            StringBuilder sb = new StringBuilder("Consumes: ");
            boolean first = true;
            for (com.atlas.model.cargo.CargoType c : consumes) {
                if (!first) sb.append(", ");
                sb.append(c.getDisplayName());
                first = false;
            }
            inspectorBody.add(inspectorText(sb.toString(), INSPECTOR_MUTED, true));
        }
        if (!produces.isEmpty()) {
            StringBuilder sb = new StringBuilder("Produces: ");
            boolean first = true;
            for (com.atlas.model.cargo.CargoType c : produces) {
                if (!first) sb.append(", ");
                sb.append(c.getDisplayName());
                first = false;
            }
            inspectorBody.add(inspectorText(sb.toString(), INSPECTOR_MUTED, true));
        }

        inspectorBody.add(inspectorText(
                "Stock (max " + Facility.MAX_STOCK_PER_TYPE + "):",
                INSPECTOR_MUTED, true));
        boolean any = false;
        for (com.atlas.model.cargo.CargoType type : com.atlas.model.cargo.CargoType.values()) {
            int stock = facility.getStock(type);
            if (stock <= 0) continue;
            inspectorBody.add(inspectorText(
                    "\u2022 " + type.getDisplayName() + ": " + stock,
                    Color.WHITE, true));
            any = true;
        }
        if (!any) {
            inspectorBody.add(inspectorText(
                    "\u2022 empty", INSPECTOR_MUTED, true));
        }
    }

    private void appendOccupants(int tx, int ty, TileType type) {
        List<Vehicle> onTile = vehicleService.getVehicles().stream()
                .filter(v -> v.getX() == tx && v.getY() == ty)
                .toList();
        if (onTile.isEmpty()) return;

        inspectorBody.add(Box.createVerticalStrut(8));
        inspectorBody.add(inspectorText(
                "Vehicles here (" + onTile.size() + "):",
                INSPECTOR_MUTED, false));
        for (Vehicle v : onTile) {
            BufferedImage vSprite = mapPanel.getSpriteFor(v.getType());
            if (vSprite != null) {
                addInspectorImage(vSprite);
            }
            String line = "\u2022 " + v.getType() + " \u2014 " + v.getState();
            if (v.getRoute() != null) {
                line += " on " + v.getRoute().getName();
            }
            inspectorBody.add(inspectorText(line, Color.WHITE, true));
            if (!v.isEmpty()) {
                inspectorBody.add(inspectorText(
                        "   carrying " + v.getCargoAmount() + " \u00D7 "
                                + v.getCargoType().getDisplayName(),
                        INSPECTOR_MUTED, true));
            }
        }
    }

    private void appendActions(TileType type, int tx, int ty) {
        if (!selectToolActive) {
            inspectorBody.add(Box.createVerticalStrut(10));
            inspectorBody.add(inspectorText(
                    "Activate the Select tool to enable tile actions.",
                    INSPECTOR_MUTED, false));
            return;
        }

        switch (type) {
            case ROAD -> addInspectorAction("Bulldoze road",
                    new Color(180, 70, 70),
                    () -> {
                        if (routeService.isTileUsedByAnyRoute(tx, ty)) {
                            mapPanel.showToast("Can't remove a road used by a route.", TOAST_WARN);
                            return;
                        }
                        roadService.removeRoad(tx, ty);
                        mapPanel.repaint();
                        refreshInspector();
                    });
            case STOP -> {
                Stop stop = stopService.getStopAt(tx, ty);
                boolean safe = stop == null
                        || routeService.getRoutes().stream()
                        .noneMatch(r -> r.getStops().contains(stop));
                JButton btn = addInspectorAction("Remove stop",
                        new Color(180, 70, 70),
                        () -> {
                            if (!safe) {
                                mapPanel.showToast(
                                        "Can't remove a stop that's on a route.",
                                        TOAST_WARN);
                                return;
                            }
                            stopService.removeStop(tx, ty);
                            mapPanel.repaint();
                            refreshInspector();
                        });
                if (!safe) {
                    btn.setToolTipText(
                            "This stop is used by a route \u2014 remove the route first.");
                }
            }
            case EMPTY -> inspectorBody.add(inspectorText(
        "Switch to the Road tool to build here.",
        INSPECTOR_MUTED, false));

            case FOREST -> inspectorBody.add(inspectorText(
            "Switch to the Road tool to clear this forest.",
            INSPECTOR_MUTED, false));

            case GARAGE -> addInspectorAction("Buy vehicle",
            new Color(70, 130, 180),
            () -> showGaragePurchaseDialog(tx, ty));

            case BRIDGE -> addInspectorAction("Remove bridge",
            new Color(180, 70, 70),
            () -> {
            if (routeService.isTileUsedByAnyRoute(tx, ty)) {
                mapPanel.showToast("Can't remove a bridge used by a route.", TOAST_WARN);
                return;
            }

            bridgeService.removeBridgeTile(tx, ty);
            mapPanel.repaint();
            refreshInspector();
        });

        case WATER -> inspectorBody.add(inspectorText(
        "Switch to the Bridge tool after building roads to both banks.",
        INSPECTOR_MUTED,
        false));

        case CITY, FACILITY ->
        inspectorBody.add(inspectorText(
                "No direct actions for this tile type.",
                INSPECTOR_MUTED,
                false));
        }
    }

    private void showGaragePurchaseDialog(int tx, int ty) {
        // Find the first empty tile in the garage before showing the dialog.
        int[] spawnTile = findEmptyGarageTile(tx, ty);
        if (spawnTile == null) {
            mapPanel.showToast("Garage is full — all bays are occupied.", TOAST_WARN);
            return;
        }

        VehicleType[] options = VehicleType.values();
        String[] labels = new String[options.length + 1];
        for (int i = 0; i < options.length; i++) {
            labels[i] = vehiclePurchaseLabel(options[i]);
        }
        labels[options.length] = "Cancel";

        int choice = ModernDialog.showChoice(this,
                "Buy vehicle",
                "Choose a vehicle to park at this garage.\n"
                        + "Current capital: \u20AC"
                        + String.format("%,d", economy.getCapital()),
                ModernDialog.Level.INFO,
                labels, 0);

        if (choice < 0 || choice >= options.length) return;

        VehicleType type = options[choice];
        try {
            Vehicle bought = vehicleService.purchaseVehicle(type, spawnTile[0], spawnTile[1]);
            refreshAssignmentModels();
            mapPanel.setSelectedVehicle(bought);
            mapPanel.repaint();
            refreshInspector();
            mapPanel.showToast(
                    prettyVehicleType(type) + " purchased.", TOAST_INFO);
        } catch (InsufficientFundsException ex) {
            mapPanel.showToast(
                    "Not enough capital to buy " + prettyVehicleType(type)
                                + " (needs \u20AC"
                            + String.format("%,d", ex.getRequiredAmount())
                            + ").",
                    TOAST_WARN);
        }
    }

    /**
     * Finds the first unoccupied tile in the 3x2 garage containing (tx, ty).
     * A tile is occupied when any non-moving vehicle is parked on it.
     *
     * @return [x, y] of a free bay, or {@code null} if all 6 bays are taken.
     */
    private int[] findEmptyGarageTile(int tx, int ty) {
        com.atlas.model.map.Garage garage = null;
        for (com.atlas.model.map.Garage g : garageService.getGarages()) {
            if (tx >= g.getX() && tx < g.getX() + GarageService.GARAGE_WIDTH
                    && ty >= g.getY() && ty < g.getY() + GarageService.GARAGE_HEIGHT) {
                garage = g;
                break;
            }
        }
        if (garage == null) {
            // Clicked tile not part of a known garage — use it directly.
            return new int[]{ tx, ty };
        }

        // Collect positions of parked vehicles (any state except MOVING).
        java.util.Set<Long> occupied = new java.util.HashSet<>();
        for (Vehicle v : vehicleService.getVehicles()) {
            if (v.getState() != com.atlas.model.vehicle.VehicleState.MOVING) {
                occupied.add((long) v.getX() << 32 | (v.getY() & 0xFFFFFFFFL));
            }
        }

        // Scan the 3x2 footprint for the first free bay.
        for (int dy = 0; dy < GarageService.GARAGE_HEIGHT; dy++) {
            for (int dx = 0; dx < GarageService.GARAGE_WIDTH; dx++) {
                int cx = garage.getX() + dx;
                int cy = garage.getY() + dy;
                long key = (long) cx << 32 | (cy & 0xFFFFFFFFL);
                if (!occupied.contains(key)) {
                    return new int[]{ cx, cy };
                }
            }
        }
        return null; // all 6 bays occupied
    }

    private String vehiclePurchaseLabel(VehicleType type) {
        long price = switch (type) {
            case BUS -> new com.atlas.model.vehicle.Bus(0, 0).getPurchasePrice();
            case MINIVAN -> new com.atlas.model.vehicle.Minivan(0, 0).getPurchasePrice();
            case TRUCK -> new com.atlas.model.vehicle.Truck(0, 0).getPurchasePrice();
            case FREIGHT_TRUCK -> new com.atlas.model.vehicle.FreightTruck(0, 0).getPurchasePrice();
        };
        return prettyVehicleType(type) + " \u2014 \u20AC" + String.format("%,d", price);
    }

    private String prettyVehicleType(VehicleType type) {
        return switch (type) {
            case BUS -> "Bus";
            case MINIVAN -> "Minivan";
            case TRUCK -> "Truck";
            case FREIGHT_TRUCK -> "Freight truck";
        };
    }

    private JButton addInspectorAction(String label, Color bg, Runnable onClick) {
        inspectorBody.add(Box.createVerticalStrut(10));
        JButton btn = new JButton(label);
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setFont(new Font("Arial", Font.BOLD, 12));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        btn.addActionListener(e -> {
            try {
                onClick.run();
            } catch (Exception ex) {
                mapPanel.showToast(ex.getMessage(), TOAST_WARN);
            }
        });
        inspectorBody.add(btn);
        return btn;
    }

    private void addInspectorImage(BufferedImage img) {
        if (img == null) return;
        int size = 96;
        Image scaled = img.getScaledInstance(size, size, Image.SCALE_SMOOTH);
        JLabel lbl = new JLabel(new ImageIcon(scaled));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbl.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        inspectorBody.add(lbl);
    }

    private JLabel inspectorText(String text, Color fg, boolean indent) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Arial", Font.PLAIN, 12));
        label.setForeground(fg);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (indent) {
            label.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        }
        return label;
    }

    private String prettyTileType(TileType type) {
        return switch (type) {
            case EMPTY -> "Empty";
            case ROAD -> "Road";
            case BRIDGE -> "Bridge";
            case STOP -> "Stop";
            case GARAGE -> "Garage";
            case CITY -> "City";
            case FACILITY -> "Facility";
            case FOREST -> "Forest";
            case WATER -> "Water";
        };
    }
}
