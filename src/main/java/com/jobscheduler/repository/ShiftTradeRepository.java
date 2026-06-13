package com.jobscheduler.repository;

import com.jobscheduler.model.ShiftTrade;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ShiftTradeRepository {
    private final DataSource dataSource;

    public ShiftTradeRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<ShiftTrade> findAllActive() throws SQLException {
        String sql = """
                SELECT t.id, t.shift_id, t.requester_employee_id, t.target_employee_id, t.status,
                       er.name AS requester_name, et.name AS target_name,
                       s.shift_date, s.start_time, s.end_time
                FROM shift_trades t
                JOIN shifts s ON s.id = t.shift_id
                JOIN employees er ON er.id = t.requester_employee_id
                LEFT JOIN employees et ON et.id = t.target_employee_id
                WHERE t.status = 'PENDING'
                ORDER BY s.shift_date, s.start_time
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<ShiftTrade> list = new ArrayList<>();
            while (rs.next()) {
                ShiftTrade trade = map(rs);
                trade.setRequesterName(rs.getString("requester_name"));
                trade.setTargetName(rs.getString("target_name"));
                trade.setShiftDate(rs.getDate("shift_date").toString());
                trade.setStartTime(rs.getTime("start_time").toString().substring(0, 5));
                trade.setEndTime(rs.getTime("end_time").toString().substring(0, 5));
                list.add(trade);
            }
            return list;
        }
    }

    public Optional<ShiftTrade> findById(long id) throws SQLException {
        String sql = "SELECT id, shift_id, requester_employee_id, target_employee_id, status FROM shift_trades WHERE id = ?";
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

    public long insert(ShiftTrade trade) throws SQLException {
        String sql = "INSERT INTO shift_trades (shift_id, requester_employee_id, target_employee_id, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, trade.getShiftId());
            ps.setLong(2, trade.getRequesterEmployeeId());
            if (trade.getTargetEmployeeId() != null) {
                ps.setLong(3, trade.getTargetEmployeeId());
            } else {
                ps.setNull(3, java.sql.Types.BIGINT);
            }
            ps.setString(4, trade.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void updateStatus(long id, String status) throws SQLException {
        String sql = "UPDATE shift_trades SET status = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private ShiftTrade map(ResultSet rs) throws SQLException {
        ShiftTrade t = new ShiftTrade();
        t.setId(rs.getLong("id"));
        t.setShiftId(rs.getLong("shift_id"));
        t.setRequesterEmployeeId(rs.getLong("requester_employee_id"));
        long targetId = rs.getLong("target_employee_id");
        t.setTargetEmployeeId(rs.wasNull() ? null : targetId);
        t.setStatus(rs.getString("status"));
        return t;
    }
}
