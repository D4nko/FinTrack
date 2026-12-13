package pl.engineering.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.engineering.model.NbpRateTable;

import java.time.LocalDate;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class NbpRateRepository {
    private final JdbcTemplate jdbc;

    public void insert(NbpRateTable table) {
        jdbc.update("""
                INSERT INTO nbp_rate_table (table_number, effective_date, eur_pln, usd_pln)
                VALUES (?, ?, ?, ?) ON CONFLICT (table_number) DO NOTHING
                """, table.number(), table.effectiveDate(), table.eurPln(), table.usdPln());
    }

    public Optional<NbpRateTable> latest(LocalDate notAfter) {
        return jdbc.query("""
                SELECT table_number, effective_date, eur_pln, usd_pln
                FROM nbp_rate_table WHERE effective_date <= ?
                ORDER BY effective_date DESC, table_number DESC LIMIT 1
                """, (rs, row) -> new NbpRateTable(rs.getString("table_number"),
                rs.getObject("effective_date", LocalDate.class), rs.getBigDecimal("eur_pln"),
                rs.getBigDecimal("usd_pln")), notAfter).stream().findFirst();
    }
}
