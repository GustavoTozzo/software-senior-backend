package com.medsafe.service;

import com.medsafe.dto.CalendarioDoMedicamentoResponse.DiaDoCalendario;
import com.medsafe.model.HistoricoIngestao;
import com.medsafe.model.Medicamento;
import com.medsafe.model.SituacaoDoDia;
import com.medsafe.model.StatusIngestao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras do calendario do historico: verde (completo), amarelo (parcial) e vermelho (nao tomado). */
class CalendarioDeDosesTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 10, 15, 0);

    private Medicamento remedio(LocalDate cadastro, String horarios) {
        Medicamento m = new Medicamento();
        m.setCriadoEm(cadastro);
        m.setHorariosProgramados(horarios);
        return m;
    }

    private HistoricoIngestao dose(int dia, int hora, StatusIngestao status) {
        HistoricoIngestao h = new HistoricoIngestao();
        h.setDataHoraProgramada(LocalDateTime.of(2026, 12, dia, hora, 0));
        h.setStatus(status);
        return h;
    }

    private DiaDoCalendario dia(List<DiaDoCalendario> dias, int numero) {
        return dias.stream().filter(d -> d.data().getDayOfMonth() == numero).findFirst().orElse(null);
    }

    @Test
    void diaComTodasAsDosesTomadasFicaCompleto() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00,20:00");
        List<HistoricoIngestao> registros = List.of(dose(8, 8, StatusIngestao.TOMADO), dose(8, 20, StatusIngestao.TOMADO));

        DiaDoCalendario d = dia(CalendarioDeDoses.calcular(m, registros, DEZEMBRO, AGORA), 8);

        assertEquals(SituacaoDoDia.COMPLETO, d.situacao());
        assertEquals(2, d.previstas());
        assertEquals(2, d.tomadas());
    }

    @Test
    void tomouDeManhaENaoTomouANoiteFicaParcial() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00,20:00");
        List<HistoricoIngestao> registros = List.of(dose(7, 8, StatusIngestao.TOMADO), dose(7, 20, StatusIngestao.PENDENTE));

        DiaDoCalendario d = dia(CalendarioDeDoses.calcular(m, registros, DEZEMBRO, AGORA), 7);

        assertEquals(SituacaoDoDia.PARCIAL, d.situacao());
        assertEquals(1, d.tomadas());
        assertEquals(2, d.previstas());
    }

    @Test
    void dosesPuladasOuPendentesDeUmDiaPassadoContamComoNaoTomadas() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00,20:00");
        List<HistoricoIngestao> registros = List.of(dose(6, 8, StatusIngestao.PULADO), dose(6, 20, StatusIngestao.PENDENTE));

        assertEquals(SituacaoDoDia.NAO_TOMADO, dia(CalendarioDeDoses.calcular(m, registros, DEZEMBRO, AGORA), 6).situacao());
    }

    @Test
    void diaSemNenhumRegistroDepoisDoCadastroContaComoNaoTomado() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00,20:00");

        DiaDoCalendario d = dia(CalendarioDeDoses.calcular(m, List.of(), DEZEMBRO, AGORA), 5);

        assertEquals(SituacaoDoDia.NAO_TOMADO, d.situacao());
        assertEquals(2, d.previstas());
        assertEquals(0, d.tomadas());
    }

    @Test
    void naoHaDiasAntesDoCadastro() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 4), "08:00");
        List<LocalDate> datas = CalendarioDeDoses.calcular(m, List.of(), DEZEMBRO, AGORA).stream().map(DiaDoCalendario::data).toList();

        assertTrue(datas.stream().allMatch(d -> !d.isBefore(LocalDate.of(2026, 12, 4))));
        assertEquals(LocalDate.of(2026, 12, 5), datas.get(0)); // o dia 4 e o do cadastro e nao esta completo
    }

    @Test
    void umRegistroMaisAntigoQueOCadastroPassaAMarcarOInicio() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 8), "08:00");
        List<HistoricoIngestao> registros = List.of(dose(3, 8, StatusIngestao.TOMADO));

        List<DiaDoCalendario> dias = CalendarioDeDoses.calcular(m, registros, DEZEMBRO, AGORA);

        assertEquals(SituacaoDoDia.COMPLETO, dia(dias, 3).situacao());
        assertEquals(SituacaoDoDia.NAO_TOMADO, dia(dias, 4).situacao());
    }

    @Test
    void hojeSoContaDosesQueJaDeviamTerSidoTomadasESoGanhaCorQuandoEstaCompleto() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00,20:00");
        // 15h: a dose das 8h ja passou e foi tomada; a das 20h ainda nao e hora.
        List<HistoricoIngestao> completo = List.of(dose(10, 8, StatusIngestao.TOMADO), dose(10, 20, StatusIngestao.PENDENTE));
        DiaDoCalendario d = dia(CalendarioDeDoses.calcular(m, completo, DEZEMBRO, AGORA), 10);
        assertEquals(SituacaoDoDia.COMPLETO, d.situacao());
        assertEquals(1, d.previstas());

        // a dose das 8h passou e nao foi tomada: o dia ainda esta em andamento, sem cor
        List<HistoricoIngestao> atrasado = List.of(dose(10, 8, StatusIngestao.PENDENTE), dose(10, 20, StatusIngestao.PENDENTE));
        assertEquals(null, dia(CalendarioDeDoses.calcular(m, atrasado, DEZEMBRO, AGORA), 10));
    }

    @Test
    void hojeSemRegistroEAntesDaPrimeiraDoseNaoTemSituacao() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "18:00");

        assertEquals(null, dia(CalendarioDeDoses.calcular(m, List.of(), DEZEMBRO, AGORA), 10));
    }

    @Test
    void oDiaDoCadastroSoGanhaCorQuandoEstaCompleto() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 4), "08:00,20:00");
        // cadastrado a tarde: a dose das 8h era de antes do cadastro e nunca foi tomada
        List<HistoricoIngestao> parcial = List.of(dose(4, 8, StatusIngestao.PENDENTE), dose(4, 20, StatusIngestao.TOMADO));
        assertEquals(null, dia(CalendarioDeDoses.calcular(m, parcial, DEZEMBRO, AGORA), 4));

        List<HistoricoIngestao> completo = List.of(dose(4, 8, StatusIngestao.TOMADO), dose(4, 20, StatusIngestao.TOMADO));
        assertEquals(SituacaoDoDia.COMPLETO, dia(CalendarioDeDoses.calcular(m, completo, DEZEMBRO, AGORA), 4).situacao());
    }

    @Test
    void doseEmAbertoDeUmHorarioRemovidoNaoContaMasUmaTomadaContinuaContando() {
        // o remedio passou de 8h e 20h para so 8h: a pendente das 20h some, a tomada das 20h de outro dia fica
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "08:00");
        List<HistoricoIngestao> registros = List.of(
                dose(8, 8, StatusIngestao.TOMADO), dose(8, 20, StatusIngestao.PENDENTE),
                dose(9, 8, StatusIngestao.TOMADO), dose(9, 20, StatusIngestao.TOMADO));

        List<DiaDoCalendario> dias = CalendarioDeDoses.calcular(m, registros, DEZEMBRO, AGORA);

        assertEquals(SituacaoDoDia.COMPLETO, dia(dias, 8).situacao());
        assertEquals(1, dia(dias, 8).previstas());
        assertEquals(2, dia(dias, 9).previstas());
    }

    @Test
    void mesPassadoVaiAteOUltimoDiaEMesFuturoFicaVazio() {
        Medicamento m = remedio(LocalDate.of(2026, 11, 20), "08:00");

        List<DiaDoCalendario> novembro = CalendarioDeDoses.calcular(m, new ArrayList<>(), YearMonth.of(2026, 11), AGORA);
        assertEquals(LocalDate.of(2026, 11, 30), novembro.get(novembro.size() - 1).data());
        assertEquals(LocalDate.of(2026, 11, 21), novembro.get(0).data());

        assertTrue(CalendarioDeDoses.calcular(m, new ArrayList<>(), YearMonth.of(2027, 1), AGORA).isEmpty());
    }

    @Test
    void semHorariosEmNenhumRegistroNaoHaDias() {
        Medicamento m = remedio(LocalDate.of(2026, 12, 1), "");

        assertTrue(CalendarioDeDoses.calcular(m, List.of(), DEZEMBRO, AGORA).isEmpty());
    }
}
