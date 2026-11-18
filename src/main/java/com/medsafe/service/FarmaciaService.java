package com.medsafe.service;

import com.medsafe.dto.FarmaciaRequest;
import com.medsafe.dto.FarmaciaResponse;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.Farmacia;
import com.medsafe.model.Usuario;
import com.medsafe.repository.FarmaciaRepository;
import com.medsafe.security.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Farmacias do usuario logado. Uma delas pode ser a preferida: e para ela que o pedido de reposicao e enviado. */
@Service
@RequiredArgsConstructor
@Transactional
public class FarmaciaService {

    private final FarmaciaRepository farmaciaRepository;
    private final UsuarioService usuarioService;
    private final UsuarioLogado usuarioLogado;

    public FarmaciaResponse criar(FarmaciaRequest request) {
        Usuario usuario = usuarioService.buscarEntidade(usuarioLogado.id());
        boolean primeira = !farmaciaRepository.existsByUsuarioId(usuario.getId());

        Farmacia farmacia = new Farmacia();
        farmacia.setUsuario(usuario);
        aplicarRequest(farmacia, request);
        farmacia = farmaciaRepository.save(farmacia);

        if (primeira || Boolean.TRUE.equals(request.preferida())) {
            tornarPreferida(farmacia);
        }
        return FarmaciaResponse.from(farmacia);
    }

    @Transactional(readOnly = true)
    public List<FarmaciaResponse> listar() {
        return farmaciaRepository.findByUsuarioIdOrderByPreferidaDescNomeAsc(usuarioLogado.id()).stream()
                .map(FarmaciaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public FarmaciaResponse buscarPorId(Long id) {
        return FarmaciaResponse.from(buscarEntidadeDoUsuario(id));
    }

    /** "preferida" ausente no corpo mantem como esta; true marca esta farmacia; false tira a marca. */
    public FarmaciaResponse atualizar(Long id, FarmaciaRequest request) {
        Farmacia farmacia = buscarEntidadeDoUsuario(id);
        aplicarRequest(farmacia, request);

        if (Boolean.TRUE.equals(request.preferida())) {
            tornarPreferida(farmacia);
        } else if (Boolean.FALSE.equals(request.preferida())) {
            farmacia.setPreferida(false);
        }
        return FarmaciaResponse.from(farmaciaRepository.save(farmacia));
    }

    /** Se a preferida for excluida e sobrar alguma farmacia, a mais antiga assume o lugar. */
    public void excluir(Long id) {
        Farmacia farmacia = buscarEntidadeDoUsuario(id);
        Long usuarioId = farmacia.getUsuario().getId();
        boolean eraPreferida = farmacia.isPreferida();

        farmaciaRepository.delete(farmacia);
        // Deixa explicito que a exclusao chega ao banco antes da promocao, sem depender do flush
        // automatico que a consulta seguinte dispararia.
        farmaciaRepository.flush();

        if (eraPreferida) {
            farmaciaRepository.findFirstByUsuarioIdOrderByIdAsc(usuarioId)
                    .ifPresent(proxima -> proxima.setPreferida(true));
        }
    }

    private void tornarPreferida(Farmacia farmacia) {
        farmaciaRepository.desmarcarPreferidas(farmacia.getUsuario().getId(), farmacia.getId());
        farmacia.setPreferida(true);
    }

    private Farmacia buscarEntidadeDoUsuario(Long id) {
        Farmacia farmacia = farmaciaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Farmacia", id));
        usuarioLogado.exigirMesmoUsuario(farmacia.getUsuario().getId());
        return farmacia;
    }

    private void aplicarRequest(Farmacia farmacia, FarmaciaRequest request) {
        String telefone = Telefone.normalizar(request.telefone());
        farmacia.setNome(request.nome().trim());
        farmacia.setTelefone(telefone);
        String link = request.whatsappLink();
        farmacia.setWhatsappLink((link == null || link.isBlank()) ? gerarLinkWhatsapp(telefone) : link.trim());
    }

    /** Gera um link wa.me a partir do telefone (so digitos) quando a farmácia não informa um link próprio. */
    private String gerarLinkWhatsapp(String telefone) {
        // Numero com DDD tem 10 ou 11 digitos; so com 12 ou mais o "55" inicial pode ser o codigo do pais
        // (e nao o DDD 55, do interior do Rio Grande do Sul).
        boolean jaTemCodigoPais = telefone.length() >= 12 && telefone.startsWith("55");
        return "https://wa.me/" + (jaTemCodigoPais ? telefone : "55" + telefone);
    }
}
