package com.medsafe.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Se a variavel DATABASE_URL existir (o Render a entrega pela "connectionString" do banco), usa-a como
 * datasource: URL JDBC, usuario e senha vem dela e prevalecem sobre DB_URL, DB_HOST etc.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = environment.getProperty("DATABASE_URL");
        if (url == null || url.isBlank()) {
            return;
        }
        environment.getPropertySources()
                .addFirst(new MapPropertySource("databaseUrl", DatabaseUrl.paraPropriedades(url)));
    }
}
