package com.atlas.view;

import com.atlas.model.map.GameMap;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.vehicle.Vehicle;
import com.atlas.model.vehicle.VehicleType;
import com.atlas.model.map.BridgeType;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.event.MouseInputAdapter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.ArrayDeque;
import java.util.Random;
import java.util.Set;

public class MapPanel extends JPanel {

    public static final int MIN_TILE_SIZE = 12;

    public interface TileClickListener {
        void onTileClicked(int tileX, int tileY);
    }

    public interface TileDragListener {
        void onTileDragged(int tileX, int tileY);
    }

    public interface HoverEvaluator {
        HoverInfo evaluate(int tileX, int tileY);
    }

    public record HoverInfo(boolean legal, String text) { }

    public interface TileHoverListener {
        void onTileHover(Integer tileX, Integer tileY);
    }

    private GameMap gameMap;
    private List<Vehicle> vehicles;
    private List<Route> routes;
    private TileClickListener tileClickListener;
    private TileDragListener tileDragListener;
    private HoverEvaluator hoverEvaluator;
    private TileHoverListener tileHoverListener;
    private Integer hoverTileX;
    private Integer hoverTileY;
    private Integer suppressedTileX;
    private Integer suppressedTileY;
    private Integer pinnedTileX;
    private Integer pinnedTileY;
    private int lastDragTileX = Integer.MIN_VALUE;
    private int lastDragTileY = Integer.MIN_VALUE;
    private final Map<Vehicle, VehicleRenderState> vehicleRenderStates;
    private final Timer animationTimer;

    private List<Stop> previewStops = List.of();

    private Vehicle selectedVehicle;

    private Route selectedRoute;

    private String toastMessage;
    private Color toastAccent = new Color(245, 175, 70);
    private long toastStartMillis = 0L;
    private Timer toastTimer;
    private static final long TOAST_FULL_MS = 1200;
    private static final long TOAST_FADE_MS = 900;
    private static final long TOAST_TOTAL_MS = TOAST_FULL_MS + TOAST_FADE_MS;
    private static final int GRASS_COUNT = 5;
    private final BufferedImage[] grassSprites;
    private int[][] grassVariant;
    private final Map<Integer, BufferedImage> roadAtlasSprites;
    private final BufferedImage roadStraightSprite;
    private final BufferedImage roadCurveSprite;
    private final BufferedImage busSprite;
    private final BufferedImage minivanSprite;
    private final BufferedImage truckSprite;
    private final BufferedImage freightTruckSprite;

    // Kenney tile sprites
    /** Single tree sprite; drawn 1-4 times per tile depending on treeCount. */
    private final BufferedImage treeSprite;
    /**
     * City building tiles keyed by 4-bit neighbor bitmask (N=1, E=2, S=4, W=8).
     * Each entry is the correct corner/edge/interior Kenney tile for that configuration.
     */
    private final BufferedImage[] cityTilesByMask;
    /**
     * Facility building tiles keyed by the same 4-bit neighbor bitmask.
     */
    private final BufferedImage[] facilityTilesByMask;
    /**
     * Garage building tiles keyed by the same 4-bit neighbor bitmask.
     */
    private final BufferedImage[] garageTilesByMask;

    private static final float ZOOM_MIN = 0.6f;
    private static final float ZOOM_DEFAULT = 0.85f;
    private static final float ZOOM_EPSILON = 0.0001f;
    private float zoomScale = ZOOM_DEFAULT;
    private static final float ZOOM_STEP = 1.15f;
    private static final float ZOOM_MAX = 8.0f;
    private double panOffsetX = Double.NaN;
    private double panOffsetY = Double.NaN;
    private int panDragLastX = Integer.MIN_VALUE;
    private int panDragLastY = Integer.MIN_VALUE;
    private boolean leftDragPans = true;

    private boolean isAtMinZoom() {
        return zoomScale <= ZOOM_MIN + ZOOM_EPSILON;
    }

    private boolean canPan() {
        return !isAtMinZoom();
    }

    private static final Color[] ROUTE_COLORS = {
            new Color(255, 80, 80, 200), // red
            new Color(80, 160, 255, 200), // blue
            new Color(80, 220, 80, 200), // green
            new Color(255, 180, 0, 200), // orange
            new Color(200, 80, 255, 200), // purple
            new Color(0, 220, 200, 200), // teal
    };

    private static class VehicleRenderState {
        double renderX;
        double renderY;
        int lastTileX;
        int lastTileY;
        boolean initialized;
        int dirDx = 1; // facing right by default
        int dirDy = 0;
    }

