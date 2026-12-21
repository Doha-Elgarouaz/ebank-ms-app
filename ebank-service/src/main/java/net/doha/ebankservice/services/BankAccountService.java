package net.doha.ebankservice.services;

import net.doha.ebankservice.entities.BankAccount;
import net.doha.ebankservice.feign.CustomerRestClient;
import net.doha.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class BankAccountService {

    private final BankAccountRepository bankAccountRepository;
    private final CustomerRestClient customerRestClient;

    public BankAccountService(BankAccountRepository bankAccountRepository,
                              CustomerRestClient customerRestClient) {
        this.bankAccountRepository = bankAccountRepository;
        this.customerRestClient = customerRestClient;
    }

    @McpTool(name = "getAllBankAccounts", description = "Get the list of all bank accounts of all customers")
    public List<BankAccount> getAllAccounts() {
        return bankAccountRepository.findAll();
    }

    @McpTool(name = "getBankAccountById", description = "Find one bank account by its account id")
    public BankAccount findAccountById(@McpToolParam(description = "The bank account id") Long id) {
        BankAccount account = bankAccountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("BankAccount not found with id: " + id));
        account.setCustomer(customerRestClient.getCustomerById(account.getCustomerId()));
        return account;
    }

    @McpTool(name = "getAccountsByCustomerId", description = "Get the bank accounts of one customer. Needs the customer id")
    public List<BankAccount> findAccountsByCustomerId(
            @McpToolParam(description = "The customer id, for example 1") Long customerId) {
        return bankAccountRepository.findByCustomerId(customerId);
    }

    public BankAccount saveAccount(BankAccount account) {
        if (account.getAccountNumber() == null || account.getAccountNumber().isBlank()) {
            account.setAccountNumber("ACC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        }
        if (account.getCreatedAt() == null) {
            account.setCreatedAt(new Date());
        }
        return bankAccountRepository.save(account);
    }

    public BankAccount updateAccount(Long id, BankAccount account) {
        BankAccount existing = findAccountById(id);
        existing.setBalance(account.getBalance());
        existing.setType(account.getType());
        existing.setAccountNumber(account.getAccountNumber());
        existing.setCustomerId(account.getCustomerId());
        existing.setCreatedAt(account.getCreatedAt());
        return bankAccountRepository.save(existing);
    }

    public void deleteAccount(Long id) {
        bankAccountRepository.deleteById(id);
    }
}
