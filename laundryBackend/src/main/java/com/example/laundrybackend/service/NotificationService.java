package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingWatchNotificationDto;
import com.example.laundrybackend.model.BookingWatch;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class NotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void notifyBookingWatchers(BookingWatch watch) {
        Long roomId = watch.getLaundryRoom().getId();
        String roomName = watch.getLaundryRoom().getName();
        LocalDate date = watch.getBookingDate();
        String watchedSlot = watch.getTimeSlot();
        Long targetUserId = watch.getUser().getId();

        String message = "The time slot you were watching has become available! ("
                + date + ", " + watchedSlot + ", " + roomName + ")";

        BookingWatchNotificationDto notification = new BookingWatchNotificationDto(
                roomId,
                roomName,
                date,
                watchedSlot,
                message
        );

        messagingTemplate.convertAndSend("/topic/users/" + targetUserId + "/watches", notification);
    }

    public void notifyGeneralRoomActivity(Long laundryRoomId, LocalDate date, String timeSlot, String roomName, Long cancelledByUserId) {
        String message = "A new time slot has opened up! ("
                + date + ", " + timeSlot + ", " + roomName + ")";

        String payload = "{\"type\":\"cancellation\",\"message\":\""
                + message.replace("\"", "\\\"")
                + "\",\"cancelledByUserId\":"
                + cancelledByUserId
                + "}";

        messagingTemplate.convertAndSend("/topic/laundry-room/" + laundryRoomId, payload);
    }

    public void notifyScheduleUpdated(Long laundryRoomId) {
        messagingTemplate.convertAndSend(
                "/topic/laundry-room/" + laundryRoomId,
                "{\"type\":\"SCHEDULE_UPDATED\"}"
        );
    }
}
