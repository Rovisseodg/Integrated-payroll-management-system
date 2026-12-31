package com.payroll.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.payroll.enums.Role;

public class AppUserDetails implements UserDetails {

    private static final long serialVersionUID = 1L;

    private final Integer id;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final Integer employeeId;
    private final String displayName;
    private final boolean enabled;

    public AppUserDetails(Integer id, String username, String passwordHash, Role role,
                          Integer employeeId, String displayName, boolean enabled) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.employeeId = employeeId;
        this.displayName = displayName;
        this.enabled = enabled;
    }

    public Integer getId() { return id; }
    public Role getRole() { return role; }
    public Integer getEmployeeId() { return employeeId; }
    public String getDisplayName() { return displayName; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return username; }

    @Override
    public boolean isEnabled() { return enabled; }
}