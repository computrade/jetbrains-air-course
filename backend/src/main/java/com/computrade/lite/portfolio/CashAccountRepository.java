package com.computrade.lite.portfolio;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CashAccountRepository extends JpaRepository<CashAccountEntity, Long> {

    @Query(value = """
            SELECT c.balance
            FROM cash_accounts c
            JOIN users u ON u.id = c.user_id
            WHERE u.username = :username
            """, nativeQuery = true)
    Optional<BigDecimal> findBalanceByUsername(@Param("username") String username);
}
