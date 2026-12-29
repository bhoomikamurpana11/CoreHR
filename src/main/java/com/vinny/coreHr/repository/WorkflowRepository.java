package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.*;
import com.vinny.coreHr.dto.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.*;

@Repository
public class WorkflowRepository {
    private final JdbcTemplate jdbc;
    public WorkflowRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private final RowMapper<LeaveRequest> leaveMapper=(rs,n)->{
        LeaveRequest l=new LeaveRequest();l.setId(rs.getInt("id"));l.setEmployeeId(rs.getInt("employee_id"));
        l.setEmployeeName(rs.getString("employee_name"));l.setLeaveType(rs.getString("leave_type"));l.setStartDate(rs.getObject("start_date",LocalDate.class));
        l.setEndDate(rs.getObject("end_date",LocalDate.class));l.setDays(rs.getInt("days"));l.setReason(rs.getString("reason"));l.setStatus(rs.getString("status"));return l;
    };
    private final RowMapper<ExpenseClaim> expenseMapper=(rs,n)->{
        ExpenseClaim e=new ExpenseClaim();e.setId(rs.getInt("id"));e.setEmployeeId(rs.getInt("employee_id"));e.setEmployeeName(rs.getString("employee_name"));e.setCategory(rs.getString("category"));
        e.setAmount(rs.getBigDecimal("amount"));e.setExpenseDate(rs.getObject("expense_date",LocalDate.class));e.setDescription(rs.getString("description"));e.setStatus(rs.getString("status"));e.setReceiptName(rs.getString("receipt_name"));return e;
    };
    private static final String LEAVE="SELECT l.*,e.name AS employee_name FROM leave_requests l JOIN employees e ON l.employee_id=e.id";
    private static final String EXPENSE="SELECT x.id,x.employee_id,x.category,x.amount,x.expense_date,x.description,x.receipt_name,x.status,e.name AS employee_name FROM expense_claims x JOIN employees e ON x.employee_id=e.id";
    // Access scope: own requests, direct reports for managers, company-wide for HR/Admin.
    private String scope(Employee actor,boolean own,List<Object> args){
        args.add(actor.getCompanyId());
        if(own||(!"MANAGER".equals(actor.getRole())&&!"HR".equals(actor.getRole())&&!"SUPER_ADMIN".equals(actor.getRole()))){
            args.add(actor.getId());return " WHERE e.company_id=? AND e.id=?";
        }
        if("MANAGER".equals(actor.getRole())){args.add(actor.getId());args.add(actor.getId());return " WHERE e.company_id=? AND (e.id=? OR e.manager_id=?)";}
        return " WHERE e.company_id=?";
    }
    public List<LeaveRequest> leaves(Employee actor,boolean own){
        List<Object> args=new ArrayList<>();return jdbc.query(LEAVE+scope(actor,own,args)+" ORDER BY l.id DESC",leaveMapper,args.toArray());
    }
    public List<ExpenseClaim> expenses(Employee actor,boolean own){
        List<Object> args=new ArrayList<>();return jdbc.query(EXPENSE+scope(actor,own,args)+" ORDER BY x.id DESC",expenseMapper,args.toArray());
    }
    public List<LeaveRequest> delegatedLeaves(int companyId,int managerId){
        return jdbc.query(LEAVE+" WHERE e.company_id=? AND e.manager_id=? AND l.status='PENDING' ORDER BY l.id DESC",leaveMapper,companyId,managerId);
    }
    public List<ExpenseClaim> delegatedExpenses(int companyId,int managerId){
        return jdbc.query(EXPENSE+" WHERE e.company_id=? AND e.manager_id=? AND x.status='SUBMITTED' ORDER BY x.id DESC",expenseMapper,companyId,managerId);
    }
    public LeaveRequest leave(int companyId,int id){
        List<LeaveRequest> list=jdbc.query(LEAVE+" WHERE e.company_id=? AND l.id=?",leaveMapper,companyId,id);return list.isEmpty()?null:list.get(0);
    }
    public ExpenseClaim expense(int companyId,int id){
        List<ExpenseClaim> list=jdbc.query(EXPENSE+" WHERE e.company_id=? AND x.id=?",expenseMapper,companyId,id);return list.isEmpty()?null:list.get(0);
    }
    public Map<String,Object> balances(int employeeId){return jdbc.queryForMap("SELECT casual,sick,earned FROM leave_balances WHERE employee_id=?",employeeId);}
    public int reserved(int employeeId,String type){
        return jdbc.queryForObject("SELECT COALESCE(SUM(days),0) FROM leave_requests WHERE employee_id=? AND leave_type=? AND status IN ('PENDING','MANAGER_APPROVED')",Integer.class,employeeId,type);
    }
    public boolean overlaps(int employeeId,LocalDate start,LocalDate end){
        return jdbc.queryForObject("SELECT COUNT(*) FROM leave_requests WHERE employee_id=? AND status IN ('PENDING','MANAGER_APPROVED','HR_APPROVED') AND start_date<=? AND end_date>=?",Integer.class,employeeId,end,start)>0;
    }
    public int insertLeave(int employeeId,LeaveRequestDTO dto,int days){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO leave_requests(employee_id,leave_type,start_date,end_date,days,reason) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,employeeId);ps.setString(2,dto.getLeaveType());ps.setObject(3,dto.getStartDate());ps.setObject(4,dto.getEndDate());ps.setInt(5,days);ps.setString(6,dto.getReason());return ps;},key);
        return key.getKey().intValue();
    }
    public boolean deduct(int employeeId,String type,int days){
        // Explicit whitelist before a dynamic column is placed into SQL.
        String column=switch(type){case "CASUAL"->"casual";case "SICK"->"sick";case "EARNED"->"earned";default->throw new IllegalArgumentException("Invalid leave type.");};
        return jdbc.update("UPDATE leave_balances SET "+column+"="+column+"-? WHERE employee_id=? AND "+column+">=?",days,employeeId,days)==1;
    }
    public boolean updateLeave(int id,String previous,String next){return jdbc.update("UPDATE leave_requests SET status=? WHERE id=? AND status=?",next,id,previous)==1;}
    public int insertExpense(int id,ExpenseRequestDTO dto,StoredFile file){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO expense_claims(employee_id,category,amount,expense_date,description,receipt_name,receipt_type,receipt_data) VALUES(?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,id);ps.setString(2,dto.getCategory());ps.setBigDecimal(3,dto.getAmount());ps.setObject(4,dto.getExpenseDate());ps.setString(5,dto.getDescription());
            ps.setString(6,file==null?null:file.getName());ps.setString(7,file==null?null:file.getType());ps.setBytes(8,file==null?null:file.getData());return ps;},key);
        return key.getKey().intValue();
    }
    public boolean updateExpense(int id,String previous,String next){return jdbc.update("UPDATE expense_claims SET status=? WHERE id=? AND status=?",next,id,previous)==1;}
    public StoredFile receipt(int id){
        List<StoredFile> list=jdbc.query("SELECT receipt_name,receipt_type,receipt_data FROM expense_claims WHERE id=? AND receipt_data IS NOT NULL",(rs,n)->new StoredFile(rs.getString(1),rs.getString(2),rs.getBytes(3)),id);return list.isEmpty()?null:list.get(0);
    }
    public List<Map<String,Object>> payslips(int employeeId){return jdbc.queryForList("SELECT id,pay_month,file_name FROM payslips WHERE employee_id=? ORDER BY pay_month DESC",employeeId);}
    public StoredFile payslip(int employeeId,int id){
        List<StoredFile> list=jdbc.query("SELECT file_name,file_data FROM payslips WHERE employee_id=? AND id=?",(rs,n)->new StoredFile(rs.getString(1),"application/pdf",rs.getBytes(2)),employeeId,id);return list.isEmpty()?null:list.get(0);
    }
    public int savePayslip(int employeeId,LocalDate month,StoredFile file){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO payslips(employee_id,pay_month,file_name,file_data) VALUES(?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,employeeId);ps.setObject(2,month);ps.setString(3,file.getName());ps.setBytes(4,file.getData());return ps;},key);
        return key.getKey().intValue();
    }
}
