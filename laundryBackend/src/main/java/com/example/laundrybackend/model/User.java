package com.example.laundrybackend.model;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BoardRole boardRole = BoardRole.NONE;

    @Column(nullable = false)
    private boolean parked = false;

    // connection to apartment (several users can belong to the same apartment)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    private LocalDate leaseStartDate;
    private LocalDate leaseEndDate;

    public User() {}

    public User(String name, String email, String password, UserType userType, Apartment apartment) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.userType = userType;
        this.apartment = apartment;
        this.boardRole = BoardRole.NONE;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public UserType getUserType() { return userType; }
    public void setUserType(UserType userType) { this.userType = userType; }

    public BoardRole getBoardRole() { return boardRole; }
    public void setBoardRole(BoardRole boardRole) { this.boardRole = boardRole; }

    public Apartment getApartment() { return apartment; }
    public void setApartment(Apartment apartment) { this.apartment = apartment; }

    public boolean isAdmin() {
        return this.boardRole == BoardRole.ADMIN || this.boardRole == BoardRole.SUPER_ADMIN;
    }

    public boolean isSuperAdmin() {
        return this.boardRole == BoardRole.SUPER_ADMIN;
    }

    public boolean isParked() { return parked; }
    public void setParked(boolean parked) {
        this.parked = parked;
    }

    public LocalDate getLeaseStartDate() { return leaseStartDate; }
    public void setLeaseStartDate(LocalDate leaseStartDate) {
        this.leaseStartDate = leaseStartDate;
    }

    public LocalDate getLeaseEndDate() {
        return leaseEndDate;
    }
    public void setLeaseEndDate(LocalDate leaseEndDate) {
        this.leaseEndDate = leaseEndDate;
    }

    public boolean isLeaseExpired(LocalDate today) {
        return this.userType == UserType.SUBTENANT
                && this.leaseEndDate != null
                && this.leaseEndDate.isBefore(today);
    }

    public boolean isAccountUnavailable(LocalDate today) {
        return this.parked || isLeaseExpired(today);
    }
}
