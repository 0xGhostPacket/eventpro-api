package com.eventpro.api.security;

import com.eventpro.api.entity.User;
import com.eventpro.api.entity.enums.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class EventProUserDetails implements UserDetails {

    private final Long id;
    private final String email;
    private final String password;
    private final Role role;
    private final List<GrantedAuthority> authorities;

    public EventProUserDetails(Long id, String email, String password, Role role) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.role = role;
        this.authorities = List.of(new SimpleGrantedAuthority(role.authority()));
    }

    public static EventProUserDetails fromUser(User user) {
        return new EventProUserDetails(
                user.getId(),
                user.getEmail(),
                user.getPassword(),
                Role.fromUser(user)
        );
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }
}
