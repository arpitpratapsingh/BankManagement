# Bank API changes

For local development with synthetic data only. The API has no authentication or account ownership checks.

Set DB_PASSWORD in the application environment. Start with Java 21 and `./mvnw spring-boot:run`.
Run `./mvnw test` with no datasource environment overrides for the H2 suite.
Tests recreate tables. Never point tests at a database containing data you need.

## Existing PostgreSQL installations

Back up the database, stop writers and rehearse [upgrade-bank.sql](upgrade-bank.sql) on a copy before starting the updated app.
The script converts balances to numeric(19,2) and removes the single-column unique constraint on address.pin_code.
Compare balances against your original records before and after conversion because legacy floating-point data may already have lost precision.
Fresh installations use the entity mappings directly.

## Example requests

Use Content-Type application/json. Replace sample IDs with those returned in data.

| Method | Path | Body or purpose |
| --- | --- | --- |
| POST | /address | {"street":"Main Road","city":"Bengaluru","state":"Karnataka","pinCode":"560001"} |
| GET | /address/pincode/560001 | List addresses sharing a PIN |
| POST | /bank | {"bankName":"Demo","ifsc":"DEMO0000001","contactNumber":9000000001,"branchName":"North","address":{"addressId":1}} |
| PATCH | /bank/update/1 | {"branchName":"South"} |
| POST | /account/bank/1 | {"accountNumber":101,"accountType":"SAVINGS","accountHolderName":"Example","balance":100.00} |
| GET | /account/balance/101 | Retrieve the numeric balance |
| PATCH | /account/transfer | {"fromAccountNumber":101,"toAccountNumber":102,"amount":12.50} |
| DELETE | /address/2 | Only unassigned addresses can be deleted |

Inline addresses still work on bank creation. Each address belongs to at most one bank.
Create account 102 before trying the transfer. Transfer responses now show only the sender balance.
Amounts accept at most two decimal places. Account deletion requires a zero balance.
