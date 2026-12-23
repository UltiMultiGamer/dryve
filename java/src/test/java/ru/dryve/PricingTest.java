package ru.dryve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;
import ru.dryve.pricing.Invoice;
import ru.dryve.pricing.PackageTariff;
import ru.dryve.pricing.PerMinuteTariff;
import ru.dryve.pricing.Quote;
import ru.dryve.pricing.SurgePolicy;
import ru.dryve.pricing.Tariff;
import ru.dryve.pricing.TariffSelector;

/** Тарификация. Сценарии читаются из общего файла testdata/pricing_cases.json (тот же, что у Python). */
class PricingTest {

    private static final Path CASES = Path.of("..", "testdata", "pricing_cases.json");
    private static final JsonNode DATA = load();
    private static final Map<Long, Tariff> TARIFFS = tariffs();

    private static JsonNode load() {
        try {
            return new ObjectMapper().readTree(CASES.toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<Long, Tariff> tariffs() {
        Map<Long, Tariff> map = new LinkedHashMap<>();
        for (JsonNode t : DATA.get("tariffs")) {
            long id = t.get("tariff_id").asLong();
            BigDecimal drive = new BigDecimal(t.get("drive_per_min").asText());
            BigDecimal park = new BigDecimal(t.get("park_per_min").asText());
            int free = t.get("free_reserve_min").asInt();
            String name = t.get("name").asText();
            Tariff tariff = "minute".equals(t.get("kind").asText())
                    ? new PerMinuteTariff(id, name, CarClass.ECONOMY, drive, park, free)
                    : new PackageTariff(id, name, CarClass.ECONOMY, drive, park, free,
                    t.get("package_minutes").asInt(), new BigDecimal(t.get("package_price").asText()),
                    t.get("km_included").asInt(), new BigDecimal(t.get("overrun_per_km").asText()));
            map.put(id, tariff);
        }
        return map;
    }

    private static Usage usage(JsonNode u) {
        return new Usage(u.get("reserve_paid_min").asInt(), u.get("drive_min").asInt(), u.get("park_min").asInt(),
                u.get("distance_km").asDouble());
    }

    static Stream<Arguments> cases() {
        List<Arguments> args = new ArrayList<>();
        DATA.get("cases").forEach(c -> args.add(Arguments.of(c.get("name").asText(), c)));
        return args.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void costMatchesSharedCases(String name, JsonNode c) {
        BigDecimal surge = new BigDecimal(c.get("surge").asText());
        c.get("expected").fields().forEachRemaining(e ->
                assertEquals(Money.of(e.getValue().asText()), TARIFFS.get(Long.parseLong(e.getKey()))
                        .cost(usage(c.get("usage")), surge), name + " / тариф " + e.getKey()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void bestTariffMatchesSharedCases(String name, JsonNode c) {
        Quote best = new TariffSelector()
                .cheapest(TARIFFS.values(), usage(c.get("usage")), new BigDecimal(c.get("surge").asText()))
                .orElseThrow();
        assertEquals(c.get("best").asLong(), best.tariff().id());
    }

    @Test
    void emptyTariffListGivesNoQuote() {
        assertTrue(new TariffSelector().cheapest(List.of(), new Usage(0, 1, 0, 1), BigDecimal.ONE).isEmpty());
    }

    @Test
    void tieIsResolvedByLowestId() {
        Tariff a = new PerMinuteTariff(7, "A", CarClass.ECONOMY, BigDecimal.ONE, BigDecimal.ONE, 20);
        Tariff b = new PerMinuteTariff(5, "B", CarClass.ECONOMY, BigDecimal.ONE, BigDecimal.ONE, 20);
        assertEquals(5, new TariffSelector().cheapest(List.of(a, b), new Usage(0, 10, 0, 2), BigDecimal.ONE)
                .orElseThrow().tariff().id());
    }

    @Test
    void invoiceAddsZoneFee() {
        Tariff minute = TARIFFS.get(1L);
        Invoice invoice = new Invoice(minute, minute.cost(new Usage(0, 15, 0, 6)), Money.of("300"));
        assertEquals(Money.of("478.50"), invoice.total());
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Usage(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PerMinuteTariff(1, "x", CarClass.ECONOMY,
                new BigDecimal("-1"), BigDecimal.ONE, 20));
        assertThrows(IllegalArgumentException.class, () -> new PackageTariff(1, "x", CarClass.ECONOMY,
                BigDecimal.ONE, BigDecimal.ONE, 20, 0, BigDecimal.TEN, 10, BigDecimal.ONE));
    }

    @Test
    void moneyRoundsHalfUp() {
        assertEquals(new BigDecimal("0.13"), Money.of("0.125").amount());
        assertTrue(Money.of("1").isLessThan(Money.of("1.01")));
    }

    @ParameterizedTest
    @CsvSource({"10,5,1.00", "10,10,1.00", "10,12,1.10", "10,16,1.20", "10,100,2.00", "0,3,2.00"})
    void surgeCoefficientMatchesPython(int cars, int requests, String expected) {
        assertEquals(new BigDecimal(expected), SurgePolicy.RATIO.coefficient(cars, requests));
        assertEquals(BigDecimal.ONE, SurgePolicy.NONE.coefficient(cars, requests));
    }
}
