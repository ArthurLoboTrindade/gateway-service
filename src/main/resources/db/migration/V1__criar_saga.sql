-- Unica tabela da Gateway: estado dos fluxos com compensacao.
CREATE TABLE saga (
    id            UUID         PRIMARY KEY,
    tipo          VARCHAR(50)  NOT NULL,
    passo_atual   VARCHAR(80)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    criada_em     TIMESTAMP    NOT NULL,
    atualizada_em TIMESTAMP    NOT NULL
);

CREATE INDEX ix_saga_status ON saga (status);
