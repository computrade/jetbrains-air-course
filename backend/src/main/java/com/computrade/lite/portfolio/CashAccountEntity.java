package com.computrade.lite.portfolio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "cash_accounts")
@Getter
@NoArgsConstructor
public class CashAccountEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal balance;
}
