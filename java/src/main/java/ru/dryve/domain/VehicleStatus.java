package ru.dryve.domain;

public enum VehicleStatus {
    AVAILABLE, RESERVED, IN_TRIP, SERVICE, OFFLINE;

    public static VehicleStatus fromCode(String code) {
        return valueOf(code.toUpperCase());
    }
}
