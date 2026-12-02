package com.example.laundrybackend.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
        name = "bookings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_booking_date_timeslot_room",
                        columnNames = {"booking_date", "time_slot"}
                )
        }
)
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate bookingDate;

    @Column(nullable = false)
    private String timeSlot; // for example "07:00-11:00", "11:00-15:00" etc

    // connection to Apartment (many bookings can belong to an apartment)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "laundry_room_id", nullable = false)
    private LaundryRoom laundryRoom;

    public Booking() {}

    public Booking(LocalDate bookingDate, String timeSlot, Apartment apartment, User user, LaundryRoom laundryRoom) {
        this.bookingDate = bookingDate;
        this.timeSlot = timeSlot;
        this.apartment = apartment;
        this.user = user;
        this.laundryRoom = laundryRoom;
    }

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public Apartment getApartment() { return apartment; }
    public void setApartment(Apartment apartment) { this.apartment = apartment; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public LaundryRoom getLaundryRoom() { return laundryRoom; }
    public void setLaundryRoom(LaundryRoom laundryRoom) { this.laundryRoom = laundryRoom; }
}
