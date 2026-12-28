package com.jspiders.bankmanagement.dto;

import java.math.BigDecimal;

import com.jspiders.bankmanagement.enums.AccountType;

public class AccountCreateDto {
	private long accountNumber;
	private String accountHolderName;
	private AccountType accountType;
	private BigDecimal balance = BigDecimal.ZERO;

	public long getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(long accountNumber) {
		this.accountNumber = accountNumber;
	}

	public String getAccountHolderName() {
		return accountHolderName;
	}

	public void setAccountHolderName(String accountHolderName) {
		this.accountHolderName = accountHolderName;
	}

	public AccountType getAccountType() {
		return accountType;
	}

	public void setAccountType(AccountType accountType) {
		this.accountType = accountType;
	}

	public BigDecimal getBalance() {
		return balance;
	}

	public void setBalance(BigDecimal balance) {
		this.balance = balance;
	}

}
