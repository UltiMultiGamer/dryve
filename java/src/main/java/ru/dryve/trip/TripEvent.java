package ru.dryve.trip;

import java.time.Instant;

/** Запись журнала событий поездки. */
public record TripEvent(TripAction action, Instant at) { }
