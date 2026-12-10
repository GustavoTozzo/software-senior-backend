-- Dia em que o medicamento foi cadastrado. O calendario do historico conta como "nao tomado" os dias sem nenhum
-- registro a partir dessa data. Medicamentos que ja existiam ficam com o dia desta migracao.
ALTER TABLE medicamentos ADD COLUMN criado_em DATE NOT NULL DEFAULT CURRENT_DATE;
