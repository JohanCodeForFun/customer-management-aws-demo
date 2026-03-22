package com.example.relationaldataaccess.config;

import com.example.relationaldataaccess.service.SecretsManagerService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataSourceConfigTest {

    @Test
    void fallsBackToLocalDefaultsWhenRdsPlaceholdersAreMissing() throws Exception {
        DataSourceConfig config = new DataSourceConfig();
        MockEnvironment env = new MockEnvironment()
                .withProperty("aws.secretsmanager.secret-name", "")
                .withProperty("spring.datasource.driver-class-name", "org.postgresql.Driver");

        setField(config, "env", env);
        setField(config, "secretsManagerService", new SecretsManagerService());

        DataSourceConfig.ResolvedDataSourceProperties props = assertDoesNotThrow(() -> invokeResolveDataSourceProperties(config));

        assertEquals("jdbc:postgresql://localhost:5432/customerdb", propsUrl(props));
        assertEquals("johanhellberg", propsUsername(props));
        assertEquals("", propsPassword(props));
    }

    @Test
    void buildsJdbcUrlFromRdsEnvironmentVariables() throws Exception {
        DataSourceConfig config = new DataSourceConfig();
        MockEnvironment env = new MockEnvironment()
                .withProperty("aws.secretsmanager.secret-name", "")
                .withProperty("spring.datasource.driver-class-name", "org.h2.Driver")
                .withProperty("RDS_HOSTNAME", "db.example.internal")
                .withProperty("RDS_PORT", "5432")
                .withProperty("RDS_DB_NAME", "customerdb")
                .withProperty("RDS_USERNAME", "dbuser")
                .withProperty("RDS_PASSWORD", "dbpass");

        setField(config, "env", env);
        setField(config, "secretsManagerService", new SecretsManagerService());

        DataSourceConfig.ResolvedDataSourceProperties props = invokeResolveDataSourceProperties(config);

        assertEquals("jdbc:postgresql://db.example.internal:5432/customerdb", propsUrl(props));
        assertEquals("dbuser", propsUsername(props));
        assertEquals("dbpass", propsPassword(props));
    }

    @Test
    void secretCredentialsOverrideEnvironmentValues() throws Exception {
        DataSourceConfig config = new DataSourceConfig();
        MockEnvironment env = new MockEnvironment()
                .withProperty("aws.secretsmanager.secret-name", "db-secret")
                .withProperty("spring.datasource.driver-class-name", "org.h2.Driver")
                .withProperty("RDS_HOSTNAME", "db.example.internal")
                .withProperty("RDS_PORT", "5432")
                .withProperty("RDS_DB_NAME", "customerdb")
                .withProperty("RDS_USERNAME", "dbuser")
                .withProperty("RDS_PASSWORD", "dbpass");

        SecretsManagerService secrets = new SecretsManagerService() {
            @Override
            public java.util.Optional<String> getSecretString(String secretName) {
                return java.util.Optional.of("{\"username\":\"secret-user\",\"password\":\"secret-pass\",\"jdbcUrl\":\"jdbc:h2:mem:secretdb\"}");
            }
        };

        setField(config, "env", env);
        setField(config, "secretsManagerService", secrets);

        DataSource dataSource = config.dataSource();

        try (Connection connection = dataSource.getConnection()) {
            assertTrue(connection.getMetaData().getURL().contains("jdbc:h2:mem:secretdb"));
        }
    }

    private static DataSourceConfig.ResolvedDataSourceProperties invokeResolveDataSourceProperties(DataSourceConfig config) throws Exception {
        var method = DataSourceConfig.class.getDeclaredMethod("resolveDataSourceProperties");
        method.setAccessible(true);
        return (DataSourceConfig.ResolvedDataSourceProperties) method.invoke(config);
    }

    private static String propsUrl(DataSourceConfig.ResolvedDataSourceProperties props) throws Exception {
        return readField(props, "url");
    }

    private static String propsUsername(DataSourceConfig.ResolvedDataSourceProperties props) throws Exception {
        return readField(props, "username");
    }

    private static String propsPassword(DataSourceConfig.ResolvedDataSourceProperties props) throws Exception {
        return readField(props, "password");
    }

    @SuppressWarnings("unchecked")
    private static <T> T readField(Object target, String fieldName) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return (T) field.get(target);
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
