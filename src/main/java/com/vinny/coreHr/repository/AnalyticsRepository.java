package com.vinny.coreHr.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.*;
import java.math.BigDecimal;

@Repository
public class AnalyticsRepository {
    private final JdbcTemplate jdbc;
    public AnalyticsRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public List<Map<String,Object>> headcount(int companyId,String dept){
        return jdbc.queryForList("""
            SELECT e.department,COUNT(*) AS total,
                SUM(CASE WHEN l.state IN ('ACTIVE','ONBOARDING','OFFBOARDING') THEN 1 ELSE 0 END) AS employed,
                SUM(CASE WHEN e.active=TRUE AND e.password_reset_pending=FALSE THEN 1 ELSE 0 END) AS active_accounts
            FROM employees e JOIN employee_lifecycle l ON e.id=l.employee_id
            WHERE e.company_id=? AND (? IS NULL OR e.department=?)
            GROUP BY e.department ORDER BY e.department
            """,companyId,dept,dept);
    }
    public List<Map<String,Object>> leaveUtilization(int companyId,String dept,LocalDate from,LocalDate to){
        return jdbc.queryForList("""
            SELECT l.leave_type,SUM(DATEDIFF(LEAST(l.end_date,?),GREATEST(l.start_date,?))+1) AS approved_days,COUNT(*) AS requests
            FROM leave_requests l JOIN employees e ON l.employee_id=e.id
            WHERE e.company_id=? AND (? IS NULL OR e.department=?) AND l.status='HR_APPROVED'
            AND l.start_date<=? AND l.end_date>=?
            GROUP BY l.leave_type ORDER BY l.leave_type
            """,to,from,companyId,dept,dept,to,from);
    }
    public int leaveDays(int companyId,String dept,LocalDate start,LocalDate end){
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(DATEDIFF(LEAST(l.end_date,?),GREATEST(l.start_date,?))+1),0)
            FROM leave_requests l JOIN employees e ON l.employee_id=e.id
            WHERE e.company_id=? AND (? IS NULL OR e.department=?) AND l.status='HR_APPROVED' AND l.start_date<=? AND l.end_date>=?
            """,Integer.class,end,start,companyId,dept,dept,end,start);
    }
    public Map<String,Object> payments(int companyId,String dept,LocalDate start,LocalDate endExclusive){
        return jdbc.queryForMap("""
            SELECT COALESCE(SUM(p.amount),0) AS amount,COUNT(*) AS claims
            FROM expense_payments p JOIN expense_claims x ON p.expense_id=x.id JOIN employees e ON x.employee_id=e.id
            WHERE p.company_id=? AND (? IS NULL OR e.department=?) AND p.paid_at>=? AND p.paid_at<?
            """,companyId,dept,dept,start,endExclusive);
    }
    public int legacyUnrecorded(int companyId,String dept){
        return jdbc.queryForObject("""
            SELECT COUNT(*) FROM expense_claims x JOIN employees e ON x.employee_id=e.id
            LEFT JOIN expense_payments p ON x.id=p.expense_id
            WHERE e.company_id=? AND (? IS NULL OR e.department=?) AND x.status='REIMBURSED' AND p.expense_id IS NULL
            """,Integer.class,companyId,dept,dept);
    }
    public List<Map<String,Object>> lifecycleCounts(int companyId,String dept){
        return jdbc.queryForList("""
            SELECT l.state,COUNT(*) AS count FROM employee_lifecycle l JOIN employees e ON l.employee_id=e.id
            WHERE l.company_id=? AND (? IS NULL OR e.department=?) GROUP BY l.state ORDER BY l.state
            """,companyId,dept,dept);
    }
}
