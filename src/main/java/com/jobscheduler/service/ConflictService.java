package com.jobscheduler.service;

import com.jobscheduler.model.Conflict;
import com.jobscheduler.model.SchedulePeriod;
import com.jobscheduler.model.TimeOffRequest;
import com.jobscheduler.repository.AssignmentRepository;
import com.jobscheduler.repository.AssignmentRepository.AssignmentRow;
import com.jobscheduler.repository.SchedulePeriodRepository;
import com.jobscheduler.repository.ShiftRepository;
import com.jobscheduler.repository.TimeOffRequestRepository;
import com.jobscheduler.util.DateUtil;

import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConflictService {
    private final AssignmentRepository assignmentRepository;
    private final ShiftRepository shiftRepository;
    private final TimeOffRequestRepository timeOffRequestRepository;
    private final SchedulePeriodRepository periodRepository;

    public ConflictService(
            AssignmentRepository assignmentRepository,
            ShiftRepository shiftRepository,
            TimeOffRequestRepository timeOffRequestRepository,
            SchedulePeriodRepository periodRepository
    ) {
        this.assignmentRepository = assignmentRepository;
        this.shiftRepository = shiftRepository;
        this.timeOffRequestRepository = timeOffRequestRepository;
        this.periodRepository = periodRepository;
    }

    public List<Conflict> findForPeriod(long periodId) throws SQLException {
        List<Conflict> conflicts = new ArrayList<>();
        conflicts.addAll(findOverlaps(periodId));
        conflicts.addAll(findUnderstaffed(periodId));
        conflicts.addAll(findOvertime(periodId));
        conflicts.addAll(findTimeOffConflicts(periodId));
        return conflicts;
    }

    private List<Conflict> findTimeOffConflicts(long periodId) throws SQLException {
        List<Conflict> conflicts = new ArrayList<>();
        java.util.Optional<SchedulePeriod> op = periodRepository.findById(periodId);
        if (op.isEmpty()) {
            return conflicts;
        }
        SchedulePeriod period = op.get();
        List<TimeOffRequest> timeOffs = timeOffRequestRepository.findByPeriod(period.getWeekStart(), period.getWeekEnd());
        if (timeOffs.isEmpty()) {
            return conflicts;
        }
        
        // Build employee -> set of dates map
        Map<Long, java.util.Set<String>> timeOffMap = new HashMap<>();
        for (TimeOffRequest to : timeOffs) {
            timeOffMap.computeIfAbsent(to.getEmployeeId(), ignored -> new java.util.HashSet<>()).add(to.getRequestDate());
        }

        List<AssignmentRow> assignments = assignmentRepository.findRowsForPeriod(periodId);
        for (AssignmentRow row : assignments) {
            java.util.Set<String> dates = timeOffMap.get(row.employeeId);
            if (dates != null && dates.contains(row.shiftDate.toString())) {
                conflicts.add(new Conflict(
                        "TIME_OFF",
                        row.employeeName + " scheduled on approved time-off day: " + row.shiftDate,
                        row.employeeId,
                        row.employeeName
                ));
            }
        }
        return conflicts;
    }

    private List<Conflict> findOverlaps(long periodId) throws SQLException {
        List<Conflict> conflicts = new ArrayList<>();
        List<AssignmentRow> rows = assignmentRepository.findRowsForPeriod(periodId);
        Map<Long, List<AssignmentRow>> byEmployee = new HashMap<>();
        for (AssignmentRow row : rows) {
            byEmployee.computeIfAbsent(row.employeeId, ignored -> new ArrayList<>()).add(row);
        }

        for (Map.Entry<Long, List<AssignmentRow>> entry : byEmployee.entrySet()) {
            List<AssignmentRow> list = entry.getValue();
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    AssignmentRow a = list.get(i);
                    AssignmentRow b = list.get(j);
                    if (!a.shiftDate.equals(b.shiftDate)) {
                        continue;
                    }
                    if (DateUtil.timesOverlap(a.startTime, a.endTime, b.startTime, b.endTime)) {
                        conflicts.add(new Conflict(
                                "OVERLAP",
                                a.employeeName + " has overlapping shifts on " + a.shiftDate,
                                a.employeeId,
                                a.employeeName
                        ));
                        break;
                    }
                }
            }
        }
        return conflicts;
    }

    private List<Conflict> findUnderstaffed(long periodId) throws SQLException {
        List<Conflict> conflicts = new ArrayList<>();
        var assignmentsByShift = assignmentRepository.findByPeriodId(periodId);
        for (var shift : shiftRepository.findByPeriodId(periodId)) {
            int assigned = assignmentsByShift.getOrDefault(shift.getId(), List.of()).size();
            if (assigned < shift.getHeadcount()) {
                conflicts.add(new Conflict(
                        "UNDERSTAFFED",
                        "Shift on " + shift.getShiftDate() + " " + shift.getStartTime()
                                + " needs " + shift.getHeadcount() + " but has " + assigned,
                        null,
                        null
                ));
            }
        }
        return conflicts;
    }

    private List<Conflict> findOvertime(long periodId) throws SQLException {
        List<Conflict> conflicts = new ArrayList<>();
        Map<Long, Double> hoursByEmployee = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        Map<Long, Double> maxHours = new HashMap<>();

        for (AssignmentRow row : assignmentRepository.findRowsForPeriod(periodId)) {
            double hours = DateUtil.hoursBetween(row.startTime, row.endTime);
            hoursByEmployee.merge(row.employeeId, hours, Double::sum);
            names.put(row.employeeId, row.employeeName);
            maxHours.put(row.employeeId, row.maxHoursPerWeek);
        }

        for (Map.Entry<Long, Double> entry : hoursByEmployee.entrySet()) {
            double max = maxHours.getOrDefault(entry.getKey(), 40.0);
            if (entry.getValue() > max + 0.01) {
                conflicts.add(new Conflict(
                        "OVERTIME",
                        names.get(entry.getKey()) + " scheduled for "
                                + String.format("%.1f", entry.getValue()) + "h (max " + max + "h)",
                        entry.getKey(),
                        names.get(entry.getKey())
                ));
            }
        }
        return conflicts;
    }

    public static boolean isOvernight(LocalTime start, LocalTime end) {
        return !end.isAfter(start);
    }
}
