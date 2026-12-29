package com.vinny.coreHr.repository;

import com.vinny.coreHr.dto.AssetRequestDTO;
import com.vinny.coreHr.model.Asset;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.sql.Statement;

@Repository
public class AssetRepository {
    private final JdbcTemplate jdbc;
    public AssetRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private static final String SELECT="""
        SELECT a.*,e.name AS employee_name FROM assets a
        LEFT JOIN employees e ON a.assigned_employee_id=e.id AND a.company_id=e.company_id
        """;
    private final RowMapper<Asset> mapper=(rs,n)->{
        Asset a=new Asset();
        a.setId(rs.getInt("id"));a.setAssetTag(rs.getString("asset_tag"));
        a.setAssetType(rs.getString("asset_type"));a.setAssetName(rs.getString("asset_name"));
        a.setConditionNote(rs.getString("condition_note"));a.setStatus(rs.getString("status"));
        a.setEmployeeId(rs.getObject("assigned_employee_id",Integer.class));a.setEmployeeName(rs.getString("employee_name"));
        a.setAssignedAt(rs.getObject("assigned_at",java.time.LocalDateTime.class));return a;
    };
    public List<Asset> list(int companyId,Integer employeeId){
        if(employeeId==null)return jdbc.query(SELECT+" WHERE a.company_id=? ORDER BY a.asset_tag",mapper,companyId);
        return jdbc.query(SELECT+" WHERE a.company_id=? AND a.assigned_employee_id=? ORDER BY a.asset_tag",mapper,companyId,employeeId);
    }
    public Asset find(int companyId,int id){
        List<Asset> list=jdbc.query(SELECT+" WHERE a.company_id=? AND a.id=?",mapper,companyId,id);
        return list.isEmpty()?null:list.get(0);
    }
    public int create(int companyId,AssetRequestDTO dto){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO assets(company_id,asset_tag,asset_type,asset_name,condition_note) VALUES(?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,companyId);ps.setString(2,dto.getAssetTag());ps.setString(3,dto.getAssetType());ps.setString(4,dto.getAssetName());ps.setString(5,dto.getConditionNote());return ps;},key);
        return key.getKey().intValue();
    }
    public void update(int companyId,int id,AssetRequestDTO dto){
        jdbc.update("UPDATE assets SET asset_tag=?,asset_type=?,asset_name=?,condition_note=?,status=? WHERE company_id=? AND id=?",
            dto.getAssetTag(),dto.getAssetType(),dto.getAssetName(),dto.getConditionNote(),dto.getStatus(),companyId,id);
    }
    public boolean assign(int companyId,int id,int employeeId,String condition){
        return jdbc.update("UPDATE assets SET assigned_employee_id=?,assigned_at=CURRENT_TIMESTAMP,status='ASSIGNED',condition_note=? WHERE company_id=? AND id=? AND status='AVAILABLE' AND assigned_employee_id IS NULL",
            employeeId,condition,companyId,id)==1;
    }
    public boolean returnAsset(int companyId,int id,String condition,String status){
        return jdbc.update("UPDATE assets SET assigned_employee_id=NULL,assigned_at=NULL,status=?,condition_note=? WHERE company_id=? AND id=? AND status='ASSIGNED' AND assigned_employee_id IS NOT NULL",
            status,condition,companyId,id)==1;
    }
    public int assignedCount(int companyId,int employeeId){
        return jdbc.queryForObject("SELECT COUNT(*) FROM assets WHERE company_id=? AND assigned_employee_id=?",Integer.class,companyId,employeeId);
    }
    public void history(int assetId,Integer employeeId,int actorId,String action,String condition){
        jdbc.update("INSERT INTO asset_history(asset_id,employee_id,actor_id,action,condition_note) VALUES(?,?,?,?,?)",assetId,employeeId,actorId,action,condition);
    }
    public List<Map<String,Object>> history(int companyId,int assetId){
        return jdbc.queryForList("""
            SELECT h.id,h.action,h.condition_note,h.created_at,e.name AS employee_name,u.name AS actor_name
            FROM asset_history h JOIN assets a ON h.asset_id=a.id
            JOIN employees u ON h.actor_id=u.id LEFT JOIN employees e ON h.employee_id=e.id
            WHERE a.company_id=? AND a.id=? ORDER BY h.id DESC
            """,companyId,assetId);
    }
}
