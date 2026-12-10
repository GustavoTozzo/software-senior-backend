package com.medsafe;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Como no Render: o banco chega so pela DATABASE_URL (postgres://usuario:senha@host:porta/banco), sem DB_HOST,
 * DB_USERNAME etc. A aplicacao precisa converter para JDBC, rodar o Flyway e validar o schema.
 * A variavel e definida como propriedade do sistema (o conversor roda antes do contexto de teste existir) e
 * removida no fim, para nao vazar para os outros testes.
 */
@SpringBootTest(properties = {"spring.profiles.active=prod", "JWT_SECRET=segredo-de-teste-do-perfil-de-producao-0123456789"})
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class PerfilProducaoComDatabaseUrlTest {

    private static final EmbeddedPostgres POSTGRES = iniciarPostgres();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Environment ambiente;

    private static EmbeddedPostgres iniciarPostgres() {
        try {
            EmbeddedPostgres postgres = EmbeddedPostgres.builder().start();
            System.setProperty("DATABASE_URL", "postgresql://postgres:postgres@localhost:" + postgres.getPort() + "/postgres");
            return postgres;
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @AfterAll
    static void limparVariavel() {
        System.clearProperty("DATABASE_URL");
    }

    @Test
    void usaADatabaseUrlComoDatasource() {
        assertEquals("jdbc:postgresql://localhost:" + POSTGRES.getPort() + "/postgres",
                ambiente.getProperty("spring.datasource.url"));
        assertEquals("postgres", ambiente.getProperty("spring.datasource.username"));
    }

    @Test
    void apiSobeContraOBancoDaUrlEProtegeOsEnderecos() throws Exception {
        mockMvc.perform(get("/api/medicamentos")).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "nome", "Render", "telefone", "11966665555", "idade", 70, "senha", "senha123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").exists());
    }
}
