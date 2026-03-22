package com.example.relationaldataaccess.config;

import com.example.relationaldataaccess.service.SecretsManagerService;
import com.example.relationaldataaccess.service.SecretsManagerService.DbCredentials;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.util.Optional;

@Configuration
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);
    private static final String DEFAULT_LOCAL_URL = "jdbc:postgresql://localhost:5432/customerdb";
    private static final String DEFAULT_LOCAL_USERNAME = "johanhellberg";
    private static final String DEFAULT_DRIVER = "org.postgresql.Driver";

    @Autowired
    private Environment env;

    @Autowired
    private SecretsManagerService secretsManagerService;

    @Bean
    @Primary
    @ConditionalOnMissingBean(DataSource.class)
    public DataSource dataSource() {
        String secretName = env.getProperty("aws.secretsmanager.secret-name", "");
        boolean secretRequired = Boolean.parseBoolean(env.getProperty("aws.secretsmanager.required", "false"));

        ResolvedDataSourceProperties properties = resolveDataSourceProperties();

        if (!secretName.isBlank()) {
            Optional<String> secretOpt = secretsManagerService.getSecretString(secretName);
            if (secretOpt.isPresent()) {
                applySecret(secretName, secretOpt.get(), properties);
            } else if (secretRequired) {
                throw new IllegalStateException("AWS Secrets Manager secret '" + secretName + "' is required but could not be loaded");
            } else {
                log.warn("Secrets Manager secret '{}' not available - falling back to configured datasource properties", secretName);
            }
        } else if (secretRequired) {
            throw new IllegalStateException("AWS Secrets Manager secret is required but aws.secretsmanager.secret-name is blank");
        }

        DataSourceBuilder<?> builder = DataSourceBuilder.create();
        builder.url(properties.url)
                .username(properties.username)
                .password(properties.password)
                .driverClassName(properties.driverClassName);
        return builder.build();
    }

    private void applySecret(String secretName, String secret, ResolvedDataSourceProperties properties) {
        Optional<DbCredentials> creds = secretsManagerService.parseDbCredentials(secret);
        if (creds.isPresent()) {
            DbCredentials c = creds.get();
            if (c.getJdbcUrl() != null && !c.getJdbcUrl().isBlank()) properties.url = c.getJdbcUrl();
            if (c.getUsername() != null && !c.getUsername().isBlank()) properties.username = c.getUsername();
            if (c.getPassword() != null) properties.password = c.getPassword();
            log.info("Using DB credentials from Secrets Manager secret: {}", secretName);
        } else {
            properties.password = secret;
            log.info("Using DB password from Secrets Manager secret (plain string): {}", secretName);
        }
    }

    private ResolvedDataSourceProperties resolveDataSourceProperties() {
        String driverClassName = firstNonBlank(
                env.getProperty("spring.datasource.driver-class-name"),
                DEFAULT_DRIVER
        );

        String username = firstNonBlank(
                env.getProperty("SPRING_DATASOURCE_USERNAME"),
                env.getProperty("RDS_USERNAME"),
                env.getProperty("DB_USERNAME"),
                DEFAULT_LOCAL_USERNAME
        );

        String password = firstNonNull(
                env.getProperty("SPRING_DATASOURCE_PASSWORD"),
                env.getProperty("RDS_PASSWORD"),
                env.getProperty("DB_PASSWORD"),
                ""
        );

        String url = firstNonBlank(
                env.getProperty("SPRING_DATASOURCE_URL"),
                buildJdbcUrlFromEnvironment(),
                DEFAULT_LOCAL_URL
        );

        return new ResolvedDataSourceProperties(url, username, password, driverClassName);
    }

    private String buildJdbcUrlFromEnvironment() {
        String host = firstNonBlank(env.getProperty("RDS_HOSTNAME"), env.getProperty("DB_HOST"));
        String port = firstNonBlank(env.getProperty("RDS_PORT"), env.getProperty("DB_PORT"), "5432");
        String dbName = firstNonBlank(env.getProperty("RDS_DB_NAME"), env.getProperty("DB_NAME"));

        if (host == null || dbName == null) {
            return null;
        }

        return String.format("jdbc:postgresql://%s:%s/%s", host, port, dbName);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    static final class ResolvedDataSourceProperties {
        private String url;
        private String username;
        private String password;
        private final String driverClassName;

        private ResolvedDataSourceProperties(String url, String username, String password, String driverClassName) {
            this.url = url;
            this.username = username;
            this.password = password;
            this.driverClassName = driverClassName;
        }
    }
}
