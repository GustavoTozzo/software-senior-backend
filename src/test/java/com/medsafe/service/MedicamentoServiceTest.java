package com.medsafe.service;

import com.medsafe.dto.MedicamentoRequest;
import com.medsafe.dto.MedicamentoResponse;
import com.medsafe.dto.RetiradaRequest;
import com.medsafe.exception.AcessoNegadoException;
import com.medsafe.exception.BusinessException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.Medicamento;
import com.medsafe.model.Usuario;
import com.medsafe.repository.MedicamentoRepository;
import com.medsafe.security.UsuarioLogado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Testes unitarios de MedicamentoService com Mockito: repository, UsuarioService e UsuarioLogado
 * sao mocks, entao as regras de negocio sao verificadas isoladas, sem Spring nem banco de dados.
 */
@ExtendWith(MockitoExtension.class)
class MedicamentoServiceTest {

    @Mock
    private MedicamentoRepository medicamentoRepository;
    @Mock
    private UsuarioService usuarioService;
    @Mock
    private UsuarioLogado usuarioLogado;

    @InjectMocks
    private MedicamentoService medicamentoService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Maria");
    }

    @Test
    void criar_devePermitirQuandoUsuarioEDonoERequisicaoEhValida() {
        MedicamentoRequest request = new MedicamentoRequest(
                1L, "Losartana 50mg", "7891234567890", 30, "a cada 12 horas", "08:00,20:00", null, null, null);

        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(medicamentoRepository.findByUsuarioIdAndCodigoBarras(1L, "7891234567890")).thenReturn(Optional.empty());
        when(medicamentoRepository.save(any(Medicamento.class))).thenAnswer(invocacao -> {
            Medicamento salvo = invocacao.getArgument(0);
            salvo.setId(10L);
            return salvo;
        });

        MedicamentoResponse resposta = medicamentoService.criar(request);

        assertThat(resposta.id()).isEqualTo(10L);
        assertThat(resposta.nomeComercial()).isEqualTo("Losartana 50mg");
        verify(medicamentoRepository).save(any(Medicamento.class));
    }

    @Test
    void criar_deveRecusarQuandoUsuarioNaoEDono() {
        MedicamentoRequest request = new MedicamentoRequest(
                2L, "Losartana 50mg", "7891234567890", 30, "a cada 12 horas", "08:00,20:00", null, null, null);
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> medicamentoService.criar(request))
                .isInstanceOf(AcessoNegadoException.class);

        verifyNoInteractions(medicamentoRepository);
        verifyNoInteractions(usuarioService);
    }

    @Test
    void criar_deveRecusarCodigoDeBarrasJaCadastradoParaOMesmoUsuario() {
        MedicamentoRequest request = new MedicamentoRequest(
                1L, "Losartana 50mg", "7891234567890", 30, "a cada 12 horas", "08:00,20:00", null, null, null);
        Medicamento existente = new Medicamento();
        existente.setId(99L);

        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(medicamentoRepository.findByUsuarioIdAndCodigoBarras(1L, "7891234567890"))
                .thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> medicamentoService.criar(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("7891234567890");

        verify(medicamentoRepository, never()).save(any());
    }

    @Test
    void registrarConsumo_deveReduzirUmaUnidadeDoEstoque() {
        Medicamento medicamento = new Medicamento();
        medicamento.setQuantidadeAtual(5);

        medicamentoService.registrarConsumo(medicamento);

        assertThat(medicamento.getQuantidadeAtual()).isEqualTo(4);
        verify(medicamentoRepository).save(medicamento);
    }

    @Test
    void registrarConsumo_nuncaDeixaOEstoqueNegativo() {
        Medicamento medicamento = new Medicamento();
        medicamento.setQuantidadeAtual(0);

        medicamentoService.registrarConsumo(medicamento);

        assertThat(medicamento.getQuantidadeAtual()).isZero();
    }

    @Test
    void registrarRetirada_deveAtualizarUltimaRetiradaESomarUnidadesAoEstoque() {
        Medicamento medicamento = new Medicamento();
        medicamento.setId(5L);
        medicamento.setUsuario(usuario);
        medicamento.setFarmaciaPopular(true);
        medicamento.setQuantidadeAtual(2);
        RetiradaRequest request = new RetiradaRequest(LocalDate.of(2026, 12, 7), 30);

        when(medicamentoRepository.findById(5L)).thenReturn(Optional.of(medicamento));
        when(medicamentoRepository.save(any(Medicamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        MedicamentoResponse resposta = medicamentoService.registrarRetirada(5L, request);

        assertThat(medicamento.getUltimaRetirada()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(resposta.quantidadeAtual()).isEqualTo(32);
    }

    @Test
    void registrarRetirada_deveRecusarQuandoMedicamentoNaoEhFarmaciaPopular() {
        Medicamento medicamento = new Medicamento();
        medicamento.setId(5L);
        medicamento.setUsuario(usuario);
        medicamento.setFarmaciaPopular(false);
        RetiradaRequest request = new RetiradaRequest(LocalDate.now(), null);

        when(medicamentoRepository.findById(5L)).thenReturn(Optional.of(medicamento));

        assertThatThrownBy(() -> medicamentoService.registrarRetirada(5L, request))
                .isInstanceOf(BusinessException.class);

        verify(medicamentoRepository, never()).save(any());
    }

    @Test
    void buscarPorId_deveRecusarAcessoAMedicamentoDeOutroUsuario() {
        Usuario outroUsuario = new Usuario();
        outroUsuario.setId(2L);
        Medicamento medicamento = new Medicamento();
        medicamento.setId(7L);
        medicamento.setUsuario(outroUsuario);

        when(medicamentoRepository.findById(7L)).thenReturn(Optional.of(medicamento));
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> medicamentoService.buscarPorId(7L))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void buscarPorId_deveLancarQuandoMedicamentoNaoExiste() {
        when(medicamentoRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> medicamentoService.buscarPorId(123L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
