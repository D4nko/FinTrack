package pl.engineering.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.engineering.model.Account;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Integer> {
    Optional<Account> findByAccountNumberAndUser_Email(String accountNumber, String email);

    Page<Account> findAllByUser_Email(String email, Pageable pageable);

    @Query("select a.id from Account a where a.accountNumber = :number and a.user.email = :email")
    Optional<Integer> findOwnedAccountId(@Param("number") String number, @Param("email") String email);

    @Query("select a.id from Account a where a.accountNumber = :number")
    Optional<Integer> findIdByAccountNumber(@Param("number") String number);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") int id);
}
