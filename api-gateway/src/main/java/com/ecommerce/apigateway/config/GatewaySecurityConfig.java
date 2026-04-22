package com.ecommerce.apigateway.config;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.SecretKey;

import com.ecommerce.common.dto.ApiResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
class GatewaySecurityConfig {
    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange.anyExchange().permitAll())
                .build();
    }

    @Bean
    RouteLocator routeLocator(RouteLocatorBuilder builder,
                              @Value("${services.product-service-url}") String productServiceUrl,
                              @Value("${services.order-service-url}") String orderServiceUrl) {
        return builder.routes()
                .route("product-service", route -> route.path("/api/products/**").uri(productServiceUrl))
                .route("order-service", route -> route.path("/api/orders/**").uri(orderServiceUrl))
                .build();
    }
}

record RegisterRequest(String email, String password, String role) {
}

record LoginRequest(String email, String password) {
}

record AuthResponse(String token, UUID userId, String role) {
}

record RegisteredUser(UUID userId, String email, String password, String role) {
}

@Service
class AuthService {
    private final Map<String, RegisteredUser> users = new ConcurrentHashMap<>();
    private final SecretKey key;

    AuthService(@Value("${security.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    RegisteredUser register(RegisterRequest request) {
        var user = new RegisteredUser(UUID.randomUUID(), request.email(), request.password(), request.role());
        users.put(request.email(), user);
        return user;
    }

    AuthResponse login(LoginRequest request) {
        var user = users.computeIfAbsent(request.email(),
                ignored -> new RegisteredUser(UUID.randomUUID(), request.email(), request.password(), "CUSTOMER"));
        var now = new Date();
        var token = Jwts.builder()
                .subject(user.email())
                .claim("userId", user.userId().toString())
                .claim("role", user.role())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 86_400_000))
                .signWith(key)
                .compact();
        return new AuthResponse(token, user.userId(), user.role());
    }

    Claims parseToken(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    ApiResponse<RegisteredUser> register(@RequestBody RegisterRequest request) {
        return ApiResponse.success("User registered", authService.register(request));
    }

    @PostMapping("/login")
    ApiResponse<AuthResponse> login(@RequestBody LoginRequest request) {
        return ApiResponse.success("Login successful", authService.login(request));
    }
}

@Component
class JwtRelayFilter implements GlobalFilter, Ordered {
    private static final String USER_ID = "X-User-Id";
    private static final String USER_ROLE = "X-User-Role";
    private final AuthService authService;

    JwtRelayFilter(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public Mono<Void> filter(org.springframework.web.server.ServerWebExchange exchange, GatewayFilterChain chain) {
        var request = exchange.getRequest();
        if (request.getPath().value().startsWith("/api/auth")) {
            return chain.filter(exchange);
        }
        if (HttpMethod.GET.equals(request.getMethod()) && request.getPath().value().startsWith("/api/products")) {
            return chain.filter(exchange);
        }

        var header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return unauthorized(exchange.getResponse(), "Missing bearer token");
        }

        try {
            var claims = authService.parseToken(header.substring(7));
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header(USER_ID, claims.get("userId", String.class))
                    .header(USER_ROLE, claims.get("role", String.class))
                    .build();
            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        } catch (Exception exception) {
            return unauthorized(exchange.getResponse(), "Invalid token");
        }
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        var body = "{\"success\":false,\"message\":\"" + message + "\",\"data\":null}";
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
