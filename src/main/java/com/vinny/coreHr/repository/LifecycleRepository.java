package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import java.time.*;
import java.util.*;

@Repository
public class LifecycleRepository {
    private final JdbcTemplate jdbc;
    public LifecycleRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    // Called once in the same transaction as employee creation, including CSV creation.
    public void initialize(int companyId,int employeeId,boolean initialAdmin){
        jdbc.update("INSERT INTO employee_lifecycle(employee_id,company_id,state) VALUES(?,?,?)",employeeId,companyId,initialAdmin?"ACTIVE":"ONBOARDING");
        if(!initialAdmin){
            LocalDate today=LocalDate.now();
            insertTask(employeeId,"ONBOARDING","DOCUMENT_VERIFICATION","Document verification",1,"EMPLOYEE",today.plusDays(3));
            insertTask(employeeId,"ONBOARDING","ACCESS_SETUP","Access setup",2,"HR",today.plusDays(6));
            insertTask(employeeId,"ONBOARDING","ASSET_ASSIGNED","Asset assigned",3,"HR",today.plusDays(9));
            insertTask(employeeId,"ONBOARDING","ACTIVE","Activate employment",4,"HR",today.plusDays(12));
        }
    }
    private void insertTask(int id,String phase,String code,String label,int seq,String owner,LocalDate due){
        jdbc.update("INSERT INTO lifecycle_tasks(employee_id,phase,task_code,task_name,sequence_no,owner_role,due_date) VALUES(?,?,?,?,?,?,?)",
            id,phase,code,label,seq,owner,due);
    }
    public void startOffboarding(int employeeId,LocalDate day,String reason){
        jdbc.update("UPDATE employee_lifecycle SET state='OFFBOARDING',last_working_day=?,exit_reason=? WHERE employee_id=?",day,reason,employeeId);
        insertTask(employeeId,"OFFBOARDING","HANDOVER","Knowledge transfer and handover",1,"EMPLOYEE",day);
        insertTask(employeeId,"OFFBOARDING","ASSET_RETURN","Return assigned assets",2,"HR",day);
        insertTask(employeeId,"OFFBOARDING","EXPENSE_REVIEW","Resolve outstanding expenses and leave",3,"HR",day);
        insertTask(employeeId,"OFFBOARDING","FINAL_SETTLEMENT","Confirm final settlement",4,"HR",day);
        insertTask(employeeId,"OFFBOARDING","EXIT_DOCUMENTATION","Exit documentation",5,"HR",day);
        insertTask(employeeId,"OFFBOARDING","ACCESS_REVOCATION","Revoke access and deactivate",6,"HR",day);
    }
    public String state(int employeeId){
        List<String> states=jdbc.queryForList("SELECT state FROM employee_lifecycle WHERE employee_id=?",String.class,employeeId);
        return states.isEmpty()?null:states.get(0);
    }
    public void setState(int employeeId,String state){
        jdbc.update("UPDATE employee_lifecycle SET state=? WHERE employee_id=?",state,employeeId);
    }
    public Map<String,Object> detail(int companyId,int employeeId){
        return jdbc.queryForMap("""
            SELECT l.*,e.name,e.department,e.designation,e.active,e.password_reset_pending
            FROM employee_lifecycle l JOIN employees e ON l.employee_id=e.id
            WHERE l.company_id=? AND l.employee_id=?
            """,companyId,employeeId);
    }
    public List<Map<String,Object>> list(int companyId){
        return jdbc.queryForList("""
            SELECT l.employee_id,l.state,l.last_working_day,e.name,e.department,e.active,
            COUNT(t.id) AS total_tasks,COALESCE(SUM(CASE WHEN t.status='COMPLETED' THEN 1 ELSE 0 END),0) AS completed_tasks
            FROM employee_lifecycle l JOIN employees e ON l.employee_id=e.id
            LEFT JOIN lifecycle_tasks t ON l.employee_id=t.employee_id
            AND t.phase=CASE WHEN l.state IN ('OFFBOARDING','OFFBOARDED') THEN 'OFFBOARDING' ELSE 'ONBOARDING' END
            WHERE l.company_id=? GROUP BY l.employee_id,l.state,l.last_working_day,e.name,e.department,e.active
            ORDER BY e.name
            """,companyId);
    }
    private final RowMapper<LifecycleTask> mapper=(rs,n)->{
        LifecycleTask t=new LifecycleTask();
        t.setId(rs.getInt("id"));t.setEmployeeId(rs.getInt("employee_id"));t.setPhase(rs.getString("phase"));t.setTaskCode(rs.getString("task_code"));
        t.setTaskName(rs.getString("task_name"));t.setSequenceNo(rs.getInt("sequence_no"));t.setOwnerRole(rs.getString("owner_role"));t.setStatus(rs.getString("status"));
        t.setComments(rs.getString("comments"));t.setDueDate(rs.getObject("due_date",LocalDate.class));t.setDocumentName(rs.getString("document_name"));
        t.setCompletedAt(rs.getObject("completed_at",LocalDateTime.class));t.setCompletedByName(rs.getString("completed_by_name"));return t;
    };
    private static final String TASK_SELECT="SELECT t.id,t.employee_id,t.phase,t.task_code,t.task_name,t.sequence_no,t.owner_role,t.status,t.comments,t.due_date,t.document_name,t.completed_at,e.name AS completed_by_name FROM lifecycle_tasks t LEFT JOIN employees e ON t.completed_by=e.id";
    public List<LifecycleTask> tasks(int employeeId){
        return jdbc.query(TASK_SELECT+" WHERE t.employee_id=? ORDER BY t.phase DESC,t.sequence_no",mapper,employeeId);
    }
    public LifecycleTask task(int employeeId,int id){
        List<LifecycleTask> list=jdbc.query(TASK_SELECT+" WHERE t.employee_id=? AND t.id=?",mapper,employeeId,id);
        return list.isEmpty()?null:list.get(0);
    }
    public boolean previousComplete(LifecycleTask task){
        return jdbc.queryForObject("SELECT COUNT(*) FROM lifecycle_tasks WHERE employee_id=? AND phase=? AND sequence_no<? AND status<>'COMPLETED'",
            Integer.class,task.getEmployeeId(),task.getPhase(),task.getSequenceNo())==0;
    }
    public void submit(int id,String comments,StoredFile doc){
        if(doc==null)jdbc.update("UPDATE lifecycle_tasks SET status='SUBMITTED',comments=? WHERE id=?",comments,id);
        else jdbc.update("UPDATE lifecycle_tasks SET status='SUBMITTED',comments=?,document_name=?,document_type=?,document_data=? WHERE id=?",comments,doc.getName(),doc.getType(),doc.getData(),id);
    }
    public void complete(int id,int actorId,String comments){
        jdbc.update("UPDATE lifecycle_tasks SET status='COMPLETED',comments=CONCAT_WS(' | ',NULLIF(comments,''),NULLIF(?,'')),completed_by=?,completed_at=CURRENT_TIMESTAMP WHERE id=?",comments,actorId,id);
    }
    public void returnForCorrection(int id,String reason){
        jdbc.update("UPDATE lifecycle_tasks SET status='PENDING',comments=?,document_name=NULL,document_type=NULL,document_data=NULL WHERE id=?",reason,id);
    }
    public StoredFile document(int employeeId,int taskId){
        List<StoredFile> list=jdbc.query("SELECT document_name,document_type,document_data FROM lifecycle_tasks WHERE employee_id=? AND id=? AND document_data IS NOT NULL",
            (rs,n)->new StoredFile(rs.getString(1),rs.getString(2),rs.getBytes(3)),employeeId,taskId);
        return list.isEmpty()?null:list.get(0);
    }
    public boolean unresolvedWorkflows(int employeeId){
        int leaves=jdbc.queryForObject("SELECT COUNT(*) FROM leave_requests WHERE employee_id=? AND status IN ('PENDING','MANAGER_APPROVED')",Integer.class,employeeId);
        int expenses=jdbc.queryForObject("SELECT COUNT(*) FROM expense_claims WHERE employee_id=? AND status IN ('SUBMITTED','MANAGER_APPROVED','HR_APPROVED')",Integer.class,employeeId);
        return leaves+expenses>0;
    }
}
