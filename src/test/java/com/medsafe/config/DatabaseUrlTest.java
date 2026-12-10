package com.medsafe.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseUrlTest {

    @Test
    void convertePostgresDoRenderNaRedeInternaSemSsl() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades("postgresql://medsafe:abc123@dpg-cxyz-a/medsafe_db");

        assertEquals("jdbc:postgresql://dpg-cxyz-a:5432/medsafe_db", p.get("spring.datasource.url"));
        assertEquals("medsafe", p.get("spring.datasource.username"));
        assertEquals("abc123", p.get("spring.datasource.password"));
    }

    @Test
    void respeitaAPortaInformadaEOEsquemaPostgres() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades("postgres://u:s@localhost:6543/banco");

        assertEquals("jdbc:postgresql://localhost:6543/banco", p.get("spring.datasource.url"));
    }

    @Test
    void hostExternoComPontoExigeSsl() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades(
                "postgresql://medsafe:abc@dpg-cxyz-a.oregon-postgres.render.com/medsafe_db");

        assertEquals("jdbc:postgresql://dpg-cxyz-a.oregon-postgres.render.com:5432/medsafe_db?sslmode=require",
                p.get("spring.datasource.url"));
    }

    @Test
    void mantemOsParametrosJaPresentesEOSslmodeInformado() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades(
                "postgresql://u:s@host.exemplo.com/banco?sslmode=disable&connectTimeout=5");

        assertEquals("jdbc:postgresql://host.exemplo.com:5432/banco?sslmode=disable&connectTimeout=5",
                p.get("spring.datasource.url"));
    }

    @Test
    void decodificaCaracteresEspeciaisDaSenha() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades("postgresql://usuario:p%40ss%3Aword@host/banco");

        assertEquals("p@ss:word", p.get("spring.datasource.password"));
    }

    @Test
    void urlSemCredenciaisDevolveUsuarioESenhaVazios() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades("postgresql://host/banco");

        assertEquals("", p.get("spring.datasource.username"));
        assertEquals("", p.get("spring.datasource.password"));
    }

    @Test
    void urlJdbcPassaDireto() {
        Map<String, Object> p = DatabaseUrl.paraPropriedades("jdbc:postgresql://localhost:5432/medsafe_db");

        assertEquals("jdbc:postgresql://localhost:5432/medsafe_db", p.get("spring.datasource.url"));
        assertEquals(1, p.size());
    }

    @Test
    void recusaEsquemaOuFormatoInvalido() {
        assertThrows(IllegalArgumentException.class, () -> DatabaseUrl.paraPropriedades("mysql://u:s@host/banco"));
        assertThrows(IllegalArgumentException.class, () -> DatabaseUrl.paraPropriedades("postgresql://u:s@host"));
        assertThrows(IllegalArgumentException.class, () -> DatabaseUrl.paraPropriedades("texto qualquer"));
        assertThrows(IllegalArgumentException.class, () -> DatabaseUrl.paraPropriedades(null));
    }
}
