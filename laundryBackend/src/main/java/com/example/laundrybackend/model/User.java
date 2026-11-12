package com.example.laundrybackend.model;

import jakarta.persistence.*;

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
    private String password; // will be encrypted with Spring Security later

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BoardRole boardRole = BoardRole.NONE;

    // connection to apartment (several users can belong to the same apartment)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    public User() {}

    public User(String name, String email, String password, UserType userType, Apartment apartment) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.userType = userType;
        this.apartment = apartment;
        this.boardRole = BoardRole.NONE;
    }

    //getters & setters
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
}
