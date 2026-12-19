package com.latepass.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.sns.SnsClient;

/** Credentials come from the default AWS provider chain (instance/task role on AWS, env vars or profile locally). */
@Configuration
public class AwsConfig {

    @Bean
    @ConditionalOnProperty(name = "latepass.storage", havingValue = "dynamodb")
    public DynamoDbClient dynamoDbClient(AppProperties props) {
        return DynamoDbClient.builder().region(Region.of(props.aws().region())).build();
    }

    @Bean
    @ConditionalOnExpression("!'${latepass.aws.sns-topic-arn:}'.isEmpty()")
    public SnsClient snsClient(AppProperties props) {
        return SnsClient.builder().region(Region.of(props.aws().region())).build();
    }
}
