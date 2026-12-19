package com.team_monk.backend.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.SnsClientBuilder;

import java.net.URI;

/**
 * Configures AWS SDK v2 clients using IAM default credentials and optional local endpoint overrides.
 */
@Configuration
public class AwsConfig {

    @Bean
    @ConditionalOnProperty(name = "app.storage.mode", havingValue = "dynamodb")
    public DynamoDbClient dynamoDbClient(AppProperties properties) {
        Region region = Region.of(properties.aws().region());
        DynamoDbClientBuilder builder = DynamoDbClient.builder()
                .region(region)
                .httpClient(UrlConnectionHttpClient.builder().build())
                .credentialsProvider(DefaultCredentialsProvider.create());

        String endpoint = properties.aws().dynamodb().endpointOverride();
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint.trim()));
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.aws.sns.enabled", havingValue = "true")
    public SnsClient snsClient(AppProperties properties) {
        Region region = Region.of(properties.aws().region());
        SnsClientBuilder builder = SnsClient.builder()
                .region(region)
                .httpClient(UrlConnectionHttpClient.builder().build())
                .credentialsProvider(DefaultCredentialsProvider.create());

        String endpoint = properties.aws().sns().endpointOverride();
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint.trim()));
        }
        return builder.build();
    }
}
