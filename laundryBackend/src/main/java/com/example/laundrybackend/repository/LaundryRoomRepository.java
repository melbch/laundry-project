package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.LaundryRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LaundryRoomRepository extends JpaRepository<LaundryRoom, Long> {
}
