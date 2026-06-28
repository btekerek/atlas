package com.atlas.model.vehicle;

import com.atlas.model.cargo.CargoType;
import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.City;
import com.atlas.model.map.Facility;
import com.atlas.model.map.FacilityRole;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleServiceTest {

    private GameMap map;
    private Economy economy;
    private VehicleService vehicleService;

    @BeforeEach
    void setUp() {
        map = new GameMap(24, 24);
        economy = new Economy();
        vehicleService = new VehicleService(map, economy);
    }

    @Test
    void addVehicleMarksStartTileAsRoad() {
        Bus bus = new Bus(6, 6);

        vehicleService.addVehicle(bus);

        assertEquals(TileType.ROAD, map.getTile(6, 6).getType());
        assertEquals(1, vehicleService.getVehicles().size());
    }

    @Test
    void assignRouteSetsVehicleStateToMoving() {
        Bus bus = new Bus(5, 10);
        vehicleService.addVehicle(bus);

        Route route = new Route("R1");
        Stop a = new Stop(5, 10, "A");
        Stop b = new Stop(6, 10, "B");
        route.addStop(a);
        route.addStop(b);

        vehicleService.assignRoute(bus, route);

        assertEquals(VehicleState.MOVING, bus.getState());
        assertEquals(route, bus.getRoute());
    }

    @Test
    void registerVehicleDoesNotMutateUnderlyingTile() {
        map.setTileType(7, 7, TileType.STOP);
        Bus bus = new Bus(7, 7);

        vehicleService.registerVehicle(bus);

        assertEquals(TileType.STOP, map.getTile(7, 7).getType());
        assertEquals(1, vehicleService.getVehicles().size());
    }

    @Test
    void purchaseVehicleRegistersAndDeductsCapital() throws InsufficientFundsException {
        long before = economy.getCapital();

        Vehicle bought = vehicleService.purchaseVehicle(VehicleType.BUS, 4, 4);

        assertTrue(bought instanceof Bus);
        assertEquals(before - bought.getPurchasePrice(), economy.getCapital());
        assertEquals(1, vehicleService.getVehicles().size());
        assertSame(bought, vehicleService.getVehicles().get(0));
    }

    @Test
    void purchaseVehicleWithoutEconomyStillRegistersVehicle() throws InsufficientFundsException {
        VehicleService noEconomyService = new VehicleService(map);

        Vehicle bought = noEconomyService.purchaseVehicle(VehicleType.TRUCK, 3, 3);

        assertTrue(bought instanceof Truck);
        assertEquals(1, noEconomyService.getVehicles().size());
    }

    @Test
    void purchaseVehicleWithInsufficientFundsThrows() {
        VehicleService poorService = new VehicleService(map, new Economy(1));

        assertThrows(InsufficientFundsException.class,
                () -> poorService.purchaseVehicle(VehicleType.FREIGHT_TRUCK, 4, 4));
    }

    @Test
    void onTickMovesVehicleTowardStopOnRoad() {
        for (int x = 5; x <= 8; x++) {
            map.setTileType(x, 10, TileType.ROAD);
        }
        map.setTileType(8, 10, TileType.STOP);

        Bus bus = new Bus(5, 10);
        vehicleService.addVehicle(bus);

        Route route = new Route("R1");
        Stop a = new Stop(5, 10, "A"); // first — vehicle teleports here
        Stop b = new Stop(8, 10, "B"); // second — vehicle moves toward here
        route.addStop(a);
        route.addStop(b);

        vehicleService.assignRoute(bus, route);
        vehicleService.onTick(1); // at A, advance index to target B
        vehicleService.onTick(2); // move one step toward B

        assertEquals(6, bus.getX());
        assertEquals(10, bus.getY());
    }

    @Test
    void onTickDoesNotMoveVehicleIntoNonRoadTile() {
        map.setTileType(5, 10, TileType.ROAD);
        map.setTileType(6, 10, TileType.WATER);
        map.setTileType(7, 10, TileType.STOP);

        Bus bus = new Bus(5, 10);
        vehicleService.addVehicle(bus);

        Route route = new Route("R1");
        Stop a = new Stop(5, 10, "A");
        Stop b = new Stop(7, 10, "B");
        route.addStop(a);
        route.addStop(b);

        vehicleService.assignRoute(bus, route);
        vehicleService.onTick(1);
        vehicleService.onTick(2);

        assertEquals(5, bus.getX());
        assertEquals(10, bus.getY());
    }

    @Test
    void onTickUnloadsToFacilityAndPaysFreightRevenue() {
        map.setTileType(1, 1, TileType.STOP);
        map.setTileType(2, 1, TileType.STOP);

        Facility steelMill = new Facility(1, 1, 1, 1, FacilityRole.STEEL_MILL);
        Stop facilityStop = new Stop(1, 1, "Mill");
        facilityStop.linkTo(steelMill);
        Stop waypoint = new Stop(2, 1, "Waypoint");

        Truck truck = new Truck(1, 1);
        truck.restoreCargo(CargoType.IRON_ORE, 10);
        vehicleService.addVehicle(truck);

        Route route = new Route("R1");
        route.addStop(facilityStop);
        route.addStop(waypoint);
        vehicleService.assignRoute(truck, route);

        long before = economy.getCapital();
        vehicleService.onTick(1);

        assertTrue(truck.isEmpty());
        assertEquals(10, steelMill.getStock(CargoType.IRON_ORE));
        assertEquals(before + (10 * CargoType.IRON_ORE.getRevenuePerUnit()), economy.getCapital());
    }

    @Test
    void onTickUnloadsAtCityThenLoadsPassengers() {
        map.setTileType(3, 3, TileType.STOP);
        map.setTileType(4, 3, TileType.STOP);

        City city = new City(3, 3, 1, 1, "City");
        city.setDemand(CargoType.PASSENGERS, 20.0);
        Stop cityStop = new Stop(3, 3, "City Stop");
        cityStop.linkTo(city);
        Stop waypoint = new Stop(4, 3, "W");

        Bus bus = new Bus(3, 3);
        bus.restoreCargo(CargoType.PASSENGERS, 10);
        vehicleService.addVehicle(bus);

        Route route = new Route("R1");
        route.addStop(cityStop);
        route.addStop(waypoint);
        vehicleService.assignRoute(bus, route);

        long before = economy.getCapital();
        vehicleService.onTick(1);

        assertEquals(10, city.getPassengersDelivered());
        assertEquals(CargoType.PASSENGERS, bus.getCargoType());
        assertEquals(bus.getCapacity(), bus.getCargoAmount());
        assertEquals(before + (10 * CargoType.PASSENGERS.getRevenuePerUnit()), economy.getCapital());
    }

    @Test
    void maintenanceCycleReturnsToGarageAndDeductsCost() {
        map.setTileType(0, 1, TileType.GARAGE);
        map.setTileType(1, 1, TileType.ROAD);
        map.setTileType(2, 1, TileType.STOP);
        map.setTileType(3, 1, TileType.STOP);

        Bus bus = new Bus(2, 1);
        vehicleService.addVehicle(bus);

        Route route = new Route("R1");
        route.addStop(new Stop(2, 1, "A"));
        route.addStop(new Stop(3, 1, "B"));
        vehicleService.assignRoute(bus, route);

        long before = economy.getCapital();

        vehicleService.onTick(360);
        assertEquals(VehicleState.WAITING_FOR_MAINTENANCE, bus.getState());
        assertEquals(1, bus.getX());
        assertEquals(1, bus.getY());

        vehicleService.onTick(361);
        assertEquals(0, bus.getX());
        assertEquals(1, bus.getY());

        vehicleService.onTick(362);
        assertEquals(VehicleState.MOVING, bus.getState());
        assertEquals(before - bus.getMaintenanceCost(), economy.getCapital());
    }

    @Test
    void getVehiclesReturnsUnmodifiableList() {
        Bus bus = new Bus(1, 1);
        vehicleService.addVehicle(bus);

        assertThrows(UnsupportedOperationException.class,
                () -> vehicleService.getVehicles().add(new Minivan(2, 2)));
    }
}