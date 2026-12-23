package ru.dryve.eligibility;

import java.util.Locale;
import java.util.Optional;
import ru.dryve.domain.Customer;

/** Стандартные правила допуска (фабрика реализаций {@link DriverRule}). */
public final class Rules {

    private Rules() { }

    public static DriverRule documentsVerified() {
        return (c, cls, today) -> c.verification() == Customer.Verification.VERIFIED
                ? Optional.empty() : Optional.of("документы не подтверждены");
    }

    public static DriverRule minAge(int regular, int premium) {
        return (c, cls, today) -> {
            int required = cls.requiresExperiencedDriver() ? premium : regular;
            return c.ageOn(today) >= required ? Optional.empty() : Optional.of("возраст менее " + required + " лет");
        };
    }

    public static DriverRule minExperience(int regular, int premium) {
        return (c, cls, today) -> {
            int required = cls.requiresExperiencedDriver() ? premium : regular;
            return c.drivingExperienceOn(today)
                    .map(years -> years >= required ? Optional.<String>empty()
                            : Optional.of("стаж менее " + required + " г."))
                    .orElse(Optional.of("нет водительского удостоверения"));
        };
    }

    public static DriverRule minRating(double min) {
        return (c, cls, today) -> c.rating() >= min ? Optional.empty()
                : Optional.of(String.format(Locale.ROOT, "рейтинг ниже %.1f", min));
    }

    public static DriverRule noUnpaidFines() {
        return (c, cls, today) -> c.unpaidFines() == 0 ? Optional.empty() : Optional.of("есть неоплаченные штрафы");
    }
}
