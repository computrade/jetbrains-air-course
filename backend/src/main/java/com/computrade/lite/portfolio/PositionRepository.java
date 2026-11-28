package com.computrade.lite.portfolio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PositionRepository extends JpaRepository<PositionEntity, Long> {

    List<PositionEntity> findByUserIdOrderBySymbolAsc(Long userId);
}
