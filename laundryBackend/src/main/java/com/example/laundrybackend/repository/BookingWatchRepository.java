package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.BookingWatch;
import com.example.laundrybackend.model.LaundryRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface BookingWatchRepository extends JpaRepository<BookingWatch, Long> {
    List<BookingWatch> findByLaundryRoomAndBookingDateAndTimeSlot(LaundryRoom laundryRoom, LocalDate bookingDate, String timeSlot);

    boolean existsByUserAndLaundryRoomAndBookingDateAndTimeSlot(com.example.laundrybackend.model.User user, LaundryRoom laundryRoom, LocalDate bookingDate, String timeSlot);
}
