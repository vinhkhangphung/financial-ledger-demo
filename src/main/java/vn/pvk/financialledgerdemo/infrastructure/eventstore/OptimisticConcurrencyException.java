package vn.pvk.financialledgerdemo.infrastructure.eventstore;

public class OptimisticConcurrencyException extends RuntimeException {
    public OptimisticConcurrencyException(String message) {
        super(message);
    }
}
