package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class HRAssistantService {
    private final AIService ai;
    private final HRPolicyRepository policies;
    private final WorkflowRepository workflow;
    private final PayrollRepository payroll;
    private final LifecycleRepository lifecycle;
    private final EmployeeService employees;
    private final ActivityService activity;
    public HRAssistantService(AIService ai,HRPolicyRepository policies,WorkflowRepository workflow,PayrollRepository payroll,LifecycleRepository lifecycle,EmployeeService employees,ActivityService activity){
        this.ai=ai;this.policies=policies;this.workflow=workflow;this.payroll=payroll;this.lifecycle=lifecycle;this.employees=employees;this.activity=activity;
    }
    public boolean enabled(){return ai.enabled();}
    public HRPolicyDTO policy(Employee actor){return policies.get(actor.getCompanyId());}
    @Transactional
    public void updatePolicy(Employee actor,HRPolicyDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);
        dto.setLeavePolicy(AuthService.required(dto.getLeavePolicy(),3000,"Leave policy"));dto.setExpensePolicy(AuthService.required(dto.getExpensePolicy(),3000,"Expense policy"));
        dto.setPayrollPolicy(AuthService.required(dto.getPayrollPolicy(),3000,"Payroll policy"));
        policies.save(actor.getCompanyId(),dto);
        activity.audit(actor,"HR_POLICY_UPDATED","POLICY",actor.getCompanyId(),null,"HR policies updated");
    }
    public Map<String,Object> ask(Employee actor,ChatRequestDTO dto){
        String question=AuthService.required(dto.getQuestion(),600,"Question");
        String topic=dto.isAllowAI()?ai.classify(question):null;
        boolean powered=topic!=null&&!topic.equals("UNKNOWN");
        if(!powered)topic=localTopic(question);
        HRPolicyDTO policy=policies.get(actor.getCompanyId());
        String answer;
        String link="";
        // The topic is an allowlist, not a SQL query. Every private read uses current employee ID.
        switch(topic){
            case "LEAVE_BALANCE" -> {
                Map<String,Object> b=workflow.balances(actor.getId());
                answer="Your current leave balances: Casual "+b.get("casual")+" days, Sick "+b.get("sick")+" days, Earned "+b.get("earned")+" days. Pending requests are reserved but not yet deducted.";
                link="leaves";
            }
            case "LEAVE_STATUS" -> {
                StringBuilder text=new StringBuilder("Your latest leave requests:");
                List<LeaveRequest> recent=workflow.leaves(actor,true);
                if(recent.isEmpty())text.append(" None submitted.");
                for(int i=0;i<Math.min(5,recent.size());i++){LeaveRequest l=recent.get(i);text.append("\n#").append(l.getId()).append(" ").append(l.getLeaveType()).append(" ").append(l.getStartDate()).append(" to ").append(l.getEndDate()).append(" — ").append(l.getStatus().replace('_',' '));}
                answer=text.toString();link="leaves";
            }
            case "LEAVE_POLICY" -> {answer=policy.getLeavePolicy();link="leaves";}
            case "EXPENSE_STATUS" -> {
                StringBuilder text=new StringBuilder("Your latest expense claims:");
                List<ExpenseClaim> recent=workflow.expenses(actor,true);
                if(recent.isEmpty())text.append(" None submitted.");
                for(int i=0;i<Math.min(5,recent.size());i++){ExpenseClaim x=recent.get(i);text.append("\n#").append(x.getId()).append(" ").append(x.getCategory()).append(" — INR ").append(x.getAmount()).append(" — ").append(x.getStatus().replace('_',' '));if(payroll.reservedExpense(x.getId())&&"HR_APPROVED".equals(x.getStatus()))text.append(" (reserved in payroll)");}
                answer=text.toString();link="expenses";
            }
            case "EXPENSE_POLICY" -> {answer=policy.getExpensePolicy();link="expenses";}
            case "PAYROLL" -> {
                List<Map<String,Object>> records=payroll.ownRecords(actor.getCompanyId(),actor.getId());
                if(records.isEmpty())answer="No finalised payroll statement is available for your account yet.";
                else {Map<String,Object> r=records.get(0);answer="Your most recent payroll ("+r.get("pay_month")+"): gross pay INR "+r.get("gross_pay")+", Loss of Pay INR "+r.get("lop_deduction")+", deductions INR "+r.get("other_deductions")+", reimbursements INR "+r.get("reimbursements")+", net pay INR "+r.get("net_pay")+". Status: "+r.get("status")+".";}
                link="payroll";
            }
            case "PAYSLIP" -> {
                List<Map<String,Object>> slips=workflow.payslips(actor.getId());
                answer=slips.isEmpty()?"No payslip is available yet.":"You have "+slips.size()+" payslip(s). The most recent is for "+slips.get(0).get("pay_month")+". Open Payslips to download your own PDF.";
                link="payslips";
            }
            case "PAYROLL_POLICY" -> {answer=policy.getPayrollPolicy();link="payroll";}
            case "ONBOARDING" -> {
                List<LifecycleTask> tasks=lifecycle.tasks(actor.getId());
                long completed=tasks.stream().filter(t->"COMPLETED".equals(t.getStatus())).count();
                answer="Your employment status is "+lifecycle.state(actor.getId())+". Checklist tasks completed: "+completed+" of "+tasks.size()+". Open My lifecycle to see the next task.";
                link="my-lifecycle";
            }
            default -> answer="I can help with your own leave balances and requests, expense claims, payroll, payslips and onboarding, or company HR policies. I cannot retrieve another employee’s records or perform approvals. Contact HR for other questions.";
        }
        return Map.of("answer",answer,"topic",topic,"source",powered?"AI intent + authorised Hirearchy records":"Hirearchy records and policy","page",link);
    }
    public static String localTopic(String question){
        String q=question.toLowerCase(Locale.ROOT);
        if(q.contains("onboard")||q.contains("offboard")||q.contains("checklist"))return "ONBOARDING";
        if(q.contains("payslip")||q.contains("pay slip")||q.contains("salary slip"))return "PAYSLIP";
        if(q.contains("leave")||q.contains("holiday")||q.contains("vacation")){
            if(q.contains("balance")||q.contains("remaining")||q.contains("left")||q.contains("how many")||q.contains("available"))return "LEAVE_BALANCE";
            if(q.contains("status")||q.contains("request")||q.contains("approved")||q.contains("pending"))return "LEAVE_STATUS";
            if(q.contains("pay")&&q.contains("unpaid")&&q.contains("calculation"))return "PAYROLL_POLICY";
            return "LEAVE_POLICY";
        }
        if(q.contains("expense")||q.contains("reimburs")||q.contains("claim")){
            if(q.contains("policy")||q.contains("how")||q.contains("receipt"))return "EXPENSE_POLICY";
            return "EXPENSE_STATUS";
        }
        if(q.contains("salary")||q.contains("payroll")||q.contains("net pay")||q.contains("lop")){
            return q.contains("policy")||q.contains("calculate")||q.contains("formula")?"PAYROLL_POLICY":"PAYROLL";
        }
        return "UNKNOWN";
    }
}
