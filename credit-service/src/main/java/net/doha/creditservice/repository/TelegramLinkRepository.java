package net.doha.creditservice.repository;

import net.doha.creditservice.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, String> {
    Optional<TelegramLink> findByClientId(String clientId);
    void deleteByClientId(String clientId);
}
