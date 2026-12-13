package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.engineering.repository.NbpRateRepository;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "fintrack.fx.refresh-enabled", havingValue = "true", matchIfMissing = true)
public class NbpRateRefreshJob {
    private final NbpRateClient client;
    private final NbpRateRepository repository;

    @Scheduled(initialDelayString = "${fintrack.fx.initial-delay-ms:1000}",
            fixedDelayString = "${fintrack.fx.refresh-delay-ms:3600000}")
    public void refresh() {
        try {
            repository.insert(client.fetch());
        } catch (RuntimeException error) {
            log.warn("NBP rate refresh failed ({}); previously saved rates remain unchanged",
                    error.getClass().getSimpleName());
        }
    }
}
