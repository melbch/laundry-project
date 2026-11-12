package com.example.laundrybackend.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "apartments")
public class Apartment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String apartmentNumber;

    @OneToMany(mappedBy = "apartment")
    private List<User> users = new ArrayList<>();

    @OneToMany(mappedBy = "apartment")
    private List<Booking> bookings = new ArrayList<>();

    public List<User> getUsers() {
        return users;
    }

    public List<Booking> getBookings() {
        return bookings;
    }

    public Apartment() {}

    public Apartment(String apartmentNumber) {
        this.apartmentNumber = apartmentNumber;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getApartmentNumber() { return apartmentNumber; }

    public void setApartmentNumber(String apartmentNumber) {
        this.apartmentNumber = apartmentNumber;
    }
}
