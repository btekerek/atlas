package com.atlas.view;


import com.atlas.model.map.GameMap;
import com.atlas.model.map.TileType;
import com.atlas.model.vehicle.Vehicle;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * Renders a compact overview of the full map and current vehicle positions.
 */
public class MinimapPanel extends JPanel {

    private static final int TILE_SIZE = 6;
    private static final int GRID_WIDTH = 24;
    private static final int GRID_HEIGHT = 24;

    private final GameMap gameMap;
    private final MapPanel mapPanel;
    private List<Vehicle> vehicles;
    private final Timer repaintTimer;

    public MinimapPanel(GameMap gameMap, MapPanel mapPanel) {
        this.gameMap = gameMap;
        this.mapPanel = mapPanel;
        this.vehicles = List.of();
        setOpaque(true);
        setPreferredSize(new Dimension(
            GRID_WIDTH * TILE_SIZE,
            GRID_HEIGHT * TILE_SIZE
        ));

        MouseAdapter navMouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                navigateToMiniPixel(e.getX(), e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                navigateToMiniPixel(e.getX(), e.getY());
            }
        };
        addMouseListener(navMouse);
        addMouseMotionListener(navMouse);

        // Keep the minimap in sync with simulation movement and edits.
        this.repaintTimer = new Timer(33, e -> repaint());
    }

    public void setVehicles(List<Vehicle> vehicles) {
        this.vehicles = vehicles;
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        repaintTimer.start();
    }

    @Override
    public void removeNotify() {
        repaintTimer.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int mapWidth = gameMap.getWidth();
        int mapHeight = gameMap.getHeight();

        int miniWidthPx = Math.max(1, getWidth());
        int miniHeightPx = Math.max(1, getHeight());
        double cellW = miniWidthPx / (double) GRID_WIDTH;
        double cellH = miniHeightPx / (double) GRID_HEIGHT;

        // Draw the minimap across the full available panel bounds.
        for (int miniX = 0; miniX < GRID_WIDTH; miniX++) {
            for (int miniY = 0; miniY < GRID_HEIGHT; miniY++) {
                int worldX = miniX * mapWidth / GRID_WIDTH;
                int worldY = miniY * mapHeight / GRID_HEIGHT;
                TileType type = gameMap.getTile(worldX, worldY).getType();
                int px = (int) Math.floor(miniX * cellW);
                int py = (int) Math.floor(miniY * cellH);
                int pw = Math.max(1, (int) Math.ceil((miniX + 1) * cellW) - px);
                int ph = Math.max(1, (int) Math.ceil((miniY + 1) * cellH) - py);
                g2.setColor(getFillColor(type));
                g2.fillRect(px, py, pw, ph);
            }
        }

        Rectangle view = mapPanel.getVisibleTileBounds();
        if (view != null) {
            int vx = (int) Math.round(view.x * miniWidthPx / (double) mapWidth);
            int vy = (int) Math.round(view.y * miniHeightPx / (double) mapHeight);
            int vw = Math.max(2, (int) Math.round(view.width * miniWidthPx / (double) mapWidth));
            int vh = Math.max(2, (int) Math.round(view.height * miniHeightPx / (double) mapHeight));

            g2.setColor(new Color(255, 255, 255, 40));
            g2.fillRect(vx, vy, vw, vh);
            g2.setColor(new Color(255, 255, 255, 220));
            g2.drawRect(vx, vy, Math.max(1, vw - 1), Math.max(1, vh - 1));
        }

        g2.setColor(new Color(255, 255, 255, 95));
        g2.drawRect(0, 0, miniWidthPx - 1, miniHeightPx - 1);

        // Draw vehicle markers as compact dots centered on their tiles.
        for (Vehicle vehicle : vehicles) {
            int centerX = (int) Math.round((vehicle.getX() + 0.5) * miniWidthPx / (double) mapWidth);
            int centerY = (int) Math.round((vehicle.getY() + 0.5) * miniHeightPx / (double) mapHeight);
            g2.setColor(getVehicleColor(vehicle));
            g2.fillOval(centerX - 2, centerY - 2, 4, 4);
        }

        g2.dispose();
    }

    private void navigateToMiniPixel(int px, int py) {
        int miniWidthPx = Math.max(1, getWidth());
        int miniHeightPx = Math.max(1, getHeight());
        int clampedX = Math.max(0, Math.min(miniWidthPx - 1, px));
        int clampedY = Math.max(0, Math.min(miniHeightPx - 1, py));

        int worldX = (int) Math.floor(clampedX * gameMap.getWidth() / (double) miniWidthPx);
        int worldY = (int) Math.floor(clampedY * gameMap.getHeight() / (double) miniHeightPx);
        mapPanel.centerOnTile(worldX, worldY);
        repaint();
    }

    private Color getFillColor(TileType type) {
        return switch (type) {
            case EMPTY -> new Color(100, 130, 90);
            case ROAD -> new Color(80, 80, 80);
            case CITY -> new Color(70, 130, 180);
            case FACILITY -> new Color(210, 140, 50);
            case WATER -> new Color(60, 140, 200);
            case FOREST -> new Color(40, 110, 40);
            case BRIDGE -> new Color(160, 120, 60);
            case STOP -> new Color(240, 220, 50);
            case GARAGE -> new Color(180, 80, 80);
        };
    }

    private Color getVehicleColor(Vehicle vehicle) {
        return switch (vehicle.getType()) {
            case BUS -> new Color(255, 80, 80);
            case MINIVAN -> new Color(255, 160, 40);
            case TRUCK -> new Color(160, 80, 200);
            case FREIGHT_TRUCK -> new Color(80, 180, 80);
        };
    }
}