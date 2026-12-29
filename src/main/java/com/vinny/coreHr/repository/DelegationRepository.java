package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.ApprovalDelegation;
import com.vinny.coreHr.dto.DelegationRequestDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.sql.Statement;
import java.util.*;

@Repository
public class DelegationRepository {
    private final JdbcTemplate jdbc;
    public DelegationRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private static final String SELECT="""
        SELECT d.*,a.name AS delegator_name,b.name AS delegate_name
        FROM approval_delegations d JOIN employees a ON d.delegator_id=a.id
        JOIN employees b ON d.delegate_id=b.id
        """;
    private final RowMapper<ApprovalDelegation> mapper=(rs,n)->{
        ApprovalDelegation d=new ApprovalDelegation();d.setId(rs.getInt("id"));d.setDelegatorId(rs.getInt("delegator_id"));d.setDelegateId(rs.getInt("delegate_id"));
        d.setDelegatorName(rs.getString("delegator_name"));d.setDelegateName(rs.getString("delegate_name"));d.setApprovalType(rs.getString("approval_type"));
        d.setStartsAt(rs.getObject("starts_at",LocalDateTime.class));d.setEndsAt(rs.getObject("ends_at",LocalDateTime.class));
        d.setRevoked(rs.getBoolean("revoked"));return d;
    };
    public List<ApprovalDelegation> list(int companyId,Integer employeeId){
        if(employeeId==null)return jdbc.query(SELECT+" WHERE d.company_id=? ORDER BY d.id DESC",mapper,companyId);
        return jdbc.query(SELECT+" WHERE d.company_id=? AND (d.delegator_id=? OR d.delegate_id=?) ORDER BY d.id DESC",mapper,companyId,employeeId,employeeId);
    }
    public ApprovalDelegation find(int companyId,int id){
        List<ApprovalDelegation> rows=jdbc.query(SELECT+" WHERE d.company_id=? AND d.id=?",mapper,companyId,id);
        return rows.isEmpty()?null:rows.get(0);
    }
    public int create(int companyId,int delegator,DelegationRequestDTO dto){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO approval_delegations(company_id,delegator_id,delegate_id,approval_type,starts_at,ends_at) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,companyId);ps.setInt(2,delegator);ps.setInt(3,dto.getDelegateId());ps.setString(4,dto.getApprovalType());ps.setObject(5,dto.getStartsAt());ps.setObject(6,dto.getEndsAt());return ps;},key);
        return key.getKey().intValue();
    }
    public boolean overlapping(int companyId,int managerId,int delegateId,DelegationRequestDTO dto){
        // No overlapping outgoing delegation or delegation chains for the same approval type.
        return jdbc.queryForObject("""
            SELECT COUNT(*) FROM approval_delegations WHERE company_id=? AND revoked=FALSE
            AND starts_at<? AND ends_at>? AND (approval_type=? OR approval_type='BOTH' OR ?='BOTH')
            AND (delegator_id=? OR delegate_id=? OR delegator_id=?)
            """,Integer.class,companyId,dto.getEndsAt(),dto.getStartsAt(),dto.getApprovalType(),dto.getApprovalType(),
            managerId,managerId,delegateId)>0;
    }
    public boolean revoke(int companyId,int id){return jdbc.update("UPDATE approval_delegations SET revoked=TRUE WHERE company_id=? AND id=? AND revoked=FALSE",companyId,id)==1;}
    public Integer delegateFor(int companyId,int managerId,String type,LocalDateTime now){
        List<Integer> result=jdbc.queryForList("""
            SELECT d.delegate_id FROM approval_delegations d
            JOIN employees e ON d.delegate_id=e.id AND d.company_id=e.company_id
            WHERE d.company_id=? AND d.delegator_id=? AND d.revoked=FALSE
            AND d.starts_at<=? AND d.ends_at>? AND (d.approval_type=? OR d.approval_type='BOTH')
            AND e.role_id=3 AND e.active=TRUE AND e.password_reset_pending=FALSE
            ORDER BY d.id LIMIT 1
            """,Integer.class,companyId,managerId,now,now,type);
        return result.isEmpty()?null:result.get(0);
    }
    public List<Integer> delegatorsFor(int companyId,int delegate,String type,LocalDateTime now){
        return jdbc.queryForList("""
            SELECT DISTINCT d.delegator_id FROM approval_delegations d
            JOIN employees e ON d.delegator_id=e.id AND d.company_id=e.company_id
            WHERE d.company_id=? AND d.delegate_id=? AND d.revoked=FALSE
            AND d.starts_at<=? AND d.ends_at>? AND (d.approval_type=? OR d.approval_type='BOTH')
            AND e.role_id IN (1,2,3) AND e.active=TRUE AND e.password_reset_pending=FALSE
            """,Integer.class,companyId,delegate,now,now,type);
    }
    public void preventOffboardedDelegations(int companyId,int employeeId){
        jdbc.update("UPDATE approval_delegations SET revoked=TRUE WHERE company_id=? AND (delegator_id=? OR delegate_id=?) AND revoked=FALSE",companyId,employeeId,employeeId);
    }
}
