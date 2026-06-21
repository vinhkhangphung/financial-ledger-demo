package vn.pvk.financialledgerdemo.domain.valueobject;

public enum AccountType {
    CASH,
    BANK,
    CREDIT;

    public static AccountType fromString(String value) {
        for (AccountType type : values()) {
            if (type.name().equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Invalid account type: " + value
                + ". Must be one of: CASH, BANK, CREDIT");
    }
}
