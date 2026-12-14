package com.example.demo.model.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.example.demo.model.dto.Notification;
import com.example.demo.model.dto.SeatMessage;

@Component
public class RealtimeNotifier {

    private final SimpMessagingTemplate messagingTemplate;

    public RealtimeNotifier(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    // 모집글의 남은 자리 실시간 전송
    // DB 트랜잭션 커밋 이후 실행
    @TransactionalEventListener
    public void sendSeats(SeatMessage message) {

        messagingTemplate.convertAndSend(
                "/topic/seats",
                message
        );
    }

    // 특정 회원에게 개인 알림 전송
    // DB 트랜잭션 커밋 이후 실행
    @TransactionalEventListener
    public void sendNotification(Notification notification) {

        messagingTemplate.convertAndSendToUser(
                notification.to(),
                "/queue/notifications",
                notification
        );
    }
}