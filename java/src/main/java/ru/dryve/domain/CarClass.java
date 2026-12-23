package ru.dryve.domain;

/** Класс автомобиля. Для дорогих классов действуют повышенные требования к водителю. */
public enum CarClass {
    ECONOMY(false), COMFORT(false), PREMIUM(true), SPORT(true);

    private final boolean premium;

    CarClass(boolean premium) {
        this.premium = premium;
    }

    public boolean requiresExperiencedDriver() {
        return premium;
    }

    public static CarClass fromCode(String code) {
        return valueOf(code.toUpperCase());
    }

    public String code() {
        return name().toLowerCase();
    }
}
