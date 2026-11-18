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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Farmacias (com a preferida) e contatos de familiares: cada usuario so enxerga e altera os proprios. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FarmaciasEContatosTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private SessaoDeTeste novaSessao(String nome) throws Exception {
        return SessaoDeTeste.registrar(mockMvc, objectMapper, nome);
    }

    private Long criarFarmacia(SessaoDeTeste sessao, String nome, String telefone, Boolean preferida) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("nome", nome);
        corpo.put("telefone", telefone);
        if (preferida != null) {
            corpo.put("preferida", preferida);
        }
        String resposta = mockMvc.perform(post("/api/farmacias")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(corpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(resposta).get("id").asLong();
    }

    private Long criarContato(SessaoDeTeste sessao, String nome, String parentesco, String telefone) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("nome", nome);
        corpo.put("parentesco", parentesco);
        corpo.put("telefone", telefone);
        String resposta = mockMvc.perform(post("/api/contatos-emergencia")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(corpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(resposta).get("id").asLong();
    }

    @Test
    void primeiraFarmaciaNasceComoPreferidaEAsOutrasNao() throws Exception {
        SessaoDeTeste sessao = novaSessao("Dona das Farmácias");
        criarFarmacia(sessao, "Farmácia Popular Centro", "(11) 3333-4444", null);
        criarFarmacia(sessao, "Drogaria do Bairro", "(11) 91234-5678", null);

        mockMvc.perform(get("/api/farmacias").header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome", is("Farmácia Popular Centro")))
                .andExpect(jsonPath("$[0].preferida", is(true)))
                .andExpect(jsonPath("$[1].preferida", is(false)));
    }

    @Test
    void marcarOutraFarmaciaComoPreferidaTiraAMarcaDaAnterior() throws Exception {
        SessaoDeTeste sessao = novaSessao("Troca de Preferida");
        criarFarmacia(sessao, "Alfa", "(11) 3333-4444", null);
        Long beta = criarFarmacia(sessao, "Beta", "(11) 91234-5678", null);

        mockMvc.perform(put("/api/farmacias/{id}", beta)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("nome", "Beta", "telefone", "(11) 91234-5678", "preferida", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferida", is(true)));

        mockMvc.perform(get("/api/farmacias").header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$[0].nome", is("Beta")))
                .andExpect(jsonPath("$[0].preferida", is(true)))
                .andExpect(jsonPath("$[1].nome", is("Alfa")))
                .andExpect(jsonPath("$[1].preferida", is(false)));
    }

    @Test
    void criarJaComoPreferidaSubstituiAAnterior() throws Exception {
        SessaoDeTeste sessao = novaSessao("Nova Preferida");
        criarFarmacia(sessao, "Antiga", "(11) 3333-4444", null);
        criarFarmacia(sessao, "Nova", "(11) 91234-5678", true);

        mockMvc.perform(get("/api/farmacias").header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$[0].nome", is("Nova")))
                .andExpect(jsonPath("$[0].preferida", is(true)))
                .andExpect(jsonPath("$[1].preferida", is(false)));
    }

    @Test
    void excluirAPreferidaPromoveAFarmaciaMaisAntigaQueSobrou() throws Exception {
        SessaoDeTeste sessao = novaSessao("Exclui Preferida");
        Long primeira = criarFarmacia(sessao, "Primeira", "(11) 3333-4444", null);
        criarFarmacia(sessao, "Segunda", "(11) 91234-5678", null);
        criarFarmacia(sessao, "Terceira", "(11) 95555-6666", null);

        mockMvc.perform(delete("/api/farmacias/{id}", primeira).header("Authorization", sessao.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/farmacias").header("Authorization", sessao.bearer()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome", is("Segunda")))
                .andExpect(jsonPath("$[0].preferida", is(true)))
                .andExpect(jsonPath("$[1].preferida", is(false)));
    }

    @Test
    void linkDoWhatsappSoAcrescentaOCodigoDoPaisQuandoFalta() throws Exception {
        SessaoDeTeste sessao = novaSessao("Links");

        // DDD 55 (interior do RS): o "55" inicial e o DDD, nao o codigo do pais.
        mockMvc.perform(post("/api/farmacias")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("nome", "Santa Maria", "telefone", "(55) 99912-3456"))))
                .andExpect(jsonPath("$.whatsappLink", is("https://wa.me/5555999123456")))
                .andExpect(jsonPath("$.telefone", is("55999123456")));

        mockMvc.perform(post("/api/farmacias")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("nome", "Com pais", "telefone", "+55 11 91234-5678"))))
                .andExpect(jsonPath("$.whatsappLink", is("https://wa.me/5511912345678")));

        mockMvc.perform(post("/api/farmacias")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("nome", "Link proprio", "telefone", "(11) 91234-5678",
                                        "whatsappLink", "https://wa.me/5511900000000"))))
                .andExpect(jsonPath("$.whatsappLink", is("https://wa.me/5511900000000")));
    }

    @Test
    void telefoneCurtoDemaisOuVazioEhRecusado() throws Exception {
        SessaoDeTeste sessao = novaSessao("Telefone Ruim");

        mockMvc.perform(post("/api/farmacias")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("nome", "Sem DDD", "telefone", "3333-4444"))))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/contatos-emergencia")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("nome", "Sem DDD", "telefone", "99999"))))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/contatos-emergencia")
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("nome", " ", "telefone", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nome").exists())
                .andExpect(jsonPath("$.fieldErrors.telefone").exists());
    }

    @Test
    void usuarioNaoVeNemAlteraFarmaciasDeOutro() throws Exception {
        SessaoDeTeste dona = novaSessao("Dona da Farmácia");
        SessaoDeTeste intruso = novaSessao("Intruso das Farmácias");
        Long id = criarFarmacia(dona, "Só da Dona", "(11) 3333-4444", null);

        mockMvc.perform(get("/api/farmacias").header("Authorization", intruso.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/farmacias/{id}", id).header("Authorization", intruso.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/farmacias/{id}", id)
                        .header("Authorization", intruso.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("nome", "Trocada", "telefone", "(11) 3333-4444"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/farmacias/{id}", id).header("Authorization", intruso.bearer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/farmacias/{id}", id).header("Authorization", dona.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("Só da Dona")));
    }

    @Test
    void contatosDeFamiliaresTemCrudComTelefoneSoComDigitos() throws Exception {
        SessaoDeTeste sessao = novaSessao("Dona dos Contatos");
        Long maria = criarContato(sessao, " Maria ", " Filha ", "(11) 98765-4321");
        criarContato(sessao, "Ana", null, "11 3333-4444");

        mockMvc.perform(get("/api/contatos-emergencia").header("Authorization", sessao.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome", is("Ana")))
                .andExpect(jsonPath("$[0].parentesco", nullValue()))
                .andExpect(jsonPath("$[1].nome", is("Maria")))
                .andExpect(jsonPath("$[1].parentesco", is("Filha")))
                .andExpect(jsonPath("$[1].telefone", is("11987654321")));

        mockMvc.perform(put("/api/contatos-emergencia/{id}", maria)
                        .header("Authorization", sessao.bearer())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("nome", "Maria Souza", "parentesco", "Neta", "telefone", "(11) 98765-0000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("Maria Souza")))
                .andExpect(jsonPath("$.telefone", is("11987650000")));

        mockMvc.perform(delete("/api/contatos-emergencia/{id}", maria).header("Authorization", sessao.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/contatos-emergencia/{id}", maria).header("Authorization", sessao.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void usuarioNaoVeNemAlteraContatosDeOutro() throws Exception {
        SessaoDeTeste dona = novaSessao("Dona dos Familiares");
        SessaoDeTeste intruso = novaSessao("Intruso dos Familiares");
        Long id = criarContato(dona, "Filha", "Filha", "(11) 98765-4321");

        mockMvc.perform(get("/api/contatos-emergencia").header("Authorization", intruso.bearer()))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/contatos-emergencia/{id}", id).header("Authorization", intruso.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/contatos-emergencia/{id}", id).header("Authorization", intruso.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void farmaciasEContatosExigemLogin() throws Exception {
        mockMvc.perform(get("/api/farmacias")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/contatos-emergencia")).andExpect(status().isUnauthorized());
    }
}
