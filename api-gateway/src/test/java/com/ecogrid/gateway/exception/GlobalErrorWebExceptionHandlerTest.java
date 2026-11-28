package com.ecogrid.gateway.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.web.reactive.error.DefaultErrorAttributes;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalErrorWebExceptionHandlerTest {

    private GlobalErrorWebExceptionHandler handler;

    @BeforeEach
    void setUp() {
        StaticApplicationContext ctx = new StaticApplicationContext();
        ctx.refresh();
        handler = new GlobalErrorWebExceptionHandler(
                new DefaultErrorAttributes(),
                new WebProperties(),
                ctx,
                ServerCodecConfigurer.create());
    }

    private MockServerWebExchange handle(Throwable error) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test").build());
        handler.handle(exchange, error).block();
        return exchange;
    }

    @Test
    void mapsAllGatewayErrorTypesToStructuredJson() {
        var notFound = handle(new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found"));
        assertThat(notFound.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getResponse().getBodyAsString().block()).contains("NOT_FOUND").contains("Route not found");

        var unauthorized = handle(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        assertThat(unauthorized.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unauthorized.getResponse().getBodyAsString().block()).contains("UNAUTHORIZED");

        var forbidden = handle(new ResponseStatusException(HttpStatus.FORBIDDEN, "Denied"));
        assertThat(forbidden.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(forbidden.getResponse().getBodyAsString().block()).contains("FORBIDDEN");

        var badRequest = handle(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid"));
        assertThat(badRequest.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(badRequest.getResponse().getBodyAsString().block()).contains("BAD_REQUEST");

        var lbUnavailable = handle(new NotFoundException("Unable to find instance for MATCHING-SERVICE"));
        assertThat(lbUnavailable.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(lbUnavailable.getResponse().getBodyAsString().block()).contains("SERVICE_UNAVAILABLE");

        var connRefused = handle(new ConnectException("Connection refused"));
        assertThat(connRefused.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(connRefused.getResponse().getBodyAsString().block()).contains("SERVICE_UNAVAILABLE");

        var internalWithNullMsg = handle(new RuntimeException());
        assertThat(internalWithNullMsg.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(internalWithNullMsg.getResponse().getBodyAsString().block()).contains("GATEWAY_ERROR");
    }
}
