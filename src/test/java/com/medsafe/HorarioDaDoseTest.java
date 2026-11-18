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
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O horario em que a dose foi tomada vem do relogio do aparelho: o servidor pode estar em outro fuso
 * (o Render usa UTC) e mostraria "Tomado as 11:00" para uma dose tomada as 08:00 no Brasil.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HorarioDaDoseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long primeiraDose(SessaoDeTeste sessao) throws Exception {
        Cenarios.criarMedicamento(mockMvc, objectMapper, sessao, "Losartana", null, 30, "08:00");
        String agenda = mockMvc.perform(get("/api/historico-ingestao/agenda")
                        .param("data", "2026-11-18")
                        .header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(agenda).get(0).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions marcar(
            SessaoDeTeste sessao, Long doseId, String novoStatus, String realizadaEm) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("status", novoStatus);
        if (realizadaEm != null) {
            corpo.put("realizadaEm", realizadaEm);
        }
        return mockMvc.perform(patch("/api/historico-ingestao/{id}/status", doseId)
                .header("Authorization", sessao.bearer())
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(corpo)));
    }

    @Test
    void guardaOHorarioDoAparelhoSemConverterParaOFusoDoServidor() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Fuso do Aparelho");
        Long dose = primeiraDose(sessao);

        marcar(sessao, dose, "TOMADO", "2026-11-18T08:05:00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("TOMADO")))
                .andExpect(jsonPath("$.dataHoraRealizada", is("2026-11-18T08:05:00")));
    }

    @Test
    void semHorarioUsaOServidorComoAntes() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Sem Horario");
        Long dose = primeiraDose(sessao);

        marcar(sessao, dose, "PULADO", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PULADO")))
                .andExpect(jsonPath("$.dataHoraRealizada", notNullValue()));
    }

    @Test
    void voltarParaPendenteLimpaOHorario() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Volta Pendente");
        Long dose = primeiraDose(sessao);
        marcar(sessao, dose, "TOMADO", "2026-11-18T08:05:00").andExpect(status().isOk());

        marcar(sessao, dose, "PENDENTE", "2026-11-18T09:00:00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataHoraRealizada", nullValue()));
    }

    @Test
    void recusaHorarioAbsurdoNoFuturo() throws Exception {
        SessaoDeTeste sessao = SessaoDeTeste.registrar(mockMvc, objectMapper, "Horario Absurdo");
        Long dose = primeiraDose(sessao);

        marcar(sessao, dose, "TOMADO", "2099-01-01T00:00:00").andExpect(status().isUnprocessableEntity());
    }
}
