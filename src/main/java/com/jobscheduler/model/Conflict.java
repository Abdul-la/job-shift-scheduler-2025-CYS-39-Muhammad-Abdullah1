package com.jobscheduler.model;

public class Conflict {
    private String type;
    private String message;
    private Long employeeId;
    private String employeeName;

    public Conflict() {
    }

    public Conflict(String type, String message, Long employeeId, String employeeName) {
        this.type = type;
        this.message = message;
        this.employeeId = employeeId;
        this.employeeName = employeeName;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }
}
