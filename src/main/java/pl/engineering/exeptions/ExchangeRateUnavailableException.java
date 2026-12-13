package pl.engineering.exeptions;

public class ExchangeRateUnavailableException extends RuntimeException {
    public ExchangeRateUnavailableException() {
        super("No recent NBP exchange rates are available");
    }
}
