package pl.engineering.repository.filter;

import org.springframework.data.jpa.domain.Specification;
import pl.engineering.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

public class TransactionSpecification {
    public static Specification<Transaction> amountBetween(BigDecimal from, BigDecimal to) {
        return (root, query, cb) -> {
            if (from != null && to != null) return cb.between(root.get("amount"), from, to);
            if (from != null) return cb.greaterThanOrEqualTo(root.get("amount"), from);
            if (to != null) return cb.lessThanOrEqualTo(root.get("amount"), to);
            return null;
        };
    }

    public static Specification<Transaction> dateBetween(LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            if (from != null && to != null) return cb.and(
                    cb.greaterThanOrEqualTo(root.get("transactionDate"), from.atStartOfDay()),
                    cb.lessThan(root.get("transactionDate"), to.plusDays(1).atStartOfDay()));
            if (from != null) return cb.greaterThanOrEqualTo(root.get("transactionDate"), from.atStartOfDay());
            if (to != null) return cb.lessThan(root.get("transactionDate"), to.plusDays(1).atStartOfDay());
            return null;
        };
    }

    public static Specification<Transaction> forUserId(Integer userId) {
        return (root, query, cb) -> userId == null ? null : cb.or(
                cb.equal(root.get("sender").get("user").get("id"), userId),
                cb.equal(root.get("recipient").get("user").get("id"), userId));
    }
}
