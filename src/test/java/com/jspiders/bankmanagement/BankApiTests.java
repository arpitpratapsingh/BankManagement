package com.jspiders.bankmanagement;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jspiders.bankmanagement.dto.AmountDto;
import com.jspiders.bankmanagement.exception.InvalidRequestException;
import com.jspiders.bankmanagement.repository.AccountRepository;
import com.jspiders.bankmanagement.service.AccountService;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
class BankApiTests {
	@Autowired WebApplicationContext context;
	@Autowired AccountRepository accounts;
	@Autowired AccountService service;
	MockMvc mvc;
	static final String ADDRESS = """
			{"city":"Bengaluru","street":"Main Road","state":"Karnataka","pinCode":"560001"}
			""";

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
	}

	int create(String uri, String body, String field) throws Exception {
		String result = mvc.perform(post(uri).contentType("application/json").content(body))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return new ObjectMapper().readTree(result).at("/data/" + field).asInt();
	}

	int bank(int suffix) throws Exception {
		int address = create("/address", ADDRESS, "addressId");
		return create("/bank", """
				{"bankName":"Demo","branchName":"North","ifsc":"TEST%d","contactNumber":%d,
				"address":{"addressId":%d}}
				""".formatted(suffix, 9000000000L + suffix, address), "bankId");
	}

	int account(int bank, long number, String opening) throws Exception {
		return create("/account/bank/" + bank, """
				{"accountNumber":%d,"accountHolderName":"Test","accountType":"SAVINGS","balance":%s}
				""".formatted(number, opening), "accountId");
	}

	@Test
	void addressLifecycleAndPartialBankUpdate() throws Exception {
		int id = bank(1);
		int free = create("/address", ADDRESS, "addressId");
		mvc.perform(get("/address/pincode/560001")).andExpect(status().isOk());
		mvc.perform(delete("/address/" + free)).andExpect(status().isNoContent());
		mvc.perform(get("/address/id/" + free)).andExpect(status().isNotFound());
		String body = mvc.perform(patch("/bank/update/" + id).contentType("application/json")
				.content("{\"branchName\":\"South\"}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.ifsc").value("TEST1")).andExpect(jsonPath("$.data.branchName").value("South"))
				.andReturn().getResponse().getContentAsString();
		int linked = new ObjectMapper().readTree(body).at("/data/address/addressId").asInt();
		mvc.perform(delete("/address/" + linked)).andExpect(status().isBadRequest());
	}

	@Test
	void decimalOperationsAndDeletionGuard() throws Exception {
		int id = account(bank(2), 201, "0.10");
		mvc.perform(patch("/account/deposit/201").contentType("application/json").content("{\"amount\":0.20}"))
				.andExpect(status().isOk());
		mvc.perform(get("/account/balance/201")).andExpect(jsonPath("$.data").value(0.30));
		mvc.perform(delete("/account/id/" + id)).andExpect(status().isBadRequest());
		for (String value : new String[]{"0.001","-1","0","0.31","null"}) {
			mvc.perform(patch("/account/withdraw/201").contentType("application/json")
					.content("{\"amount\":" + value + "}")).andExpect(status().isBadRequest());
		}
		mvc.perform(patch("/account/withdraw/201").contentType("application/json").content("{\"amount\":0.30}"))
				.andExpect(status().isOk());
		mvc.perform(delete("/account/id/" + id)).andExpect(status().isOk());
	}

	@Test
	void transferRollsBackWhenRecipientOverflows() throws Exception {
		int bank = bank(3);
		account(bank, 301, "10.00");
		account(bank, 302, "99999999999999999.99");
		String transfer = "{\"fromAccountNumber\":301,\"toAccountNumber\":302,\"amount\":1}";
		mvc.perform(patch("/account/transfer").contentType("application/json").content(transfer))
				.andExpect(status().isBadRequest());
		assertEquals(new BigDecimal("10.00"), accounts.findByAccountNumber(301).orElseThrow().getBalance());
		mvc.perform(patch("/account/transfer").contentType("application/json")
				.content("{\"fromAccountNumber\":302,\"toAccountNumber\":301,\"amount\":1}"))
				.andExpect(status().isOk());
		assertEquals(new BigDecimal("11.00"), accounts.findByAccountNumber(301).orElseThrow().getBalance());
		assertEquals(new BigDecimal("99999999999999998.99"), accounts.findByAccountNumber(302).orElseThrow().getBalance());
	}

	@Test
	void concurrentWithdrawalsCannotSpendTheSameBalanceTwice() throws Exception {
		account(bank(4), 401, "10.00");
		CyclicBarrier start = new CyclicBarrier(2);
		Callable<Boolean> withdraw = () -> {
			AmountDto dto = new AmountDto();
			dto.setAmount(new BigDecimal("8.00"));
			start.await(5, TimeUnit.SECONDS);
			try {
				service.amountWithdraw(dto, 401);
				return true;
			} catch (InvalidRequestException rejected) {
				return false;
			}
		};
		try (var pool = Executors.newFixedThreadPool(2)) {
			var first = pool.submit(withdraw);
			var second = pool.submit(withdraw);
			assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
		}
		assertEquals(new BigDecimal("2.00"), accounts.findByAccountNumber(401).orElseThrow().getBalance());
	}
}
