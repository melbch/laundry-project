package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.Apartment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    boolean existsByApartmentNumber(String apartmentNumber);
}
