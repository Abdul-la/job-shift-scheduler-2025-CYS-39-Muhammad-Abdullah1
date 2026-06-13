package com.jobscheduler.model;

public class DashboardSummary {
    private long activeEmployees;
    private long shiftTemplates;
    private long draftPeriods;
    private long publishedPeriods;
    private long openShiftSlots;
    private long conflictCount;

    public long getActiveEmployees() {
        return activeEmployees;
    }

    public void setActiveEmployees(long activeEmployees) {
        this.activeEmployees = activeEmployees;
    }

    public long getShiftTemplates() {
        return shiftTemplates;
    }

    public void setShiftTemplates(long shiftTemplates) {
        this.shiftTemplates = shiftTemplates;
    }

    public long getDraftPeriods() {
        return draftPeriods;
    }

    public void setDraftPeriods(long draftPeriods) {
        this.draftPeriods = draftPeriods;
    }

    public long getPublishedPeriods() {
        return publishedPeriods;
    }

    public void setPublishedPeriods(long publishedPeriods) {
        this.publishedPeriods = publishedPeriods;
    }

    public long getOpenShiftSlots() {
        return openShiftSlots;
    }

    public void setOpenShiftSlots(long openShiftSlots) {
        this.openShiftSlots = openShiftSlots;
    }

    public long getConflictCount() {
        return conflictCount;
    }

    public void setConflictCount(long conflictCount) {
        this.conflictCount = conflictCount;
    }
}
