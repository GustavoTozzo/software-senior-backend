package com.medsafe.service;

import com.medsafe.dto.ContatoEmergenciaRequest;
import com.medsafe.dto.ContatoEmergenciaResponse;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.ContatoEmergencia;
import com.medsafe.repository.ContatoEmergenciaRepository;
import com.medsafe.security.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Familiares e cuidadores do usuario logado. */
@Service
@RequiredArgsConstructor
@Transactional
public class ContatoEmergenciaService {

    private final ContatoEmergenciaRepository contatoRepository;
    private final UsuarioService usuarioService;
    private final UsuarioLogado usuarioLogado;

    public ContatoEmergenciaResponse criar(ContatoEmergenciaRequest request) {
        ContatoEmergencia contato = new ContatoEmergencia();
        contato.setUsuario(usuarioService.buscarEntidade(usuarioLogado.id()));
        aplicarRequest(contato, request);
        return ContatoEmergenciaResponse.from(contatoRepository.save(contato));
    }

    @Transactional(readOnly = true)
    public List<ContatoEmergenciaResponse> listar() {
        return contatoRepository.findByUsuarioIdOrderByNomeAsc(usuarioLogado.id()).stream()
                .map(ContatoEmergenciaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ContatoEmergenciaResponse buscarPorId(Long id) {
        return ContatoEmergenciaResponse.from(buscarEntidadeDoUsuario(id));
    }

    public ContatoEmergenciaResponse atualizar(Long id, ContatoEmergenciaRequest request) {
        ContatoEmergencia contato = buscarEntidadeDoUsuario(id);
        aplicarRequest(contato, request);
        return ContatoEmergenciaResponse.from(contatoRepository.save(contato));
    }

    public void excluir(Long id) {
        contatoRepository.delete(buscarEntidadeDoUsuario(id));
    }

    private ContatoEmergencia buscarEntidadeDoUsuario(Long id) {
        ContatoEmergencia contato = contatoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contato de emergencia", id));
        usuarioLogado.exigirMesmoUsuario(contato.getUsuario().getId());
        return contato;
    }

    private void aplicarRequest(ContatoEmergencia contato, ContatoEmergenciaRequest request) {
        contato.setNome(request.nome().trim());
        contato.setParentesco(request.parentesco() == null || request.parentesco().isBlank()
                ? null : request.parentesco().trim());
        contato.setTelefone(Telefone.normalizar(request.telefone()));
    }
}
