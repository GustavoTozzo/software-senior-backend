package com.medsafe;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Remedios da Farmacia Popular: a proxima retirada e a ultima retirada mais o prazo entre retiradas. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FarmaciaPopularTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private SessaoDeTeste novaSessao() throws Exception {
        return SessaoDeTeste.registrar(mockMvc, objectMapper, "Farmácia Popular");
    }

    private Map<String, Object> corpo(SessaoDeTeste sessao, int quantidade, Map<String, Object> extras) {
        Map<String, Object> corpo = new HashMap<>(Cenarios.corpoMedicamento(
                sessao.usuarioId(), "Losartana", null, quantidade, "08:00"));
        corpo.putAll(extras);
        return corpo;
    }

    private Long criar(SessaoDeTeste sessao, int quantidade, Map<String, Object> extras) throws Exception {
        String resposta = mockMvc.perform(post("/api/medicamentos")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(corpo(sessao, quantidade, extras))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(resposta).get("id").asLong();
    }

    @Test
    void proximaRetiradaEAUltimaMaisOIntervalo() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 30, Map.of(
                "farmaciaPopular", true, "ultimaRetirada", "2026-11-10", "intervaloRetiradaDias", 30));

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.farmaciaPopular", is(true)))
                .andExpect(jsonPath("$.ultimaRetirada", is("2026-11-10")))
                .andExpect(jsonPath("$.intervaloRetiradaDias", is(30)))
                .andExpect(jsonPath("$.proximaRetirada", is("2026-12-10")));
    }

    @Test
    void semFarmaciaPopularNaoHaProximaRetiradaEOIntervaloPadraoE30() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 30, Map.of());

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.farmaciaPopular", is(false)))
                .andExpect(jsonPath("$.ultimaRetirada", nullValue()))
                .andExpect(jsonPath("$.intervaloRetiradaDias", is(30)))
                .andExpect(jsonPath("$.proximaRetirada", nullValue()));
    }

    @Test
    void marcadoSemDataDeRetiradaAindaNaoTemProximaRetirada() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 30, Map.of("farmaciaPopular", true));

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$.farmaciaPopular", is(true)))
                .andExpect(jsonPath("$.proximaRetirada", nullValue()));
    }

    @Test
    void atualizarSemOsCamposDeFarmaciaPopularMantemOsValores() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 5, Map.of(
                "farmaciaPopular", true, "ultimaRetirada", "2026-11-10", "intervaloRetiradaDias", 60));

        // Como na reposicao de estoque do app: PUT com os dados do remedio e uma nova quantidade.
        mockMvc.perform(put("/api/medicamentos/{id}", id)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(corpo(sessao, 35, Map.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtual", is(35)))
                .andExpect(jsonPath("$.farmaciaPopular", is(true)))
                .andExpect(jsonPath("$.ultimaRetirada", is("2026-11-10")))
                .andExpect(jsonPath("$.proximaRetirada", is("2027-01-09")));
    }

    @Test
    void registrarRetiradaAtualizaADataESomaAsUnidadesAoEstoque() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 5, Map.of(
                "farmaciaPopular", true, "ultimaRetirada", "2026-10-10", "intervaloRetiradaDias", 30));

        mockMvc.perform(post("/api/medicamentos/{id}/retirada", id)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("data", "2026-11-12", "unidades", 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtual", is(35)))
                .andExpect(jsonPath("$.ultimaRetirada", is("2026-11-12")))
                .andExpect(jsonPath("$.proximaRetirada", is("2026-12-12")));
    }

    @Test
    void registrarRetiradaSemUnidadesSoMudaAData() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 5, Map.of("farmaciaPopular", true, "ultimaRetirada", "2026-10-10"));

        mockMvc.perform(post("/api/medicamentos/{id}/retirada", id)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("data", "2026-11-12"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtual", is(5)))
                .andExpect(jsonPath("$.proximaRetirada", is("2026-12-12")));
    }

    @Test
    void retiradaDeRemedioForaDaFarmaciaPopularEhRecusada() throws Exception {
        SessaoDeTeste sessao = novaSessao();
        Long id = criar(sessao, 5, Map.of());

        mockMvc.perform(post("/api/medicamentos/{id}/retirada", id)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("data", "2026-11-12"))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void camposInvalidosSaoRecusados() throws Exception {
        SessaoDeTeste sessao = novaSessao();

        mockMvc.perform(post("/api/medicamentos")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(corpo(sessao, 5, Map.of("intervaloRetiradaDias", 0)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.intervaloRetiradaDias").exists());

        Long id = criar(sessao, 5, Map.of("farmaciaPopular", true));
        mockMvc.perform(post("/api/medicamentos/{id}/retirada", id)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("unidades", -1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.data").exists())
                .andExpect(jsonPath("$.fieldErrors.unidades").exists());
    }

    @Test
    void outroUsuarioNaoRegistraRetirada() throws Exception {
        SessaoDeTeste dona = novaSessao();
        SessaoDeTeste intruso = SessaoDeTeste.registrar(mockMvc, objectMapper, "Intruso");
        Long id = criar(dona, 5, Map.of("farmaciaPopular", true, "ultimaRetirada", "2026-11-01"));

        mockMvc.perform(post("/api/medicamentos/{id}/retirada", id)
                        .header("Authorization", intruso.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("data", "2026-11-12", "unidades", 30))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/medicamentos/{id}", id).header("Authorization", dona.bearer()))
                .andExpect(jsonPath("$.quantidadeAtual", is(5)))
                .andExpect(jsonPath("$.ultimaRetirada", is("2026-11-01")));
    }
}
