package com.medsafe.service;

import com.medsafe.dto.CalendarioDoMedicamentoResponse.DiaDoCalendario;
import com.medsafe.model.HistoricoIngestao;
import com.medsafe.model.Horarios;
import com.medsafe.model.Medicamento;
import com.medsafe.model.SituacaoDoDia;
import com.medsafe.model.StatusIngestao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Situacao de cada dia de um medicamento, para o calendario do historico.
 *
 * <ul>
 *   <li>Vai do dia do cadastro (ou do primeiro registro, se vier antes) ate hoje; "hoje" e a data do aparelho.</li>
 *   <li>Dia sem nenhum registro conta como nao tomado: cada horario do cadastro era uma dose e nenhuma foi registrada.</li>
 *   <li>Dose pulada ou ainda pendente conta como nao tomada; pendente de um horario que foi removido nao conta.</li>
 *   <li>Hoje so entram as doses cujo horario ja passou (ou que ja foram tomadas), e o dia so ganha cor quando esta
 *       completo: enquanto falta tomar, o dia ainda esta em andamento.</li>
 *   <li>O dia do cadastro tambem so ganha cor quando esta completo, porque doses de antes do cadastro nao contam.</li>
 * </ul>
 */
public final class CalendarioDeDoses {

    private CalendarioDeDoses() {
    }

    public static List<DiaDoCalendario> calcular(
            Medicamento medicamento, List<HistoricoIngestao> registros, YearMonth mes, LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        LocalDate inicio = medicamento.getCriadoEm();
        LocalDate primeiroRegistro = registros.stream()
                .map(r -> r.getDataHoraProgramada().toLocalDate())
                .min(Comparator.naturalOrder())
                .orElse(null);
        if (primeiroRegistro != null && primeiroRegistro.isBefore(inicio)) {
            inicio = primeiroRegistro;
        }

        LocalDate de = inicio.isAfter(mes.atDay(1)) ? inicio : mes.atDay(1);
        LocalDate ate = hoje.isBefore(mes.atEndOfMonth()) ? hoje : mes.atEndOfMonth();

        List<LocalTime> horarios = Horarios.interpretar(medicamento.getHorariosProgramados());
        // como na agenda do dia: dose pendente de um horario que foi removido do medicamento deixa de contar
        Map<LocalDate, List<HistoricoIngestao>> porDia = registros.stream()
                .filter(r -> r.getStatus() != StatusIngestao.PENDENTE || horarios.contains(r.getDataHoraProgramada().toLocalTime()))
                .collect(Collectors.groupingBy(r -> r.getDataHoraProgramada().toLocalDate()));

        List<DiaDoCalendario> dias = new ArrayList<>();
        for (LocalDate dia = de; !dia.isAfter(ate); dia = dia.plusDays(1)) {
            boolean ehHoje = dia.equals(hoje);
            List<HistoricoIngestao> doDia = porDia.getOrDefault(dia, List.of());

            int previstas;
            int tomadas = 0;
            if (doDia.isEmpty()) {
                previstas = (int) horarios.stream().filter(h -> !ehHoje || !h.isAfter(agora.toLocalTime())).count();
            } else {
                previstas = (int) doDia.stream()
                        .filter(r -> r.getStatus() == StatusIngestao.TOMADO || !ehHoje
                                || !r.getDataHoraProgramada().toLocalTime().isAfter(agora.toLocalTime()))
                        .count();
                tomadas = (int) doDia.stream().filter(r -> r.getStatus() == StatusIngestao.TOMADO).count();
            }
            if (previstas == 0) {
                continue;
            }

            SituacaoDoDia situacao = tomadas >= previstas ? SituacaoDoDia.COMPLETO
                    : tomadas == 0 ? SituacaoDoDia.NAO_TOMADO : SituacaoDoDia.PARCIAL;
            boolean emAndamento = ehHoje || dia.equals(inicio);
            if (emAndamento && situacao != SituacaoDoDia.COMPLETO) {
                continue;
            }
            dias.add(new DiaDoCalendario(dia, previstas, tomadas, situacao));
        }
        return dias;
    }
}
