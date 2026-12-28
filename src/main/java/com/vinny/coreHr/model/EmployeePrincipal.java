package com.vinny.coreHr.model;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

// Session also records the account version, so deactivation/password changes revoke old logins.
public class EmployeePrincipal extends org.springframework.security.core.userdetails.User {
    private final int version;
    public EmployeePrincipal(Employee e,String hash) {
        super(e.getEmail(),hash,e.isActive(),true,true,true,List.of(new SimpleGrantedAuthority("ROLE_"+e.getRole())));
        version=e.getAuthVersion();
    }
    public int getVersion(){return version;}
}
