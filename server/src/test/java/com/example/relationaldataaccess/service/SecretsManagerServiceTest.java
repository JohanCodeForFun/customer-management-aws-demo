package com.example.relationaldataaccess.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SecretsManagerServiceTest {

    private final SecretsManagerService service = new SecretsManagerService();

    @Test
    void parseDbCredentials_parsesJsonSecretIntoJdbcCredentials() {
        String secret = """
                {
                  "username": "postgres",
                  "password": "secret",
                  "engine": "postgres",
                  "host": "database.example.eu-north-1.rds.amazonaws.com",
                  "port": "5432",
                  "dbname": "customerdb"
                }
                """;

        Optional<SecretsManagerService.DbCredentials> creds = service.parseDbCredentials(secret);

        assertTrue(creds.isPresent());
        assertEquals("postgres", creds.get().getUsername());
        assertEquals("secret", creds.get().getPassword());
        assertEquals("jdbc:postgresql://database.example.eu-north-1.rds.amazonaws.com:5432/customerdb", creds.get().getJdbcUrl());
    }

    @Test
    void parseDbCredentials_supportsDbClusterIdentifierFallback() {
        String secret = """
                {
                  "username": "postgres",
                  "password": "secret",
                  "engine": "postgres",
                  "host": "database.example.eu-north-1.rds.amazonaws.com",
                  "port": "5432",
                  "dbClusterIdentifier": "db-lab9"
                }
                """;

        Optional<SecretsManagerService.DbCredentials> creds = service.parseDbCredentials(secret);

        assertTrue(creds.isPresent());
        assertEquals("jdbc:postgresql://database.example.eu-north-1.rds.amazonaws.com:5432/db-lab9", creds.get().getJdbcUrl());
    }

    @Test
    void parseDbCredentials_returnsEmptyForPlainPasswordSecret() {
        assertTrue(service.parseDbCredentials("just-a-password").isEmpty());
    }
}
