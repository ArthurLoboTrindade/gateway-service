package bes.ucsal.scmaf.gatewayservice.saga;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Estado de um fluxo com compensacao. Unica tabela da Gateway. */
@Entity
@Table(name = "saga")
public class Saga {

    public enum Status { EM_ANDAMENTO, CONCLUIDA, COMPENSANDO, COMPENSADA, FALHOU }

    @Id
    private UUID id;

    @Column(nullable = false, length = 50)
    private String tipo;

    @Column(name = "passo_atual", nullable = false, length = 80)
    private String passoAtual;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    @Column(name = "atualizada_em", nullable = false)
    private LocalDateTime atualizadaEm;

    protected Saga() {
    }

    Saga(String tipo) {
        this.id = UUID.randomUUID();
        this.tipo = tipo;
        this.passoAtual = "INICIO";
        this.status = Status.EM_ANDAMENTO;
        this.criadaEm = LocalDateTime.now();
        this.atualizadaEm = this.criadaEm;
    }

    void mudar(String passo, Status novoStatus) {
        this.passoAtual = passo;
        this.status = novoStatus;
        this.atualizadaEm = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public String getTipo() { return tipo; }
    public String getPassoAtual() { return passoAtual; }
    public Status getStatus() { return status; }
}
