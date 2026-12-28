package com.Abhishek.voucher_engine.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Profile("!cloud-demo")
@Component
public class VoucherEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(VoucherEventConsumer.class);

    @RetryableTopic(
            attempts = "4", // 1 initial attempt + 3 retries
            backOff = @BackOff(delay = 2000, multiplier = 2.0, maxDelay = 10000),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = "-dlt"
    )
    @KafkaListener(topics = OutboxPublisher.TOPIC, groupId = "voucher-notification-group")
    public void handleVoucherAllocated(
            String payload,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.info("Consumed Kafka event from {}: {}", topic, payload);
    }

    @DltHandler
    public void handleDlt(
            String payload,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(value = KafkaHeaders.EXCEPTION_MESSAGE, required = false) String errorMessage) {
        log.error("Moved message to DLT [{}]. Reason: {}. Payload: {}", topic, errorMessage, payload);
    }
}