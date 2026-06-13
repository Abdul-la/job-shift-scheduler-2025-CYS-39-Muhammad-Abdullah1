package com.jobscheduler.repository;

import com.jobscheduler.model.TimeOffRequest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class TimeOffRequestRepository {
    private final DataSource dataSource;

    public TimeOffRequestRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<TimeOffRequest> findByPeriod(String start, String end) throws SQLException {
        String sql = """
                SELECT id, employee_id, request_date, reason, status
                FROM time_off_requests
                WHERE request_date >= ? AND request_date <= ? AND status = 'APPROVED'
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, start);
            ps.setString(2, end);
            try (ResultSet rs = ps.executeQuery()) {
                List<TimeOffRequest> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(map(rs));
                }
                return list;
            }
        }
    }

    public List<TimeOffRequest> findAll() throws SQLException {
        String sql = "SELECT id, employee_id, request_date, reason, status FROM time_off_requests ORDER BY request_date DESC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<TimeOffRequest> list = new ArrayList<>();
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        }
    }

    public long insert(TimeOffRequest req) throws SQLException {
        String sql = "INSERT INTO time_off_requests (employee_id, request_date, reason, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, req.getEmployeeId());
            ps.setString(2, req.getRequestDate());
            ps.setString(3, req.getReason());
            ps.setString(4, req.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public boolean delete(long id) throws SQLException {
        String sql = "DELETE FROM time_off_requests WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private TimeOffRequest map(ResultSet rs) throws SQLException {
        TimeOffRequest req = new TimeOffRequest();
        req.setId(rs.getLong("id"));
        req.setEmployeeId(rs.getLong("employee_id"));
        req.setRequestDate(rs.getDate("request_date").toString());
        req.setReason(rs.getString("reason"));
        req.setStatus(rs.getString("status"));
        return req;
    }
}
