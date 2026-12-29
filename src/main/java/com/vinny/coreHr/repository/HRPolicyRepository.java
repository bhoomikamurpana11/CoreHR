package com.vinny.coreHr.repository;
import com.vinny.coreHr.dto.HRPolicyDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;
@Repository
public class HRPolicyRepository {
    private final JdbcTemplate jdbc;
    public HRPolicyRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public HRPolicyDTO get(int companyId){
        List<HRPolicyDTO> rows=jdbc.query("SELECT leave_policy,expense_policy,payroll_policy FROM hr_policies WHERE company_id=?",(rs,n)->{
            HRPolicyDTO p=new HRPolicyDTO();p.setLeavePolicy(rs.getString(1));p.setExpensePolicy(rs.getString(2));p.setPayrollPolicy(rs.getString(3));return p;
        },companyId);
        if(!rows.isEmpty())return rows.get(0);
        HRPolicyDTO defaults=new HRPolicyDTO();
        defaults.setLeavePolicy("Casual, sick and earned leave are limited by your available balance. Unpaid leave has no paid leave deduction. Calendar days are counted. Manager review followed by HR approval is required. Paid balances are deducted only on HR approval. Overlapping requests are not permitted.");
        defaults.setExpensePolicy("Submit the business expense category, amount, date, description and any available receipt. The manager reviews, HR approves, and HR records reimbursement. Approved claims reserved for payroll are paid only when payroll is marked paid.");
        defaults.setPayrollPolicy("Monthly gross pay equals base salary plus allowances. Loss of Pay equals gross pay multiplied by approved unpaid days divided by calendar days in the month. Net pay subtracts Loss of Pay and configured deductions and adds eligible reimbursements. Finalised payroll is read-only; payment status is recorded separately.");
        return defaults;
    }
    public void save(int companyId,HRPolicyDTO dto){
        jdbc.update("""
            INSERT INTO hr_policies(company_id,leave_policy,expense_policy,payroll_policy) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE leave_policy=?,expense_policy=?,payroll_policy=?
            """,companyId,dto.getLeavePolicy(),dto.getExpensePolicy(),dto.getPayrollPolicy(),dto.getLeavePolicy(),dto.getExpensePolicy(),dto.getPayrollPolicy());
    }
}
