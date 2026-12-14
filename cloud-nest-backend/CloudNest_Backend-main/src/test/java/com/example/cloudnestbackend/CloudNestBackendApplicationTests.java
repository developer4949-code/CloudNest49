package com.example.cloudnestbackend;

import com.example.cloudnestbackend.controller.HealthController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Lightweight unit test for the public health endpoint.
 * It intentionally avoids starting the full application context, which
 * requires external PostgreSQL and AWS configuration.
 */
class CloudNestBackendApplicationTests {

    @Test
    void healthEndpointReturnsUpMessage() {
        HealthController controller = new HealthController();

        assertEquals("CloudNest Backend is UP 🚀", controller.health());
    }
}
