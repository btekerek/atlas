package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Represents the game world as a 2D grid of tiles.
 * Pre-places cities and industrial facilities at fixed positions, and owns the
 * authoritative registries of {@link Facility} and {@link City} instances so
 * every part of the game (services, UI, persistence) looks them up in one
 * place.
 */
public class GameMap {

    private final int width;
    private final int height;
    private final Tile[][] tiles;
    private final List<Facility> facilities;
    private final List<City> cities;

    public GameMap(int width, int height) {
        this.width = width;
        this.height = height;
        this.tiles = new Tile[width][height];
        this.facilities = new ArrayList<>();
        this.cities = new ArrayList<>();
        initTiles();
        generateTerrain();
        placeDefaultEntities();
    }

    /**
 * Generates natural terrain: connected rivers, compact lakes, and forest clusters.
 */
private void generateTerrain() {
    generateWaterFields();
    generateForests();
}

/**
 * Places deterministic water fields so every new map starts with actual
 * lakes and rivers instead of isolated decorative water tiles.
 */
private void generateWaterFields() {
    if (width < 30 || height < 20) {
        return;
    }

    int riverBaseY = Math.max(8, Math.min(height - 8, (int) Math.round(height * 0.34)));

    for (int x = 0; x < width; x++) {
        int y = riverBaseY + (int) Math.round(2.0 * Math.sin(x / 8.0));
        paintWater(x, y);

        if (height >= 35) {
            paintWater(x, y + 1);
        }
    }

    if (width >= 80 && height >= 45) {
        int branchX = Math.min(width - 8, Math.max(8, (int) Math.round(width * 0.76)));

        for (int y = riverBaseY; y < Math.min(height - 8, (int) Math.round(height * 0.82)); y++) {
            int x = branchX + (int) Math.round(2.0 * Math.sin(y / 5.0));
            paintWater(x, y);
        }
    }

    paintLake(
            Math.max(12, width / 4),
            Math.max(12, (int) Math.round(height * 0.42)),
            5,
            3
    );

    if (width >= 70 && height >= 40) {
        paintLake(
                Math.min(width - 7, (int) Math.round(width * 0.92)),
                Math.max(10, (int) Math.round(height * 0.46)),
                4,
                3
        );
    }
}

private void paintLake(int centerX, int centerY, int radiusX, int radiusY) {
    for (int dx = -radiusX; dx <= radiusX; dx++) {
        for (int dy = -radiusY; dy <= radiusY; dy++) {
            double normalized = (dx * dx) / (double) (radiusX * radiusX)
                    + (dy * dy) / (double) (radiusY * radiusY);

            if (normalized <= 1.0) {
                paintWater(centerX + dx, centerY + dy);
            }
        }
    }
}

private void paintWater(int x, int y) {
    if (isInBounds(x, y) && tiles[x][y].getType() == TileType.EMPTY) {
        tiles[x][y].setType(TileType.WATER);
    }
}

private void generateForests() {
    Random rng = new Random(0xA71A5L);

    int rightStart = Math.max(0, width - 28);
    int rightEnd = Math.min(width - 1, width - 14);
    int upperStartY = 1;
    int upperEndY = Math.min(height - 1, 9);

    for (int x = rightStart; x <= rightEnd; x++) {
        for (int y = upperStartY; y <= upperEndY; y++) {
            if (tiles[x][y].getType() == TileType.EMPTY && rng.nextDouble() < 0.55) {
                tiles[x][y].setType(TileType.FOREST);
                tiles[x][y].setTreeCount(1 + rng.nextInt(4));
            }
        }
    }

    int leftStart = 5;
    int leftEnd = Math.min(width - 1, 18);
    int lowerStartY = Math.max(0, height - 12);
    int lowerEndY = Math.max(lowerStartY, Math.min(height - 1, height - 4));

    for (int x = leftStart; x <= leftEnd; x++) {
        for (int y = lowerStartY; y <= lowerEndY; y++) {
            if (tiles[x][y].getType() == TileType.EMPTY && rng.nextDouble() < 0.50) {
                tiles[x][y].setType(TileType.FOREST);
                tiles[x][y].setTreeCount(1 + rng.nextInt(4));
            }
        }
    }
}

