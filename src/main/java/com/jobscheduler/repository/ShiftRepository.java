package com.jobscheduler.repository;

import com.jobscheduler.model.Shift;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ShiftRepository {
    private final DataSource dataSource;

    public ShiftRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Shift> findByPeriodId(long periodId) throws SQLException {
        String sql = """
                SELECT id, period_id, template_id, shift_date, start_time, end_time, role_required, headcount, notes
                FROM shifts WHERE period_id = ? ORDER BY shift_date, start_time
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, periodId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Shift> shifts = new ArrayList<>();
                while (rs.next()) {
                    shifts.add(map(rs));
                }
                return shifts;
            }
        }
    }

    public java.util.Optional<Shift> findById(long id) throws SQLException {
        String sql = """
                SELECT id, period_id, template_id, shift_date, start_time, end_time, role_required, headcount, notes
                FROM shifts WHERE id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return java.util.Optional.empty();
                }
                return java.util.Optional.of(map(rs));
            }
        }
    }

    public long insert(Shift shift) throws SQLException {
        String sql = """
                INSERT INTO shifts (period_id, template_id, shift_date, start_time, end_time, role_required, headcount, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, shift);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public boolean delete(long id) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM shifts WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public long countOpenSlots(long periodId) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(GREATEST(s.headcount - COALESCE(a.cnt, 0), 0)), 0)
                FROM shifts s
                LEFT JOIN (
                    SELECT shift_id, COUNT(*) AS cnt FROM assignments GROUP BY shift_id
                ) a ON a.shift_id = s.id
                WHERE s.period_id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, periodId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private void bind(PreparedStatement ps, Shift shift) throws SQLException {
        ps.setLong(1, shift.getPeriodId());
        if (shift.getTemplateId() == null) {
            ps.setNull(2, Types.BIGINT);
        } else {
            ps.setLong(2, shift.getTemplateId());
        }
        ps.setDate(3, Date.valueOf(LocalDate.parse(shift.getShiftDate())));
        ps.setTime(4, Time.valueOf(shift.getStartTime() + ":00"));
        ps.setTime(5, Time.valueOf(shift.getEndTime() + ":00"));
        ps.setString(6, shift.getRoleRequired());
        ps.setInt(7, shift.getHeadcount() <= 0 ? 1 : shift.getHeadcount());
        ps.setString(8, shift.getNotes());
    }

    private Shift map(ResultSet rs) throws SQLException {
        Shift shift = new Shift();
        shift.setId(rs.getLong("id"));
        shift.setPeriodId(rs.getLong("period_id"));
        long templateId = rs.getLong("template_id");
        if (!rs.wasNull()) {
            shift.setTemplateId(templateId);
        }
        shift.setShiftDate(rs.getDate("shift_date").toLocalDate().toString());
        shift.setStartTime(rs.getTime("start_time").toLocalTime().toString().substring(0, 5));
        shift.setEndTime(rs.getTime("end_time").toLocalTime().toString().substring(0, 5));
        shift.setRoleRequired(rs.getString("role_required"));
        shift.setHeadcount(rs.getInt("headcount"));
        shift.setNotes(rs.getString("notes"));
        return shift;
    }
}
