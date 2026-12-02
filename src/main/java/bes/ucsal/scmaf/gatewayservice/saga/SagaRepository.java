package bes.ucsal.scmaf.gatewayservice.saga;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SagaRepository extends JpaRepository<Saga, UUID> {
}
