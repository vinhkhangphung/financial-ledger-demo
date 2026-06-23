package vn.pvk.financialledgerdemo.domain.aggregate;

import vn.pvk.financialledgerdemo.domain.valueobject.Category;
import vn.pvk.financialledgerdemo.domain.valueobject.TransactionId;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionRecord(TransactionId transactionId, String type, BigDecimal amount, String description,
                                Category category, LocalDateTime occurredAt, String status, TransactionId correctionOf) {
}
