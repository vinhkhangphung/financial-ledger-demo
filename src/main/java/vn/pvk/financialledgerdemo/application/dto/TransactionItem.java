package vn.pvk.financialledgerdemo.application.dto;

import vn.pvk.financialledgerdemo.domain.aggregate.TransactionRecord;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionItem(String id, String type, BigDecimal amount,
                              String description, String category,
                              LocalDateTime occurredAt, String status) {

    public static TransactionItem from(TransactionRecord record) {
        return new TransactionItem(
                record.transactionId().value(),
                record.type(),
                record.amount(),
                record.description(),
                record.category() != null ? record.category().value() : null,
                record.occurredAt(),
                record.status()
        );
    }
}
