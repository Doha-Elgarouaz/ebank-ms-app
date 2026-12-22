package net.doha.ebankservice.controllers;

import net.doha.ebankservice.entities.AccountOperation;
import net.doha.ebankservice.entities.BankAccount;
import net.doha.ebankservice.entities.OperationType;
import net.doha.ebankservice.services.BankAccountService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/accounts")
public class BankAccountRestController {

    private final BankAccountService bankAccountService;

    public BankAccountRestController(BankAccountService bankAccountService) {
        this.bankAccountService = bankAccountService;
    }

    @GetMapping
    public List<BankAccount> getAllAccounts() {
        return bankAccountService.getAllAccounts();
    }

    @GetMapping("/{id}")
    public BankAccount findAccountById(@PathVariable Long id) {
        return bankAccountService.findAccountById(id);
    }

    @GetMapping("/customer/{customerId}")
    public List<BankAccount> findAccountsByCustomer(@PathVariable Long customerId) {
        return bankAccountService.findAccountsByCustomerId(customerId);
    }

    @PostMapping
    public BankAccount saveAccount(@RequestBody BankAccount account) {
        return bankAccountService.saveAccount(account);
    }

    @PutMapping("/{id}")
    public BankAccount updateAccount(@PathVariable Long id, @RequestBody BankAccount account) {
        return bankAccountService.updateAccount(id, account);
    }

    @DeleteMapping("/{id}")
    public void deleteAccount(@PathVariable Long id) {
        bankAccountService.deleteAccount(id);
    }

    @PostMapping("/{id}/operations")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperation addOperation(@PathVariable Long id, @RequestBody NewOperationRequest request) {
        return bankAccountService.addOperation(id, request.type(), request.amount(), request.description());
    }

    @GetMapping("/{id}/operations")
    public List<AccountOperation> getOperations(@PathVariable Long id) {
        return bankAccountService.getOperationsByAccountId(id);
    }

    @GetMapping("/operations")
    public List<AccountOperation> getAllOperations() {
        return bankAccountService.getAllOperations();
    }

    public record NewOperationRequest(OperationType type, double amount, String description) {}
}
