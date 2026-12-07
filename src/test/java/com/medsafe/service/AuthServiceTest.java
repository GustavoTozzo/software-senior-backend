package com.medsafe.service;

import com.medsafe.dto.AuthResponse;
import com.medsafe.dto.LoginRequest;
import com.medsafe.dto.RegistroRequest;
import com.medsafe.exception.BusinessException;
import com.medsafe.exception.CredenciaisInvalidasException;
import com.medsafe.model.TipoPerfil;
import com.medsafe.model.Usuario;
import com.medsafe.repository.UsuarioRepository;
import com.medsafe.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitarios de AuthService com Mockito. O construtor real e usado (em vez de @InjectMocks)
 * porque ele monta o hash ficticio usado para nao revelar, pelo tempo de resposta, quais telefones
 * tem conta - esse e exatamente o comportamento que os testes de login abaixo verificam.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenService tokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode("senha-ficticia")).thenReturn("hash-ficticio");
        authService = new AuthService(usuarioRepository, passwordEncoder, tokenService);
    }

    @Test
    void registrar_devePermitirQuandoOTelefoneEstaLivre() {
        RegistroRequest request = new RegistroRequest(
                "Nova Usuaria", "(44) 91234-5678", 65, TipoPerfil.IDOSO, "senha123");

        when(usuarioRepository.existsByTelefone("44912345678")).thenReturn(false);
        when(passwordEncoder.encode("senha123")).thenReturn("hash-da-senha");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacao -> {
            Usuario salvo = invocacao.getArgument(0);
            salvo.setId(1L);
            return salvo;
        });
        when(tokenService.gerar(any(Usuario.class))).thenReturn("token-abc");
        when(tokenService.validadeEmSegundos()).thenReturn(604800L);

        AuthResponse resposta = authService.registrar(request);

        assertThat(resposta.token()).isEqualTo("token-abc");
        assertThat(resposta.usuario().nome()).isEqualTo("Nova Usuaria");
        assertThat(resposta.usuario().telefone()).isEqualTo("44912345678");
        verify(usuarioRepository).save(Mockito.argThat(u -> "hash-da-senha".equals(u.getSenhaHash())));
    }

    @Test
    void registrar_deveRecusarTelefoneJaCadastrado() {
        RegistroRequest request = new RegistroRequest(
                "Nova Usuaria", "44912345678", 65, TipoPerfil.IDOSO, "senha123");
        when(usuarioRepository.existsByTelefone("44912345678")).thenReturn(true);

        assertThatThrownBy(() -> authService.registrar(request))
                .isInstanceOf(BusinessException.class);

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void entrar_devePermitirComSenhaCorreta() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Maria");
        usuario.setTelefone("44999009783");
        usuario.setSenhaHash("hash-real");
        LoginRequest request = new LoginRequest("44999009783", "senhaCorreta");

        when(usuarioRepository.findByTelefone("44999009783")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("senhaCorreta", "hash-real")).thenReturn(true);
        when(tokenService.gerar(usuario)).thenReturn("token-xyz");
        when(tokenService.validadeEmSegundos()).thenReturn(604800L);

        AuthResponse resposta = authService.entrar(request);

        assertThat(resposta.token()).isEqualTo("token-xyz");
        assertThat(resposta.usuario().id()).isEqualTo(1L);
    }

    @Test
    void entrar_deveRecusarSenhaIncorreta() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setSenhaHash("hash-real");
        LoginRequest request = new LoginRequest("44999009783", "senhaErrada");

        when(usuarioRepository.findByTelefone("44999009783")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("senhaErrada", "hash-real")).thenReturn(false);

        assertThatThrownBy(() -> authService.entrar(request))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verify(tokenService, never()).gerar(any());
    }

    @Test
    void entrar_deveRecusarTelefoneNaoCadastradoSemRevelarIssoPeloTempoDeResposta() {
        LoginRequest request = new LoginRequest("44900000000", "qualquerSenha");
        when(usuarioRepository.findByTelefone("44900000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.entrar(request))
                .isInstanceOf(CredenciaisInvalidasException.class);

        // Mesmo sem usuario, o encoder e chamado contra o hash ficticio: o tempo de resposta
        // nao deve diferenciar "telefone inexistente" de "senha errada".
        verify(passwordEncoder).matches(eq("qualquerSenha"), eq("hash-ficticio"));
    }

    @Test
    void entrar_deveRecusarQuandoUsuarioAindaNaoTemSenhaDefinida() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setSenhaHash(null);
        LoginRequest request = new LoginRequest("44999009783", "qualquerSenha");

        when(usuarioRepository.findByTelefone("44999009783")).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> authService.entrar(request))
                .isInstanceOf(CredenciaisInvalidasException.class);

        // Usuario sem senha definida tambem cai no hash ficticio, nao em null, pelo mesmo motivo.
        verify(passwordEncoder).matches(eq("qualquerSenha"), eq("hash-ficticio"));
    }
}
