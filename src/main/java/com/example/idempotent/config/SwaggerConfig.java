package com.example.idempotent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring Boot Idempotent API")
                        .version("1.0.0")
                        .description("""
                                ## What is Idempotency?

                                An **idempotent** operation produces the same result no matter how many times it is executed.
                                In REST APIs, `GET`, `PUT`, and `DELETE` are naturally idempotent.
                                `POST` is **not** — submitting the same POST request twice can create duplicate resources.

                                ---

                                ## Why Does It Matter?

                                In distributed systems, **network failures are inevitable**. When a client sends a request
                                and doesn't receive a response (timeout, disconnect, etc.), it doesn't know whether:
                                - The request **never reached** the server → safe to retry
                                - The request **was processed** but the response was lost → retrying would create a duplicate!

                                ### Real-world consequences without idempotency:
                                - 💳 **Double charges** — customer is billed twice for one purchase
                                - 📦 **Duplicate orders** — warehouse ships two items instead of one
                                - 📧 **Duplicate emails** — customer receives the same confirmation twice
                                - 💾 **Duplicate records** — database accumulates phantom rows

                                ---

                                ## Industry Standard: Idempotency-Key Header

                                The most widely adopted pattern (used by Stripe, PayPal, AWS, Adyen) is:

                                1. **Client generates** a unique UUID before sending the request
                                2. **Client includes** it as the `Idempotency-Key: <uuid>` header
                                3. **Server stores** the result against that key after first execution
                                4. **On replay**: server returns the cached result without re-executing

                                ### Response Headers:
                                | Header | Value | Meaning |
                                |--------|-------|---------|
                                | `X-Idempotent-Replay` | `true` | This is a cached response, not a fresh execution |

                                ---

                                ## This Demo

                                - **POST /api/v1/payments** — Idempotent payment creation
                                - **POST /api/v1/orders** — Idempotent order creation
                                - **GET /api/v1/idempotency/{key}** — Inspect idempotency records

                                To test: use the same `Idempotency-Key` UUID across multiple POST calls
                                and observe that only one record is created in the database.
                                """)
                        .contact(new Contact()
                                .name("Idempotency API Demo")
                                .email("demo@example.com"))
                        .license(new License()
                                .name("MIT License")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local Development Server")
                ));
    }
}
