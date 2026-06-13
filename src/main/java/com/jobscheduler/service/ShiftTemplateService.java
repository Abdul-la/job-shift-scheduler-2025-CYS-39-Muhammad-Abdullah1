package com.jobscheduler.service;

import com.jobscheduler.model.ShiftTemplate;
import com.jobscheduler.repository.ShiftTemplateRepository;
import com.jobscheduler.util.DateUtil;

import java.sql.SQLException;
import java.util.List;

public class ShiftTemplateService {
    private final ShiftTemplateRepository repository;

    public ShiftTemplateService(ShiftTemplateRepository repository) {
        this.repository = repository;
    }

    public List<ShiftTemplate> list() throws SQLException {
        return repository.findAll();
    }

    public ShiftTemplate create(ShiftTemplate template) throws SQLException {
        validate(template);
        long id = repository.insert(template);
        return repository.findById(id).orElseThrow();
    }

    public ShiftTemplate update(long id, ShiftTemplate template) throws SQLException {
        repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Template not found"));
        validate(template);
        template.setId(id);
        repository.update(template);
        return repository.findById(id).orElseThrow();
    }

    public void delete(long id) throws SQLException {
        if (!repository.delete(id)) {
            throw new IllegalArgumentException("Template not found");
        }
    }

    private void validate(ShiftTemplate template) {
        if (template.getName() == null || template.getName().isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        DateUtil.parseTime(template.getStartTime());
        DateUtil.parseTime(template.getEndTime());
    }
}
