package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingWatchNotificationDto;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class NotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void notifyBookingWatchers(Long laundryRoomId, LocalDate date, String timeSlot) {
        BookingWatchNotificationDto notification = new BookingWatchNotificationDto(
                laundryRoomId,
                date,
                timeSlot,
                "An earlier booked time slot has become available (" + date + " at " + timeSlot + ")!"
        );

        messagingTemplate.convertAndSend("/topic/laundry-room" + laundryRoomId, notification);
    }
}
