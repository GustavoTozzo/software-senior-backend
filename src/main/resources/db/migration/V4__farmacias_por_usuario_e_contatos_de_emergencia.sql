-- Farmacias passam a ser do usuario (antes eram uma lista unica compartilhada por todos).
-- As linhas antigas nao tem dono e nenhuma tela do app as criava; nao ha como atribui-las a alguem.
DELETE FROM farmacias;

ALTER TABLE farmacias ADD COLUMN usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE;
ALTER TABLE farmacias ADD COLUMN preferida BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_farmacias_usuario_id ON farmacias(usuario_id);

-- No maximo uma farmacia preferida por usuario: e para ela que o aviso de estoque manda o pedido por WhatsApp.
CREATE UNIQUE INDEX uk_farmacias_usuario_preferida ON farmacias (usuario_id) WHERE preferida;

-- Familiares e cuidadores que o usuario quer ter a um toque (ligar ou chamar no WhatsApp).
CREATE TABLE contatos_emergencia (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    nome VARCHAR(150) NOT NULL,
    parentesco VARCHAR(50),
    telefone VARCHAR(20) NOT NULL
);

CREATE INDEX idx_contatos_emergencia_usuario_id ON contatos_emergencia(usuario_id);
