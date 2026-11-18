-- Remedios retirados na Farmacia Popular: guarda a data da ultima retirada e o prazo entre retiradas,
-- para o app lembrar quando o proximo fornecimento sera liberado (ultima retirada + intervalo).
ALTER TABLE medicamentos ADD COLUMN farmacia_popular BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE medicamentos ADD COLUMN ultima_retirada DATE;
ALTER TABLE medicamentos ADD COLUMN intervalo_retirada_dias INT NOT NULL DEFAULT 30;
