package com.jobscheduler.repository;

import com.jobscheduler.model.Assignment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AssignmentRepository {
    private final DataSource dataSource;

    public AssignmentRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Map<Long, List<Assignment>> findByPeriodId(long periodId) throws SQLException {
        String sql = """
                SELECT a.id, a.shift_id, a.employee_id, e.name AS employee_name, e.role_title AS employee_role
                FROM assignments a
                JOIN shifts s ON s.id = a.shift_id
                JOIN employees e ON e.id = a.employee_id
                WHERE s.period_id = ?
                ORDER BY a.shift_id, e.name
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, periodId);
            try (ResultSet rs = ps.executeQuery()) {
                Map<Long, List<Assignment>> byShift = new HashMap<>();
                while (rs.next()) {
                    Assignment assignment = map(rs);
                    byShift.computeIfAbsent(assignment.getShiftId(), ignored -> new ArrayList<>()).add(assignment);
                }
                return byShift;
            }
        }
    }

    public long insert(long shiftId, long employeeId) throws SQLException {
        String sql = "INSERT INTO assignments (shift_id, employee_id) VALUES (?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, shiftId);
            ps.setLong(2, employeeId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public boolean delete(long assignmentId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM assignments WHERE id = ?")) {
            ps.setLong(1, assignmentId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean exists(long shiftId, long employeeId) throws SQLException {
        String sql = "SELECT 1 FROM assignments WHERE shift_id = ? AND employee_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, shiftId);
            ps.setLong(2, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<AssignmentRow> findRowsForPeriod(long periodId) throws SQLException {
        String sql = """
                SELECT a.id AS assignment_id, a.shift_id, a.employee_id, e.name AS employee_name,
                       s.shift_date, s.start_time, s.end_time, e.max_hours_per_week
                FROM assignments a
                JOIN shifts s ON s.id = a.shift_id
                JOIN employees e ON e.id = a.employee_id
                WHERE s.period_id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, periodId);
            try (ResultSet rs = ps.executeQuery()) {
                List<AssignmentRow> rows = new ArrayList<>();
                while (rs.next()) {
                    AssignmentRow row = new AssignmentRow();
                    row.assignmentId = rs.getLong("assignment_id");
                    row.shiftId = rs.getLong("shift_id");
                    row.employeeId = rs.getLong("employee_id");
                    row.employeeName = rs.getString("employee_name");
                    row.shiftDate = rs.getDate("shift_date").toLocalDate();
                    row.startTime = rs.getTime("start_time").toLocalTime();
                    row.endTime = rs.getTime("end_time").toLocalTime();
                    row.maxHoursPerWeek = rs.getDouble("max_hours_per_week");
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    private Assignment map(ResultSet rs) throws SQLException {
        Assignment a = new Assignment();
        a.setId(rs.getLong("id"));
        a.setShiftId(rs.getLong("shift_id"));
        a.setEmployeeId(rs.getLong("employee_id"));
        a.setEmployeeName(rs.getString("employee_name"));
        a.setEmployeeRole(rs.getString("employee_role"));
        return a;
    }

    public static final class AssignmentRow {
        public long assignmentId;
        public long shiftId;
        public long employeeId;
        public String employeeName;
        public java.time.LocalDate shiftDate;
        public java.time.LocalTime startTime;
        public java.time.LocalTime endTime;
        public double maxHoursPerWeek;
    }
}
