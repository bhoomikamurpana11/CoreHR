package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.Employee;
import com.vinny.coreHr.dto.EmployeeRequestDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.Statement;
import java.util.*;

@Repository
public class EmployeeRepository {
    private final JdbcTemplate jdbc;
    public EmployeeRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // Self join: each employee may have one reporting manager.
    private static final String SELECT = """
        SELECT e.id,e.company_id,c.company_name,e.name,e.email,e.phone,e.department,e.designation,
               e.manager_id,m.name AS manager_name,e.role_id,r.name AS role,e.active,
               e.password_reset_pending,e.auth_version,e.created_at
        FROM employees e JOIN companies c ON e.company_id=c.company_id
        JOIN roles r ON e.role_id=r.id
        LEFT JOIN employees m ON e.manager_id=m.id AND e.company_id=m.company_id
        """;
    private final RowMapper<Employee> rowMapper = (rs,n) -> {
        Employee e = new Employee();
        e.setId(rs.getInt("id")); e.setCompanyId(rs.getInt("company_id")); e.setCompanyName(rs.getString("company_name"));
        e.setName(rs.getString("name")); e.setEmail(rs.getString("email")); e.setPhone(rs.getString("phone"));
        e.setDepartment(rs.getString("department")); e.setDesignation(rs.getString("designation"));
        e.setManagerId(rs.getObject("manager_id",Integer.class)); e.setManagerName(rs.getString("manager_name"));
        e.setRoleId(rs.getInt("role_id")); e.setRole(rs.getString("role")); e.setActive(rs.getBoolean("active"));
        e.setPasswordResetPending(rs.getBoolean("password_reset_pending")); e.setAuthVersion(rs.getInt("auth_version")); e.setCreatedAt(rs.getObject("created_at", java.time.LocalDateTime.class));
        return e;
    };
    public Employee findByEmail(String email) {
        List<Employee> list = jdbc.query(SELECT+" WHERE e.email=?", rowMapper,email);
        return list.isEmpty()?null:list.get(0);
    }
    public Employee findById(int companyId,int id) {
        List<Employee> list = jdbc.query(SELECT+" WHERE e.company_id=? AND e.id=?", rowMapper,companyId,id);
        return list.isEmpty()?null:list.get(0);
    }
    public String password(int id) {
        return jdbc.queryForObject("SELECT password_hash FROM employees WHERE id=?",String.class,id);
    }
    public int roleId(String role) {
        List<Integer> ids=jdbc.queryForList("SELECT id FROM roles WHERE name=?",Integer.class,role);
        return ids.isEmpty()?0:ids.get(0);
    }
    public void lockCompany(int companyId) {
        jdbc.queryForObject("SELECT company_id FROM companies WHERE company_id=? FOR UPDATE",Integer.class,companyId);
    }
    public int create(int companyId, EmployeeRequestDTO e,int roleId,String hash) {
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps=con.prepareStatement("INSERT INTO employees(company_id,name,email,phone,department,designation,manager_id,role_id,password_hash) VALUES(?,?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1,companyId); ps.setString(2,e.getName()); ps.setString(3,e.getEmail()); ps.setString(4,e.getPhone());
            ps.setString(5,e.getDepartment()); ps.setString(6,e.getDesignation()); ps.setObject(7,e.getManagerId()); ps.setInt(8,roleId); ps.setString(9,hash);
            return ps;
        },key);
        int id=key.getKey().intValue();
        jdbc.update("INSERT INTO leave_balances(employee_id) VALUES(?)",id);
        return id;
    }
    public void update(int companyId,int id,EmployeeRequestDTO e,int roleId) {
        jdbc.update("UPDATE employees SET name=?,email=?,phone=?,department=?,designation=?,manager_id=?,role_id=? WHERE company_id=? AND id=?",
            e.getName(),e.getEmail(),e.getPhone(),e.getDepartment(),e.getDesignation(),e.getManagerId(),roleId,companyId,id);
    }
    public void setActive(int companyId,int id,boolean active) {
        jdbc.update("UPDATE employees SET active=?,auth_version=auth_version+1 WHERE company_id=? AND id=?",active,companyId,id);
    }
    public void reissuePassword(int id,String hash) {
        jdbc.update("UPDATE employees SET password_hash=?,auth_version=auth_version+1 WHERE id=? AND password_reset_pending=TRUE",hash,id);
    }
    public void resetPassword(int id,String hash) {
        jdbc.update("UPDATE employees SET password_hash=?,password_reset_pending=FALSE,auth_version=auth_version+1 WHERE id=?",hash,id);
    }
    public List<Employee> list(int companyId,Integer managerId,String search,String department,String designation,String role) {
        StringBuilder sql=new StringBuilder(SELECT+" WHERE e.company_id=?");
        List<Object> args=new ArrayList<>(); args.add(companyId);
        if(managerId!=null){sql.append(" AND e.manager_id=?");args.add(managerId);}
        if(search!=null&&!search.isBlank()){sql.append(" AND (e.name LIKE ? OR e.email LIKE ?)");args.add("%"+search.trim()+"%");args.add("%"+search.trim()+"%");}
        if(department!=null&&!department.isBlank()){sql.append(" AND e.department=?");args.add(department);}
        if(designation!=null&&!designation.isBlank()){sql.append(" AND e.designation=?");args.add(designation);}
        if(role!=null&&!role.isBlank()){sql.append(" AND r.name=?");args.add(role);}
        sql.append(" ORDER BY e.name,e.id");
        return jdbc.query(sql.toString(),rowMapper,args.toArray());
    }
}
