package com.team_monk.backend.config;

import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyUpdateRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryNotificationStateRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryPassRepository;
import com.team_monk.backend.service.NotificationService;
import com.team_monk.backend.service.PassService;
import com.team_monk.backend.service.RiskAssessmentService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityAndRateLimitTest {

    private static AppProperties props(int rateLimitPerMinute, boolean requireExplicitSecret, String secret) {
        return new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of("http://localhost:5173")),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("https://latepass.example.com", secret, requireExplicitSecret),
                new AppProperties.RateLimit(rateLimitPerMinute, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );
    }

    @Test
    void securityHeadersFilterAddsHstsOnHttpsAndCspOnApiRoutes() throws Exception {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/health");
        req.addHeader("X-Forwarded-Proto", "https");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());

        assertThat(res.getHeader("Strict-Transport-Security")).isEqualTo("max-age=31536000; includeSubDomains");
        assertThat(res.getHeader("Content-Security-Policy")).isEqualTo("default-src 'none'; frame-ancestors 'none'");
        assertThat(res.getHeader("X-Permitted-Cross-Domain-Policies")).isEqualTo("none");
        assertThat(res.getHeader("Cache-Control")).isEqualTo("no-store");
    }

    @Test
    void rateLimitFilterProtectsPostJourneysAndSetsRetryAfter() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-12-20T04:00:00Z"), ZoneOffset.UTC);
        RateLimitFilter filter = new RateLimitFilter(
                props(2, false, ""),
                new ObjectMapper(),
                new org.springframework.beans.factory.support.StaticListableBeanFactory().getBeanProvider(Clock.class)
        );

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/journeys");
            req.setRemoteAddr("203.0.113.10");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blocked = new MockHttpServletRequest("POST", "/api/journeys");
        blocked.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blocked, blockedRes, new MockFilterChain());

        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isEqualTo("60");
        assertThat(blockedRes.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
        assertThat(clock.instant()).isNotNull();
    }

    @Test
    void passServiceRejectsWeakSigningSecretWhenExplicitSecretRequired() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-20T04:00:00Z"), ZoneOffset.UTC);
        AppProperties weakProps = props(60, true, "too-short-secret");
        InMemoryJourneyRepository journeyRepo = new InMemoryJourneyRepository();
        InMemoryJourneyUpdateRepository updateRepo = new InMemoryJourneyUpdateRepository();
        InMemoryNotificationStateRepository stateRepo = new InMemoryNotificationStateRepository();
        InMemoryPassRepository passRepo = new InMemoryPassRepository();
        NotificationService notificationService = new NotificationService(
                stateRepo,
                new com.team_monk.backend.adapter.notification.LogAlertNotifier(),
                clock
        );
        RiskAssessmentService riskService = new RiskAssessmentService(
                journeyRepo, updateRepo,
                new com.team_monk.backend.adapter.external.SampleTrainStatusProvider(new ObjectMapper(), weakProps, clock),
                (loc, lat, lon) -> null,
                notificationService,
                weakProps,
                clock
        );

        assertThatThrownBy(() -> new PassService(passRepo, journeyRepo, riskService, weakProps, clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 characters");
    }

    @Test
    void webConfigAllowsCloudFrontOriginPatternAndRejectsUntrustedOrigins() throws Exception {
        AppProperties cfProps = new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of("https://*.cloudfront.net", "http://localhost:5173")),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("https://drf4dfwr4fgq3.cloudfront.net", "", false),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );

        var registry = new CorsRegistry() {
            @Override
            public java.util.Map<String, CorsConfiguration> getCorsConfigurations() {
                return super.getCorsConfigurations();
            }
        };
        new WebConfig(cfProps).addCorsMappings(registry);
        CorsConfiguration apiCors = registry.getCorsConfigurations().get("/api/**");
        assertThat(apiCors).isNotNull();

        DefaultCorsProcessor processor = new DefaultCorsProcessor();

        MockHttpServletRequest allowedReq = new MockHttpServletRequest("POST", "/api/journeys");
        allowedReq.addHeader("Origin", "https://drf4dfwr4fgq3.cloudfront.net");
        MockHttpServletResponse allowedRes = new MockHttpServletResponse();
        assertThat(processor.processRequest(apiCors, allowedReq, allowedRes)).isTrue();
        assertThat(allowedRes.getHeader("Access-Control-Allow-Origin")).isEqualTo("https://drf4dfwr4fgq3.cloudfront.net");

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/journeys");
        blockedReq.addHeader("Origin", "https://evil.example.com");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        assertThat(processor.processRequest(apiCors, blockedReq, blockedRes)).isFalse();
        assertThat(blockedRes.getStatus()).isEqualTo(403);
    }
}
