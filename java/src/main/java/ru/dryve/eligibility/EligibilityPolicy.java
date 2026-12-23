package ru.dryve.eligibility;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Customer;

/** Компоновщик правил допуска: водитель допущен, если не нарушено ни одно правило. */
public class EligibilityPolicy {

    public record Result(boolean allowed, List<String> reasons) { }

    private final List<DriverRule> rules;

    public EligibilityPolicy(List<DriverRule> rules) {
        this.rules = List.copyOf(rules);
    }

    /** Политика по умолчанию: 19 лет и 1 год стажа; для premium/sport — 23 года и 3 года. */
    public static EligibilityPolicy standard() {
        return new EligibilityPolicy(List.of(
                Rules.documentsVerified(),
                Rules.minAge(19, 23),
                Rules.minExperience(1, 3),
                Rules.minRating(3.5),
                Rules.noUnpaidFines()));
    }

    public Result check(Customer customer, CarClass carClass, LocalDate today) {
        List<String> reasons = rules.stream()
                .map(rule -> rule.violation(customer, carClass, today))
                .flatMap(Optional::stream)
                .toList();
        return new Result(reasons.isEmpty(), reasons);
    }
}
