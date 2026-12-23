package ru.dryve.pricing;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import ru.dryve.domain.Usage;

/** Подбор тарифа с минимальной стоимостью для сценария поездки. O(T). */
public class TariffSelector {

    private static final Comparator<Quote> BY_COST_THEN_ID =
            Comparator.comparing(Quote::cost).thenComparingLong(q -> q.tariff().id());

    public Optional<Quote> cheapest(Collection<? extends Tariff> tariffs, Usage usage, BigDecimal surge) {
        return quotes(tariffs, usage, surge).stream().min(BY_COST_THEN_ID);
    }

    public List<Quote> quotes(Collection<? extends Tariff> tariffs, Usage usage, BigDecimal surge) {
        return tariffs.stream().map(t -> new Quote(t, t.cost(usage, surge))).sorted(BY_COST_THEN_ID).toList();
    }
}
