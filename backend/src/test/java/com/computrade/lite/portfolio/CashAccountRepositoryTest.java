package com.computrade.lite.portfolio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class CashAccountRepositoryTest {

    // Same image as backend/compose.yaml; Flyway loads the demo data on startup.
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @Autowired
    CashAccountRepository cashAccounts;

    @Test
    void investor2GetsOwnCash() {
        assertThat(cashAccounts.findBalanceByUsername("investor2"))
                .hasValueSatisfying(b -> assertThat(b).isEqualByComparingTo(new BigDecimal("2000.00")));
    }

    @Test
    void demoGetsOwnCash() {
        assertThat(cashAccounts.findBalanceByUsername("demo"))
                .hasValueSatisfying(b -> assertThat(b).isEqualByComparingTo(new BigDecimal("5250.00")));
    }

    @Test
    void unknownUserGetsNoCash() {
        assertThat(cashAccounts.findBalanceByUsername("nobody")).isEmpty();
    }
}
