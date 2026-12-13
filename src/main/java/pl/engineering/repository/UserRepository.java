package pl.engineering.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pl.engineering.dto.UserTransactionCountDto;
import pl.engineering.model.User;

public interface UserRepository extends JpaRepository<User, Integer> {
    @Query(value = """
            select new pl.engineering.dto.UserTransactionCountDto(u.id, count(t))
            from User u left join u.transactions t
            group by u.id
            """, countQuery = "select count(u) from User u")
    Page<UserTransactionCountDto> findAllWithTransactionCount(Pageable pageable);
}
