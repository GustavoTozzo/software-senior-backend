package com.medsafe.dto;

import com.medsafe.model.StatusIngestao;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record HistoricoIngestaoStatusUpdateRequest(
        @NotNull(message = "status é obrigatório")
        StatusIngestao status,

        /**
         * Horário (do relógio do aparelho) em que a dose foi tomada ou pulada. Opcional: sem ele, vale o horário
         * do servidor, que pode estar em outro fuso (por exemplo UTC) e mostrar "Tomado às 11:00" para uma dose
         * tomada às 08:00 no Brasil.
         */
        LocalDateTime realizadaEm
) {
}
