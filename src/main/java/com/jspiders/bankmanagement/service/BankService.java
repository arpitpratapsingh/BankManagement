package com.jspiders.bankmanagement.service;

import java.util.List;
import jakarta.transaction.Transactional;
import static com.jspiders.bankmanagement.service.AddressService.required;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.jspiders.bankmanagement.dto.BankUpdateDto;
import com.jspiders.bankmanagement.dto.ResponseStructure;
import com.jspiders.bankmanagement.entity.Account;
import com.jspiders.bankmanagement.entity.Address;
import com.jspiders.bankmanagement.entity.Bank;
import com.jspiders.bankmanagement.exception.AddressAlreadyExistsException;
import com.jspiders.bankmanagement.exception.AddressNotFoundException;
import com.jspiders.bankmanagement.exception.BankAlreadyExistsException;
import com.jspiders.bankmanagement.exception.BankNotFoundException;
import com.jspiders.bankmanagement.exception.InvalidRequestException;
import com.jspiders.bankmanagement.repository.AccountRepository;
import com.jspiders.bankmanagement.repository.AddressRepository;
import com.jspiders.bankmanagement.repository.BankRepository;

@Service
public class BankService {

	@Autowired
	BankRepository bankRepository;
	@Autowired
	AddressRepository addressRepository;
	@Autowired
	AccountRepository accountRepository;

