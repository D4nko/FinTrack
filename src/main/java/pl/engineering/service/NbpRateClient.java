package pl.engineering.service;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import pl.engineering.model.NbpRateTable;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Component
public class NbpRateClient {
    static final String URL = "https://api.nbp.pl/api/exchangerates/tables/a/?format=json";
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private final RestTemplate client;

    public NbpRateClient(RestTemplateBuilder builder) {
        client = builder.setConnectTimeout(Duration.ofSeconds(3)).setReadTimeout(Duration.ofSeconds(3)).build();
    }

    public NbpRateTable fetch() {
        TablePayload[] tables = client.getForObject(URL, TablePayload[].class);
        if (tables == null || tables.length != 1 || tables[0] == null) {
            throw new IllegalStateException("Expected one NBP exchange-rate table");
        }
        TablePayload table = tables[0];
        if (!"A".equals(table.table()) || table.no() == null || !table.no().matches("\\d{1,4}/A/NBP/\\d{4}")
                || table.effectiveDate() == null || table.effectiveDate().isAfter(LocalDate.now(WARSAW))
                || table.rates() == null) {
            throw new IllegalStateException("Invalid NBP table metadata");
        }
        return new NbpRateTable(table.no(), table.effectiveDate(), rate(table.rates(), "EUR"),
                rate(table.rates(), "USD"), rate(table.rates(), "GBP"), rate(table.rates(), "CHF"));
    }

    private static BigDecimal rate(List<RatePayload> rates, String code) {
        var entries = rates.stream().filter(rate -> rate != null && code.equals(rate.code())).toList();
        if (entries.size() != 1 || entries.get(0).mid() == null) {
            throw new IllegalStateException("Missing or repeated NBP rate for " + code);
        }
        BigDecimal value = entries.get(0).mid().stripTrailingZeros();
        if (value.signum() <= 0 || value.scale() > 8 || value.compareTo(new BigDecimal("10000000000")) >= 0) {
            throw new IllegalStateException("Invalid NBP rate for " + code);
        }
        return value;
    }

    record TablePayload(String table, String no, LocalDate effectiveDate, List<RatePayload> rates) {}
    record RatePayload(String code, BigDecimal mid) {}
}
