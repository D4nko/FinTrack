package pl.engineering.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pl.engineering.model.LedgerEntry;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Integer> {
    @EntityGraph(attributePaths = "transfer")
    Page<LedgerEntry> findAllByAccount_Id(int accountId, Pageable pageable);
}
