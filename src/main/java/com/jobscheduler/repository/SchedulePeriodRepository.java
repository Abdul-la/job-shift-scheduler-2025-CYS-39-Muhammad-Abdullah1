package com.jobscheduler.repository;

import com.jobscheduler.model.PeriodStatus;
import com.jobscheduler.model.SchedulePeriod;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Optional;

public class SchedulePeriodRepository {
    private final DataSource dataSource;

    public SchedulePeriodRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Optional<SchedulePeriod> findByWeekStart(LocalDate weekStart) throws SQLException {
        String sql = "SELECT id, week_start, week_end, status FROM schedule_periods WHERE week_start = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(weekStart));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(map(rs));
            }
        }
    }

    public Optional<SchedulePeriod> findById(long id) throws SQLException {
        String sql = "SELECT id, week_start, week_end, status FROM schedule_periods WHERE id = ?";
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

    public long insert(LocalDate weekStart, LocalDate weekEnd) throws SQLException {
        String sql = "INSERT INTO schedule_periods (week_start, week_end, status) VALUES (?, ?, 'DRAFT')";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(weekEnd));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void publish(long periodId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE schedule_periods SET status = 'PUBLISHED' WHERE id = ?")) {
            ps.setLong(1, periodId);
            ps.executeUpdate();
        }
    }

    public void unpublish(long periodId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE schedule_periods SET status = 'DRAFT' WHERE id = ?")) {
            ps.setLong(1, periodId);
            ps.executeUpdate();
        }
    }

    public long countByStatus(PeriodStatus status) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM schedule_periods WHERE status = ?")) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private SchedulePeriod map(ResultSet rs) throws SQLException {
        SchedulePeriod period = new SchedulePeriod();
        period.setId(rs.getLong("id"));
        period.setWeekStart(rs.getDate("week_start").toLocalDate().toString());
        period.setWeekEnd(rs.getDate("week_end").toLocalDate().toString());
        period.setStatus(PeriodStatus.fromString(rs.getString("status")));
        return period;
    }
}
