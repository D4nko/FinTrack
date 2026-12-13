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
                INSERT INTO nbp_rate_table AS saved (table_number, effective_date, eur_pln, usd_pln, gbp_pln, chf_pln)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (table_number) DO UPDATE
                SET gbp_pln = COALESCE(saved.gbp_pln, EXCLUDED.gbp_pln),
                    chf_pln = COALESCE(saved.chf_pln, EXCLUDED.chf_pln)
                WHERE saved.effective_date = EXCLUDED.effective_date
                  AND saved.eur_pln = EXCLUDED.eur_pln AND saved.usd_pln = EXCLUDED.usd_pln
                  AND ((saved.gbp_pln IS NULL AND EXCLUDED.gbp_pln IS NOT NULL)
                    OR (saved.chf_pln IS NULL AND EXCLUDED.chf_pln IS NOT NULL))
                """, table.number(), table.effectiveDate(), table.eurPln(), table.usdPln(),
                table.gbpPln(), table.chfPln());
    }

    public Optional<NbpRateTable> latest(LocalDate notAfter) {
        return jdbc.query("""
                SELECT table_number, effective_date, eur_pln, usd_pln, gbp_pln, chf_pln
                FROM nbp_rate_table WHERE effective_date <= ?
                ORDER BY effective_date DESC, table_number DESC LIMIT 1
                """, (rs, row) -> new NbpRateTable(rs.getString("table_number"),
                rs.getObject("effective_date", LocalDate.class), rs.getBigDecimal("eur_pln"),
                rs.getBigDecimal("usd_pln"), rs.getBigDecimal("gbp_pln"), rs.getBigDecimal("chf_pln")),
                notAfter).stream().findFirst();
    }
}
