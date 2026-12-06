CREATE TABLE telegram_atualizacoes_excluidas (
    empresa_id BIGINT NOT NULL REFERENCES empresas(id),
    atualizacao_id BIGINT NOT NULL,
    PRIMARY KEY (empresa_id, atualizacao_id)
);
