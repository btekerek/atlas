package com.atlas.model.map;

/**
 * Thrown when a bridge cannot be placed across the selected water crossing.
 */
public class InvalidBridgePlacementException extends Exception {

    public InvalidBridgePlacementException(String message) {
        super(message);
    }
}