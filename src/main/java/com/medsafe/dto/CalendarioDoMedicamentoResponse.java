package com.medsafe.dto;

import com.medsafe.model.SituacaoDoDia;

import java.time.LocalDate;
import java.util.List;

/** Dias de um mes em que o medicamento tem situacao no calendario; os demais dias nao entram na lista. */
public record CalendarioDoMedicamentoResponse(String mes, List<DiaDoCalendario> dias) {

    public record DiaDoCalendario(LocalDate data, int previstas, int tomadas, SituacaoDoDia situacao) {
    }
}
