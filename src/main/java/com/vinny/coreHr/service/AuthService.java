package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.exceptions.*;
import com.vinny.coreHr.repository.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern EMAIL=Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private final AuthRepository authRepository;
    private final EmployeeRepository employees;
    private final PasswordEncoder encoder;
    private final EmailService emailService;
    private final ActivityService activity;
    private final LifecycleRepository lifecycle;
    public AuthService(AuthRepository authRepository,EmployeeRepository employees,PasswordEncoder encoder,EmailService emailService,ActivityService activity,LifecycleRepository lifecycle){
        this.authRepository=authRepository;this.employees=employees;this.encoder=encoder;this.emailService=emailService;this.activity=activity;this.lifecycle=lifecycle;
    }
    public static String validEmail(String email){
        email=email==null?"":email.trim().toLowerCase(Locale.ROOT);
        if(email.length()>255 || !EMAIL.matcher(email).matches()) throw new EmailNotValid();
        return email;
    }
    public static String required(String value,int max,String field){
        if(value==null||value.isBlank()||value.trim().length()>max) throw new IllegalArgumentException(field+" is required (max "+max+" characters).");
        return value.trim();
    }
    @Transactional
    public void registerRequest(CompanyLoginDTO request){
        String name=required(request.getName(),255,"Company name");
        String email=validEmail(request.getEmail());
        if(authRepository.findByEmail(email)!=null||employees.findByEmail(email)!=null)throw new UserAlreadyExists();
        int companyId=authRepository.registerRequest(name,email);
        createInitialAdmin(companyId,name,email,request.getAdminName());
    }
    // Trusted local maintenance only; never expose this as a public HTTP endpoint.
    @Transactional
    public void bootstrapExistingCompany(String address) {
        String email=validEmail(address);
        User company=authRepository.findByEmail(email);
        if(company==null)throw new IllegalArgumentException("Existing company not found.");
        employees.lockCompany(company.getId());
        if(!employees.list(company.getId(),null,null,null,null,null).isEmpty()||employees.findByEmail(email)!=null)
            throw new IllegalArgumentException("Company already has employees or its email is in use.");
        createInitialAdmin(company.getId(),company.getName(),email,null);
    }
    private void createInitialAdmin(int companyId,String name,String email,String adminName){
        EmployeeRequestDTO admin=new EmployeeRequestDTO();
        admin.setName(adminName==null||adminName.isBlank()?name:required(adminName,255,"Administrator name"));
        admin.setEmail(email);admin.setPhone("");admin.setDepartment("Administration");admin.setDesignation("Super Admin");
        String temporary=emailService.generatePassword();
        int id=employees.create(companyId,admin,employees.roleId("SUPER_ADMIN"),encoder.encode(temporary));
        lifecycle.initialize(companyId,id,true);
        Employee created=employees.findById(companyId,id);
        activity.audit(created,"ORGANIZATION_REGISTERED","EMPLOYEE",id,null,"SUPER_ADMIN");
        activity.notify(created,"Account created. Reset your temporary password to activate.",false);
        emailService.sendMail(email,temporary);
    }
    public Employee current(Authentication authentication,boolean allowPending){
        if(authentication==null||!(authentication.getPrincipal() instanceof EmployeePrincipal principal))
            throw new ApiException(401,"Please sign in.");
        Employee e=employees.findByEmail(principal.getUsername());
        if(e==null||!e.isActive()||e.getAuthVersion()!=principal.getVersion())throw new ApiException(401,"Session expired. Sign in again.");
        if(e.isPasswordResetPending()&&!allowPending)throw new ApiException(403,"Reset your temporary password first.");
        return e;
    }
    public static boolean admin(Employee e){return "SUPER_ADMIN".equals(e.getRole())||"HR".equals(e.getRole());}
    public static void requireAdmin(Employee e){if(!admin(e))throw new ApiException(403,"HR or Super Admin access required.");}
    @Transactional
    public void reset(Employee actor,String currentPassword,String newPassword){
        // Lock before the first ordinary read in this transaction so concurrent resets
        // cannot both see a stale password-reset flag under MySQL REPEATABLE READ.
        employees.lockCompany(actor.getCompanyId());
        Employee e=employees.findById(actor.getCompanyId(),actor.getId());
        if(e==null||!e.isActive()||e.getAuthVersion()!=actor.getAuthVersion())
            throw new ApiException(401,"Session expired. Sign in again.");
        if(!e.isPasswordResetPending())throw new ApiException(409,"Password already reset.");
        if(currentPassword==null||!encoder.matches(currentPassword,employees.password(e.getId())))throw new ApiException(400,"Temporary password is incorrect.");
        if(newPassword==null||newPassword.length()<12||newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72||newPassword.equals(currentPassword))
            throw new IllegalArgumentException("Use a new password of at least 12 characters (maximum 72 UTF-8 bytes).");
        employees.resetPassword(e.getId(),encoder.encode(newPassword));
        activity.audit(e,"ACCOUNT_ACTIVATED","EMPLOYEE",e.getId(),"PASSWORD_RESET_PENDING","ACTIVE");
        activity.notify(e,"Your account is now active.",true);
    }
    @Transactional
    public void remind(Authentication authentication){
        Employee e=current(authentication,true);
        if(!e.isPasswordResetPending())throw new ApiException(400,"Your account is already active.");
        emailService.send(e.getEmail(),"Hirearchy: Password reset reminder","Please sign in using your temporary credentials and reset your password.");
    }
}
