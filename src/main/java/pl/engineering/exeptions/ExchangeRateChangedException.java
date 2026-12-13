package pl.engineering.exeptions;

public class ExchangeRateChangedException extends RuntimeException {
    public ExchangeRateChangedException() {
        super("The exchange rate changed; request a new quote");
    }
}
