package com.medsafe.service;

import com.medsafe.dto.UsuarioRequest;
import com.medsafe.dto.UsuarioResponse;
import com.medsafe.exception.AcessoNegadoException;
import com.medsafe.exception.BusinessException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.TipoPerfil;
import com.medsafe.model.Usuario;
import com.medsafe.repository.UsuarioRepository;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testes unitarios de UsuarioService com Mockito: perfil, atualizacao e controle de acesso. */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private UsuarioLogado usuarioLogado;

    @InjectMocks
    private UsuarioService usuarioService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Maria");
        usuario.setTelefone("44999009783");
        usuario.setTipoPerfil(TipoPerfil.IDOSO);
    }

    @Test
    void perfilLogado_devolveOUsuarioDaSessaoAtual() {
        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));

        UsuarioResponse resposta = usuarioService.perfilLogado();

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.nome()).isEqualTo("Maria");
    }

    @Test
    void buscarPorId_deveRecusarAcessoAPerfilDeOutroUsuario() {
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> usuarioService.buscarPorId(2L))
                .isInstanceOf(AcessoNegadoException.class);

        verify(usuarioRepository, never()).findById(2L);
    }

    @Test
    void atualizar_devePermitirQuandoOTelefoneNovoEhLivre() {
        UsuarioRequest request = new UsuarioRequest("Maria Silva", "(44) 98888-7777", 70, TipoPerfil.CUIDADOR);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByTelefone("44988887777")).thenReturn(Optional.empty());
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        UsuarioResponse resposta = usuarioService.atualizar(1L, request);

        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.telefone()).isEqualTo("44988887777");
        assertThat(resposta.tipoPerfil()).isEqualTo(TipoPerfil.CUIDADOR);
    }

    @Test
    void atualizar_devePermitirManterOProprioTelefone() {
        UsuarioRequest request = new UsuarioRequest("Maria Silva", "44999009783", 70, null);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByTelefone("44999009783")).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        UsuarioResponse resposta = usuarioService.atualizar(1L, request);

        assertThat(resposta.telefone()).isEqualTo("44999009783");
        assertThat(resposta.tipoPerfil()).isEqualTo(TipoPerfil.IDOSO);
    }

    @Test
    void atualizar_deveRecusarTelefoneJaUsadoPorOutroUsuario() {
        Usuario outro = new Usuario();
        outro.setId(2L);
        UsuarioRequest request = new UsuarioRequest("Maria Silva", "44988887777", 70, null);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByTelefone("44988887777")).thenReturn(Optional.of(outro));

        assertThatThrownBy(() -> usuarioService.atualizar(1L, request))
                .isInstanceOf(BusinessException.class);

        verify(usuarioRepository, never()).save(usuario);
    }

    @Test
    void excluir_deveExigirQueSejaOProprioUsuarioAntesDeApagar() {
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(1L);

        assertThatThrownBy(() -> usuarioService.excluir(1L))
                .isInstanceOf(AcessoNegadoException.class);

        verify(usuarioRepository, never()).delete(usuario);
    }

    @Test
    void buscarPorId_deveLancarQuandoUsuarioNaoExiste() {
        when(usuarioRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioService.buscarPorId(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
