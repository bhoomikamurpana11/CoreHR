package com.vinny.coreHr.service;

import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.EmployeeRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailService implements UserDetailsService {
    private final EmployeeRepository repository;
    public CustomUserDetailService(EmployeeRepository repository){this.repository=repository;}
    @Override public UserDetails loadUserByUsername(String username) {
        Employee e=repository.findByEmail(username.trim().toLowerCase(java.util.Locale.ROOT));
        if(e==null) throw new UsernameNotFoundException("Invalid credentials");
        return new EmployeePrincipal(e,repository.password(e.getId()));
    }
}
