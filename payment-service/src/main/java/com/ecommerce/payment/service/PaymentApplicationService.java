package com.ecommerce.payment.service;

import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.payment.entity.PaymentEntity;
import com.ecommerce.payment.entity.PaymentStatus;
import com.ecommerce.payment.event.PaymentEventPublisher;
import com.ecommerce.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentApplicationService {
    private final PaymentRepository paymentRepository;
    private final PaymentEventPublisher paymentEventPublisher;

    public PaymentApplicationService(PaymentRepository paymentRepository, PaymentEventPublisher paymentEventPublisher) {
        this.paymentRepository = paymentRepository;
        this.paymentEventPublisher = paymentEventPublisher;
    }

    @Transactional
    public void processOrder(OrderEvent event) {
        if (!"PENDING".equals(event.status())) {
            return;
        }
        var payment = paymentRepository.findByOrderId(event.orderId()).orElseGet(PaymentEntity::new);
        payment.setOrderId(event.orderId());
        payment.setUserId(event.userId());
        payment.setAmount(event.totalAmount());
        if (event.totalAmount().signum() <= 0) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentEventPublisher.publishFailed(paymentRepository.save(payment), "Invalid amount");
            return;
        }
        payment.setStatus(PaymentStatus.PROCESSED);
        paymentEventPublisher.publishProcessed(paymentRepository.save(payment));
    }

    @Transactional
    public void compensate(OrderEvent event) {
        if (!"PAYMENT_CONFIRMED".equals(event.status()) || event.reason() == null || !event.reason().contains("Inventory")) {
            return;
        }
        paymentRepository.findByOrderId(event.orderId()).ifPresent(payment -> {
            payment.setStatus(PaymentStatus.REFUNDED);
            payment.touch();
            paymentEventPublisher.publishRefunded(paymentRepository.save(payment));
        });
    }
}