    /**
     * Fills the entire grid with empty tiles.
     */
    private void initTiles() {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                tiles[x][y] = new Tile(x, y, TileType.EMPTY);
            }
        }
    }

    private void placeDefaultEntities() {
        registerCity(new City(2, 2, 10, 5, "A"),
                new double[] { 10.0, 13.0, 3.0, 0.0, 3.0 });
        registerCity(new City(81, 12, 7, 9, "B"),
                new double[] { 10.0, 10.0, 2.0, 0.0, 4.0 });
        registerCity(new City(37, 48, 11, 3, "C"),
                new double[] { 10.0, 10.0, 2.0, 0.0, 4.0 });
        registerCity(new City(19, 32, 17, 5, "D"),
                new double[] { 10.0, 10.0, 2.0, 0.0, 4.0 });
        registerCity(new City(84, 33, 4, 8, "E"),
                new double[] { 10.0, 10.0, 2.0, 0.0, 4.0 });
        registerCity(new City(53, 28, 20, 7, "E"),
                new double[] { 10.0, 10.0, 2.0, 0.0, 4.0 });

        registerFacility(new Facility(4, 25, 4, 3, FacilityRole.MINE));
        registerFacility(new Facility(69, 10, 6, 7, FacilityRole.MINE));
        registerFacility(new Facility(40, 17, 5, 5, FacilityRole.FOREST_CAMP));
        registerFacility(new Facility(29, 8, 5, 3, FacilityRole.FOREST_CAMP));
        registerFacility(new Facility(80, 46, 2, 6, FacilityRole.STEEL_MILL));
        registerFacility(new Facility(69, 3, 10, 3, FacilityRole.STEEL_MILL));
        registerFacility(new Facility(50, 2, 3, 4, FacilityRole.PAPER_MILL));
        registerFacility(new Facility(3, 48, 9, 2, FacilityRole.PAPER_MILL));

        placeArea(10, 10, GarageService.GARAGE_WIDTH, GarageService.GARAGE_HEIGHT, TileType.GARAGE);
        placeArea(14, 6, GarageService.GARAGE_WIDTH, GarageService.GARAGE_HEIGHT, TileType.GARAGE);
    }

    /**
     * Paints a city's footprint with CITY tiles, seeds its demand from the
     * provided values (indexed by {@link CargoType#ordinal()}), and registers
     * it with this map.
     */
    private void registerCity(City city, double[] initialDemandByOrdinal) {
        placeArea(city.getX(), city.getY(), city.getWidth(), city.getHeight(), TileType.CITY);
        CargoType[] all = CargoType.values();
        for (int i = 0; i < all.length && i < initialDemandByOrdinal.length; i++) {
            double v = initialDemandByOrdinal[i];
            if (v > 0) {
                city.setDemand(all[i], v);
            }
        }
        cities.add(city);
    }

    /**
     * Paints a facility's footprint with FACILITY tiles and registers it.
     */
    private void registerFacility(Facility facility) {
        placeArea(facility.getX(), facility.getY(),
                facility.getWidth(), facility.getHeight(), TileType.FACILITY);
        facilities.add(facility);
    }

    /**
     * Marks a rectangular area of tiles with the given type.
     */
    private void placeArea(int startX, int startY, int w, int h, TileType type) {
        for (int x = startX; x < startX + w; x++) {
            for (int y = startY; y < startY + h; y++) {
                if (isInBounds(x, y)) {
                    tiles[x][y].setType(type);
                }
            }
        }
    }

    /**
     * Returns the tile at the given coordinates.
     *
     * @throws IllegalArgumentException if coordinates are out of bounds
     */
    public Tile getTile(int x, int y) {
        if (!isInBounds(x, y)) {
            throw new IllegalArgumentException(
                    "Coordinates out of bounds: (" + x + ", " + y + ")");
        }
        return tiles[x][y];
    }

    /**
     * Sets the type of the tile at the given coordinates.
     *
     * @throws IllegalArgumentException if coordinates are out of bounds
     */
    public void setTileType(int x, int y, TileType type) {
        if (!isInBounds(x, y)) {
            throw new IllegalArgumentException(
                    "Coordinates out of bounds: (" + x + ", " + y + ")");
        }
        tiles[x][y].setType(type);
    }

    public void setBridge(int x, int y, BridgeType bridgeType) {
    if (!isInBounds(x, y)) {
        throw new IllegalArgumentException(
                "Coordinates out of bounds: (" + x + ", " + y + ")");
    }

    Tile tile = tiles[x][y];
    tile.setType(TileType.BRIDGE);
    tile.setBridgeType(bridgeType == null ? BridgeType.WOODEN : bridgeType);
}

public BridgeType getBridgeTypeAt(int x, int y) {
    if (!isInBounds(x, y)) {
        throw new IllegalArgumentException(
                "Coordinates out of bounds: (" + x + ", " + y + ")");
    }

    return tiles[x][y].getBridgeType();
}

public int countTiles(TileType type) {
    int count = 0;

    for (int x = 0; x < width; x++) {
        for (int y = 0; y < height; y++) {
            if (tiles[x][y].getType() == type) {
                count++;
            }
        }
    }

    return count;
}

    /**
     * Returns true if the given coordinates are within the map boundaries.
     */
    public boolean isInBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** Read-only view of all facilities on the map. */
    public List<Facility> getFacilities() {
        return Collections.unmodifiableList(facilities);
    }

    /** Read-only view of all cities on the map. */
    public List<City> getCities() {
        return Collections.unmodifiableList(cities);
    }

    /**
     * Returns the facility whose 2×2 footprint contains (x,y), or null if
     * none does. O(n) over facilities — n is small (single digits).
     */
    public Facility getFacilityAt(int x, int y) {
        for (Facility f : facilities) {
            if (f.contains(x, y))
                return f;
        }
        return null;
    }

    /**
     * Returns the city whose 3×3 footprint contains (x,y), or null if none
     * does.
     */
    public City getCityAt(int x, int y) {
        for (City c : cities) {
            if (c.contains(x, y))
                return c;
        }
        return null;
    }

    /**
     * Returns the facility that <i>neighbours</i> (x,y) along one of the four
     * cardinal directions, if any. Used to match a newly-placed STOP tile to
     * the facility whose edge it sits on.
     */
    public Facility getAdjacentFacility(int x, int y) {
        int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int[] d : dirs) {
            Facility f = getFacilityAt(x + d[0], y + d[1]);
            if (f != null)
                return f;
        }
        return null;
    }

    public City getAdjacentCity(int x, int y) {
        int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int[] d : dirs) {
            City c = getCityAt(x + d[0], y + d[1]);
            if (c != null)
                return c;
        }
        return null;
    }

    /**
     * Restore hook used only by the persistence layer. Replaces the facility
     * and city registries wholesale — callers are responsible for also
     * restoring the tile grid so the two remain consistent.
     */
    public void restoreFacilitiesAndCities(List<Facility> newFacilities, List<City> newCities) {
        facilities.clear();
        cities.clear();
        if (newFacilities != null)
            facilities.addAll(newFacilities);
        if (newCities != null)
            cities.addAll(newCities);
    }
}
