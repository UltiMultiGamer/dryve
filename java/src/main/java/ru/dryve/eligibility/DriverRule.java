package ru.dryve.eligibility;

import java.time.LocalDate;
import java.util.Optional;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Customer;

/** Правило допуска водителя. Возвращает причину отказа либо пусто. */
@FunctionalInterface
public interface DriverRule {
    Optional<String> violation(Customer customer, CarClass carClass, LocalDate today);
}
