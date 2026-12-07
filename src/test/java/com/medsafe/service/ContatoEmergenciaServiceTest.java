package com.medsafe.service;

import com.medsafe.dto.ContatoEmergenciaRequest;
import com.medsafe.dto.ContatoEmergenciaResponse;
import com.medsafe.exception.AcessoNegadoException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.ContatoEmergencia;
import com.medsafe.model.Usuario;
import com.medsafe.repository.ContatoEmergenciaRepository;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testes unitarios de ContatoEmergenciaService com Mockito. */
@ExtendWith(MockitoExtension.class)
class ContatoEmergenciaServiceTest {

    @Mock
    private ContatoEmergenciaRepository contatoRepository;
    @Mock
    private UsuarioService usuarioService;
    @Mock
    private UsuarioLogado usuarioLogado;

    @InjectMocks
    private ContatoEmergenciaService contatoEmergenciaService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1L);
    }

    @Test
    void criar_devePermitirComParentescoInformado() {
        ContatoEmergenciaRequest request = new ContatoEmergenciaRequest("Joana", "Filha", "(44) 98888-7777");

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(contatoRepository.save(any(ContatoEmergencia.class))).thenAnswer(invocacao -> {
            ContatoEmergencia salvo = invocacao.getArgument(0);
            salvo.setId(20L);
            return salvo;
        });

        ContatoEmergenciaResponse resposta = contatoEmergenciaService.criar(request);

        assertThat(resposta.id()).isEqualTo(20L);
        assertThat(resposta.nome()).isEqualTo("Joana");
        assertThat(resposta.parentesco()).isEqualTo("Filha");
        assertThat(resposta.telefone()).isEqualTo("44988887777");
    }

    @Test
    void criar_deveTratarParentescoEmBrancoComoAusente() {
        ContatoEmergenciaRequest request = new ContatoEmergenciaRequest("Carlos", "   ", "44988887777");

        when(usuarioLogado.id()).thenReturn(1L);
        when(usuarioService.buscarEntidade(1L)).thenReturn(usuario);
        when(contatoRepository.save(any(ContatoEmergencia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        ContatoEmergenciaResponse resposta = contatoEmergenciaService.criar(request);

        assertThat(resposta.parentesco()).isNull();
    }

    @Test
    void atualizar_deveSubstituirOsDados() {
        ContatoEmergencia contato = new ContatoEmergencia();
        contato.setId(7L);
        contato.setUsuario(usuario);
        contato.setNome("Nome Antigo");
        ContatoEmergenciaRequest request = new ContatoEmergenciaRequest("Nome Novo", "Vizinho", "44988887777");

        when(contatoRepository.findById(7L)).thenReturn(Optional.of(contato));
        when(contatoRepository.save(any(ContatoEmergencia.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        ContatoEmergenciaResponse resposta = contatoEmergenciaService.atualizar(7L, request);

        assertThat(resposta.nome()).isEqualTo("Nome Novo");
        assertThat(resposta.parentesco()).isEqualTo("Vizinho");
    }

    @Test
    void buscarPorId_deveRecusarAcessoAContatoDeOutroUsuario() {
        Usuario outro = new Usuario();
        outro.setId(2L);
        ContatoEmergencia contato = new ContatoEmergencia();
        contato.setId(9L);
        contato.setUsuario(outro);

        when(contatoRepository.findById(9L)).thenReturn(Optional.of(contato));
        doThrow(new AcessoNegadoException()).when(usuarioLogado).exigirMesmoUsuario(2L);

        assertThatThrownBy(() -> contatoEmergenciaService.buscarPorId(9L))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void buscarPorId_deveLancarQuandoContatoNaoExiste() {
        when(contatoRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contatoEmergenciaService.buscarPorId(123L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void excluir_deveApagarApenasAposConfirmarODono() {
        ContatoEmergencia contato = new ContatoEmergencia();
        contato.setId(7L);
        contato.setUsuario(usuario);

        when(contatoRepository.findById(7L)).thenReturn(Optional.of(contato));

        contatoEmergenciaService.excluir(7L);

        verify(contatoRepository).delete(contato);
    }
}
