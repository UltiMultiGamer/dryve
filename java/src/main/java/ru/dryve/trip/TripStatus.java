package ru.dryve.trip;

import java.util.Map;
import java.util.Optional;

/**
 * Состояние поездки — конечный автомат. Каждое состояние само знает,
 * в какие состояния из него можно перейти (таблица переходов внутри перечисления).
 */
public enum TripStatus {
    RESERVED, DRIVING, PARKED, FINISHED, CANCELLED, EXPIRED;

    private static final Map<TripStatus, Map<TripAction, TripStatus>> TRANSITIONS = Map.of(
            RESERVED, Map.of(TripAction.START, DRIVING, TripAction.CANCEL, CANCELLED, TripAction.EXPIRE, EXPIRED),
            DRIVING, Map.of(TripAction.PARK, PARKED, TripAction.FINISH, FINISHED),
            PARKED, Map.of(TripAction.RESUME, DRIVING, TripAction.FINISH, FINISHED));

    public Optional<TripStatus> on(TripAction action) {
        return Optional.ofNullable(TRANSITIONS.getOrDefault(this, Map.of()).get(action));
    }

    public TripStatus next(TripAction action) {
        return on(action).orElseThrow(() -> new IllegalTransitionException(this, action));
    }

    public boolean isActive() {
        return this == RESERVED || this == DRIVING || this == PARKED;
    }

    public boolean isFinal() {
        return !isActive();
    }
}
