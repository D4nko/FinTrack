package pl.engineering.dto;

import pl.engineering.model.LedgerEntry;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LedgerEntryDto(int id, int transferId, LedgerEntry.Direction direction,
                             BigDecimal amount, LocalDateTime transactionDate) {
    public static LedgerEntryDto from(LedgerEntry entry) {
        return new LedgerEntryDto(entry.getId(), entry.getTransfer().getId(), entry.getDirection(),
                entry.getAmount(), entry.getTransfer().getTransactionDate());
    }
}
