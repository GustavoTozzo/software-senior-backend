package com.medsafe.dto;

import com.medsafe.model.CatalogoMedicamento;

public record CatalogoMedicamentoResponse(
        String codigoBarras,
        String nome,
        String marca,
        String apresentacao,
        Integer quantidadeNaCaixa,
        String indicacao,
        boolean farmaciaPopular
) {
    public static CatalogoMedicamentoResponse from(CatalogoMedicamento item) {
        return new CatalogoMedicamentoResponse(
                item.getCodigoBarras(),
                item.getNome(),
                item.getMarca(),
                item.getApresentacao(),
                item.getQuantidadeNaCaixa(),
                item.getIndicacao(),
                item.isFarmaciaPopular()
        );
    }
}
