package com.jspiders.bankmanagement.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.jspiders.bankmanagement.dto.AddressUpdateDto;
import com.jspiders.bankmanagement.dto.ResponseStructure;
import com.jspiders.bankmanagement.entity.Address;
import com.jspiders.bankmanagement.entity.Bank;
import jakarta.transaction.Transactional;
import com.jspiders.bankmanagement.exception.AddressNotFoundException;
import com.jspiders.bankmanagement.exception.BankNotFoundException;
import com.jspiders.bankmanagement.exception.InvalidRequestException;
import com.jspiders.bankmanagement.repository.AddressRepository;
import com.jspiders.bankmanagement.repository.BankRepository;

@Service
public class AddressService {

	@Autowired
	AddressRepository addressRepository;

	@Autowired
	BankRepository bankRepository;

	// 1. get address by Id
	public ResponseEntity<ResponseStructure<Address>> getAddressById(int addressId) {

		Optional<Address> opt = addressRepository.findById(addressId);

		if (opt.isPresent()) {
			ResponseStructure<Address> response = new ResponseStructure<Address>();
			response.setMessage("Address retrived associated with the given id");
			response.setData(opt.get());

			return new ResponseEntity<>(response, HttpStatus.OK);
		} else {
			throw new AddressNotFoundException("This addressId is not assocatied with any address");
		}
	}

	// 2. update address
	public ResponseEntity<ResponseStructure<Address>> updateAddress(AddressUpdateDto addressDto, int addressId) {
		Optional<Address> opt = addressRepository.findById(addressId);

		if (opt.isEmpty()) {
			throw new AddressNotFoundException("Address associated with given id does not exist in database");
		}

		Address existingAddress = opt.get();
		apply(existingAddress, addressDto);
		addressRepository.save(existingAddress);

		ResponseStructure<Address> response = new ResponseStructure<>();
		response.setMessage("Address updated successfully");
		response.setData(existingAddress);

		return new ResponseEntity<>(response, HttpStatus.OK);

	}

	// 3. get address by bank
	public ResponseEntity<ResponseStructure<Address>> getByBank(int bankId) {

		Optional<Bank> opt = bankRepository.findById(bankId);
		if (opt.isEmpty()) {
			throw new BankNotFoundException("This id is not associated with any bank");
		} else {
			ResponseStructure<Address> response = new ResponseStructure<>();

			response.setMessage("Address retrieved");
			response.setData(opt.get().getAddress());

			return new ResponseEntity<>(response, HttpStatus.OK);
		}
	}

	// 4. get address by city
	public ResponseEntity<ResponseStructure<List<Address>>> getByCity(String city) {

		List<Address> addresses = addressRepository.findByCity(city);

		if (addresses.isEmpty()) {
			throw new AddressNotFoundException("No address exists in this city");
		} else {
			ResponseStructure<List<Address>> response = new ResponseStructure<List<Address>>();
			response.setMessage("Address retrieved");
			response.setData(addresses);

			return new ResponseEntity<>(response, HttpStatus.OK);
		}
	}

	// 5. get address by city and street

	public ResponseEntity<ResponseStructure<List<Address>>> getByCityAndStreet(String city, String street) {

		List<Address> addresses = addressRepository.findByCityAndStreet(city, street);

		if (addresses.isEmpty()) {
			throw new AddressNotFoundException("No address exists in this city");
		} else {
			ResponseStructure<List<Address>> response = new ResponseStructure<List<Address>>();
			response.setMessage("Address retrieved");
			response.setData(addresses);

			return new ResponseEntity<>(response, HttpStatus.OK);
		}
	}

	// 6. get all existing address
	public ResponseEntity<ResponseStructure<List<Address>>> getAllAddress() {

		List<Address> addresses = addressRepository.findAll();

		if (addresses.isEmpty()) {
			throw new AddressNotFoundException("Address does not exist");
		} else {
			ResponseStructure<List<Address>> response = new ResponseStructure<List<Address>>();
			response.setMessage("Address fetched successfully");
			response.setData(addresses);

			return new ResponseEntity<ResponseStructure<List<Address>>>(response, HttpStatus.OK);
		}

	}


	static String required(String value) {
		if (value == null || value.isBlank()) {
			throw new InvalidRequestException("Required text fields cannot be blank");
		}
		return value.trim();
	}

	static String pin(String value) {
		if (value == null || !value.matches("[0-9]{6}")) {
			throw new InvalidRequestException("PIN code must have six digits");
		}
		return value;
	}

	private void apply(Address address, AddressUpdateDto dto) {
		address.setCity(required(dto.getCity()));
		address.setStreet(required(dto.getStreet()));
		address.setState(required(dto.getState()));
		address.setPinCode(pin(dto.getPinCode()));
	}

	public ResponseEntity<ResponseStructure<Address>> create(AddressUpdateDto dto) {
		Address address = new Address();
		apply(address, dto);
		ResponseStructure<Address> result = new ResponseStructure<>();
		result.setData(addressRepository.save(address));
		result.setMessage("Address created");
		return ResponseEntity.status(HttpStatus.CREATED).body(result);
	}

	public ResponseEntity<ResponseStructure<List<Address>>> byPin(String pinCode) {
		ResponseStructure<List<Address>> result = new ResponseStructure<>();
		result.setData(addressRepository.findByPinCode(pin(pinCode)));
		result.setMessage("Addresses for PIN code");
		return ResponseEntity.ok(result);
	}

	@Transactional
	public void delete(int id) {
		Address address = addressRepository.findById(id)
				.orElseThrow(() -> new AddressNotFoundException("Address not found"));
		if (bankRepository.findByAddress_AddressId(id).isPresent()) {
			throw new InvalidRequestException("Address is associated with a bank");
		}
		addressRepository.delete(address);
	}
}
