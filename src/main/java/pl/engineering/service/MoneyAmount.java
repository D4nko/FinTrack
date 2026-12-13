package pl.engineering.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class MoneyAmount {
    static final BigDecimal MAX = new BigDecimal("99999999999999999.99");

    static BigDecimal normalizeTransfer(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("Amount must be positive and fit DECIMAL(19,2)");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount must be an exact number of cents");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private MoneyAmount() {}
}
