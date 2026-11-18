package com.medsafe.dto;

import com.medsafe.model.Medicamento;

import java.time.LocalDate;

public record MedicamentoResponse(
        Long id,
        Long usuarioId,
        String nomeComercial,
        String codigoBarras,
        Integer quantidadeAtual,
        boolean estoqueBaixo,
        Integer diasRestantes,
        String doseFrequencia,
        String horariosProgramados,
        boolean farmaciaPopular,
        LocalDate ultimaRetirada,
        int intervaloRetiradaDias,
        LocalDate proximaRetirada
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
                medicamento.getHorariosProgramados(),
                medicamento.isFarmaciaPopular(),
                medicamento.getUltimaRetirada(),
                medicamento.getIntervaloRetiradaDias(),
                medicamento.proximaRetirada()
        );
    }
}
