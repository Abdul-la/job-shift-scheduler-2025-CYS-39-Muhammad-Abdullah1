package com.jobscheduler.model;

import java.util.ArrayList;
import java.util.List;

public class WeekSchedule {
    private SchedulePeriod period;
    private List<Employee> employees = new ArrayList<>();
    private List<Shift> shifts = new ArrayList<>();
    private List<Conflict> conflicts = new ArrayList<>();
    private double estimatedCost;

    public double getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(double estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    public SchedulePeriod getPeriod() {
        return period;
    }

    public void setPeriod(SchedulePeriod period) {
        this.period = period;
    }

    public List<Employee> getEmployees() {
        return employees;
    }

    public void setEmployees(List<Employee> employees) {
        this.employees = employees;
    }

    public List<Shift> getShifts() {
        return shifts;
    }

    public void setShifts(List<Shift> shifts) {
        this.shifts = shifts;
    }

    public List<Conflict> getConflicts() {
        return conflicts;
    }

    public void setConflicts(List<Conflict> conflicts) {
        this.conflicts = conflicts;
    }
}
