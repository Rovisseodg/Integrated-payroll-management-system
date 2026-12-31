package com.payroll.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.repository.AppUserRepository;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur inconnu"));
        Employee employee = user.getEmployee();
        String displayName = employee == null
                ? user.getUsername()
                : employee.getFirstName() + " " + employee.getLastName();
        boolean enabled = employee == null || employee.isActive();
        return new AppUserDetails(user.getId(), user.getUsername(), user.getPasswordHash(),
                user.getRole(), employee == null ? null : employee.getId(), displayName, enabled);
    }
}