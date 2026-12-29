package com.vinny.coreHr.service;

import com.vinny.coreHr.model.Employee;
import com.vinny.coreHr.repository.ActivityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ActivityService {
    private final ActivityRepository repository;
    private final EmailService email;
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(ActivityService.class);
    public ActivityService(ActivityRepository repository,EmailService email){this.repository=repository;this.email=email;}
    public void audit(Employee actor,String action,String type,int id,String before,String after){
        repository.audit(actor,action,type,id,before,after);
    }
    public void notify(Employee recipient,String message,boolean sendEmail){
        repository.notify(recipient.getId(),message);
        if(sendEmail) {
            // Mail is a side effect: only send after the enclosing DB transaction commits.
            if(TransactionSynchronizationManager.isSynchronizationActive()){
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                    @Override public void afterCommit(){send(recipient.getEmail(),message);}
                });
            } else send(recipient.getEmail(),message);
        }
    }
    private void send(String address,String message){
        try{email.send(address,"Hirearchy notification",message);}
        catch(org.springframework.mail.MailException e){log.warn("Notification email failed; in-app notification retained");}
    }
}
