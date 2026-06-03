package vn.pvk.financialledgerdemo.domain.valueobject;

import jakarta.validation.constraints.NotBlank;
import vn.pvk.financialledgerdemo.domain.Validatable;

import java.util.UUID;

@Validatable
public record TransactionId(@NotBlank String value) {

    public static TransactionId generate() {
        return new TransactionId(UUID.randomUUID().toString());
    }
}
