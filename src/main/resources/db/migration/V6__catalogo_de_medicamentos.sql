-- Catalogo de medicamentos conhecidos, compartilhado por todos os usuarios. O codigo de barras da caixa (EAN/GTIN)
-- identifica o produto e serve para preencher sozinho o nome e a quantidade de comprimidos no cadastro.
-- O codigo e guardado so com digitos e completado com zeros a esquerda ate 14 posicoes (formato GTIN-14), para que
-- EAN-13 e GTIN-14 do mesmo produto sejam encontrados pela mesma chave.
CREATE TABLE catalogo_medicamentos (
    id BIGSERIAL PRIMARY KEY,
    codigo_barras VARCHAR(14) NOT NULL,
    nome VARCHAR(200) NOT NULL,
    marca VARCHAR(120),
    apresentacao VARCHAR(300),
    quantidade_na_caixa INT,
    indicacao VARCHAR(80),
    farmacia_popular BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE UNIQUE INDEX uk_catalogo_medicamentos_codigo_barras ON catalogo_medicamentos (codigo_barras);
