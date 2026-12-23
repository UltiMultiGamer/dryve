package ru.dryve.trip;

public class IllegalTransitionException extends IllegalStateException {

    public IllegalTransitionException(TripStatus from, TripAction action) {
        super("недопустимый переход: " + from + " --" + action + "-->");
    }
}
