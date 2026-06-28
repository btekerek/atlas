package com.atlas.model.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Drives the game loop by firing ticks to all registered Tickable listeners.
 * The tick rate is determined by the current TimeSpeed.
 */
public class SimulationClock {

    private static final int BASE_TICKS_PER_SECOND = 4;

    private final ScheduledExecutorService scheduler;
    private final List<Tickable> listeners;
    private ScheduledFuture<?> tickTask;
    private TimeSpeed speed;
    private long tickCount;

    public SimulationClock() {
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.listeners = new ArrayList<>();
        this.speed = TimeSpeed.PAUSED;
        this.tickCount = 0;
    }

    /**
     * Registers a Tickable to receive onTick() calls each tick.
     */
    public void register(Tickable listener) {
        listeners.add(listener);
    }

    /**
     * Unregisters a Tickable from receiving tick calls.
     */
    public void unregister(Tickable listener) {
        listeners.remove(listener);
    }

    /**
     * Sets the simulation speed and restarts the tick scheduler.
     */
    public void setSpeed(TimeSpeed newSpeed) {
        this.speed = newSpeed;
        restartScheduler();
    }

    public TimeSpeed getSpeed() { return speed; }
    public long getTickCount() { return tickCount; }

    /**
     * Restores the tick counter from a saved game so in-game elapsed time
     * (used for vehicle age progression and future-dated maintenance events)
     * resumes from the saved value rather than resetting to zero.
     */
    public void setTickCount(long tickCount) {
        if (tickCount < 0) {
            throw new IllegalArgumentException("Tick count cannot be negative: " + tickCount);
        }
        this.tickCount = tickCount;
    }

    /**
     * Stops the scheduler and releases resources.
     * Call this when the game session ends.
     */
    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel(false);
        }
        scheduler.shutdownNow();
    }

    private void restartScheduler() {
        if (tickTask != null) {
            tickTask.cancel(false);
            tickTask = null;
        }

        if (speed == TimeSpeed.PAUSED) {
            return;
        }

        long intervalMillis = getIntervalMillis(speed);
        tickTask = scheduler.scheduleAtFixedRate(
            this::tick, 0, intervalMillis, TimeUnit.MILLISECONDS
        );
    }

    private void tick() {
        tickCount++;
        for (Tickable listener : new ArrayList<>(listeners)) {
            listener.onTick(tickCount);
        }
    }

    private long getIntervalMillis(TimeSpeed speed) {
        int multiplier = switch (speed) {
            case NORMAL    -> 1;
            case FAST      -> 2;
            case VERY_FAST -> 4;
            case PAUSED    -> 1;
        };
        return 1000L / (BASE_TICKS_PER_SECOND * multiplier);
    }
}