package com.phokaia.notification.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.phokaia.events.KafkaTopics;
import com.phokaia.events.TransactionCompleted;
import com.phokaia.events.TransactionFailed;
import com.phokaia.notification.services.*;

@Component 
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationService notificationService;

    public NotificationListener(NotificationService notificationService){
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = KafkaTopics.TRANSACTION_COMPLETED)
    public void onCompleted(TransactionCompleted event) {
        log.info("Received TransactionCompleted {}", event.transactionId());
        notificationService.handleCompleted(event);
    }

    @KafkaListener(topics = KafkaTopics.TRANSACTION_FAILED)
    public void onFailed(TransactionFailed event) {
        log.info("Received TransactionFailed {}: {}", event.transactionId(), event.reason());
        notificationService.handleFailed(event);
    }

}
