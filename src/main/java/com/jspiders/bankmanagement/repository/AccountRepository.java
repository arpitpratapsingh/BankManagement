package com.jspiders.bankmanagement.repository;

import java.math.BigDecimal;

import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jspiders.bankmanagement.entity.Account;
import com.jspiders.bankmanagement.enums.AccountType;

public interface AccountRepository extends JpaRepository<Account, Integer> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Account> findLockedByAccountNumber(long accountNumber);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Account> findLockedByAccountId(int accountId);

	Optional<Account> findByAccountNumber(long accountNumber);

	List<Account> findByBankBankId(int bankId);

	List<Account> findByAccountType(AccountType accountType);

	List<Account> findByBalanceGreaterThan(BigDecimal balance);
}
