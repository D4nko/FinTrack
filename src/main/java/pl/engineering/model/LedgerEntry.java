package pl.engineering.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Check;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "ledger_entry", uniqueConstraints = @UniqueConstraint(
        name = "uk_ledger_transfer_direction", columnNames = {"transfer_id", "direction"}))
@Check(constraints = "amount > 0")
public class LedgerEntry {
    public enum Direction { DEBIT, CREDIT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false, updatable = false)
    private Transaction transfer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 6)
    private Direction direction;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 3)
    private AccountCurrency currency;

    LedgerEntry(Transaction transfer, Account account, Direction direction, BigDecimal amount) {
        this.transfer = transfer;
        this.account = account;
        this.currency = account.getCurrency();
        this.direction = direction;
        this.amount = amount;
    }
}
