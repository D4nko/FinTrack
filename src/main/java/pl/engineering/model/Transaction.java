package pl.engineering.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.engineering.dto.TransferQuote;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transfers", uniqueConstraints = @UniqueConstraint(
        name = "uk_transaction_sender_key", columnNames = {"sender_id", "idempotency_key_hash"}))
public class Transaction implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal targetAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private AccountCurrency sourceCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private AccountCurrency targetCurrency;

    @Column(length = 32, updatable = false)
    private String rateTableNumber;

    @Column(updatable = false)
    private LocalDate rateDate;

    @Column(precision = 18, scale = 8, updatable = false)
    private BigDecimal sourcePlnRate;

    @Column(precision = 18, scale = 8, updatable = false)
    private BigDecimal targetPlnRate;
    @Column(nullable = false)
    private LocalDateTime transactionDate;

    @Column(name = "idempotency_key_hash", length = 64, updatable = false)
    private String idempotencyKeyHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private Account sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Account recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "transfer", cascade = CascadeType.PERSIST)
    private List<LedgerEntry> ledgerEntries = new ArrayList<>();

    public Transaction(TransferQuote quote, Account sender, Account recipient, User user) {
        this.amount = quote.amount();
        this.targetAmount = quote.targetAmount();
        this.sourceCurrency = quote.sourceCurrency();
        this.targetCurrency = quote.targetCurrency();
        this.rateTableNumber = quote.rateTableNumber();
        this.rateDate = quote.rateDate();
        this.sourcePlnRate = quote.sourcePlnRate();
        this.targetPlnRate = quote.targetPlnRate();
        this.sender = sender;
        this.recipient = recipient;
        this.user = user;
        this.transactionDate = LocalDateTime.now(ZoneOffset.UTC);
        ledgerEntries.add(new LedgerEntry(this, sender, LedgerEntry.Direction.DEBIT, amount));
        ledgerEntries.add(new LedgerEntry(this, recipient, LedgerEntry.Direction.CREDIT, targetAmount));
    }
}
