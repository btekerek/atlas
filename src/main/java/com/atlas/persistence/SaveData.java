package com.atlas.persistence;

import java.util.List;
import java.util.Map;

public record SaveData(
        int version,
        long savedAtMillis,
        MapData map,
        EconomyData economy,
        ClockData clock,
        List<StopData> stops,
        List<GarageData> garages,
        List<RouteData> routes,
        List<VehicleData> vehicles,
        List<FacilityData> facilities,
        List<CityData> cities,
        int stopCounter,
        int routeCounter
) {

    public static final int CURRENT_VERSION = 2;

    public record MapData(
            int width,
            int height,
            String[][] tileTypes,
            int[][] treeCounts,
            String[][] bridgeTypes
    ) {
        public MapData(int width, int height, String[][] tileTypes, int[][] treeCounts) {
            this(width, height, tileTypes, treeCounts, null);
        }
    }

    public record StopData(int x, int y, String name) { }

    public record GarageData(int x, int y) { }

    public record RouteData(
            String name,
            List<Integer> stopIndices,
            int currentStopIndex,
            int direction
    ) { }

    public record VehicleData(
            String vehicleType,
            int x,
            int y,
            int age,
            String state,
            Integer routeIndex,
            String cargoType,
            int cargoAmount
    ) { }

    public record FacilityData(
            int x,
            int y,
            int width,
            int height,
            String role,
            Map<String, Integer> stock
    ) { }

    public record CityData(
            int x,
            int y,
            int width,
            int height,
            String name,
            Map<String, Double> demand,
            int passengersDelivered,
            int freightDelivered
    ) { }

    public record EconomyData(
            long capital,
            boolean bankrupt,
            List<TransactionData> transactions
    ) { }

    public record TransactionData(
            long amount,
            String type,
            boolean isIncome,
            long timestampEpochMillis
    ) { }

    public record ClockData(String speed, long tickCount) { }
}