package ru.anbn.credit.loans.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.anbn.credit.loans.infrastructure.persistence.entity.LoanEntity;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanRepository extends JpaRepository<LoanEntity, Long> {
    boolean existsByApplicationId(UUID applicationId);

    List<LoanEntity> findAllByStatus(String status);
}
