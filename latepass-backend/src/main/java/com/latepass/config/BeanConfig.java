package com.latepass.config;

import com.latepass.service.RiskEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class BeanConfig {

    @Bean
    public Clock clock(AppProperties props) {
        return Clock.system(ZoneId.of(props.zone()));
    }

    @Bean
    public RiskEngine riskEngine(AppProperties props) {
        return new RiskEngine(props.risk().safeMinutes(), props.risk().warningMinutes(), props.risk().maxStatusAgeMinutes());
    }

    @Bean
    public RestClient weatherRestClient(AppProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.weather().timeoutMillis());
        factory.setReadTimeout(props.weather().timeoutMillis());
        return RestClient.builder().baseUrl("https://api.open-meteo.com").requestFactory(factory).build();
    }
}
