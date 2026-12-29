package com.vinny.coreHr.service;
import com.vinny.coreHr.model.Employee;
import com.vinny.coreHr.repository.AnalyticsRepository;
import org.springframework.stereotype.Service;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AnalyticsService {
    private final AnalyticsRepository repository;
    public AnalyticsService(AnalyticsRepository repository){this.repository=repository;}
    public Map<String,Object> analytics(Employee actor,LocalDate from,LocalDate to,String department){
        AuthService.requireAdmin(actor);
        LocalDate current=LocalDate.now().withDayOfMonth(1);
        from=from==null?current.minusMonths(5):from.withDayOfMonth(1);
        to=to==null?current:to.withDayOfMonth(1);
        if(to.isBefore(from)||ChronoUnit.MONTHS.between(from,to)>23)throw new IllegalArgumentException("Select up to 24 months, in chronological order.");
        if(department!=null){department=department.trim();if(department.isBlank())department=null;if(department!=null&&department.length()>100)throw new IllegalArgumentException("Invalid department.");}
        int companyId=actor.getCompanyId();
        List<Map<String,Object>> monthly=new ArrayList<>();
        for(LocalDate month=from;!month.isAfter(to);month=month.plusMonths(1)){
            LocalDate next=month.plusMonths(1);
            Map<String,Object> payments=repository.payments(companyId,department,month,next);
            monthly.add(Map.of("month",month.toString().substring(0,7),"approvedLeaveDays",repository.leaveDays(companyId,department,month,next.minusDays(1)),
                "reimbursements",payments.get("amount"),"paidClaims",payments.get("claims")));
        }
        return Map.of("headcount",repository.headcount(companyId,department),"leaveUtilization",repository.leaveUtilization(companyId,department,from,to.plusMonths(1).minusDays(1)),
            "monthly",monthly,"lifecycle",repository.lifecycleCounts(companyId,department),"unrecordedLegacyPayments",repository.legacyUnrecorded(companyId,department));
    }
}
