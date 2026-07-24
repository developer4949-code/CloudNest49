package com.example.cloudnestbackend;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;


@SpringBootApplication
public class CloudNestBackendApplication {

    public static void main(String[] args) {
        configureRenderDatabaseUrl();
        SpringApplication.run(CloudNestBackendApplication.class, args);
    }

    private static void configureRenderDatabaseUrl() {
        String databaseUrl = System.getenv("DATABASE_URL");

        if (hasText(databaseUrl)) {
            applyDatabaseUrl(databaseUrl);
            return;
        }

        String springDatasourceUrl = System.getenv("SPRING_DATASOURCE_URL");
        if (hasText(springDatasourceUrl)) {
            if (springDatasourceUrl.startsWith("postgres://") || springDatasourceUrl.startsWith("postgresql://")) {
                applyDatabaseUrl(springDatasourceUrl);
            }
        }
    }

    private static void applyDatabaseUrl(String databaseUrl) {
        if (databaseUrl.startsWith("jdbc:postgresql://")) {
            System.setProperty("spring.datasource.url", databaseUrl);
            return;
        }

        URI uri = URI.create(databaseUrl);
        String[] userInfo = uri.getUserInfo() == null ? new String[0] : uri.getUserInfo().split(":", 2);
        String databaseName = uri.getPath() == null ? "" : uri.getPath();
        String query = uri.getQuery();
        String jdbcUrl = "jdbc:postgresql://" + uri.getHost() + ":" + resolvePort(uri) + databaseName
                + (hasText(query) ? "?" + query : "");

        System.setProperty("spring.datasource.url", jdbcUrl);
        if (userInfo.length > 0) {
            System.setProperty("spring.datasource.username", decode(userInfo[0]));
        }
        if (userInfo.length > 1) {
            System.setProperty("spring.datasource.password", decode(userInfo[1]));
        }
    }

    private static int resolvePort(URI uri) {
        return uri.getPort() == -1 ? 5432 : uri.getPort();
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

}
