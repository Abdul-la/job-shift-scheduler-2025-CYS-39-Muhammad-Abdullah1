package com.jobscheduler.model;

public enum PeriodStatus {
    DRAFT,
    PUBLISHED;

    public static PeriodStatus fromString(String value) {
        return PeriodStatus.valueOf(value.trim().toUpperCase());
    }
}
