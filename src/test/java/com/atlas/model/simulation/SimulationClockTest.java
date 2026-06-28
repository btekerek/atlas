package com.atlas.model.simulation;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class SimulationClockTest {

    @Test
    void clockTicksRegisteredListeners() throws Exception {
        SimulationClock clock = new SimulationClock();
        CountDownLatch latch = new CountDownLatch(2);
        AtomicLong lastTick = new AtomicLong();

        try {
            clock.register(tick -> {
                lastTick.set(tick);
                latch.countDown();
            });

            clock.setSpeed(TimeSpeed.VERY_FAST);

            assertTrue(latch.await(2, TimeUnit.SECONDS), "Expected listener to receive ticks");
            assertTrue(lastTick.get() >= 1);
            assertEquals(TimeSpeed.VERY_FAST, clock.getSpeed());
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void unregisterStopsFurtherCallbacks() throws Exception {
        SimulationClock clock = new SimulationClock();
        CountDownLatch firstTick = new CountDownLatch(1);
        CountDownLatch afterUnregister = new CountDownLatch(1);
        Tickable listener = tick -> {
            if (firstTick.getCount() > 0) {
                firstTick.countDown();
            } else {
                afterUnregister.countDown();
            }
        };

        try {
            clock.register(listener);
            clock.setSpeed(TimeSpeed.NORMAL);
            assertTrue(firstTick.await(2, TimeUnit.SECONDS));

            clock.unregister(listener);
            assertFalse(afterUnregister.await(600, TimeUnit.MILLISECONDS),
                    "Listener should not be called after unregister");
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void setTickCountRejectsNegative() {
        SimulationClock clock = new SimulationClock();
        try {
            assertThrows(IllegalArgumentException.class, () -> clock.setTickCount(-1));
        } finally {
            clock.shutdown();
        }
    }

    @Test
    void setTickCountAcceptsPositive() {
        SimulationClock clock = new SimulationClock();
        try {
            clock.setTickCount(123);
            assertEquals(123, clock.getTickCount());
        } finally {
            clock.shutdown();
        }
    }
}
