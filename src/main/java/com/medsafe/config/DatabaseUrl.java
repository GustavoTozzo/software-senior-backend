package com.medsafe.config;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte a URL de conexao no formato das plataformas (postgres://usuario:senha@host:5432/banco, a
 * "connectionString" do Render) para as propriedades de datasource do Spring, que exigem jdbc:postgresql://.
 */
public final class DatabaseUrl {

    private static final int PORTA_PADRAO = 5432;

    private DatabaseUrl() {
    }

    public static Map<String, Object> paraPropriedades(String url) {
        String texto = url == null ? "" : url.trim();
        Map<String, Object> propriedades = new LinkedHashMap<>();

        if (texto.startsWith("jdbc:")) {
            propriedades.put("spring.datasource.url", texto);
            return propriedades;
        }

        URI uri;
        try {
            uri = URI.create(texto);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("DATABASE_URL invalida (esperado postgres://usuario:senha@host:porta/banco)", e);
        }
        String esquema = uri.getScheme();
        if (!"postgres".equals(esquema) && !"postgresql".equals(esquema)) {
            throw new IllegalArgumentException("DATABASE_URL precisa comecar com postgres:// ou postgresql://");
        }
        if (uri.getHost() == null || uri.getPath() == null || uri.getPath().length() <= 1) {
            throw new IllegalArgumentException("DATABASE_URL precisa ter host e nome do banco");
        }

        int porta = uri.getPort() > 0 ? uri.getPort() : PORTA_PADRAO;
        String banco = uri.getPath().substring(1);
        String consulta = uri.getRawQuery();
        // Fora da rede interna da plataforma (host com ponto, como xxx.oregon-postgres.render.com) o SSL e obrigatorio.
        if (uri.getHost().contains(".") && (consulta == null || !consulta.contains("sslmode="))) {
            consulta = (consulta == null || consulta.isBlank() ? "" : consulta + "&") + "sslmode=require";
        }

        propriedades.put("spring.datasource.url",
                "jdbc:postgresql://" + uri.getHost() + ":" + porta + "/" + banco
                        + (consulta == null || consulta.isBlank() ? "" : "?" + consulta));

        String usuario = "";
        String senha = "";
        String credenciais = uri.getUserInfo();
        if (credenciais != null) {
            int separador = credenciais.indexOf(':');
            usuario = separador < 0 ? credenciais : credenciais.substring(0, separador);
            senha = separador < 0 ? "" : credenciais.substring(separador + 1);
        }
        propriedades.put("spring.datasource.username", usuario);
        propriedades.put("spring.datasource.password", senha);
        return propriedades;
    }
}
