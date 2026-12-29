package com.vinny.coreHr.service;

import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class DashboardService {
    private final EmployeeRepository employees;
    private final WorkflowRepository workflow;
    private final ActivityRepository activity;
    private final WorkflowService workflows;
    public DashboardService(EmployeeRepository employees,WorkflowRepository workflow,ActivityRepository activity,WorkflowService workflows){this.employees=employees;this.workflow=workflow;this.activity=activity;this.workflows=workflows;}
    public Map<String,Object> dashboard(Employee actor){
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("balance",workflow.balances(actor.getId()));
        result.put("ownLeaves",workflow.leaves(actor,true).size());
        result.put("ownExpenses",workflow.expenses(actor,true).size());
        int unread=0;for(Map<String,Object> n:activity.notifications(actor.getId()))if(!Boolean.TRUE.equals(n.get("is_read"))&&!Objects.equals(n.get("is_read"),1))unread++;
        result.put("unreadNotifications",unread);
        if(AuthService.admin(actor)||"MANAGER".equals(actor.getRole())){
            List<Employee> list=employees.list(actor.getCompanyId(),AuthService.admin(actor)?null:actor.getId(),null,null,null,null);
            Map<String,Integer> departments=new TreeMap<>(),statuses=new TreeMap<>();
            Map<Integer,Employee> byId=new HashMap<>();
            for(Employee e:list){byId.put(e.getId(),e);departments.merge(e.getDepartment(),1,Integer::sum);statuses.merge(e.getAccountStatus(),1,Integer::sum);}
            result.put("totalEmployees",list.size());result.put("departments",departments);result.put("onboarding",statuses);
            int pendingLeaves=0,pendingExpenses=0;
            for(LeaveRequest l:workflows.leaves(actor,false)){
                if(l.getEmployeeId()==actor.getId())continue;
                Employee owner=byId.get(l.getEmployeeId());
                if(("PENDING".equals(l.getStatus())&&Objects.equals(l.getApproverId(),actor.getId()))
                    ||("MANAGER_APPROVED".equals(l.getStatus())&&AuthService.admin(actor)))pendingLeaves++;
            }
            for(ExpenseClaim e:workflows.expenses(actor,false)){
                if(e.getEmployeeId()==actor.getId())continue;
                Employee owner=byId.get(e.getEmployeeId());
                if(("SUBMITTED".equals(e.getStatus())&&Objects.equals(e.getApproverId(),actor.getId()))
                    ||(List.of("MANAGER_APPROVED","HR_APPROVED").contains(e.getStatus())&&AuthService.admin(actor)&&!e.isPayrollReserved()))pendingExpenses++;
            }
            result.put("pendingLeaves",pendingLeaves);result.put("pendingExpenses",pendingExpenses);
        }
        return result;
    }
    public List<Map<String,Object>> notifications(Employee actor){return activity.notifications(actor.getId());}
    public void read(Employee actor,int id){activity.markRead(actor.getId(),id);}
    public List<Map<String,Object>> audit(Employee actor){AuthService.requireAdmin(actor);return activity.auditList(actor.getCompanyId());}
}
