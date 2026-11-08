package com.example.laundrybackend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "apartments")
public class Apartment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String apartmentNumber;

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
