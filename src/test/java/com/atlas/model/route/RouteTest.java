package com.atlas.model.route;

import com.atlas.model.map.Stop;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteTest {

    @Test
    void addStopAndGetCurrentStop() {
        Route route = new Route("R1");
        Stop a = new Stop(1, 1, "A");

        route.addStop(a);

        assertEquals(1, route.getStopCount());
        assertEquals(a, route.getCurrentStop());
    }

    @Test
    void nextStopPingPongsThroughStops() {
        Route route = new Route("R1");
        Stop a = new Stop(1, 1, "A");
        Stop b = new Stop(2, 2, "B");
        Stop c = new Stop(3, 3, "C");

        route.addStop(a);
        route.addStop(b);
        route.addStop(c);

        assertEquals(a, route.getCurrentStop()); // start at A
        route.nextStop();
        assertEquals(b, route.getCurrentStop()); // move to B
        route.nextStop();
        assertEquals(c, route.getCurrentStop()); // move to C
        route.nextStop();
        assertEquals(b, route.getCurrentStop()); // bounce back to B
        route.nextStop();
        assertEquals(a, route.getCurrentStop()); // bounce back to A
    }

    @Test
    void nextStopTwoStopsBouncesCorrectly() {
        Route route = new Route("R1");
        Stop a = new Stop(1, 1, "A");
        Stop b = new Stop(2, 2, "B");

        route.addStop(a);
        route.addStop(b);

        assertEquals(a, route.getCurrentStop());
        route.nextStop();
        assertEquals(b, route.getCurrentStop());
        route.nextStop();
        assertEquals(a, route.getCurrentStop());
    }

    @Test
    void getCurrentStopWithoutStopsThrows() {
        Route route = new Route("R1");

        assertThrows(IllegalStateException.class, route::getCurrentStop);
    }

    @Test
    void getStopsReturnsUnmodifiableList() {
        Route route = new Route("R1");
        route.addStop(new Stop(1, 1, "A"));
        route.addStop(new Stop(2, 2, "B"));

        assertThrows(UnsupportedOperationException.class,
                () -> route.getStops().add(new Stop(3, 3, "C")));
    }
}