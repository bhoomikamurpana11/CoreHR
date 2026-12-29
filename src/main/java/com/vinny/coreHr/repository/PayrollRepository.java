package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.*;
import com.vinny.coreHr.dto.SalaryRequestDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.Statement;

@Repository
public class PayrollRepository {
    private final JdbcTemplate jdbc;
    public PayrollRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private final RowMapper<SalaryConfig> salaryMapper=(rs,n)->{
        SalaryConfig s=new SalaryConfig();s.setEmployeeId(rs.getInt("employee_id"));s.setEmployeeName(rs.getString("employee_name"));
        s.setBaseSalary(rs.getBigDecimal("base_salary"));s.setAllowances(rs.getBigDecimal("allowances"));s.setOtherDeductions(rs.getBigDecimal("other_deductions"));return s;
    };
    public List<SalaryConfig> salaries(int companyId){
        return jdbc.query("SELECT s.*,e.name AS employee_name FROM salary_configs s JOIN employees e ON s.employee_id=e.id WHERE e.company_id=? ORDER BY e.name",salaryMapper,companyId);
    }
    public SalaryConfig salary(int companyId,int employeeId){
        List<SalaryConfig> list=jdbc.query("SELECT s.*,e.name AS employee_name FROM salary_configs s JOIN employees e ON s.employee_id=e.id WHERE e.company_id=? AND e.id=?",salaryMapper,companyId,employeeId);
        return list.isEmpty()?null:list.get(0);
    }
    public void upsertSalary(int employeeId,SalaryRequestDTO dto){
        jdbc.update("""
            INSERT INTO salary_configs(employee_id,base_salary,allowances,other_deductions) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE base_salary=?,allowances=?,other_deductions=?
            """,employeeId,dto.getBaseSalary(),dto.getAllowances(),dto.getOtherDeductions(),dto.getBaseSalary(),dto.getAllowances(),dto.getOtherDeductions());
    }
    public List<Integer> eligibleEmployees(int companyId,LocalDate start,LocalDate end){
        // Account activation and employment are separate. Include workers whose employment overlaps the period.
        return jdbc.queryForList("""
            SELECT e.id FROM employees e JOIN employee_lifecycle l ON e.id=l.employee_id
            LEFT JOIN salary_configs s ON e.id=s.employee_id
            WHERE e.company_id=? AND DATE(e.created_at)<=?
              AND (l.state<>'OFFBOARDED' OR l.last_working_day>=?)
              AND (e.role_id<>1 OR s.employee_id IS NOT NULL)
            ORDER BY e.id
            """,Integer.class,companyId,end,start);
    }
    public boolean closedPeriodForLeave(int companyId,LocalDate start,LocalDate end){
        return jdbc.queryForObject("SELECT COUNT(*) FROM payroll_runs WHERE company_id=? AND pay_month<=? AND LAST_DAY(pay_month)>=?",Integer.class,companyId,end,start)>0;
    }
    public boolean pendingUnpaid(int employeeId,LocalDate start,LocalDate end){
        return jdbc.queryForObject("SELECT COUNT(*) FROM leave_requests WHERE employee_id=? AND leave_type='UNPAID' AND status IN ('PENDING','MANAGER_APPROVED') AND start_date<=? AND end_date>=?",Integer.class,employeeId,end,start)>0;
    }
    public int unpaidDays(int employeeId,LocalDate start,LocalDate end){
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(DATEDIFF(LEAST(end_date,?),GREATEST(start_date,?))+1),0)
            FROM leave_requests WHERE employee_id=? AND leave_type='UNPAID' AND status='HR_APPROVED'
            AND start_date<=? AND end_date>=?
            """,Integer.class,end,start,employeeId,end,start);
    }
    public List<Map<String,Object>> eligibleExpenses(int employeeId,LocalDate end){
        // Older approved unpaid claims carry forward. Future-dated claims cannot be included.
        return jdbc.queryForList("""
            SELECT x.id,x.amount FROM expense_claims x LEFT JOIN payroll_claims p ON x.id=p.expense_id
            LEFT JOIN expense_payments ep ON x.id=ep.expense_id
            WHERE x.employee_id=? AND x.status='HR_APPROVED' AND x.expense_date<=?
            AND p.expense_id IS NULL AND ep.expense_id IS NULL ORDER BY x.id
            """,employeeId,end);
    }
    public boolean reservedExpense(int expenseId){
        return jdbc.queryForObject("SELECT COUNT(*) FROM payroll_claims WHERE expense_id=?",Integer.class,expenseId)>0;
    }
    public boolean payslipExists(int employeeId,LocalDate month){
        return jdbc.queryForObject("SELECT COUNT(*) FROM payslips WHERE employee_id=? AND pay_month=?",Integer.class,employeeId,month)>0;
    }
    public List<Map<String,Object>> runs(int companyId){
        return jdbc.queryForList("""
            SELECT r.id,r.pay_month,r.status,r.finalised_at,r.paid_at,r.payment_reference,
                COUNT(p.id) AS employee_count,COALESCE(SUM(p.net_pay),0) AS total_net
            FROM payroll_runs r LEFT JOIN payroll_records p ON r.id=p.run_id
            WHERE r.company_id=? GROUP BY r.id,r.pay_month,r.status,r.finalised_at,r.paid_at,r.payment_reference
            ORDER BY r.pay_month DESC
            """,companyId);
    }
    public Map<String,Object> run(int companyId,LocalDate month){
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT id,pay_month,status,finalised_at,paid_at,payment_reference FROM payroll_runs WHERE company_id=? AND pay_month=?",companyId,month);
        return rows.isEmpty()?null:rows.get(0);
    }
    public int insertRun(int companyId,LocalDate month,int actor){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO payroll_runs(company_id,pay_month,finalised_by) VALUES(?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,companyId);ps.setObject(2,month);ps.setInt(3,actor);return ps;},key);
        return key.getKey().intValue();
    }
    public int insertRecord(int runId,PayrollLine line,int payslipId){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("""
            INSERT INTO payroll_records(run_id,employee_id,employee_name,department,designation,base_salary,allowances,
            gross_pay,calendar_days,unpaid_days,lop_deduction,other_deductions,reimbursements,net_pay,payslip_id)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,runId);ps.setInt(2,line.getEmployeeId());ps.setString(3,line.getEmployeeName());ps.setString(4,line.getDepartment());ps.setString(5,line.getDesignation());
            ps.setBigDecimal(6,line.getBaseSalary());ps.setBigDecimal(7,line.getAllowances());ps.setBigDecimal(8,line.getGrossPay());
            ps.setInt(9,line.getCalendarDays());ps.setInt(10,line.getUnpaidDays());ps.setBigDecimal(11,line.getLopDeduction());
            ps.setBigDecimal(12,line.getOtherDeductions());ps.setBigDecimal(13,line.getReimbursements());ps.setBigDecimal(14,line.getNetPay());ps.setInt(15,payslipId);return ps;},key);
        return key.getKey().intValue();
    }
    public void reserveExpense(int recordId,int expenseId){jdbc.update("INSERT INTO payroll_claims(expense_id,payroll_record_id) VALUES(?,?)",expenseId,recordId);}
    public List<Map<String,Object>> runRecords(int companyId,int runId){
        return jdbc.queryForList("""
            SELECT p.*,r.pay_month,r.status FROM payroll_records p JOIN payroll_runs r ON p.run_id=r.id
            WHERE r.company_id=? AND r.id=? ORDER BY p.employee_name
            """,companyId,runId);
    }
    public List<Map<String,Object>> ownRecords(int companyId,int employeeId){
        return jdbc.queryForList("""
            SELECT p.*,r.pay_month,r.status,r.paid_at FROM payroll_records p JOIN payroll_runs r ON p.run_id=r.id
            WHERE r.company_id=? AND p.employee_id=? ORDER BY r.pay_month DESC
            """,companyId,employeeId);
    }
    public List<Map<String,Object>> reservedClaims(int companyId,int runId){
        return jdbc.queryForList("""
            SELECT x.id,x.employee_id,x.amount,x.status FROM payroll_claims pc
            JOIN expense_claims x ON pc.expense_id=x.id JOIN payroll_records p ON pc.payroll_record_id=p.id
            JOIN payroll_runs r ON p.run_id=r.id WHERE r.company_id=? AND r.id=?
            """,companyId,runId);
    }
    public boolean markPaid(int companyId,int runId,int actor,String reference){
        return jdbc.update("UPDATE payroll_runs SET status='PAID',paid_by=?,paid_at=CURRENT_TIMESTAMP,payment_reference=? WHERE company_id=? AND id=? AND status='FINALISED'",actor,reference,companyId,runId)==1;
    }
    public void payment(int companyId,int expenseId,BigDecimal amount,String method,String ref,int actorId){
        jdbc.update("INSERT INTO expense_payments(company_id,expense_id,amount,payment_method,payment_reference,paid_by) VALUES(?,?,?,?,?,?)",companyId,expenseId,amount,method,ref,actorId);
    }
}
