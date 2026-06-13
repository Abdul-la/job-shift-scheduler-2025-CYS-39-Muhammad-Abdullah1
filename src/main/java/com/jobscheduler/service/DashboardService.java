package com.jobscheduler.service;

import com.jobscheduler.model.DashboardSummary;
import com.jobscheduler.model.PeriodStatus;
import com.jobscheduler.repository.EmployeeRepository;
import com.jobscheduler.repository.SchedulePeriodRepository;
import com.jobscheduler.repository.ShiftRepository;
import com.jobscheduler.repository.ShiftTemplateRepository;
import com.jobscheduler.util.DateUtil;

import java.sql.SQLException;
import java.time.LocalDate;

public class DashboardService {
    private final EmployeeRepository employeeRepository;
    private final ShiftTemplateRepository templateRepository;
    private final SchedulePeriodRepository periodRepository;
    private final ShiftRepository shiftRepository;
    private final ConflictService conflictService;
    private final SchedulePeriodRepository schedulePeriodRepository;

    public DashboardService(
            EmployeeRepository employeeRepository,
            ShiftTemplateRepository templateRepository,
            SchedulePeriodRepository periodRepository,
            ShiftRepository shiftRepository,
            ConflictService conflictService
    ) {
        this.employeeRepository = employeeRepository;
        this.templateRepository = templateRepository;
        this.periodRepository = periodRepository;
        this.shiftRepository = shiftRepository;
        this.conflictService = conflictService;
        this.schedulePeriodRepository = periodRepository;
    }

    public DashboardSummary getSummary() throws SQLException {
        DashboardSummary summary = new DashboardSummary();
        summary.setActiveEmployees(employeeRepository.countActive());
        summary.setShiftTemplates(templateRepository.count());
        summary.setDraftPeriods(periodRepository.countByStatus(PeriodStatus.DRAFT));
        summary.setPublishedPeriods(periodRepository.countByStatus(PeriodStatus.PUBLISHED));

        LocalDate monday = DateUtil.mondayOfWeek(LocalDate.now());
        long openSlots = 0;
        long conflicts = 0;
        var period = schedulePeriodRepository.findByWeekStart(monday);
        if (period.isPresent()) {
            openSlots = shiftRepository.countOpenSlots(period.get().getId());
            conflicts = conflictService.findForPeriod(period.get().getId()).size();
        }
        summary.setOpenShiftSlots(openSlots);
        summary.setConflictCount(conflicts);
        return summary;
    }
}
