package net.doha.creditservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.*;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TelegramLink {
    @Id
    private String chatId;
    @Column(unique = true, nullable = false)
    private String clientId;
    private Instant linkedAt;
}
