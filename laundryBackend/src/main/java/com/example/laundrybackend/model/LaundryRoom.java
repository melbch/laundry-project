package com.example.laundrybackend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "laundry_rooms")
public class LaundryRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LaundryRoomType type;

    @Column(nullable = false)
    private boolean active = true;

    public LaundryRoom() {}

    public LaundryRoom(String name, LaundryRoomType type) {
        this.name = name;
        this.type = type;
        this.active = true;
    }

    public Long getId() { return id;}
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public LaundryRoomType getType() { return type; }
    public void setType(LaundryRoomType type) { this.type = type; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

}
