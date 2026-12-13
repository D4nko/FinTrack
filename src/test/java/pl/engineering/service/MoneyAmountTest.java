package pl.engineering.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class MoneyAmountTest {
    @Test
    void keepsExactDecimalCents() {
        assertThat(MoneyAmount.normalizeTransfer(new BigDecimal("250.5000"))).isEqualTo(new BigDecimal("250.50"));
        assertThat(MoneyAmount.normalizeTransfer(new BigDecimal("0.01"))).isEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void rejectsZeroNegativeAndMissingAmounts() {
        assertThatThrownBy(() -> MoneyAmount.normalizeTransfer(null)).isInstanceOf(IllegalArgumentException.class);
        for (String amount : List.of("0.00", "-0.01")) {
            assertThatThrownBy(() -> MoneyAmount.normalizeTransfer(new BigDecimal(amount)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsSubCentAndOverflowWithoutRounding() {
        for (String amount : List.of("1.001", "1E-10000000", "100000000000000000.00")) {
            assertThatThrownBy(() -> MoneyAmount.normalizeTransfer(new BigDecimal(amount)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
