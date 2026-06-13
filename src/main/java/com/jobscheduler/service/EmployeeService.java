package com.jobscheduler.service;

import com.jobscheduler.model.Employee;
import com.jobscheduler.repository.EmployeeRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class EmployeeService {
    private final EmployeeRepository repository;

    public EmployeeService(EmployeeRepository repository) {
        this.repository = repository;
    }

    public List<Employee> list(boolean activeOnly) throws SQLException {
        return repository.findAll(activeOnly);
    }

    public Employee create(Employee employee) throws SQLException {
        validate(employee);
        if (employee.getRoleTitle() == null || employee.getRoleTitle().isBlank()) {
            employee.setRoleTitle("Staff");
        }
        if (employee.getMaxHoursPerWeek() <= 0) {
            employee.setMaxHoursPerWeek(40);
        }
        long id = repository.insert(employee);
        return repository.findById(id).orElseThrow();
    }

    public Employee update(long id, Employee employee) throws SQLException {
        repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        validate(employee);
        employee.setId(id);
        repository.update(employee);
        return repository.findById(id).orElseThrow();
    }

    public void delete(long id) throws SQLException {
        if (!repository.delete(id)) {
            throw new IllegalArgumentException("Employee not found");
        }
    }

    public Optional<Employee> get(long id) throws SQLException {
        return repository.findById(id);
    }

    private void validate(Employee employee) {
        if (employee.getName() == null || employee.getName().isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
    }
}
