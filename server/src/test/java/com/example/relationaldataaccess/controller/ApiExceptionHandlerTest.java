package com.example.relationaldataaccess.controller;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void returnsServiceUnavailableWhenDatabaseConnectionFails() {
        ResponseEntity<Map<String, Object>> response = handler.handleDatabaseConnectionFailure(
                new CannotGetJdbcConnectionException("Connection refused")
        );
        Map<String, Object> body = assertBody(response);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Database unavailable", body.get("error"));
        assertEquals("The application could not connect to the database. Verify RDS hostname, port, and security group connectivity.", body.get("message"));
    }

    @Test
    void returnsInternalServerErrorForOtherDataAccessFailures() {
        ResponseEntity<Map<String, Object>> response = handler.handleDataAccessFailure(
                new DataAccessResourceFailureException("Query failed")
        );
        Map<String, Object> body = assertBody(response);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Database request failed", body.get("error"));
    }

    @Test
    void returnsBadRequestForIllegalArgument() {
        ResponseEntity<Map<String, Object>> response = handler.handleIllegalArgument(
                new IllegalArgumentException("First name cannot be empty")
        );
        Map<String, Object> body = assertBody(response);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid request", body.get("error"));
        assertEquals("First name cannot be empty", body.get("message"));
    }

    private Map<String, Object> assertBody(ResponseEntity<Map<String, Object>> response) {
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        return body;
    }
}
