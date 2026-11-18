package com.medsafe.dto;

import com.medsafe.model.ContatoEmergencia;

public record ContatoEmergenciaResponse(
        Long id,
        String nome,
        String parentesco,
        String telefone
) {
    public static ContatoEmergenciaResponse from(ContatoEmergencia contato) {
        return new ContatoEmergenciaResponse(
                contato.getId(),
                contato.getNome(),
                contato.getParentesco(),
                contato.getTelefone()
        );
    }
}
