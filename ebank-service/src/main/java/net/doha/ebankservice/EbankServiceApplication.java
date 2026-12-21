package net.doha.ebankservice;

import net.doha.ebankservice.entities.AccountType;
import net.doha.ebankservice.entities.BankAccount;
import net.doha.ebankservice.services.BankAccountService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

import java.util.Date;

@SpringBootApplication
@EnableFeignClients
public class EbankServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbankServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(BankAccountService bankAccountService) {
        return args -> {
            // Comptes pour customer 1 (Mohamed)
            bankAccountService.saveAccount(BankAccount.builder()
                    .accountNumber("ACC-001").balance(5000.0)
                    .createdAt(new Date()).type(AccountType.CURRENT).customerId(1L).build());
            bankAccountService.saveAccount(BankAccount.builder()
                    .accountNumber("ACC-002").balance(12000.0)
                    .createdAt(new Date()).type(AccountType.SAVING).customerId(1L).build());
            // Comptes pour customer 2 (Imane)
            bankAccountService.saveAccount(BankAccount.builder()
                    .accountNumber("ACC-003").balance(3500.0)
                    .createdAt(new Date()).type(AccountType.CURRENT).customerId(2L).build());
            // Comptes pour customer 3 (Yassine)
            bankAccountService.saveAccount(BankAccount.builder()
                    .accountNumber("ACC-004").balance(8000.0)
                    .createdAt(new Date()).type(AccountType.SAVING).customerId(3L).build());
        };
    }
}
