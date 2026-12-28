package io.github.adarshshukla.ledgerask.ledger;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByCustomerUsernameOrderByName(String username);
}
