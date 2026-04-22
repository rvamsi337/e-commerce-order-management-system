package com.ecommerce.notification.service;

import java.util.Map;

import com.ecommerce.notification.entity.NotificationLog;
import com.ecommerce.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;

@Service
public class NotificationApplicationService {
    private final NotificationRepository notificationRepository;

    public NotificationApplicationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void store(String aggregateId, String eventType, String recipient, Map<String, Object> payload) {
        var log = new NotificationLog();
        log.setAggregateId(aggregateId);
        log.setEventType(eventType);
        log.setChannel("EMAIL");
        log.setRecipient(recipient);
        log.setPayload(payload);
        notificationRepository.save(log);
    }
}