	// 1. create bank
	@Transactional
	public ResponseEntity<ResponseStructure<Bank>> createBank(Bank bank) {
		if (bank.getBankId() != 0 || bank.getAddress() == null) {
			throw new InvalidRequestException("New banks require an address and no bank ID");
		}
		bank.setBankName(required(bank.getBankName()));
		bank.setBranchName(required(bank.getBranchName()));
		bank.setIfsc(required(bank.getIfsc()));
		checkContact(bank.getContactNumber());
		if (bankRepository.existsByIfsc(bank.getIfsc()) || bankRepository.existsByContactNumber(bank.getContactNumber())) {
			throw new BankAlreadyExistsException("IFSC or contact number already registered");
		}
		Address address = bank.getAddress();
		int id = address.getAddressId();
		if (id != 0) {
			if (bankRepository.findByAddress_AddressId(id).isPresent()) {
				throw new AddressAlreadyExistsException("Address already assigned");
			}
			bank.setAddress(addressRepository.findById(id)
					.orElseThrow(() -> new AddressNotFoundException("Address not found")));
		} else {
			address.setCity(required(address.getCity()));
			address.setStreet(required(address.getStreet()));
			address.setState(required(address.getState()));
			AddressService.pin(address.getPinCode());
		}
		ResponseStructure<Bank> response = new ResponseStructure<>();
		response.setData(bankRepository.save(bank));
		response.setMessage("Bank created");
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	private void checkContact(long contact) {
		if (contact < 1000000000L || contact > 9999999999L) {
			throw new InvalidRequestException("Contact number must contain exactly 10 digits");
		}
	}

	public ResponseEntity<ResponseStructure<List<Bank>>> getAllBank() {

		ResponseStructure<List<Bank>> response = new ResponseStructure<List<Bank>>();
		List<Bank> banks = bankRepository.findAll();

		if (banks.isEmpty()) {
			response.setMessage("No banks found");
			response.setData(banks);
		} else {
			response.setMessage("Banks retrieved");
			response.setData(banks);
		}

		return new ResponseEntity<>(response, HttpStatus.OK);

	}

	// 3. get bank by id
	public ResponseEntity<ResponseStructure<Bank>> getBankById(int id) {

		Optional<Bank> opt = bankRepository.findById(id);

		if (opt.isPresent()) {
			ResponseStructure<Bank> response = new ResponseStructure<Bank>();

			response.setMessage("Bank retrieved");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else
			throw new BankNotFoundException("Bank with this id does not exist");
	}

	// 4. delete bank
	public ResponseEntity<ResponseStructure<Void>> deleteByContactNumber(long contactNumber) {
		Optional<Bank> opt = bankRepository.findByContactNumber(contactNumber);

		if (opt.isEmpty()) {
			throw new BankNotFoundException("Bank associated with this number does not exist");
		}
		Bank bank = opt.get();

		List<Account> accounts = accountRepository.findByBankBankId(bank.getBankId());

		if (!accounts.isEmpty()) {
			throw new InvalidRequestException("Bank cannot be deleted becuase accounts are associated with it");
		}
		bankRepository.delete(bank);

		ResponseStructure<Void> response = new ResponseStructure<Void>();
		response.setMessage("Bank deleted");
		response.setData(null);

		return new ResponseEntity<>(response, HttpStatus.OK);

	}

	// 5. update bank
	public ResponseEntity<ResponseStructure<Bank>> updateBank(BankUpdateDto bankUpdateDto, int bankId) {

		Optional<Bank> opt = bankRepository.findById(bankId);

		if (opt.isEmpty()) {
			throw new BankNotFoundException("Bank assocated with this id does not exist");
		}

		Bank existingBank = opt.get();

		// checking the length of contact number
		if (bankUpdateDto.getContactNumber() == null && bankUpdateDto.getIfsc() == null
				&& bankUpdateDto.getBankName() == null && bankUpdateDto.getBranchName() == null) {
			throw new InvalidRequestException("Supply at least one field");
		}
		if (bankUpdateDto.getContactNumber() != null) {
			checkContact(bankUpdateDto.getContactNumber());
			existingBank.setContactNumber(bankUpdateDto.getContactNumber());
		}
		if (bankUpdateDto.getIfsc() != null) existingBank.setIfsc(required(bankUpdateDto.getIfsc()));
		if (bankUpdateDto.getBranchName() != null) existingBank.setBranchName(required(bankUpdateDto.getBranchName()));
		if (bankUpdateDto.getBankName() != null) existingBank.setBankName(required(bankUpdateDto.getBankName()));
		bankRepository.save(existingBank);

		ResponseStructure<Bank> response = new ResponseStructure<Bank>();
		response.setMessage("Bank updated successfully");
		response.setData(existingBank);

		return new ResponseEntity<ResponseStructure<Bank>>(response, HttpStatus.OK);
	}

	// 6. get bank by pagination and sorting
	public ResponseEntity<ResponseStructure<List<Bank>>> getBanksByPaginationAndSorting(int pageNo, int pageSize,
			String sortBy, String sortDir) {

		if (pageNo < 0 || pageSize <= 0 || !List.of("bankId", "bankName", "branchName", "ifsc", "contactNumber").contains(sortBy)) {
			throw new InvalidRequestException("Invalid page or sort field");
		}
		Sort sort = null;
		if (sortDir.equalsIgnoreCase("ASC")) {
			sort = Sort.by(sortBy).ascending();
		} else if (sortDir.equalsIgnoreCase("DESC")) {
			sort = Sort.by(sortBy).descending();
		} else {
			throw new InvalidRequestException("Sort direction must be ASC or DESC");
		}
		List<Bank> banks = bankRepository.findAll(PageRequest.of(pageNo, pageSize, sort)).getContent();

		if (banks.isEmpty()) {
			throw new BankNotFoundException("Bank does not exist");
		}

		ResponseStructure<List<Bank>> response = new ResponseStructure<>();

		response.setMessage("Bank retrieved");
		response.setData(banks);

		return new ResponseEntity<>(response, HttpStatus.OK);
	}

	// 7. get by IFSC
	public ResponseEntity<ResponseStructure<Bank>> getBankByIfsc(String ifsc) {

		Optional<Bank> opt = bankRepository.findByIfsc(ifsc);

		if (opt.isPresent()) {
			ResponseStructure<Bank> response = new ResponseStructure<Bank>();

			response.setMessage("Bank retrieved");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else
			throw new BankNotFoundException("Bank with this IFSC does not exist");
	}

	// 8. get by AddressId
	public ResponseEntity<ResponseStructure<Bank>> getBankByAddressId(int addressId) {

		Optional<Bank> opt = bankRepository.findByAddress_AddressId(addressId);

		if (opt.isPresent()) {
			ResponseStructure<Bank> response = new ResponseStructure<Bank>();

			response.setMessage("Bank retrieved");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else
			throw new BankNotFoundException("Bank with the give address id does not exist");
	}

	// 9. get by address
	public ResponseEntity<ResponseStructure<Bank>> getBankByAddress(Address address) {

		Optional<Bank> opt = bankRepository.findByAddress(address);

		if (opt.isPresent()) {
			ResponseStructure<Bank> response = new ResponseStructure<Bank>();

			response.setMessage("Bank retrieved");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else
			throw new BankNotFoundException("Bank with the give address does not exist");
	}

	// 10. get banks by city
	public ResponseEntity<ResponseStructure<List<Bank>>> getByCity(String city) {

		List<Bank> banks = bankRepository.findByAddress_City(city);

		if (banks.isEmpty()) {
			throw new BankNotFoundException("No bank found in this city");
		} else {
			ResponseStructure<List<Bank>> response = new ResponseStructure<List<Bank>>();

			response.setMessage("Banks retrived");
			response.setData(banks);

			return new ResponseEntity<>(response, HttpStatus.OK);
		}

	}

	// 11. get bank by contactNumber

	public ResponseEntity<ResponseStructure<Bank>> getBankByContact(long contactNumber) {

		Optional<Bank> opt = bankRepository.findByContactNumber(contactNumber);

		if (opt.isPresent()) {
			ResponseStructure<Bank> response = new ResponseStructure<Bank>();

			response.setMessage("Bank details retrieved successfully");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else {
			throw new BankNotFoundException("This contact number is not associated with any bank");
		}

	}

}
