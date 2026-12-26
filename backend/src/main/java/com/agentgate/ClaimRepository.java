package com.agentgate;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    @Query("select c.customerId from Claim c where c.id = :id")
    Optional<String> findCustomerId(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Claim> findByCustomerIdOrderById(String customerId);

    @Query(value = "select nextval('claim_ids')", nativeQuery = true)
    long nextId();
}
