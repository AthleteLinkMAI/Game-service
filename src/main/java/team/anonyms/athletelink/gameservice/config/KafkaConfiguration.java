package team.anonyms.athletelink.gameservice.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(KafkaTopicsProperties.class)
@RequiredArgsConstructor
@Slf4j
public class KafkaConfiguration {
    @Bean
    public NewTopic activityRequestChangesTopic(KafkaTopicsProperties topic) {
        return TopicBuilder.name(topic.activityRequestChanges()).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic closeRequestsTopic(KafkaTopicsProperties topic) {
        return TopicBuilder.name(topic.closeRequests()).partitions(3).replicas(1).build();
    }
}
