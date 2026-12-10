package com.medsafe.service;

import com.medsafe.dto.CalendarioDoMedicamentoResponse;
import com.medsafe.dto.MedicamentoRequest;
import com.medsafe.dto.MedicamentoResponse;
import com.medsafe.dto.RetiradaRequest;
import com.medsafe.exception.BusinessException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.model.Medicamento;
import com.medsafe.model.Usuario;
import com.medsafe.repository.HistoricoIngestaoRepository;
import com.medsafe.repository.MedicamentoRepository;
import com.medsafe.security.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class MedicamentoService {

    private final MedicamentoRepository medicamentoRepository;
    private final HistoricoIngestaoRepository historicoRepository;
    private final UsuarioService usuarioService;
    private final UsuarioLogado usuarioLogado;

    public MedicamentoResponse criar(MedicamentoRequest request) {
        usuarioLogado.exigirMesmoUsuario(request.usuarioId());
        Usuario usuario = usuarioService.buscarEntidade(request.usuarioId());
        validarCodigoBarrasUnico(usuario.getId(), request.codigoBarras(), null);

        Medicamento medicamento = new Medicamento();
        medicamento.setUsuario(usuario);
        aplicarRequest(medicamento, request);
        return MedicamentoResponse.from(medicamentoRepository.save(medicamento));
    }

    /** Medicamentos do usuario logado; se usuarioId for informado, precisa ser o proprio usuario. */
    @Transactional(readOnly = true)
    public List<MedicamentoResponse> listar(Long usuarioId) {
        if (usuarioId != null) {
            usuarioLogado.exigirMesmoUsuario(usuarioId);
        }
        return medicamentoRepository.findByUsuarioId(usuarioLogado.id()).stream()
                .map(MedicamentoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MedicamentoResponse buscarPorId(Long id) {
        return MedicamentoResponse.from(buscarEntidadeDoUsuario(id));
    }

    public MedicamentoResponse atualizar(Long id, MedicamentoRequest request) {
        usuarioLogado.exigirMesmoUsuario(request.usuarioId());
        Medicamento medicamento = buscarEntidadeDoUsuario(id);
        validarCodigoBarrasUnico(medicamento.getUsuario().getId(), request.codigoBarras(), id);

        aplicarRequest(medicamento, request);
        return MedicamentoResponse.from(medicamentoRepository.save(medicamento));
    }

    /**
     * Calendario do historico de um medicamento do usuario logado: a situacao de cada dia do mes (AAAA-MM) ate hoje.
     * "agora" e a data e hora do aparelho, porque o dia de quem usa o app nem sempre e o do servidor (fusos diferentes).
     */
    @Transactional(readOnly = true)
    public CalendarioDoMedicamentoResponse calendario(Long id, String mes, LocalDateTime agora) {
        Medicamento medicamento = buscarEntidadeDoUsuario(id);
        YearMonth anoMes;
        try {
            anoMes = YearMonth.parse(mes);
        } catch (DateTimeParseException e) {
            throw new BusinessException("Mês inválido: use o formato AAAA-MM, por exemplo 2026-12");
        }
        var registros = historicoRepository.findByMedicamentoIdOrderByDataHoraProgramadaDesc(id);
        return new CalendarioDoMedicamentoResponse(anoMes.toString(), CalendarioDeDoses.calcular(medicamento, registros, anoMes, agora));
    }

    public void excluir(Long id) {
        medicamentoRepository.delete(buscarEntidadeDoUsuario(id));
    }

    /**
     * Registra uma retirada na Farmacia Popular: a data passa a ser a ultima retirada (e a proxima
     * liberacao e recalculada) e, se informadas, as unidades recebidas entram no estoque.
     */
    public MedicamentoResponse registrarRetirada(Long id, RetiradaRequest request) {
        Medicamento medicamento = buscarEntidadeDoUsuario(id);
        if (!medicamento.isFarmaciaPopular()) {
            throw new BusinessException("Este medicamento não está marcado como retirado na Farmácia Popular");
        }
        medicamento.setUltimaRetirada(request.data());
        if (request.unidades() != null) {
            medicamento.setQuantidadeAtual(medicamento.getQuantidadeAtual() + request.unidades());
        }
        return MedicamentoResponse.from(medicamentoRepository.save(medicamento));
    }

    /** Reduz o estoque em 1 unidade quando uma dose e registrada como tomada. Nunca deixa o estoque negativo. */
    void registrarConsumo(Medicamento medicamento) {
        int restante = Math.max(0, medicamento.getQuantidadeAtual() - 1);
        medicamento.setQuantidadeAtual(restante);
        medicamentoRepository.save(medicamento);
    }

    List<Medicamento> entidadesDoUsuarioLogado() {
        return medicamentoRepository.findByUsuarioId(usuarioLogado.id());
    }

    /** Busca o medicamento garantindo que ele pertence ao usuario logado. */
    Medicamento buscarEntidadeDoUsuario(Long id) {
        Medicamento medicamento = medicamentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medicamento", id));
        usuarioLogado.exigirMesmoUsuario(medicamento.getUsuario().getId());
        return medicamento;
    }

    private void validarCodigoBarrasUnico(Long usuarioId, String codigoBarras, Long idAtual) {
        if (codigoBarras == null || codigoBarras.isBlank()) {
            return;
        }
        medicamentoRepository.findByUsuarioIdAndCodigoBarras(usuarioId, codigoBarras).ifPresent(existente -> {
            if (!existente.getId().equals(idAtual)) {
                throw new BusinessException("Você já cadastrou um medicamento com o código de barras " + codigoBarras);
            }
        });
    }

    private void aplicarRequest(Medicamento medicamento, MedicamentoRequest request) {
        medicamento.setNomeComercial(request.nomeComercial().trim());
        medicamento.setCodigoBarras(request.codigoBarras() == null || request.codigoBarras().isBlank()
                ? null : request.codigoBarras().trim());
        medicamento.setQuantidadeAtual(request.quantidadeAtual());
        medicamento.setDoseFrequencia(request.doseFrequencia());
        medicamento.setHorariosProgramados(request.horariosProgramados());
        if (request.farmaciaPopular() != null) {
            medicamento.setFarmaciaPopular(request.farmaciaPopular());
        }
        if (request.ultimaRetirada() != null) {
            medicamento.setUltimaRetirada(request.ultimaRetirada());
        }
        if (request.intervaloRetiradaDias() != null) {
            medicamento.setIntervaloRetiradaDias(request.intervaloRetiradaDias());
        }
    }
}
