package com.example.laundrybackend.security;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class CustomUserDetails implements UserDetails {

    private final User user;

    public CustomUserDetails(User user) {
        this.user = user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();

        authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getUserType().name()));

        if (user.getBoardRole() != null && user.getBoardRole() != BoardRole.NONE) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getBoardRole().name()));
        }

        System.out.println("DEBUG - Users: " + user.getEmail() + " har rolees: " + authorities);

        return authorities;
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getEmail(); //email is used as login name
    }

    public Long getId() {
        return user.getId();
    }
}
