package com.example.relationaldataaccess.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueResponse;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SecretsManagerService {

    private static final Logger log = LoggerFactory.getLogger(SecretsManagerService.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${aws.secretsmanager.region:eu-north-1}")
    private String awsRegion;

    // Simple in-memory cache with no TTL by default; can be extended to include timestamps
    private final Map<String, CachedSecret> cache = new ConcurrentHashMap<>();

    public Optional<String> getSecretString(String secretName) {
        if (secretName == null || secretName.isBlank()) {
            return Optional.empty();
        }

        // Return cached value if present (no TTL implemented here)
        CachedSecret cached = cache.get(secretName);
        if (cached != null) {
            log.debug("Returning cached secret for {} (cached at {})", secretName, cached.fetchedAt);
            return Optional.of(cached.value);
        }

        Region region = Region.of(awsRegion);
        try (SecretsManagerClient client = SecretsManagerClient.builder()
                .region(region)
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build()) {

            GetSecretValueRequest req = GetSecretValueRequest.builder()
                    .secretId(secretName)
                    .build();

            GetSecretValueResponse resp = client.getSecretValue(req);

            String secret;
            if (resp.secretString() != null) {
                secret = resp.secretString();
            } else if (resp.secretBinary() != null) {
                secret = new String(resp.secretBinary().asByteArray(), StandardCharsets.UTF_8);
            } else {
                return Optional.empty();
            }

            cache.put(secretName, new CachedSecret(secret, Instant.now()));
            return Optional.of(secret);
        } catch (Exception e) {
            log.warn("Unable to read secret {} from AWS Secrets Manager: {}", secretName, e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<DbCredentials> parseDbCredentials(String secretString) {
        if (secretString == null || secretString.isBlank()) return Optional.empty();
        try {
            JsonNode node = mapper.readTree(secretString);
            // common structure: {"username": "...", "password":"...", "host":"...", "port":5432, "dbname":"..."}
            String username = node.has("username") ? node.get("username").asText() : null;
            String password = node.has("password") ? node.get("password").asText() : null;
            String host = node.has("host") ? node.get("host").asText() : null;
            String port = node.has("port") ? node.get("port").asText() : null;
            // support db name under several keys: dbname, database, dbClusterIdentifier
            String dbname = null;
            if (node.has("dbname")) dbname = node.get("dbname").asText();
            else if (node.has("database")) dbname = node.get("database").asText();
            else if (node.has("dbClusterIdentifier")) dbname = node.get("dbClusterIdentifier").asText();
            // If dbClusterIdentifier exists but host or dbname are missing, use it as a sensible default
            String dbClusterIdentifier = node.has("dbClusterIdentifier") ? node.get("dbClusterIdentifier").asText() : null;
            if (dbname == null && dbClusterIdentifier != null) {
                dbname = dbClusterIdentifier;
            }
            if (host == null && dbClusterIdentifier != null) {
                // In some setups the cluster identifier can be used as a host alias or will be resolved via DNS/hosts in dev.
                host = dbClusterIdentifier;
            }
            String jdbcUrl = node.has("jdbcUrl") ? node.get("jdbcUrl").asText() : null;
            String engine = node.has("engine") ? node.get("engine").asText() : null;

            if (jdbcUrl == null && host != null && dbname != null) {
                // choose driver prefix based on engine, default to postgresql
                String prefix = "jdbc:postgresql://";
                if (engine != null && engine.toLowerCase().contains("mysql")) {
                    prefix = "jdbc:mysql://";
                } else if (engine != null && engine.toLowerCase().contains("postgres")) {
                    prefix = "jdbc:postgresql://";
                }
                jdbcUrl = String.format("%s%s:%s/%s", prefix, host, (port == null ? "5432" : port), dbname);
            }

            DbCredentials c = new DbCredentials(username, password, jdbcUrl);
            return Optional.of(c);
        } catch (Exception e) {
            log.debug("Secret is not JSON or cannot be parsed as DB credentials: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static final class CachedSecret {
        final String value;
        final Instant fetchedAt;

        CachedSecret(String value, Instant fetchedAt) {
            this.value = value;
            this.fetchedAt = fetchedAt;
        }
    }

    public static final class DbCredentials {
        private final String username;
        private final String password;
        private final String jdbcUrl;

        public DbCredentials(String username, String password, String jdbcUrl) {
            this.username = username;
            this.password = password;
            this.jdbcUrl = jdbcUrl;
        }

        public String getUsername() {
            return username;
        }

        public String getPassword() {
            return password;
        }

        public String getJdbcUrl() {
            return jdbcUrl;
        }
    }
}