    public MapPanel(GameMap gameMap) {
        this.gameMap = gameMap;
        this.vehicles = List.of();
        this.routes = List.of();
        this.vehicleRenderStates = new HashMap<>();
        this.grassSprites = loadGrassSprites();
        this.grassVariant = buildGrassVariant(gameMap.getWidth(), gameMap.getHeight());
        this.roadAtlasSprites = loadRoadAtlasSprites();
        this.roadStraightSprite = loadSprite("/sprites/road-straight.png");
        BufferedImage corner = loadSprite("/sprites/road-corner.png");
        this.roadCurveSprite = corner != null ? corner : loadSprite("/sprites/road-curve.png");
        this.busSprite = loadSprite("/sprites/bus.png");
        BufferedImage loadedMinivan = loadSprite("/sprites/minivan.png");
        this.minivanSprite = loadedMinivan != null ? loadedMinivan : this.busSprite;
        this.truckSprite = loadSprite("/sprites/truck.png");
        this.freightTruckSprite = loadSprite("/sprites/freight-truck.png");

        // Kenney tile sprites
        this.treeSprite = loadSprite("/sprites/tree.png");
        BufferedImage kenneyAtlas = loadSprite("/sprites/kenney/tilemap.png");
        this.cityTilesByMask     = buildBuildingTiles(kenneyAtlas, CITY_TILE_COORDS);
        this.facilityTilesByMask = buildBuildingTiles(kenneyAtlas, FACILITY_TILE_COORDS);
        this.garageTilesByMask   = buildGarageTiles();
        setPreferredSize(new Dimension(
                gameMap.getWidth() * MIN_TILE_SIZE,
                gameMap.getHeight() * MIN_TILE_SIZE));
        setBackground(new Color(60, 70, 60));

        this.animationTimer = new Timer(16, e -> {
            updateVehicleAnimation();
            repaint();
        });

        MouseInputAdapter mouse = new MouseInputAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (javax.swing.SwingUtilities.isMiddleMouseButton(e)
                        || javax.swing.SwingUtilities.isRightMouseButton(e)
                        || (javax.swing.SwingUtilities.isLeftMouseButton(e) && leftDragPans)) {
                    if (!canPan()) {
                        panOffsetX = Double.NaN;
                        panOffsetY = Double.NaN;
                    } else {
                    panDragLastX = e.getX();
                    panDragLastY = e.getY();
                    }
                    if (!javax.swing.SwingUtilities.isLeftMouseButton(e)) return;
                }
                int tileX = pixelToTileX(e.getX());
                int tileY = pixelToTileY(e.getY());
                if (!gameMap.isInBounds(tileX, tileY)) return;
                if (!leftDragPans) {
                    lastDragTileX = tileX;
                    lastDragTileY = tileY;
                }
                if (tileClickListener != null) {
                    tileClickListener.onTileClicked(tileX, tileY);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (panDragLastX != Integer.MIN_VALUE) {
                    panDragLastX = Integer.MIN_VALUE;
                    panDragLastY = Integer.MIN_VALUE;
                }
                lastDragTileX = Integer.MIN_VALUE;
                lastDragTileY = Integer.MIN_VALUE;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (panDragLastX != Integer.MIN_VALUE) {
                    if (!canPan()) {
                        panDragLastX = Integer.MIN_VALUE;
                        panDragLastY = Integer.MIN_VALUE;
                        panOffsetX = Double.NaN;
                        panOffsetY = Double.NaN;
                        repaint();
                        return;
                    }
                    int dx = e.getX() - panDragLastX;
                    int dy = e.getY() - panDragLastY;
                    panDragLastX = e.getX();
                    panDragLastY = e.getY();
                    if (Double.isNaN(panOffsetX)) {
                        panOffsetX = mapOriginX();
                        panOffsetY = mapOriginY();
                    }
                    panOffsetX += dx;
                    panOffsetY += dy;
                    clampPanOffsets();
                    repaint();
                    return;
                }
                int tileX = pixelToTileX(e.getX());
                int tileY = pixelToTileY(e.getY());
                if (!gameMap.isInBounds(tileX, tileY)) return;
                if (hoverTileX == null || hoverTileX != tileX || hoverTileY != tileY) {
                    if (suppressedTileX != null
                            && (suppressedTileX != tileX || suppressedTileY != tileY)) {
                        suppressedTileX = null;
                        suppressedTileY = null;
                    }
                    hoverTileX = tileX;
                    hoverTileY = tileY;
                    fireTileHover(tileX, tileY);
                    repaint();
                }
                if (tileDragListener == null) {
                    lastDragTileX = tileX;
                    lastDragTileY = tileY;
                    return;
                }
                if (lastDragTileX == Integer.MIN_VALUE || lastDragTileY == Integer.MIN_VALUE) {
                    lastDragTileX = tileX;
                    lastDragTileY = tileY;
                    tileDragListener.onTileDragged(tileX, tileY);
                    return;
                }
                if (tileX == lastDragTileX && tileY == lastDragTileY) return;

                int cx = lastDragTileX;
                int cy = lastDragTileY;
                while (cx != tileX || cy != tileY) {
                    if (cx != tileX) {
                        cx += Integer.signum(tileX - cx);
                    } else if (cy != tileY) {
                        cy += Integer.signum(tileY - cy);
                    }
                    if (gameMap.isInBounds(cx, cy)) {
                        tileDragListener.onTileDragged(cx, cy);
                    }
                }
                lastDragTileX = tileX;
                lastDragTileY = tileY;
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int tileX = pixelToTileX(e.getX());
                int tileY = pixelToTileY(e.getY());
                if (!gameMap.isInBounds(tileX, tileY)) {
                    if (hoverTileX != null) {
                        hoverTileX = null;
                        hoverTileY = null;
                        suppressedTileX = null;
                        suppressedTileY = null;
                        fireTileHover(null, null);
                        repaint();
                    }
                    return;
                }
                if (hoverTileX == null || hoverTileX != tileX || hoverTileY != tileY) {
                    if (suppressedTileX != null
                            && (suppressedTileX != tileX || suppressedTileY != tileY)) {
                        suppressedTileX = null;
                        suppressedTileY = null;
                    }
                    hoverTileX = tileX;
                    hoverTileY = tileY;
                    fireTileHover(tileX, tileY);
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoverTileX != null) {
                    hoverTileX = null;
                    hoverTileY = null;
                    suppressedTileX = null;
                    suppressedTileY = null;
                    fireTileHover(null, null);
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);

        addMouseWheelListener(e -> {
            int mouseX = e.getX();
            int mouseY = e.getY();
            int oldTs = tileSize();
            if (Double.isNaN(panOffsetX)) {
                panOffsetX = mapOriginX();
                panOffsetY = mapOriginY();
            }
            double fracX = (mouseX - panOffsetX) / oldTs;
            double fracY = (mouseY - panOffsetY) / oldTs;

            float factor = e.getWheelRotation() < 0 ? ZOOM_STEP : 1f / ZOOM_STEP;
            zoomScale = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoomScale * factor));

            if (isAtMinZoom() || Math.abs(zoomScale - ZOOM_DEFAULT) <= ZOOM_EPSILON) {
                panOffsetX = Double.NaN;
                panOffsetY = Double.NaN;
                panDragLastX = Integer.MIN_VALUE;
                panDragLastY = Integer.MIN_VALUE;
            } else {
                int newTs = tileSize();
                panOffsetX = mouseX - fracX * newTs;
                panOffsetY = mouseY - fracY * newTs;
                clampPanOffsets();
            }
            repaint();
        });
    }

    public void setGameMap(GameMap gameMap) {
        this.gameMap = gameMap;
        this.grassVariant = buildGrassVariant(gameMap.getWidth(), gameMap.getHeight());
        repaint();
    }

    public void setVehicles(List<Vehicle> vehicles) {
        this.vehicles = vehicles;
        vehicleRenderStates.keySet().removeIf(v -> !vehicles.contains(v));
        for (Vehicle v : vehicles) {
            vehicleRenderStates.computeIfAbsent(v, key -> new VehicleRenderState());
        }
        repaint();
    }

    public void setRoutes(List<Route> routes) {
        this.routes = routes;
    }

    public void setSelectedVehicle(Vehicle vehicle) {
        this.selectedVehicle = vehicle;
        repaint();
    }

    public void setSelectedRoute(Route route) {
        this.selectedRoute = route;
        repaint();
    }

    public void setPreviewStops(List<Stop> previewStops) {
        this.previewStops = previewStops == null ? List.of() : List.copyOf(previewStops);
        repaint();
    }

    public boolean isRoadConnected(int startX, int startY, int endX, int endY) {
        if (startX == endX && startY == endY) return true;
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        queue.add(new int[] { startX, startY });
        seen.add(startX + "," + startY);
        int[][] dirs = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == endX && cur[1] == endY) return true;
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !seen.contains(key)) {
                    TileType t = gameMap.getTile(nx, ny).getType();
                    if (t == TileType.ROAD || t == TileType.STOP
                            || t == TileType.BRIDGE || t == TileType.CITY) {
                        seen.add(key);
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        return false;
    }

    public void showToast(String message, Color accent) {
        this.toastMessage = message;
        this.toastAccent = accent != null ? accent : this.toastAccent;
        this.toastStartMillis = System.currentTimeMillis();
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new Timer(30, e -> {
            long elapsed = System.currentTimeMillis() - toastStartMillis;
            if (elapsed >= TOAST_TOTAL_MS) {
                toastTimer.stop();
                toastMessage = null;
            }
            repaint();
        });
        toastTimer.start();
        repaint();
    }

    public void setLeftDragPans(boolean pans) {
        this.leftDragPans = pans;
    }

    public void setTileClickListener(TileClickListener listener) {
        this.tileClickListener = listener;
    }

    public void setTileDragListener(TileDragListener listener) {
        this.tileDragListener = listener;
    }

    public void setHoverEvaluator(HoverEvaluator evaluator) {
        this.hoverEvaluator = evaluator;
        repaint();
    }

    public void setTileHoverListener(TileHoverListener listener) {
        this.tileHoverListener = listener;
    }

    public void suppressHoverForTile(int tileX, int tileY) {
        this.suppressedTileX = tileX;
        this.suppressedTileY = tileY;
        repaint();
    }

    public void setPinnedTile(Integer tileX, Integer tileY) {
        this.pinnedTileX = tileX;
        this.pinnedTileY = tileY;
        repaint();
    }

    public int tileSize() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return MIN_TILE_SIZE;
        int base = Math.max(MIN_TILE_SIZE, Math.min(w / gameMap.getWidth(), h / gameMap.getHeight()));
        return Math.max(MIN_TILE_SIZE, (int)(base * zoomScale));
    }

    public Rectangle getVisibleTileBounds() {
        int ts = tileSize();
        int ox = mapOriginX();
        int oy = mapOriginY();
        int startX = Math.max(0, (int) Math.floor((0 - ox) / (double) ts));
        int startY = Math.max(0, (int) Math.floor((0 - oy) / (double) ts));
        int endX = Math.min(gameMap.getWidth() - 1,
                (int) Math.ceil((getWidth() - ox) / (double) ts) - 1);
        int endY = Math.min(gameMap.getHeight() - 1,
                (int) Math.ceil((getHeight() - oy) / (double) ts) - 1);
        int width = Math.max(1, endX - startX + 1);
        int height = Math.max(1, endY - startY + 1);
        return new Rectangle(startX, startY, width, height);
    }

    public void centerOnTile(int tileX, int tileY) {
        int clampedX = Math.max(0, Math.min(gameMap.getWidth() - 1, tileX));
        int clampedY = Math.max(0, Math.min(gameMap.getHeight() - 1, tileY));
        int ts = tileSize();
        panOffsetX = getWidth() / 2.0 - (clampedX + 0.5) * ts;
        panOffsetY = getHeight() / 2.0 - (clampedY + 0.5) * ts;
        clampPanOffsets();
        repaint();
    }

    private double clampPanX(double rawX, int ts) {
        int mapPx = gameMap.getWidth() * ts;
        int viewPx = getWidth();
        if (mapPx <= viewPx) {
            return (viewPx - mapPx) / 2.0;
        }
        double min = viewPx - mapPx;
        return Math.max(min, Math.min(0.0, rawX));
    }

    private double clampPanY(double rawY, int ts) {
        int mapPx = gameMap.getHeight() * ts;
        int viewPx = getHeight();
        if (mapPx <= viewPx) {
            return (viewPx - mapPx) / 2.0;
        }
        double min = viewPx - mapPx;
        return Math.max(min, Math.min(0.0, rawY));
    }

    private void clampPanOffsets() {
        if (Double.isNaN(panOffsetX) || Double.isNaN(panOffsetY)) return;
        int ts = tileSize();
        panOffsetX = clampPanX(panOffsetX, ts);
        panOffsetY = clampPanY(panOffsetY, ts);
    }

    private int mapOriginX() {
        if (Double.isNaN(panOffsetX))
            return Math.max(0, (getWidth() - gameMap.getWidth() * tileSize()) / 2);
        panOffsetX = clampPanX(panOffsetX, tileSize());
        return (int) Math.round(panOffsetX);
    }

    private int mapOriginY() {
        if (Double.isNaN(panOffsetY))
            return Math.max(0, (getHeight() - gameMap.getHeight() * tileSize()) / 2);
        panOffsetY = clampPanY(panOffsetY, tileSize());
        return (int) Math.round(panOffsetY);
    }

    private int pixelToTileX(int pixelX) {
        return (pixelX - mapOriginX()) / tileSize();
    }

    private int pixelToTileY(int pixelY) {
        return (pixelY - mapOriginY()) / tileSize();
    }

    private void fireTileHover(Integer tileX, Integer tileY) {
        if (tileHoverListener != null) {
            tileHoverListener.onTileHover(tileX, tileY);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int ts = tileSize();
        int ox = mapOriginX();
        int oy = mapOriginY();
        int labelFontSize = Math.max(8, ts / 3);
        int gridAlpha = (int) Math.min(25, Math.max(0, (ts - 16) / (40.0 - 16) * 25));

        for (int x = 0; x < gameMap.getWidth(); x++) {
            for (int y = 0; y < gameMap.getHeight(); y++) {
                TileType type = gameMap.getTile(x, y).getType();
                int px = ox + x * ts;
                int py = oy + y * ts;

                if (type == TileType.EMPTY) {
                    BufferedImage sprite = grassSprites[grassVariant[x][y]];
                    if (sprite != null) {
                        g2.drawImage(sprite, px, py, ts, ts, null);
                    } else {
                        g2.setColor(getFillColor(type));
                        g2.fillRect(px, py, ts, ts);
                    }
                } else if (type == TileType.BRIDGE) {
                    drawBridgeSprite(g2, x, y, px, py, ts);
                } else if (type == TileType.ROAD || type == TileType.STOP) {
                    if (type == TileType.STOP && gameMap.getBridgeTypeAt(x, y) != null) {
                        drawBridgeSprite(g2, x, y, px, py, ts);
                    } else {
                        drawRoadSprite(g2, x, y, px, py, ts);
                    }
                } else if (type == TileType.FOREST) {
                    drawForestTile(g2, x, y, px, py, ts);
                } else if (type == TileType.CITY) {
                    drawBuildingTile(g2, x, y, px, py, ts, TileType.CITY, cityTilesByMask);
                } else if (type == TileType.FACILITY) {
                    drawBuildingTile(g2, x, y, px, py, ts, TileType.FACILITY, facilityTilesByMask);
                } else if (type == TileType.GARAGE) {
                    drawBuildingTile(g2, x, y, px, py, ts, TileType.GARAGE, garageTilesByMask);
                } else {
                    g2.setColor(getFillColor(type));
                    g2.fillRect(px, py, ts, ts);
                }

                if (gridAlpha > 0) {
                    g2.setColor(new Color(0, 0, 0, gridAlpha));
                    g2.drawRect(px, py, ts, ts);
                }
            }
        }

        int stopSize = Math.max(8, (int) (ts * 0.36));
        int stopBorder = Math.max(1, ts / 18);
        for (int x = 0; x < gameMap.getWidth(); x++) {
            for (int y = 0; y < gameMap.getHeight(); y++) {
                if (gameMap.getTile(x, y).getType() != TileType.STOP) continue;
                int cx = ox + x * ts + ts / 2;
                int cy = oy + y * ts + ts / 2;
                int r = stopSize / 2;
                g2.setColor(new Color(255, 220, 70, 230));
                g2.fillOval(cx - r, cy - r, stopSize, stopSize);
                g2.setColor(new Color(70, 55, 20, 220));
                g2.setStroke(new BasicStroke(stopBorder));
                g2.drawOval(cx - r, cy - r, stopSize, stopSize);
            }
        }

        float routeStrokeNormal   = Math.max(1.5f, ts * 0.08f);
        float routeStrokeSelected = Math.max(3.0f, ts * 0.18f);
        for (int pass = 0; pass < 2; pass++) {
            boolean selectedPass = (pass == 1);
            for (int i = 0; i < routes.size(); i++) {
                Route route = routes.get(i);
                boolean isSelected = route == selectedRoute;
                if (isSelected != selectedPass) continue;

                Color routeColor = ROUTE_COLORS[i % ROUTE_COLORS.length];
                if (isSelected) {
                    g2.setStroke(new BasicStroke(routeStrokeSelected,
                            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.setColor(new Color(
                            routeColor.getRed(),
                            routeColor.getGreen(),
                            routeColor.getBlue(), 255));
                } else {
                    g2.setStroke(new BasicStroke(routeStrokeNormal));
                    g2.setColor(routeColor);
                }

                List<Stop> stops = route.getStops();
                for (int j = 0; j < stops.size() - 1; j++) {
                    Stop a = stops.get(j);
                    Stop b = stops.get(j + 1);
                    List<int[]> path = findPath(a.getX(), a.getY(), b.getX(), b.getY());
                    for (int k = 0; k < path.size() - 1; k++) {
                        int x1 = ox + path.get(k)[0] * ts + ts / 2;
                        int y1 = oy + path.get(k)[1] * ts + ts / 2;
                        int x2 = ox + path.get(k + 1)[0] * ts + ts / 2;
                        int y2 = oy + path.get(k + 1)[1] * ts + ts / 2;
                        g2.drawLine(x1, y1, x2, y2);
                    }
                }
            }
        }

        if (previewStops.size() >= 1) {
            float stroke = Math.max(1.5f, ts * 0.09f);
            float[] dash = { Math.max(4f, ts * 0.25f), Math.max(4f, ts * 0.2f) };
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND, 0f, dash, 0f));
            g2.setColor(new Color(255, 240, 120, 230));
            for (int j = 0; j < previewStops.size() - 1; j++) {
                Stop a = previewStops.get(j);
                Stop b = previewStops.get(j + 1);
                List<int[]> path = findPath(a.getX(), a.getY(), b.getX(), b.getY());
                for (int k = 0; k < path.size() - 1; k++) {
                    int x1 = ox + path.get(k)[0] * ts + ts / 2;
                    int y1 = oy + path.get(k)[1] * ts + ts / 2;
                    int x2 = ox + path.get(k + 1)[0] * ts + ts / 2;
                    int y2 = oy + path.get(k + 1)[1] * ts + ts / 2;
                    g2.drawLine(x1, y1, x2, y2);
                }
            }
            g2.setFont(new Font("Segoe UI", Font.BOLD, Math.max(10, ts / 2)));
            FontMetrics fmPrev = g2.getFontMetrics();
            int badge = Math.max(14, ts - 4);
            for (int j = 0; j < previewStops.size(); j++) {
                Stop s = previewStops.get(j);
                int cx = ox + s.getX() * ts + ts / 2;
                int cy = oy + s.getY() * ts + ts / 2;
                g2.setColor(new Color(30, 30, 30, 200));
                g2.fillOval(cx - badge / 2, cy - badge / 2, badge, badge);
                g2.setColor(new Color(255, 240, 120));
                String label = String.valueOf(j + 1);
                int lw = fmPrev.stringWidth(label);
                g2.drawString(label, cx - lw / 2, cy + fmPrev.getAscent() / 2 - 2);
            }
        }

        int margin = Math.max(2, ts / 5);
        int vehicleFontSize = Math.max(7, ts / 4);
        for (Vehicle v : vehicles) {
            VehicleRenderState state = vehicleRenderStates.computeIfAbsent(v, key -> new VehicleRenderState());
            if (!state.initialized) {
                state.renderX = v.getX();
                state.renderY = v.getY();
                state.lastTileX = v.getX();
                state.lastTileY = v.getY();
                state.initialized = true;
            }

            int px = ox + (int) Math.round(state.renderX * ts);
            int py = oy + (int) Math.round(state.renderY * ts);
            BufferedImage sprite = spriteFor(v.getType());
            if (sprite != null) {
                drawVehicleSprite(g2, sprite, px, py, ts, margin,
                        state.dirDx, state.dirDy);
            } else if (v.getType() == VehicleType.BUS) {
                drawTopDownBus(g2, px, py, ts, margin, state.dirDx, state.dirDy);
            } else {
                g2.setColor(getVehicleColor(v));
                g2.fillOval(px + margin, py + margin, ts - margin * 2, ts - margin * 2);
                int cx = px + ts / 2, cy = py + ts / 2;
                int r = (ts - margin * 2) / 2;
                int a = Math.max(3, ts / 5);
                int[] xp, yp;
                if (state.dirDx == 1)       { xp = new int[]{cx+r, cx+r-a, cx+r-a}; yp = new int[]{cy, cy-a/2, cy+a/2}; }
                else if (state.dirDx == -1) { xp = new int[]{cx-r, cx-r+a, cx-r+a}; yp = new int[]{cy, cy-a/2, cy+a/2}; }
                else if (state.dirDy == 1)  { xp = new int[]{cx, cx-a/2, cx+a/2}; yp = new int[]{cy+r, cy+r-a, cy+r-a}; }
                else                        { xp = new int[]{cx, cx-a/2, cx+a/2}; yp = new int[]{cy-r, cy-r+a, cy-r+a}; }
                g2.setColor(new Color(255, 255, 255, 200));
                g2.fillPolygon(xp, yp, 3);
            }

            if (v == selectedVehicle && sprite == null
                    && v.getType() != VehicleType.BUS) {
                float ringStroke = Math.max(2f, ts * 0.12f);
                g2.setStroke(new BasicStroke(ringStroke));
                g2.setColor(new Color(255, 255, 255, 235));
                int inset = margin - 2;
                g2.drawOval(px + inset, py + inset,
                        ts - inset * 2, ts - inset * 2);
            }

            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Arial", Font.BOLD, vehicleFontSize));
            String label = v.getType().name().substring(0, 1);
            FontMetrics fmV = g2.getFontMetrics();
            int sw = fmV.stringWidth(label);
            g2.drawString(label, px + (ts - sw) / 2, py + (ts + fmV.getAscent()) / 2 - 2);
        }

        boolean suppressed = suppressedTileX != null
                && hoverTileX != null
                && suppressedTileX.equals(hoverTileX)
                && suppressedTileY.equals(hoverTileY);
        if (hoverTileX != null && hoverTileY != null && !suppressed) {
            int hx = ox + hoverTileX * ts;
            int hy = oy + hoverTileY * ts;
            HoverInfo info = hoverEvaluator != null ? hoverEvaluator.evaluate(hoverTileX, hoverTileY) : null;

            Color fill;
            Color edge;
            if (info == null) {
                fill = new Color(255, 255, 255, 55);
                edge = new Color(255, 255, 255, 180);
            } else if (info.legal()) {
                fill = new Color(90, 220, 110, 80);
                edge = new Color(120, 240, 140, 220);
            } else {
                fill = new Color(230, 90, 90, 80);
                edge = new Color(255, 120, 120, 220);
            }
            g2.setColor(fill);
            g2.fillRect(hx, hy, ts, ts);
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(edge);
            g2.drawRect(hx + 1, hy + 1, ts - 2, ts - 2);

            if (info != null && info.text() != null && !info.text().isBlank()) {
                Font labelFont = new Font("Arial", Font.BOLD, 11);
                g2.setFont(labelFont);
                FontMetrics fm = g2.getFontMetrics();
                int textW = fm.stringWidth(info.text());
                int textH = fm.getHeight();
                int padX = 4, padY = 2;
                int boxW = textW + padX * 2;
                int boxH = textH + padY;
                int boxX = hx + ts + 4;
                int boxY = hy;
                if (boxX + boxW > getWidth()) {
                    boxX = hx - boxW - 4;
                }
                if (boxY + boxH > getHeight()) {
                    boxY = getHeight() - boxH;
                }
                g2.setColor(new Color(0, 0, 0, 180));
                g2.fillRoundRect(boxX, boxY, boxW, boxH, 6, 6);
                g2.setColor(info.legal() ? new Color(200, 255, 210) : new Color(255, 210, 210));
                g2.drawString(info.text(), boxX + padX, boxY + padY + fm.getAscent());
            }
        }

        // Draw pinned-tile selection ring (yellow border, stays even when mouse moves away)
        if (pinnedTileX != null && pinnedTileY != null) {
            int px2 = ox + pinnedTileX * ts;
            int py2 = oy + pinnedTileY * ts;
            g2.setStroke(new BasicStroke(2.5f));
            g2.setColor(new Color(255, 230, 50, 230));
            g2.drawRect(px2 + 2, py2 + 2, ts - 4, ts - 4);
        }

        if (toastMessage != null) {
            long elapsed = System.currentTimeMillis() - toastStartMillis;
            if (elapsed < TOAST_TOTAL_MS) {
                float opacity;
                if (elapsed <= TOAST_FULL_MS) {
                    opacity = 1.0f;
                } else {
                    opacity = 1.0f - (elapsed - TOAST_FULL_MS) / (float) TOAST_FADE_MS;
                    opacity = Math.max(0f, Math.min(1f, opacity));
                }
                g2.setFont(new Font("Segoe UI", Font.BOLD, 14));
                FontMetrics fmT = g2.getFontMetrics();
                int textWidth = fmT.stringWidth(toastMessage);
                int padX = 22;
                int padY = 10;
                int boxW = textWidth + padX * 2;
                int boxH = fmT.getHeight() + padY * 2;
                int boxX = (getWidth() - boxW) / 2;
                int boxY = getHeight() - boxH - 40;

                int bgAlpha = Math.round(220 * opacity);
                int accentAlpha = Math.round(255 * opacity);
                int textAlpha = Math.round(245 * opacity);

                g2.setColor(new Color(28, 36, 50, bgAlpha));
                g2.fillRoundRect(boxX, boxY, boxW, boxH, 14, 14);
                g2.setColor(new Color(toastAccent.getRed(), toastAccent.getGreen(),
                        toastAccent.getBlue(), accentAlpha));
                g2.fillRoundRect(boxX, boxY, 4, boxH, 14, 14);
                g2.setColor(new Color(230, 235, 245, textAlpha));
                g2.drawString(toastMessage, boxX + padX,
                        boxY + padY + fmT.getAscent() - 2);
            }
        }

        g2.dispose();
    }

    private List<int[]> findPath(int startX, int startY, int endX, int endY) {
        boolean swap = (startY > endY) || (startY == endY && startX > endX);
        int sx = swap ? endX : startX;
        int sy = swap ? endY : startY;
        int ex = swap ? startX : endX;
        int ey = swap ? startY : endY;
        List<int[]> path = bfsPath(sx, sy, ex, ey);
        if (swap) java.util.Collections.reverse(path);
        return path;
    }

    private List<int[]> bfsPath(int startX, int startY, int endX, int endY) {
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Map<String, int[]> cameFrom = new java.util.HashMap<>();
        queue.add(new int[] { startX, startY });
        String startKey = startX + "," + startY;
        cameFrom.put(startKey, null);
        int[][] directions = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };
        while (!queue.isEmpty()) {
            int[] current = queue.poll();
            int cx = current[0];
            int cy = current[1];
            if (cx == endX && cy == endY) {
                List<int[]> path = new java.util.ArrayList<>();
                int[] step = new int[] { endX, endY };
                while (step != null) {
                    path.add(0, step);
                    step = cameFrom.get(step[0] + "," + step[1]);
                }
                return path;
            }
            for (int[] dir : directions) {
                int nx = cx + dir[0];
                int ny = cy + dir[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !cameFrom.containsKey(key)) {
                    TileType type = gameMap.getTile(nx, ny).getType();
                    if (type == TileType.ROAD || type == TileType.STOP
                            || type == TileType.BRIDGE || type == TileType.CITY) {
                        cameFrom.put(key, new int[] { cx, cy });
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        List<int[]> fallback = new java.util.ArrayList<>();
        fallback.add(new int[] { startX, startY });
        fallback.add(new int[] { endX, endY });
        return fallback;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        animationTimer.start();
    }

    @Override
    public void removeNotify() {
        animationTimer.stop();
        super.removeNotify();
    }

    private void updateVehicleAnimation() {
        for (Vehicle v : vehicles) {
            VehicleRenderState state = vehicleRenderStates.computeIfAbsent(v, key -> new VehicleRenderState());
            int targetX = v.getX();
            int targetY = v.getY();

            if (!state.initialized) {
                state.renderX = targetX;
                state.renderY = targetY;
                state.lastTileX = targetX;
                state.lastTileY = targetY;
                state.initialized = true;
                continue;
            }

            if (targetX != state.lastTileX || targetY != state.lastTileY) {
                int ddx = targetX - state.lastTileX;
                int ddy = targetY - state.lastTileY;
                if (Math.abs(ddx) >= Math.abs(ddy)) {
                    if (ddx != 0) { state.dirDx = Integer.signum(ddx); state.dirDy = 0; }
                } else {
                    if (ddy != 0) { state.dirDy = Integer.signum(ddy); state.dirDx = 0; }
                }
            }
            state.lastTileX = targetX;
            state.lastTileY = targetY;

            double smoothing = 0.18;
            state.renderX += (targetX - state.renderX) * smoothing;
            state.renderY += (targetY - state.renderY) * smoothing;

            if (Math.abs(targetX - state.renderX) < 0.01) {
                state.renderX = targetX;
            }
            if (Math.abs(targetY - state.renderY) < 0.01) {
                state.renderY = targetY;
            }
        }
    }

    private static void drawTopDownBus(Graphics2D g2, int px, int py, int tileSize, int margin,
                                       int dirDx, int dirDy) {
        int cx = px + tileSize / 2;
        int cy = py + tileSize / 2;

        int bodyW = Math.max(8, (tileSize - margin * 2) * 2 / 3);
        int bodyH = Math.max(10, tileSize - margin * 2);
        int corner = Math.max(4, tileSize / 5);

        double angle = 0;
        if (dirDx == 1) angle = Math.PI / 2;
        else if (dirDx == -1) angle = -Math.PI / 2;
        else if (dirDy == 1) angle = Math.PI;

        AffineTransform save = g2.getTransform();
        g2.translate(cx, cy);
        g2.rotate(angle);

        g2.setColor(new Color(214, 58, 58));
        g2.fillRoundRect(-bodyW / 2, -bodyH / 2, bodyW, bodyH, corner, corner);

        g2.setColor(new Color(245, 245, 245, 210));
        int windshieldH = Math.max(3, bodyH / 4);
        g2.fillRoundRect(-bodyW / 2 + 2, -bodyH / 2 + 2, bodyW - 4, windshieldH, corner / 2, corner / 2);

        g2.setColor(new Color(35, 35, 35, 130));
        int stripeY = -bodyH / 2 + windshieldH + 3;
        g2.fillRect(-bodyW / 2 + 2, stripeY, bodyW - 4, Math.max(2, bodyH / 10));

        g2.setColor(new Color(255, 255, 255, 220));
        int arrow = Math.max(3, bodyW / 4);
        int[] xp = {0, -arrow / 2, arrow / 2};
        int[] yp = {-bodyH / 2 + 2, -bodyH / 2 + 2 + arrow, -bodyH / 2 + 2 + arrow};
        g2.fillPolygon(xp, yp, 3);

        g2.setTransform(save);
    }

    private Color getVehicleColor(Vehicle v) {
        return switch (v.getType()) {
            case BUS -> new Color(255, 80, 80);
            case MINIVAN -> new Color(255, 160, 40);
            case TRUCK -> new Color(160, 80, 200);
            case FREIGHT_TRUCK -> new Color(80, 180, 80);
        };
    }

    private void drawBridgeSprite(Graphics2D g2, int x, int y, int px, int py, int ts) {
    g2.setColor(getFillColor(TileType.WATER));
    g2.fillRect(px, py, ts, ts);

    boolean n = connectsRoadAt(x, y - 1);
    boolean e = connectsRoadAt(x + 1, y);
    boolean s = connectsRoadAt(x, y + 1);
    boolean w = connectsRoadAt(x - 1, y);

    boolean vertical = (n || s) && !(e || w);

    int deckInset = Math.max(2, ts / 5);
    int railInset = Math.max(1, ts / 10);

    BridgeType bridgeType = gameMap.getBridgeTypeAt(x, y);

    g2.setColor(bridgeColor(bridgeType));

    if (vertical) {
        g2.fillRect(px + deckInset, py, ts - 2 * deckInset, ts);

        g2.setColor(new Color(80, 70, 55, 180));
        g2.fillRect(px + deckInset - railInset, py, railInset, ts);
        g2.fillRect(px + ts - deckInset, py, railInset, ts);
    } else {
        g2.fillRect(px, py + deckInset, ts, ts - 2 * deckInset);

        g2.setColor(new Color(80, 70, 55, 180));
        g2.fillRect(px, py + deckInset - railInset, ts, railInset);
        g2.fillRect(px, py + ts - deckInset, ts, railInset);
    }

    if (bridgeType != null && ts >= 18) {
        g2.setColor(new Color(255, 255, 255, 210));
        g2.setFont(new Font("Arial", Font.BOLD, Math.max(8, ts / 3)));

        String label = bridgeType.getDisplayName().substring(0, 1);
        FontMetrics fm = g2.getFontMetrics();
        int sw = fm.stringWidth(label);

        g2.drawString(label, px + (ts - sw) / 2, py + (ts + fm.getAscent()) / 2 - 2);
    }
}

private Color bridgeColor(BridgeType bridgeType) {
    if (bridgeType == BridgeType.WOODEN) {
        return new Color(145, 100, 55);
    }

    if (bridgeType == BridgeType.STONE) {
        return new Color(135, 135, 130);
    }

    return new Color(85, 95, 105);
}

    private void drawRoadSprite(Graphics2D g2, int x, int y, int px, int py, int ts) {
        boolean n = connectsRoadAt(x, y - 1);
        boolean e = connectsRoadAt(x + 1, y);
        boolean s = connectsRoadAt(x, y + 1);
        boolean w = connectsRoadAt(x - 1, y);
        int mask = (n ? 1 : 0) | (e ? 2 : 0) | (s ? 4 : 0) | (w ? 8 : 0);

        BufferedImage ground = getGrassSpriteAt(x, y);
        if (ground != null) {
            g2.drawImage(ground, px, py, ts, ts, null);
        }

        BufferedImage atlasSprite = roadAtlasSprites.get(mask);
        if (atlasSprite != null) {
            drawRoadAtlasSprite(g2, atlasSprite, mask, px, py, ts);
        } else {
            BufferedImage fallback = roadStraightSprite != null ? roadStraightSprite : roadCurveSprite;
            if (fallback != null) {
                g2.drawImage(fallback, px, py, ts, ts, null);
            } else {
                g2.setColor(getFillColor(TileType.ROAD));
                g2.fillRect(px, py, ts, ts);
            }
        }
    }

    private static void drawRoadAtlasSprite(Graphics2D g2, BufferedImage atlasSprite,
                                            int mask, int px, int py, int ts) {
        // All sprites are pre-padded to square via makeSquare(), so render uniformly.
        g2.drawImage(atlasSprite, px, py, ts, ts, null);
    }

    private boolean connectsRoadAt(int x, int y) {
        if (!gameMap.isInBounds(x, y)) return false;
        TileType t = gameMap.getTile(x, y).getType();
        return t == TileType.ROAD || t == TileType.STOP || t == TileType.BRIDGE
                || t == TileType.CITY || t == TileType.FACILITY || t == TileType.GARAGE;
    }

    private static void drawSpriteQuarterTurn(Graphics2D g2, BufferedImage sprite,
                                              int px, int py, int ts, int quarterTurns) {
        if (sprite == null) return;
        int q = ((quarterTurns % 4) + 4) % 4;
        if (q == 0) {
            g2.drawImage(sprite, px, py, ts, ts, null);
            return;
        }
        AffineTransform save = g2.getTransform();
        g2.translate(px + ts / 2.0, py + ts / 2.0);
        g2.rotate(q * Math.PI / 2.0);
        g2.drawImage(sprite, -ts / 2, -ts / 2, ts, ts, null);
        g2.setTransform(save);
    }

    private static Map<Integer, BufferedImage> loadRoadAtlasSprites() {
        BufferedImage atlas = loadSprite("/sprites/Road_test.png");

        Map<Integer, BufferedImage> spritesByMask = new HashMap<>();

        if (atlas == null) return spritesByMask;

        BufferedImage vStraight  = makeSquare(padSprite(cropAndTrim(atlas,  213,  647,  881, 1039), 67,  0)); // N+S    = mask 5
        BufferedImage hStraight  = makeSquare(padSprite(cropAndTrim(atlas, 1315,  206, 1056,  705),  0, 36)); // E+W    = mask 10
        BufferedImage cross      = makeSquare(cropAndTrim(atlas, 1315, 1076, 1056, 1355)); // N+E+S+W= mask 15
        BufferedImage tRight     = makeSquare(cropAndTrim(atlas, 2502,  490,  916, 1371)); // N+S+W  = mask 13 (stem faces East)
        BufferedImage cornerTL   = makeSquare(cropAndTrim(atlas,  213, 2097,  881, 1050)); // N+W    = mask 9
        BufferedImage tDown      = makeSquare(cropAndTrim(atlas, 1315, 2815, 1056, 1025)); // E+S+W  = mask 14 (stem faces North)
        BufferedImage cornerTR   = makeSquare(cropAndTrim(atlas, 2502, 2301,  916, 1036)); // S+W    = mask 12

        spritesByMask.put(5,  vStraight);
        spritesByMask.put(10, hStraight);

        spritesByMask.put(15, cross);

        addRotations(spritesByMask, 9, cornerTL);
        spritesByMask.put(12, cornerTR);

        addRotations(spritesByMask, 13, tRight);
        spritesByMask.put(14, tDown);

        spritesByMask.putIfAbsent(0, vStraight);  // isolated â†’ vertical
        spritesByMask.putIfAbsent(1, vStraight);  // N only   â†’ vertical
        spritesByMask.putIfAbsent(4, vStraight);  // S only   â†’ vertical
        spritesByMask.putIfAbsent(2, hStraight);  // E only   â†’ horizontal
        spritesByMask.putIfAbsent(8, hStraight);  // W only   â†’ horizontal

        return spritesByMask;
    }

    private static BufferedImage cropAndTrim(BufferedImage atlas, int x, int y, int w, int h) {
        BufferedImage sub = atlas.getSubimage(x, y, w, h);
        int minX = w;
        int minY = h;
        int maxX = -1;
        int maxY = -1;

        for (int yy = 0; yy < h; yy++) {
            for (int xx = 0; xx < w; xx++) {
                int alpha = (sub.getRGB(xx, yy) >>> 24) & 0xFF;
                if (alpha != 0) {
                    if (xx < minX) minX = xx;
                    if (yy < minY) minY = yy;
                    if (xx > maxX) maxX = xx;
                    if (yy > maxY) maxY = yy;
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return sub;
        }
        return sub.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    private static void addRotations(Map<Integer, BufferedImage> spritesByMask,
                                     int baseMask, BufferedImage sprite) {
        if (sprite == null) return;
        int mask = baseMask;
        BufferedImage rotated = sprite;
        for (int i = 0; i < 4; i++) {
            spritesByMask.putIfAbsent(mask, rotated);
            mask = rotateMaskClockwise(mask);
            rotated = rotateImageClockwise(rotated);
        }
    }

    private static int rotateMaskClockwise(int mask) {
        int n = mask & 1;
        int e = mask & 2;
        int s = mask & 4;
        int w = mask & 8;
        return (w != 0 ? 1 : 0)
                | (n != 0 ? 2 : 0)
                | (e != 0 ? 4 : 0)
                | (s != 0 ? 8 : 0);
    }

    private static BufferedImage rotateImageClockwise(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getHeight(), src.getWidth(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.translate(out.getWidth() / 2.0, out.getHeight() / 2.0);
        g2.rotate(Math.PI / 2);
        g2.translate(-src.getWidth() / 2.0, -src.getHeight() / 2.0);
        g2.drawImage(src, 0, 0, null);
        g2.dispose();
        return out;
    }

    private static BufferedImage padSprite(BufferedImage img, int padX, int padY) {
        if (img == null || (padX <= 0 && padY <= 0)) return img;
        int newW = img.getWidth()  + padX * 2;
        int newH = img.getHeight() + padY * 2;
        BufferedImage padded = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = padded.createGraphics();
        g2.drawImage(img, padX, padY, null);
        g2.dispose();
        return padded;
    }

    private static BufferedImage makeSquare(BufferedImage img) {
        if (img == null) return null;
        int w = img.getWidth();
        int h = img.getHeight();
        if (w == h) return img;
        int side = Math.max(w, h);
        int padX = (side - w) / 2;
        int padY = (side - h) / 2;
        BufferedImage sq = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = sq.createGraphics();
        g2.drawImage(img, padX, padY, null);
        g2.dispose();
        return sq;
    }

    private static BufferedImage loadSprite(String path) {
        try (InputStream in = MapPanel.class.getResourceAsStream(path)) {
            if (in != null) return ImageIO.read(in);
        } catch (IOException e) {
        }
        return null;
    }

    private static BufferedImage[] loadGrassSprites() {
        BufferedImage[] sprites = new BufferedImage[GRASS_COUNT];
        for (int i = 1; i <= GRASS_COUNT; i++) {
            String path = "/sprites/Grass " + i + ".png";
            try (InputStream in = MapPanel.class.getResourceAsStream(path)) {
                if (in != null) sprites[i - 1] = ImageIO.read(in);
            } catch (IOException e) {
            }
        }
        return sprites;
    }

    private static int[][] buildGrassVariant(int width, int height) {
        Random rng = new Random(0xDEADBEEFL);
        int[][] grid = new int[width][height];
        for (int x = 0; x < width; x++)
            for (int y = 0; y < height; y++)
                grid[x][y] = rng.nextInt(GRASS_COUNT);
        return grid;
    }

    public BufferedImage getGrassSpriteAt(int x, int y) {
        if (grassVariant == null || grassSprites == null) return null;
        return grassSprites[grassVariant[x][y]];
    }

    public BufferedImage getBusSprite() {
        return busSprite;
    }

    public BufferedImage getSpriteFor(VehicleType type) {
        return spriteFor(type);
    }

    private BufferedImage spriteFor(VehicleType type) {
        return switch (type) {
            case BUS -> busSprite;
            case MINIVAN -> minivanSprite;
            case TRUCK -> truckSprite;
            case FREIGHT_TRUCK -> freightTruckSprite;
        };
    }

    private void drawVehicleSprite(Graphics2D g2, BufferedImage sprite,
            int px, int py, int ts, int margin, int dirDx, int dirDy) {
        int bx = px + margin;
        int by = py + margin;
        int bw = ts - margin * 2;
        int bh = ts - margin * 2;
        if (dirDx < 0) {
            AffineTransform at = new AffineTransform();
            at.translate(bx + bw, by);
            at.scale(-(double) bw / sprite.getWidth(),
                    (double) bh / sprite.getHeight());
            g2.drawImage(sprite, at, null);
        } else if (dirDy != 0) {
            AffineTransform save = g2.getTransform();
            g2.translate(bx + bw / 2.0, by + bh / 2.0);
            g2.rotate(dirDy > 0 ? Math.PI / 2 : -Math.PI / 2);
            g2.drawImage(sprite, -bw / 2, -bh / 2, bw, bh, null);
            g2.setTransform(save);
        } else {
            g2.drawImage(sprite, bx, by, bw, bh, null);
        }
    }

    /**

    // -------------------------------------------------------------------------
    // Kenney atlas tile coordinates for the 9 building positions (col, row).
    // Bitmask: N=1, E=2, S=4, W=8.  Index into arrays = bitmask value (0-15).
    // -------------------------------------------------------------------------

    /** Kenney tilemap grid coords [col, row] for each city building position. */
    private static final int[][] CITY_TILE_COORDS = {
        // TL=0   T=1    TR=2   L=3    C=4    R=5    BL=6   B=7    BR=8
        {16, 0}, {18, 0}, {21, 0},
        {16, 2}, {18, 2}, {21, 2},
        {16, 4}, {18, 4}, {21, 4}
    };

    /** Kenney tilemap grid coords [col, row] for each facility building position. */
    private static final int[][] FACILITY_TILE_COORDS = {
        // TL=0    T=1     TR=2    L=3     C=4     R=5     BL=6    B=7     BR=8
        {0, 10}, {1, 10}, {2, 10},
        {0, 11}, {1, 11}, {2, 11},
        {0, 12}, {1, 12}, {2, 12}
    };

    /**
     * Builds the 16-entry garage bitmask array from 6 pre-saved PNG tiles:
     * 3 originals (left/center/right) for the top half and their vertical mirrors for the bottom half.
     *
     * <p>Row selection: top if no north neighbor, bottom if north neighbor present.
     * Col selection: left if only east neighbor present, right if only west neighbor present, center otherwise.
     */
    private static BufferedImage[] buildGarageTiles() {
        BufferedImage topL = loadSprite("/sprites/kenney/garage-top-l.png");
        BufferedImage topC = loadSprite("/sprites/kenney/garage-top-c.png");
        BufferedImage topR = loadSprite("/sprites/kenney/garage-top-r.png");
        BufferedImage botL = loadSprite("/sprites/kenney/garage-bot-l.png");
        BufferedImage botC = loadSprite("/sprites/kenney/garage-bot-c.png");
        BufferedImage botR = loadSprite("/sprites/kenney/garage-bot-r.png");

        BufferedImage[] result = new BufferedImage[16];
        for (int mask = 0; mask < 16; mask++) {
            boolean hasN = (mask & 1) != 0;  // N=1
            boolean hasE = (mask & 2) != 0;  // E=2
            boolean hasW = (mask & 8) != 0;  // W=8

            // Top row when no northern neighbour; bottom row otherwise.
            BufferedImage[] row = hasN
                    ? new BufferedImage[]{botL, botC, botR}
                    : new BufferedImage[]{topL, topC, topR};

            // Left-most tile: has east neighbour but no west; right-most: opposite; else center.
            if (!hasW && hasE) {
                result[mask] = row[0]; // left
            } else if (hasW && !hasE) {
                result[mask] = row[2]; // right
            } else {
                result[mask] = row[1]; // center
            }
        }
        return result;
    }

    /**
     * Crops a 16×16 tile from the Kenney tilemap atlas at the given grid position.
     * The atlas uses 16px tiles with 1px spacing between them.
     */
    private static BufferedImage cropAtlasTile(BufferedImage atlas, int col, int row) {
        if (atlas == null) return null;
        int x = col * 17;
        int y = row * 17;
        if (x + 16 > atlas.getWidth() || y + 16 > atlas.getHeight()) return null;
        BufferedImage out = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(atlas.getSubimage(x, y, 16, 16), 0, 0, null);
        g.dispose();
        return out;
    }

    /**
     * Builds a 16-entry bitmask lookup array for a building type (city or facility).
     * The {@code coords} array holds 9 [col,row] pairs in order:
     * TL, T, TR, L, C, R, BL, B, BR.
     * Each bitmask entry maps to the correct border/corner/interior tile.
     */
    private static BufferedImage[] buildBuildingTiles(BufferedImage atlas, int[][] coords) {
        // Extract the 9 position sprites
        BufferedImage tl = cropAtlasTile(atlas, coords[0][0], coords[0][1]);
        BufferedImage t  = cropAtlasTile(atlas, coords[1][0], coords[1][1]);
        BufferedImage tr = cropAtlasTile(atlas, coords[2][0], coords[2][1]);
        BufferedImage l  = cropAtlasTile(atlas, coords[3][0], coords[3][1]);
        BufferedImage c  = cropAtlasTile(atlas, coords[4][0], coords[4][1]);
        BufferedImage r  = cropAtlasTile(atlas, coords[5][0], coords[5][1]);
        BufferedImage bl = cropAtlasTile(atlas, coords[6][0], coords[6][1]);
        BufferedImage b  = cropAtlasTile(atlas, coords[7][0], coords[7][1]);
        BufferedImage br = cropAtlasTile(atlas, coords[8][0], coords[8][1]);

        BufferedImage[] byMask = new BufferedImage[16];
        for (int mask = 0; mask < 16; mask++) {
            boolean noN = (mask & 1) == 0;
            boolean noE = (mask & 2) == 0;
            boolean noS = (mask & 4) == 0;
            boolean noW = (mask & 8) == 0;

            BufferedImage tile;
            if      (noN && noW && !noS && !noE) tile = tl;  // top-left corner
            else if (noN && noE && !noS && !noW) tile = tr;  // top-right corner
            else if (noS && noW && !noN && !noE) tile = bl;  // bottom-left corner
            else if (noS && noE && !noN && !noW) tile = br;  // bottom-right corner
            else if (noN && !noS)                tile = t;   // top edge
            else if (noS && !noN)                tile = b;   // bottom edge
            else if (noW && !noE)                tile = l;   // left edge
            else if (noE && !noW)                tile = r;   // right edge
            else                                 tile = c;   // interior or isolated
            byMask[mask] = tile;
        }
        return byMask;
    }

    /**
     * Draws a city or facility tile using neighbor-aware Kenney building sprites.
     * Checks the four cardinal neighbours for the same tile type and picks the
     * correct corner/edge/interior tile from the pre-built bitmask lookup.
     */
    private void drawBuildingTile(Graphics2D g2, int tileX, int tileY,
                                  int px, int py, int ts,
                                  TileType type, BufferedImage[] byMask) {
        int mask = 0;
        if (isSameType(tileX, tileY - 1, type)) mask |= 1; // N
        if (isSameType(tileX + 1, tileY, type)) mask |= 2; // E
        if (isSameType(tileX, tileY + 1, type)) mask |= 4; // S
        if (isSameType(tileX - 1, tileY, type)) mask |= 8; // W

        BufferedImage sprite = (byMask != null) ? byMask[mask] : null;
        if (sprite != null) {
            g2.drawImage(sprite, px, py, ts, ts, null);
        } else {
            g2.setColor(getFillColor(type));
            g2.fillRect(px, py, ts, ts);
        }
    }

    private boolean isSameType(int x, int y, TileType type) {
        return gameMap.isInBounds(x, y) && gameMap.getTile(x, y).getType() == type;
    }

    /**
     * Draws a forest tile: grass base, then the tree sprite chosen by treeCount.
     */
    private void drawForestTile(Graphics2D g2, int tileX, int tileY, int px, int py, int ts) {
        // Draw grass base
        BufferedImage grass = getGrassSpriteAt(tileX, tileY);
        if (grass != null) {
            g2.drawImage(grass, px, py, ts, ts, null);
        } else {
            g2.setColor(getFillColor(TileType.EMPTY));
            g2.fillRect(px, py, ts, ts);
        }

        if (treeSprite == null) {
            g2.setColor(getFillColor(TileType.FOREST));
            g2.fillRect(px, py, ts, ts);
            return;
        }

        int count = Math.max(1, Math.min(4, gameMap.getTile(tileX, tileY).getTreeCount()));

        // Each entry: { centerX_frac, centerY_frac, treeWidth_frac } — fractions of ts.
        // Trees are centered at (cx, cy) and drawn treeWidth wide (height scales by sprite aspect).
        float[][] layout = switch (count) {
            case 1  -> new float[][] {
                    {0.50f, 0.58f, 0.90f}
            };
            case 2  -> new float[][] {
                    {0.27f, 0.60f, 0.54f},
                    {0.73f, 0.60f, 0.54f}
            };
            case 3  -> new float[][] {
                    {0.50f, 0.33f, 0.50f},
                    {0.22f, 0.70f, 0.50f},
                    {0.78f, 0.70f, 0.50f}
            };
            default -> new float[][] {
                    {0.25f, 0.28f, 0.50f},
                    {0.75f, 0.28f, 0.50f},
                    {0.25f, 0.73f, 0.50f},
                    {0.75f, 0.73f, 0.50f}
            };
        };

        float aspect = (float) treeSprite.getWidth() / treeSprite.getHeight();
        for (float[] pos : layout) {
            float treeW = pos[2] * ts;
            float treeH = treeW / aspect;
            int tx = Math.round(px + pos[0] * ts - treeW / 2);
            int ty = Math.round(py + pos[1] * ts - treeH / 2);
            g2.drawImage(treeSprite, tx, ty, Math.round(treeW), Math.round(treeH), null);
        }
    }

    private Color getFillColor(TileType type) {
        return switch (type) {
            case EMPTY    -> new Color(100, 130, 90);
            case ROAD     -> new Color(80, 80, 80);
            case CITY     -> new Color(70, 130, 180);
            case FACILITY -> new Color(210, 140, 50);
            case WATER    -> new Color(60, 140, 200);
            case FOREST   -> new Color(40, 110, 40);
            case BRIDGE   -> new Color(160, 120, 60);
            case STOP     -> new Color(240, 220, 50);
            case GARAGE   -> new Color(100, 100, 180);
        };
    }
}
