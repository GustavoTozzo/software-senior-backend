package com.medsafe;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O aviso de reposicao olha quantos dias o estoque dura no ritmo de doses programado, nao so a quantidade. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EstoquePreditivoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private SessaoDeTeste novaSessao() throws Exception {
        return SessaoDeTeste.registrar(mockMvc, objectMapper, "Estoque Preditivo");
    }

    @Test
    void diasRestantesDividemOEstoquePelasDosesDoDia() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Losartana", null, 12, "08:00,14:00,20:00");

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasRestantes", is(4)))
                .andExpect(jsonPath("$.estoqueBaixo", is(true)));
    }

    @Test
    void remedioDeUmaDosePorDiaComMuitoEstoqueNaoGeraAviso() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Sinvastatina", null, 30, "21:00");

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.diasRestantes", is(30)))
                .andExpect(jsonPath("$.estoqueBaixo", is(false)));
    }

    @Test
    void oLimiteDeCincoDiasEInclusivo() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long noLimite = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "No limite", null, 10, "08:00,20:00");
        Long acima = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Acima", null, 12, "08:00,20:00");

        mockMvc.perform(get("/api/medicamentos/{id}", noLimite).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.diasRestantes", is(5)))
                .andExpect(jsonPath("$.estoqueBaixo", is(true)));
        mockMvc.perform(get("/api/medicamentos/{id}", acima).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.diasRestantes", is(6)))
                .andExpect(jsonPath("$.estoqueBaixo", is(false)));
    }

    @Test
    void estoqueZeradoMostraZeroDiasEAviso() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Acabou", null, 0, "08:00");

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.diasRestantes", is(0)))
                .andExpect(jsonPath("$.estoqueBaixo", is(true)));
    }

    @Test
    void tomarUmaDoseReduzOsDiasRestantesEPodeDisparOAviso() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Metformina", null, 12, "08:00,20:00");

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.diasRestantes", is(6)))
                .andExpect(jsonPath("$.estoqueBaixo", is(false)));

        String agenda = mockMvc.perform(get("/api/historico-ingestao/agenda")
                        .param("data", "2026-11-02")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode primeiraDose = objectMapper.readTree(agenda).get(0);

        mockMvc.perform(patch("/api/historico-ingestao/{id}/status", primeiraDose.get("id").asLong())
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("status", "TOMADO"))))
                .andExpect(status().isOk());

        // 11 unidades a 2 doses por dia: cobre 5 dias, entrando na faixa de aviso.
        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.quantidadeAtual", is(11)))
                .andExpect(jsonPath("$.diasRestantes", is(5)))
                .andExpect(jsonPath("$.estoqueBaixo", is(true)));
    }
}
