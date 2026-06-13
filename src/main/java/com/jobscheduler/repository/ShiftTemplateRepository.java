package com.jobscheduler.repository;

import com.jobscheduler.model.ShiftTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ShiftTemplateRepository {
    private final DataSource dataSource;

    public ShiftTemplateRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<ShiftTemplate> findAll() throws SQLException {
        String sql = "SELECT id, name, start_time, end_time, role_required, color FROM shift_templates ORDER BY start_time";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<ShiftTemplate> list = new ArrayList<>();
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        }
    }

    public Optional<ShiftTemplate> findById(long id) throws SQLException {
        String sql = "SELECT id, name, start_time, end_time, role_required, color FROM shift_templates WHERE id = ?";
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

    public long insert(ShiftTemplate template) throws SQLException {
        String sql = "INSERT INTO shift_templates (name, start_time, end_time, role_required, color) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, template);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void update(ShiftTemplate template) throws SQLException {
        String sql = "UPDATE shift_templates SET name = ?, start_time = ?, end_time = ?, role_required = ?, color = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, template);
            ps.setLong(6, template.getId());
            ps.executeUpdate();
        }
    }

    public boolean delete(long id) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM shift_templates WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public long count() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM shift_templates");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private void bind(PreparedStatement ps, ShiftTemplate template) throws SQLException {
        ps.setString(1, template.getName());
        ps.setTime(2, Time.valueOf(template.getStartTime() + ":00"));
        ps.setTime(3, Time.valueOf(template.getEndTime() + ":00"));
        ps.setString(4, template.getRoleRequired());
        ps.setString(5, template.getColor() == null ? "#3b82f6" : template.getColor());
    }

    private ShiftTemplate map(ResultSet rs) throws SQLException {
        ShiftTemplate t = new ShiftTemplate();
        t.setId(rs.getLong("id"));
        t.setName(rs.getString("name"));
        t.setStartTime(rs.getTime("start_time").toLocalTime().toString().substring(0, 5));
        t.setEndTime(rs.getTime("end_time").toLocalTime().toString().substring(0, 5));
        t.setRoleRequired(rs.getString("role_required"));
        t.setColor(rs.getString("color"));
        return t;
    }
}
