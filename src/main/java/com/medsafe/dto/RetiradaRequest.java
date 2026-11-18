package com.medsafe.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Registro de uma retirada na Farmacia Popular: a data (do aparelho) e, opcionalmente, as unidades recebidas. */
public record RetiradaRequest(
        @NotNull(message = "data é obrigatória")
        LocalDate data,

        @Min(value = 0, message = "unidades não pode ser negativa")
        @Max(value = 9999, message = "unidades deve ser no máximo 9999")
        Integer unidades
) {
}
