package com.medsafe.service;

import com.medsafe.dto.HistoricoIngestaoRequest;
import com.medsafe.dto.HistoricoIngestaoResponse;
import com.medsafe.exception.AcessoNegadoException;
import com.medsafe.exception.BusinessException;
import com.medsafe.model.HistoricoIngestao;
import com.medsafe.model.Medicamento;
import com.medsafe.model.StatusIngestao;
import com.medsafe.model.Usuario;
import com.medsafe.repository.HistoricoIngestaoRepository;
import com.medsafe.security.UsuarioLogado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testes unitarios de HistoricoIngestaoService com Mockito: criacao, status e geracao da agenda do dia. */
@ExtendWith(MockitoExtension.class)
class HistoricoIngestaoServiceTest {

    @Mock
    private HistoricoIngestaoRepository historicoRepository;
    @Mock
    private MedicamentoService medicamentoService;
    @Mock
    private UsuarioLogado usuarioLogado;

    @InjectMocks
    private HistoricoIngestaoService historicoIngestaoService;

    private Usuario usuario;
    private Medicamento medicamento;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1L);

        medicamento = new Medicamento();
        medicamento.setId(10L);
        medicamento.setUsuario(usuario);
        medicamento.setNomeComercial("Losartana 50mg");
    }

    @Test
    void criar_devePermitirUmaDoseNovaComoPendente() {
        LocalDateTime horario = LocalDateTime.of(2026, 12, 7, 8, 0);
        HistoricoIngestaoRequest request = new HistoricoIngestaoRequest(10L, horario);

        when(medicamentoService.buscarEntidadeDoUsuario(10L)).thenReturn(medicamento);
        when(historicoRepository.existsByMedicamentoIdAndDataHoraProgramada(10L, horario)).thenReturn(false);
        when(historicoRepository.save(any(HistoricoIngestao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        HistoricoIngestaoResponse resposta = historicoIngestaoService.criar(request);

        assertThat(resposta.status()).isEqualTo(StatusIngestao.PENDENTE);
        assertThat(resposta.medicamentoNome()).isEqualTo("Losartana 50mg");
    }

    @Test
    void criar_deveRecusarDoseDuplicadaNoMesmoHorario() {
        LocalDateTime horario = LocalDateTime.of(2026, 12, 7, 8, 0);
        HistoricoIngestaoRequest request = new HistoricoIngestaoRequest(10L, horario);

        when(medicamentoService.buscarEntidadeDoUsuario(10L)).thenReturn(medicamento);
        when(historicoRepository.existsByMedicamentoIdAndDataHoraProgramada(10L, horario)).thenReturn(true);

        assertThatThrownBy(() -> historicoIngestaoService.criar(request))
                .isInstanceOf(BusinessException.class);

        verify(historicoRepository, never()).save(any());
    }

    @Test
    void atualizarStatus_marcarTomadoDaBaixaNoEstoqueUmaUnicaVez() {
        HistoricoIngestao historico = new HistoricoIngestao();
        historico.setId(5L);
        historico.setMedicamento(medicamento);
        historico.setStatus(StatusIngestao.PENDENTE);

        when(historicoRepository.findById(5L)).thenReturn(Optional.of(historico));
        when(historicoRepository.save(any(HistoricoIngestao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        historicoIngestaoService.atualizarStatus(5L, StatusIngestao.TOMADO, null);

        verify(medicamentoService).registrarConsumo(medicamento);
        assertThat(historico.getStatus()).isEqualTo(StatusIngestao.TOMADO);
        assertThat(historico.getDataHoraRealizada()).isNotNull();
    }

    @Test
    void atualizarStatus_naoDaBaixaDeNovoSeJaEstavaTomado() {
        HistoricoIngestao historico = new HistoricoIngestao();
        historico.setId(5L);
        historico.setMedicamento(medicamento);
        historico.setStatus(StatusIngestao.TOMADO);
        historico.setDataHoraRealizada(LocalDateTime.of(2026, 12, 7, 8, 5));

        when(historicoRepository.findById(5L)).thenReturn(Optional.of(historico));
        when(historicoRepository.save(any(HistoricoIngestao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        historicoIngestaoService.atualizarStatus(5L, StatusIngestao.TOMADO, null);

        verify(medicamentoService, never()).registrarConsumo(any());
    }

    @Test
    void atualizarStatus_voltarParaPendenteLimpaODataHoraRealizada() {
        HistoricoIngestao historico = new HistoricoIngestao();
        historico.setId(5L);
        historico.setMedicamento(medicamento);
        historico.setStatus(StatusIngestao.TOMADO);
        historico.setDataHoraRealizada(LocalDateTime.of(2026, 12, 7, 8, 5));

        when(historicoRepository.findById(5L)).thenReturn(Optional.of(historico));
        when(historicoRepository.save(any(HistoricoIngestao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        historicoIngestaoService.atualizarStatus(5L, StatusIngestao.PENDENTE, null);

        assertThat(historico.getDataHoraRealizada()).isNull();
        verify(medicamentoService, never()).registrarConsumo(any());
    }

    @Test
    void atualizarStatus_deveRecusarHorarioRealizadoMuitoNoFuturo() {
        LocalDateTime futuroAbsurdo = LocalDateTime.now().plusDays(10);

        assertThatThrownBy(() -> historicoIngestaoService.atualizarStatus(5L, StatusIngestao.TOMADO, futuroAbsurdo))
                .isInstanceOf(BusinessException.class);

        verify(historicoRepository, never()).findById(anyLong());
    }

    @Test
    void buscarPorId_deveRecusarAcessoADoseDeOutroUsuario() {
        Usuario outro = new Usuario();
        outro.setId(2L);
        Medicamento medicamentoDeOutro = new Medicamento();
        medicamentoDeOutro.setId(11L);
        medicamentoDeOutro.setUsuario(outro);
        HistoricoIngestao historico = new HistoricoIngestao();
        historico.setId(5L);
        historico.setMedicamento(medicamentoDeOutro);

        when(historicoRepository.findById(5L)).thenReturn(Optional.of(historico));
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> historicoIngestaoService.buscarPorId(5L))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void agenda_deveGerarUmaDosePendenteParaCadaHorarioQuandoNaoHaNadaSalvo() {
        medicamento.setHorariosProgramados("08:00,20:00");
        LocalDate hoje = LocalDate.of(2026, 12, 7);

        when(usuarioLogado.id()).thenReturn(1L);
        when(historicoRepository.findByMedicamentoUsuarioIdAndDataHoraProgramadaBetweenOrderByDataHoraProgramadaDesc(
                1L, hoje.atStartOfDay(), hoje.atTime(LocalTime.MAX))).thenReturn(List.of());
        when(medicamentoService.entidadesDoUsuarioLogado()).thenReturn(List.of(medicamento));

        List<HistoricoIngestaoResponse> agenda = historicoIngestaoService.agenda(hoje);

        assertThat(agenda).hasSize(2);
        assertThat(agenda.get(0).dataHoraProgramada()).isEqualTo(hoje.atTime(8, 0));
        assertThat(agenda.get(1).dataHoraProgramada()).isEqualTo(hoje.atTime(20, 0));
        assertThat(agenda).allMatch(dose -> dose.status() == StatusIngestao.PENDENTE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoricoIngestao>> captor = ArgumentCaptor.forClass(List.class);
        verify(historicoRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
    }

    @Test
    void agenda_reaproveitaDoseExistenteERemoveHorarioQueSumiuSoSeAindaEstiverPendente() {
        medicamento.setHorariosProgramados("08:00"); // 20:00 foi removido do medicamento
        LocalDate hoje = LocalDate.of(2026, 12, 7);

        HistoricoIngestao existenteOito = new HistoricoIngestao();
        existenteOito.setId(100L);
        existenteOito.setMedicamento(medicamento);
        existenteOito.setDataHoraProgramada(hoje.atTime(8, 0));
        existenteOito.setStatus(StatusIngestao.PENDENTE);

        HistoricoIngestao existenteVinteTomado = new HistoricoIngestao();
        existenteVinteTomado.setId(101L);
        existenteVinteTomado.setMedicamento(medicamento);
        existenteVinteTomado.setDataHoraProgramada(hoje.atTime(20, 0));
        existenteVinteTomado.setStatus(StatusIngestao.TOMADO);

        when(usuarioLogado.id()).thenReturn(1L);
        when(historicoRepository.findByMedicamentoUsuarioIdAndDataHoraProgramadaBetweenOrderByDataHoraProgramadaDesc(
                1L, hoje.atStartOfDay(), hoje.atTime(LocalTime.MAX)))
                .thenReturn(List.of(existenteOito, existenteVinteTomado));
        when(medicamentoService.entidadesDoUsuarioLogado()).thenReturn(List.of(medicamento));

        List<HistoricoIngestaoResponse> agenda = historicoIngestaoService.agenda(hoje);

        // A dose das 8h existente e reaproveitada (nao duplicada); a das 20h continua aparecendo
        // porque ja foi TOMADO, mesmo o horario tendo sido removido do medicamento.
        assertThat(agenda).extracting(HistoricoIngestaoResponse::id).containsExactlyInAnyOrder(100L, 101L);
        verify(historicoRepository, never()).saveAll(any());
    }
}
