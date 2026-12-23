package ru.dryve.domain;

/**
 * Тарифицируемые показатели поездки.
 *
 * @param reservePaidMin платные минуты бронирования (сверх бесплатных)
 * @param driveMin       минуты в движении
 * @param parkMin        минуты ожидания (парковки) во время поездки
 * @param distanceKm     пробег, км
 */
public record Usage(int reservePaidMin, int driveMin, int parkMin, double distanceKm) {

    public Usage {
        if (reservePaidMin < 0 || driveMin < 0 || parkMin < 0 || distanceKm < 0) {
            throw new IllegalArgumentException("показатели поездки не могут быть отрицательными");
        }
    }

    public int rentedMinutes() {
        return driveMin + parkMin;
    }

    public Usage withDistance(double km) {
        return new Usage(reservePaidMin, driveMin, parkMin, km);
    }
}
