package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Every query filters by username, so one customer can never read another's data. */
public interface LedgerTransactionRepository extends JpaRepository<LedgerTransaction, Long> {

    String MATCHES = """
             from LedgerTransaction t
             where t.account.customer.username = :username
               and t.bookedOn between :from and :to
               and (:category is null or t.category = :category)
               and (:direction is null or t.direction = :direction)
               and (:merchant is null or locate(lower(:merchant), lower(t.merchant)) > 0)
               and t.amount >= :minAmount
            """;

    @Query(value = "select t" + MATCHES + " order by t.bookedOn desc, t.id desc", countQuery = "select count(t)" + MATCHES)
    Page<LedgerTransaction> search(String username, LocalDate from, LocalDate to, Category category,
            Direction direction, String merchant, BigDecimal minAmount, Pageable page);

    @Query("select coalesce(sum(t.amount), 0)" + MATCHES)
    BigDecimal total(String username, LocalDate from, LocalDate to, Category category, Direction direction,
            String merchant, BigDecimal minAmount);

    @Query("""
            select new io.github.adarshshukla.ledgerask.ledger.CategoryTotal(t.category, sum(t.amount))
            from LedgerTransaction t
            where t.account.customer.username = :username
              and t.bookedOn between :from and :to
              and t.direction = :direction
            group by t.category
            order by sum(t.amount) desc, t.category
            """)
    List<CategoryTotal> totalsByCategory(String username, LocalDate from, LocalDate to, Direction direction);
}
