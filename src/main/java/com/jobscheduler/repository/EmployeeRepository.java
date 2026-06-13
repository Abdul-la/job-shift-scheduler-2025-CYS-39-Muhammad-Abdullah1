package com.jobscheduler.repository;

import com.jobscheduler.model.Employee;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EmployeeRepository {
    private final DataSource dataSource;

    public EmployeeRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Employee> findAll(boolean activeOnly) throws SQLException {
        String sql = activeOnly
                ? "SELECT id, name, email, role_title, max_hours_per_week, hourly_rate, active FROM employees WHERE active = 1 ORDER BY name"
                : "SELECT id, name, email, role_title, max_hours_per_week, hourly_rate, active FROM employees ORDER BY name";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Employee> list = new ArrayList<>();
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        }
    }

    public Optional<Employee> findById(long id) throws SQLException {
        String sql = "SELECT id, name, email, role_title, max_hours_per_week, hourly_rate, active FROM employees WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(map(rs));
            }
        }
    }

    public long insert(Employee employee) throws SQLException {
        String sql = "INSERT INTO employees (name, email, role_title, max_hours_per_week, hourly_rate, active) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, employee.getName());
            ps.setString(2, employee.getEmail());
            ps.setString(3, employee.getRoleTitle());
            ps.setDouble(4, employee.getMaxHoursPerWeek());
            ps.setDouble(5, employee.getHourlyRate());
            ps.setBoolean(6, employee.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void update(Employee employee) throws SQLException {
        String sql = "UPDATE employees SET name = ?, email = ?, role_title = ?, max_hours_per_week = ?, hourly_rate = ?, active = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employee.getName());
            ps.setString(2, employee.getEmail());
            ps.setString(3, employee.getRoleTitle());
            ps.setDouble(4, employee.getMaxHoursPerWeek());
            ps.setDouble(5, employee.getHourlyRate());
            ps.setBoolean(6, employee.isActive());
            ps.setLong(7, employee.getId());
            ps.executeUpdate();
        }
    }

    public boolean delete(long id) throws SQLException {
        String sql = "DELETE FROM employees WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public long countActive() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM employees WHERE active = 1");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private Employee map(ResultSet rs) throws SQLException {
        Employee e = new Employee();
        e.setId(rs.getLong("id"));
        e.setName(rs.getString("name"));
        e.setEmail(rs.getString("email"));
        e.setRoleTitle(rs.getString("role_title"));
        e.setMaxHoursPerWeek(rs.getDouble("max_hours_per_week"));
        e.setHourlyRate(rs.getDouble("hourly_rate"));
        e.setActive(rs.getBoolean("active"));
        return e;
    }
}
