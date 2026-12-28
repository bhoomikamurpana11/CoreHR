package com.vinny.coreHr.repository;

import com.vinny.coreHr.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;

@Repository
public class AuthRepository {

    @Autowired
    JdbcTemplate jdbcTemplate;

    RowMapper<User> UserRowMapper = (ResultSet rs , int rowNum) -> {
        User user = new User();

        user.setId(rs.getInt("company_id"));
        user.setName(rs.getString("company_name"));
        user.setEmail(rs.getString("email"));
        return user;
    };

    public User findByEmail (String email)
    {
        String sql = "SELECT company_id, company_name , email " +
                "FROM companies " +
                "WHERE email=?";
        try {
            User user = jdbcTemplate.queryForObject(sql,UserRowMapper,email);
            return user;
        } catch(EmptyResultDataAccessException e) {
            return null;
        }
    }

    public int registerRequest(String company_name  , String email)
    {
        String query = "INSERT INTO companies(company_name, email)" +
                "VALUES (?,?)";
        org.springframework.jdbc.support.GeneratedKeyHolder key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            var ps = con.prepareStatement(query, java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, company_name);
            ps.setString(2, email);
            return ps;
        }, key);
        return key.getKey().intValue();
    }

}
