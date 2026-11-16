package com.example.laundrybackend.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "booking_watches",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "laundry_room_id", "booking_date", "time_slot"})
)
public class BookingWatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "laundry_room_id", nullable = false)
    private LaundryRoom laundryRoom;

    @Column(nullable = false)
    private LocalDate bookingDate;

    @Column(nullable = false)
    private String timeSlot;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public BookingWatch() {}

    public BookingWatch(User user, LaundryRoom laundryRoom, LocalDate bookingDate, String timeSlot) {
        this.user = user;
        this.laundryRoom = laundryRoom;
        this.bookingDate = bookingDate;
        this.timeSlot = timeSlot;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public LaundryRoom getLaundryRoom() { return laundryRoom; }
    public void setLaundryRoom(LaundryRoom laundryRoom) { this.laundryRoom = laundryRoom; }

    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
