package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.Employee;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class ActivityRepository {
    private final JdbcTemplate jdbc;
    public ActivityRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void audit(Employee actor,String action,String type,int id,String before,String after) {
        jdbc.update("INSERT INTO audit_logs(company_id,actor_id,action,record_type,record_id,previous_value,updated_value) VALUES(?,?,?,?,?,?,?)",
            actor.getCompanyId(),actor.getId(),action,type,id,before,after);
    }
    public void notify(int employeeId,String message) {
        jdbc.update("INSERT INTO notifications(employee_id,message) VALUES(?,?)",employeeId,message);
    }
    public List<Map<String,Object>> notifications(int employeeId){
        return jdbc.queryForList("SELECT id,message,is_read,created_at FROM notifications WHERE employee_id=? ORDER BY id DESC",employeeId);
    }
    public void markRead(int employeeId,int id){
        jdbc.update("UPDATE notifications SET is_read=TRUE WHERE employee_id=? AND id=?",employeeId,id);
    }
    public List<Map<String,Object>> auditList(int companyId){
        return jdbc.queryForList("SELECT a.*,e.name AS actor_name FROM audit_logs a JOIN employees e ON a.actor_id=e.id WHERE a.company_id=? ORDER BY a.id DESC",companyId);
    }
    public List<Map<String,Object>> history(int companyId,String type,int id){
        return jdbc.queryForList("SELECT a.action,a.previous_value,a.updated_value,a.created_at,e.name AS actor_name FROM audit_logs a JOIN employees e ON a.actor_id=e.id WHERE a.company_id=? AND a.record_type=? AND a.record_id=? ORDER BY a.id",companyId,type,id);
    }
}
