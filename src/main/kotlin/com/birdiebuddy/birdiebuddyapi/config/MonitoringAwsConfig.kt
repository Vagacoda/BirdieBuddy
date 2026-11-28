package com.birdiebuddy.birdiebuddyapi.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient
import software.amazon.awssdk.services.ec2.Ec2Client
import java.time.Duration

@Configuration
class MonitoringAwsConfig {

    // 재시도를 포함한 전체 호출 시간과 개별 시도 시간 제한
    private val requestConfig =
        ClientOverrideConfiguration.builder()
            .apiCallTimeout(Duration.ofSeconds(15))
            .apiCallAttemptTimeout(Duration.ofSeconds(7))
            .build()

    @Bean
    fun cloudWatchClient(): CloudWatchClient {
        return CloudWatchClient.builder()
            .region(Region.AP_NORTHEAST_2)
            .httpClientBuilder(
                UrlConnectionHttpClient.builder()
                    .connectionTimeout(Duration.ofSeconds(3))
                    .socketTimeout(Duration.ofSeconds(5))
            )
            .overrideConfiguration(requestConfig)
            .build()
    }

    @Bean
    fun ec2Client(): Ec2Client {
        return Ec2Client.builder()
            .region(Region.AP_NORTHEAST_2)
            .httpClientBuilder(
                UrlConnectionHttpClient.builder()
                    .connectionTimeout(Duration.ofSeconds(3))
                    .socketTimeout(Duration.ofSeconds(5))
            )
            .overrideConfiguration(requestConfig)
            .build()
    }
}