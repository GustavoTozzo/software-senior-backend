package com.medsafe.service;

import com.medsafe.dto.FarmaciaRequest;
import com.medsafe.dto.FarmaciaResponse;
import com.medsafe.exception.AcessoNegadoException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.Farmacia;
import com.medsafe.model.Usuario;
import com.medsafe.repository.FarmaciaRepository;
import com.medsafe.security.UsuarioLogado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitarios de FarmaciaService com Mockito: cobrem a promocao/remocao da farmacia preferida,
 * a geracao do link do WhatsApp (incluindo o caso do DDD 55) e o controle de acesso entre usuarios.
 */
@ExtendWith(MockitoExtension.class)
class FarmaciaServiceTest {

    @Mock
    private FarmaciaRepository farmaciaRepository;
    @Mock
    private UsuarioService usuarioService;
    @Mock
    private UsuarioLogado usuarioLogado;

    @InjectMocks
    private FarmaciaService farmaciaService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1L);
    }

    @Test
    void criar_primeiraFarmaciaDoUsuarioJaNasceComoPreferida() {
        FarmaciaRequest request = new FarmaciaRequest("Farmácia Bem Estar", "(44) 99900-9783", null, null);

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(farmaciaRepository.existsByUsuarioId(1L)).thenReturn(false);
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> {
            Farmacia salva = invocacao.getArgument(0);
            salva.setId(50L);
            return salva;
        });

        FarmaciaResponse resposta = farmaciaService.criar(request);

        assertThat(resposta.preferida()).isTrue();
        verify(farmaciaRepository).desmarcarPreferidas(1L, 50L);
    }

    @Test
    void criar_segundaFarmaciaNaoVirarPreferidaSemPedirExplicitamente() {
        FarmaciaRequest request = new FarmaciaRequest("Outra Farmácia", "44999009783", null, null);

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(farmaciaRepository.existsByUsuarioId(1L)).thenReturn(true);
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FarmaciaResponse resposta = farmaciaService.criar(request);

        assertThat(resposta.preferida()).isFalse();
        verify(farmaciaRepository, never()).desmarcarPreferidas(anyLong(), anyLong());
    }

    @Test
    void criar_segundaFarmaciaComPreferidaTrueTiraAMarcaDaAnterior() {
        FarmaciaRequest request = new FarmaciaRequest("Nova Preferida", "44999009783", null, true);

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(farmaciaRepository.existsByUsuarioId(1L)).thenReturn(true);
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> {
            Farmacia salva = invocacao.getArgument(0);
            salva.setId(60L);
            return salva;
        });

        FarmaciaResponse resposta = farmaciaService.criar(request);

        assertThat(resposta.preferida()).isTrue();
        verify(farmaciaRepository).desmarcarPreferidas(1L, 60L);
    }

    @Test
    void criar_geraLinkDoWhatsappComDDD55SemConfundirComCodigoDePais() {
        // DDD 55 (interior do RS) com 11 digitos: nao pode ser tratado como se ja tivesse o codigo do pais.
        FarmaciaRequest request = new FarmaciaRequest("Farmácia RS", "(55) 99900-9783", null, null);

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(farmaciaRepository.existsByUsuarioId(1L)).thenReturn(true);
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FarmaciaResponse resposta = farmaciaService.criar(request);

        assertThat(resposta.whatsappLink()).isEqualTo("https://wa.me/5555999009783");
    }

    @Test
    void criar_naoSobrescreveWhatsappLinkInformadoPeloUsuario() {
        FarmaciaRequest request = new FarmaciaRequest(
                "Farmácia Parceira", "44999009783", "https://wa.me/5544999009783?text=ola", null);

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(farmaciaRepository.existsByUsuarioId(1L)).thenReturn(true);
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FarmaciaResponse resposta = farmaciaService.criar(request);

        assertThat(resposta.whatsappLink()).isEqualTo("https://wa.me/5544999009783?text=ola");
    }

    @Test
    void atualizar_preferidaFalseSoTiraAMarcaSemMexerNasOutras() {
        Farmacia farmacia = new Farmacia();
        farmacia.setId(5L);
        farmacia.setUsuario(usuario);
        farmacia.setPreferida(true);
        FarmaciaRequest request = new FarmaciaRequest("Farmácia X", "44999009783", null, false);

        when(farmaciaRepository.findById(5L)).thenReturn(Optional.of(farmacia));
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FarmaciaResponse resposta = farmaciaService.atualizar(5L, request);

        assertThat(resposta.preferida()).isFalse();
        verify(farmaciaRepository, never()).desmarcarPreferidas(anyLong(), anyLong());
    }

    @Test
    void atualizar_preferidaAusenteMantemComoEstava() {
        Farmacia farmacia = new Farmacia();
        farmacia.setId(5L);
        farmacia.setUsuario(usuario);
        farmacia.setPreferida(true);
        FarmaciaRequest request = new FarmaciaRequest("Farmácia X", "44999009783", null, null);

        when(farmaciaRepository.findById(5L)).thenReturn(Optional.of(farmacia));
        when(farmaciaRepository.save(any(Farmacia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FarmaciaResponse resposta = farmaciaService.atualizar(5L, request);

        assertThat(resposta.preferida()).isTrue();
    }

    @Test
    void excluir_promoveAMaisAntigaQuandoAPreferidaESaiu() {
        Farmacia preferida = new Farmacia();
        preferida.setId(5L);
        preferida.setUsuario(usuario);
        preferida.setPreferida(true);
        Farmacia maisAntiga = new Farmacia();
        maisAntiga.setId(3L);
        maisAntiga.setPreferida(false);

        when(farmaciaRepository.findById(5L)).thenReturn(Optional.of(preferida));
        when(farmaciaRepository.findFirstByUsuarioIdOrderByIdAsc(1L)).thenReturn(Optional.of(maisAntiga));

        farmaciaService.excluir(5L);

        verify(farmaciaRepository).delete(preferida);
        assertThat(maisAntiga.isPreferida()).isTrue();
    }

    @Test
    void excluir_naoPromoveNinguemQuandoAExcluidaNaoEraPreferida() {
        Farmacia naoPreferida = new Farmacia();
        naoPreferida.setId(5L);
        naoPreferida.setUsuario(usuario);
        naoPreferida.setPreferida(false);

        when(farmaciaRepository.findById(5L)).thenReturn(Optional.of(naoPreferida));

        farmaciaService.excluir(5L);

        verify(farmaciaRepository).delete(naoPreferida);
        verify(farmaciaRepository, never()).findFirstByUsuarioIdOrderByIdAsc(anyLong());
    }

    @Test
    void buscarPorId_deveRecusarAcessoAFarmaciaDeOutroUsuario() {
        Usuario outro = new Usuario();
        outro.setId(2L);
        Farmacia farmacia = new Farmacia();
        farmacia.setId(9L);
        farmacia.setUsuario(outro);

        when(farmaciaRepository.findById(9L)).thenReturn(Optional.of(farmacia));
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> farmaciaService.buscarPorId(9L))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void buscarPorId_deveLancarQuandoFarmaciaNaoExiste() {
        when(farmaciaRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> farmaciaService.buscarPorId(123L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
