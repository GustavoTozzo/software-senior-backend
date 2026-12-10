package com.medsafe;

import com.medsafe.model.HistoricoIngestao;
import com.medsafe.model.Medicamento;
import com.medsafe.model.StatusIngestao;
import com.medsafe.repository.HistoricoIngestaoRepository;
import com.medsafe.repository.MedicamentoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Endpoint do calendario do historico de um medicamento. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CalendarioDoMedicamentoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MedicamentoRepository medicamentoRepository;

    @Autowired
    private HistoricoIngestaoRepository historicoRepository;

    private void registrar(Long medicamentoId, LocalDateTime programada, StatusIngestao status) {
        HistoricoIngestao h = new HistoricoIngestao();
        h.setMedicamento(medicamentoRepository.findById(medicamentoId).orElseThrow());
        h.setDataHoraProgramada(programada);
        h.setStatus(status);
        historicoRepository.save(h);
    }

    private Long remedioCadastradoEm(SessaoDeTeste sessao, LocalDate cadastro) throws Exception {
        Long id = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Losartana 50mg", null, 30, "08:00,20:00");
        Medicamento m = medicamentoRepository.findById(id).orElseThrow();
        m.setCriadoEm(cadastro);
        medicamentoRepository.save(m);
        return id;
    }

    @Test
    void devolveOCalendarioDoMesComVerdeAmareloEVermelho() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Maria");
        Long id = remedioCadastradoEm(sessao, LocalDate.of(2026, 12, 1));
        registrar(id, LocalDateTime.of(2026, 12, 8, 8, 0), StatusIngestao.TOMADO);
        registrar(id, LocalDateTime.of(2026, 12, 8, 20, 0), StatusIngestao.TOMADO);
        registrar(id, LocalDateTime.of(2026, 12, 9, 8, 0), StatusIngestao.TOMADO);
        registrar(id, LocalDateTime.of(2026, 12, 9, 20, 0), StatusIngestao.PENDENTE);

        mockMvc.perform(get("/api/medicamentos/" + id + "/calendario")
                        .param("mes", "2026-12").param("agora", "2026-12-10T15:00:00")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mes", is("2026-12")))
                // dias 2 a 7 sem registro (nao tomados), 8 completo, 9 parcial; o dia 1 e o do cadastro e o 10 e hoje
                .andExpect(jsonPath("$.dias", hasSize(8)))
                .andExpect(jsonPath("$.dias[0].data", is("2026-12-02")))
                .andExpect(jsonPath("$.dias[0].situacao", is("NAO_TOMADO")))
                .andExpect(jsonPath("$.dias[6].data", is("2026-12-08")))
                .andExpect(jsonPath("$.dias[6].situacao", is("COMPLETO")))
                .andExpect(jsonPath("$.dias[7].data", is("2026-12-09")))
                .andExpect(jsonPath("$.dias[7].situacao", is("PARCIAL")))
                .andExpect(jsonPath("$.dias[7].tomadas", is(1)))
                .andExpect(jsonPath("$.dias[7].previstas", is(2)));
    }

    @Test
    void outroUsuarioNaoVeOCalendario() throws Exception {
        SessaoDeTeste dona = SessaoDeTeste.registrar(mockMvc, objectMapper, "Maria");
        SessaoDeTeste outra = SessaoDeTeste.registrar(mockMvc, objectMapper, "Joana");
        Long id = remedioCadastradoEm(dona, LocalDate.of(2026, 12, 1));

        mockMvc.perform(get("/api/medicamentos/" + id + "/calendario")
                        .param("mes", "2026-12").param("agora", "2026-12-10T15:00:00")
                        .header("Authorization", outra.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void mesInvalidoOuParametroAusenteSaoRecusados() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Maria");
        Long id = remedioCadastradoEm(sessao, LocalDate.of(2026, 12, 1));

        mockMvc.perform(get("/api/medicamentos/" + id + "/calendario")
                        .param("mes", "dezembro").param("agora", "2026-12-10T15:00:00")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", is("Mês inválido: use o formato AAAA-MM, por exemplo 2026-12")));
        mockMvc.perform(get("/api/medicamentos/" + id + "/calendario")
                        .param("mes", "2026-12")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void medicamentoInexistenteResponde404EsemLoginResponde401() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Maria");

        mockMvc.perform(get("/api/medicamentos/999999/calendario")
                        .param("mes", "2026-12").param("agora", "2026-12-10T15:00:00")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/medicamentos/1/calendario")
                        .param("mes", "2026-12").param("agora", "2026-12-10T15:00:00"))
                .andExpect(status().isUnauthorized());
    }
}
