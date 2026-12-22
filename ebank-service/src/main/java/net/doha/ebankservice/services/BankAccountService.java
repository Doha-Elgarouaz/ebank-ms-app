package net.doha.ebankservice.services;

import net.doha.ebankservice.entities.AccountOperation;
import net.doha.ebankservice.entities.BankAccount;
import net.doha.ebankservice.entities.OperationType;
import net.doha.ebankservice.events.OperationEvent;
import net.doha.ebankservice.events.OperationEventProducer;
import net.doha.ebankservice.feign.CustomerRestClient;
import net.doha.ebankservice.repository.AccountOperationRepository;
import net.doha.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class BankAccountService {

    private final BankAccountRepository bankAccountRepository;
    private final AccountOperationRepository operationRepository;
    private final CustomerRestClient customerRestClient;
    private final OperationEventProducer operationEventProducer;

    public BankAccountService(BankAccountRepository bankAccountRepository,
                              AccountOperationRepository operationRepository,
                              CustomerRestClient customerRestClient,
                              OperationEventProducer operationEventProducer) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationRepository = operationRepository;
        this.customerRestClient = customerRestClient;
        this.operationEventProducer = operationEventProducer;
    }

    @McpTool(name = "getAllBankAccounts", description = "Get the list of all bank accounts of all customers")
    public List<BankAccount> getAllAccounts() {
        return bankAccountRepository.findAll();
    }

    @McpTool(name = "getBankAccountById", description = "Find one bank account by its account id")
    public BankAccount findAccountById(@McpToolParam(description = "The bank account id") Long id) {
        BankAccount account = bankAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "BankAccount not found with id: " + id));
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

    @Transactional
    public AccountOperation addOperation(Long accountId, OperationType type, double amount, String description) {
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type d'opération obligatoire (CREDIT ou DEBIT)");
        }
        if (amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le montant doit être strictement positif");
        }
        BankAccount account = bankAccountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable : " + accountId));

        if (type == OperationType.DEBIT) {
            if (account.getBalance() < amount) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solde insuffisant");
            }
            account.setBalance(account.getBalance() - amount);
        } else {
            account.setBalance(account.getBalance() + amount);
        }
        bankAccountRepository.save(account);

        AccountOperation saved = operationRepository.save(AccountOperation.builder()
                .accountId(account.getId())
                .accountNumber(account.getAccountNumber())
                .type(type)
                .amount(amount)
                .description(description == null || description.isBlank() ? type.name() : description.trim())
                .operationDate(Instant.now())
                .build());

        operationEventProducer.publish(new OperationEvent(
                saved.getId(),
                saved.getAccountId(),
                saved.getAccountNumber(),
                saved.getType().name(),
                saved.getAmount(),
                saved.getDescription(),
                saved.getOperationDate()
        ));
        return saved;
    }

    public List<AccountOperation> getOperationsByAccountId(Long accountId) {
        return operationRepository.findByAccountIdOrderByOperationDateDesc(accountId);
    }

    public List<AccountOperation> getAllOperations() {
        return operationRepository.findAll();
    }
}
