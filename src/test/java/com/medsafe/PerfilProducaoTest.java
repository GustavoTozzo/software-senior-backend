package com.medsafe;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sobe a aplicacao com o perfil de producao de verdade (application-prod.properties), recebendo o banco e o
 * segredo do JWT so por variaveis (DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, JWT_SECRET), como no
 * Render. Garante que a configuracao monta a URL do banco, roda o Flyway, valida o schema e protege a API.
 */
@SpringBootTest(properties = "spring.profiles.active=prod")
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class PerfilProducaoTest {

    private static final EmbeddedPostgres POSTGRES = iniciarPostgres();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Environment ambiente;

    private static EmbeddedPostgres iniciarPostgres() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void variaveisDeProducao(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", () -> "localhost");
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getPort()));
        registry.add("DB_NAME", () -> "postgres");
        registry.add("DB_USERNAME", () -> "postgres");
        registry.add("DB_PASSWORD", () -> "postgres");
        registry.add("JWT_SECRET", () -> "segredo-de-teste-do-perfil-de-producao-0123456789");
    }

    @Test
    void usaSoOPerfilDeProducaoEMontaAUrlDoBancoPelasVariaveis() {
        assertEquals(Arrays.asList("prod"), Arrays.asList(ambiente.getActiveProfiles()));
        assertEquals("jdbc:postgresql://localhost:" + POSTGRES.getPort() + "/postgres",
                ambiente.getProperty("spring.datasource.url"));
        assertEquals("false", ambiente.getProperty("spring.jpa.show-sql"));
    }

    @Test
    void apiFuncionaDeFimAFimEMantemOsEnderecosProtegidos() throws Exception {
        mockMvc.perform(get("/api/medicamentos")).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "nome", "Produção", "telefone", "11977776666", "idade", 70, "senha", "senha123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").exists());
    }
}
