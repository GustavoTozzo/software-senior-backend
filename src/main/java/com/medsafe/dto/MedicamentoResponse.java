package com.medsafe.dto;

import com.medsafe.model.Medicamento;

public record MedicamentoResponse(
        Long id,
        Long usuarioId,
        String nomeComercial,
        String codigoBarras,
        Integer quantidadeAtual,
        boolean estoqueBaixo,
        Integer diasRestantes,
        String doseFrequencia,
        String horariosProgramados
) {
    public static MedicamentoResponse from(Medicamento medicamento) {
        return new MedicamentoResponse(
                medicamento.getId(),
                medicamento.getUsuario().getId(),
                medicamento.getNomeComercial(),
                medicamento.getCodigoBarras(),
                medicamento.getQuantidadeAtual(),
                medicamento.estoqueBaixo(),
                medicamento.diasRestantes(),
                medicamento.getDoseFrequencia(),
                medicamento.getHorariosProgramados()
        );
    }
}
