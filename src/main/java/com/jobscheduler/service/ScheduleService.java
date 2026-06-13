package com.jobscheduler.service;

import com.jobscheduler.model.Assignment;
import com.jobscheduler.model.Employee;
import com.jobscheduler.model.PeriodStatus;
import com.jobscheduler.model.SchedulePeriod;
import com.jobscheduler.model.Shift;
import com.jobscheduler.model.ShiftTemplate;
import com.jobscheduler.model.TimeOffRequest;
import com.jobscheduler.model.ShiftTrade;
import com.jobscheduler.model.WeekSchedule;
import com.jobscheduler.repository.AssignmentRepository;
import com.jobscheduler.repository.AssignmentRepository.AssignmentRow;
import com.jobscheduler.repository.SchedulePeriodRepository;
import com.jobscheduler.repository.ShiftRepository;
import com.jobscheduler.repository.ShiftTemplateRepository;
import com.jobscheduler.repository.TimeOffRequestRepository;
import com.jobscheduler.repository.ShiftTradeRepository;
import com.jobscheduler.util.DateUtil;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ScheduleService {
    private final SchedulePeriodRepository periodRepository;
    private final ShiftRepository shiftRepository;
    private final AssignmentRepository assignmentRepository;
    private final ShiftTemplateRepository templateRepository;
    private final ConflictService conflictService;
    private final TimeOffRequestRepository timeOffRequestRepository;
    private final ShiftTradeRepository shiftTradeRepository;

    public ScheduleService(
            SchedulePeriodRepository periodRepository,
            ShiftRepository shiftRepository,
            AssignmentRepository assignmentRepository,
            ShiftTemplateRepository templateRepository,
            ConflictService conflictService,
            TimeOffRequestRepository timeOffRequestRepository,
            ShiftTradeRepository shiftTradeRepository
    ) {
        this.periodRepository = periodRepository;
        this.shiftRepository = shiftRepository;
        this.assignmentRepository = assignmentRepository;
        this.templateRepository = templateRepository;
        this.conflictService = conflictService;
        this.timeOffRequestRepository = timeOffRequestRepository;
        this.shiftTradeRepository = shiftTradeRepository;
    }

    public WeekSchedule getWeek(String weekStartParam, EmployeeService employeeService) throws SQLException {
        LocalDate parsed = weekStartParam == null || weekStartParam.isBlank()
                ? DateUtil.mondayOfWeek(LocalDate.now())
                : DateUtil.parseDate(weekStartParam);
        final LocalDate weekStart = DateUtil.mondayOfWeek(parsed);
        final LocalDate weekEnd = weekStart.plusDays(6);

        SchedulePeriod period = periodRepository.findByWeekStart(weekStart)
                .orElseGet(() -> {
                    try {
                        long id = periodRepository.insert(weekStart, weekEnd);
                        return periodRepository.findById(id).orElseThrow();
                    } catch (SQLException ex) {
                        throw new RuntimeException(ex);
                    }
                });

        List<Shift> shifts = shiftRepository.findByPeriodId(period.getId());
        Map<Long, List<Assignment>> assignments = assignmentRepository.findByPeriodId(period.getId());
        for (Shift shift : shifts) {
            shift.setAssignments(assignments.getOrDefault(shift.getId(), List.of()));
        }

        WeekSchedule week = new WeekSchedule();
        week.setPeriod(period);
        List<Employee> employees = employeeService.list(true);
        week.setEmployees(employees);
        week.setShifts(shifts);
        week.setConflicts(conflictService.findForPeriod(period.getId()));
        
        // Calculate estimated cost
        double cost = 0.0;
        Map<Long, Double> rates = new HashMap<>();
        for (Employee e : employees) {
            rates.put(e.getId(), e.getHourlyRate());
        }
        for (Shift s : shifts) {
            double hrs = DateUtil.hoursBetween(DateUtil.parseTime(s.getStartTime()), DateUtil.parseTime(s.getEndTime()));
            List<Assignment> assigns = s.getAssignments();
            if (assigns != null) {
                for (Assignment a : assigns) {
                    double rate = rates.getOrDefault(a.getEmployeeId(), 15.0);
                    cost += hrs * rate;
                }
            }
        }
        week.setEstimatedCost(cost);
        return week;
    }

    public Shift addShift(Shift shift) throws SQLException {
        if (shift.getPeriodId() == null) {
            throw new IllegalArgumentException("periodId is required");
        }
        periodRepository.findById(shift.getPeriodId())
                .orElseThrow(() -> new IllegalArgumentException("Period not found"));
        DateUtil.parseDate(shift.getShiftDate());
        DateUtil.parseTime(shift.getStartTime());
        DateUtil.parseTime(shift.getEndTime());
        if (shift.getHeadcount() <= 0) {
            shift.setHeadcount(1);
        }
        long id = shiftRepository.insert(shift);
        shift.setId(id);
        shift.setAssignments(List.of());
        return shift;
    }

    public Shift addShiftFromTemplate(long periodId, long templateId, String shiftDate) throws SQLException {
        ShiftTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Template not found"));
        Shift shift = new Shift();
        shift.setPeriodId(periodId);
        shift.setTemplateId(templateId);
        shift.setShiftDate(shiftDate);
        shift.setStartTime(template.getStartTime());
        shift.setEndTime(template.getEndTime());
        shift.setRoleRequired(template.getRoleRequired());
        shift.setHeadcount(1);
        return addShift(shift);
    }

    public void deleteShift(long shiftId) throws SQLException {
        if (!shiftRepository.delete(shiftId)) {
            throw new IllegalArgumentException("Shift not found");
        }
    }

    public Assignment assign(long shiftId, long employeeId) throws SQLException {
        if (assignmentRepository.exists(shiftId, employeeId)) {
            throw new IllegalArgumentException("Employee already assigned to this shift");
        }
        long id = assignmentRepository.insert(shiftId, employeeId);
        Assignment assignment = new Assignment();
        assignment.setId(id);
        assignment.setShiftId(shiftId);
        assignment.setEmployeeId(employeeId);
        return assignment;
    }

    public void unassign(long assignmentId) throws SQLException {
        if (!assignmentRepository.delete(assignmentId)) {
            throw new IllegalArgumentException("Assignment not found");
        }
    }

    public SchedulePeriod publish(long periodId) throws SQLException {
        SchedulePeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Period not found"));
        List<com.jobscheduler.model.Conflict> conflicts = conflictService.findForPeriod(periodId);
        long blocking = conflicts.stream()
                .filter(c -> "OVERLAP".equals(c.getType()) || "OVERTIME".equals(c.getType()) || "UNDERSTAFFED".equals(c.getType()))
                .count();
        if (blocking > 0) {
            throw new IllegalArgumentException("Fix overlap, overtime, and understaffed conflicts before publishing");
        }
        periodRepository.publish(periodId);
        return periodRepository.findById(periodId).orElseThrow();
    }

    public void generateWeekFromTemplates(long periodId) throws SQLException {
        SchedulePeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Period not found"));
        if (period.getStatus() == PeriodStatus.PUBLISHED) {
            throw new IllegalArgumentException("Cannot modify a published week");
        }
        LocalDate start = DateUtil.parseDate(period.getWeekStart());
        List<ShiftTemplate> templates = templateRepository.findAll();
        for (int day = 0; day < 7; day++) {
            LocalDate date = start.plusDays(day);
            for (ShiftTemplate template : templates) {
                Shift shift = new Shift();
                shift.setPeriodId(periodId);
                shift.setTemplateId(template.getId());
                shift.setShiftDate(DateUtil.formatDate(date));
                shift.setStartTime(template.getStartTime());
                shift.setEndTime(template.getEndTime());
                shift.setRoleRequired(template.getRoleRequired());
                shift.setHeadcount(1);
                shiftRepository.insert(shift);
            }
        }
    }

    public SchedulePeriod unpublish(long periodId) throws SQLException {
        SchedulePeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Period not found"));
        if (period.getStatus() != PeriodStatus.PUBLISHED) {
            throw new IllegalArgumentException("Only published weeks can be reopened");
        }
        periodRepository.unpublish(periodId);
        return periodRepository.findById(periodId).orElseThrow();
    }

    public Map<String, Object> autoAssign(long periodId, EmployeeService employeeService) throws SQLException {
        SchedulePeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Period not found"));
        if (period.getStatus() == PeriodStatus.PUBLISHED) {
            throw new IllegalArgumentException("Cannot modify a published week");
        }
        
        List<Shift> shifts = shiftRepository.findByPeriodId(periodId);
        if (shifts.isEmpty()) {
            throw new IllegalArgumentException("No shifts this week — use Fill from templates first");
        }
        List<Employee> activeEmployees = employeeService.list(true);
        if (activeEmployees.isEmpty()) {
            throw new IllegalArgumentException("No active employees — add staff first");
        }
        List<TimeOffRequest> timeOffs = timeOffRequestRepository.findByPeriod(period.getWeekStart(), period.getWeekEnd());
        Map<Long, List<Assignment>> currentAssignments = assignmentRepository.findByPeriodId(periodId);
        
        // Build map of employeeId -> hours already scheduled this week
        Map<Long, Double> employeeHours = new HashMap<>();
        for (Employee e : activeEmployees) {
            employeeHours.put(e.getId(), 0.0);
        }
        
        // Populate existing assignment hours
        for (Map.Entry<Long, List<Assignment>> entry : currentAssignments.entrySet()) {
            long shiftId = entry.getKey();
            Shift shift = shifts.stream().filter(s -> s.getId().longValue() == shiftId).findFirst().orElse(null);
            if (shift == null) continue;
            double hrs = DateUtil.hoursBetween(DateUtil.parseTime(shift.getStartTime()), DateUtil.parseTime(shift.getEndTime()));
            for (Assignment a : entry.getValue()) {
                employeeHours.merge(a.getEmployeeId(), hrs, Double::sum);
            }
        }
        
        // Map employeeId -> set of date strings they requested off
        Map<Long, Set<String>> timeOffDates = new HashMap<>();
        for (TimeOffRequest to : timeOffs) {
            timeOffDates.computeIfAbsent(to.getEmployeeId(), ignored -> new HashSet<>()).add(to.getRequestDate());
        }

        // Run assignment loop
        int totalAssigned = 0;
        for (Shift shift : shifts) {
            List<Assignment> currentAssigns = currentAssignments.getOrDefault(shift.getId(), List.of());
            int filledOnShift = currentAssigns.size();
            int needed = shift.getHeadcount() - filledOnShift;
            if (needed <= 0) {
                continue;
            }

            double duration = DateUtil.hoursBetween(DateUtil.parseTime(shift.getStartTime()), DateUtil.parseTime(shift.getEndTime()));

            for (int k = 0; k < needed; k++) {
                Employee bestCandidate = null;
                double bestHours = Double.MAX_VALUE;

                for (Employee emp : activeEmployees) {
                    long empId = emp.getId();

                    // 1. Check if employee is already assigned to this shift
                    boolean alreadyAssigned = false;
                    for (Assignment a : currentAssigns) {
                        if (a.getEmployeeId().longValue() == empId) {
                            alreadyAssigned = true;
                            break;
                        }
                    }
                    if (alreadyAssigned) continue;

                    // 2. Check Role title requirements
                    String reqRole = shift.getRoleRequired();
                    if (reqRole != null && !reqRole.isBlank() && !reqRole.equalsIgnoreCase("Staff")) {
                        if (!reqRole.equalsIgnoreCase(emp.getRoleTitle())) {
                            continue;
                        }
                    }

                    // 3. Check approved time off
                    Set<String> offDates = timeOffDates.get(empId);
                    if (offDates != null && offDates.contains(shift.getShiftDate())) {
                        continue;
                    }

                    // 4. Check weekly hours limit
                    double currentHrs = employeeHours.getOrDefault(empId, 0.0);
                    if (currentHrs + duration > emp.getMaxHoursPerWeek()) {
                        continue;
                    }

                    // 5. Check overlapping shifts on same day
                    boolean overlaps = false;
                    for (Shift otherShift : shifts) {
                        if (otherShift.getId().equals(shift.getId()) || !otherShift.getShiftDate().equals(shift.getShiftDate())) {
                            continue;
                        }
                        List<Assignment> otherAssigns = currentAssignments.getOrDefault(otherShift.getId(), List.of());
                        boolean otherAssigned = otherAssigns.stream().anyMatch(a -> a.getEmployeeId().longValue() == empId);
                        if (otherAssigned) {
                            if (DateUtil.timesOverlap(
                                    DateUtil.parseTime(shift.getStartTime()),
                                    DateUtil.parseTime(shift.getEndTime()),
                                    DateUtil.parseTime(otherShift.getStartTime()),
                                    DateUtil.parseTime(otherShift.getEndTime())
                            )) {
                                overlaps = true;
                                break;
                            }
                        }
                    }
                    if (overlaps) continue;

                    // Rank by lowest weekly hours so far
                    if (currentHrs < bestHours) {
                        bestHours = currentHrs;
                        bestCandidate = emp;
                    }
                }

                if (bestCandidate != null) {
                    // Create assignment
                    long assId = assignmentRepository.insert(shift.getId(), bestCandidate.getId());
                    Assignment newAss = new Assignment();
                    newAss.setId(assId);
                    newAss.setShiftId(shift.getId());
                    newAss.setEmployeeId(bestCandidate.getId());
                    newAss.setEmployeeName(bestCandidate.getName());
                    newAss.setEmployeeRole(bestCandidate.getRoleTitle());

                    // Update memory maps
                    List<Assignment> newList = new ArrayList<>(currentAssignments.getOrDefault(shift.getId(), List.of()));
                    newList.add(newAss);
                    currentAssignments.put(shift.getId(), newList);
                    currentAssigns = newList;

                    employeeHours.put(bestCandidate.getId(), bestHours + duration);
                    totalAssigned++;
                }
            }
        }

        int openSlots = 0;
        for (Shift shift : shifts) {
            int filled = currentAssignments.getOrDefault(shift.getId(), List.of()).size();
            openSlots += Math.max(0, shift.getHeadcount() - filled);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("assigned", totalAssigned);
        result.put("openSlots", openSlots);
        return result;
    }

    public List<TimeOffRequest> listTimeOffRequests() throws SQLException {
        return timeOffRequestRepository.findAll();
    }

    public TimeOffRequest addTimeOffRequest(TimeOffRequest req) throws SQLException {
        if (req.getEmployeeId() == null || req.getRequestDate() == null) {
            throw new IllegalArgumentException("employeeId and requestDate are required");
        }
        DateUtil.parseDate(req.getRequestDate());
        long id = timeOffRequestRepository.insert(req);
        req.setId(id);
        return req;
    }

    public void deleteTimeOffRequest(long id) throws SQLException {
        if (!timeOffRequestRepository.delete(id)) {
            throw new IllegalArgumentException("Time-off request not found");
        }
    }

    public List<ShiftTrade> getActiveTrades() throws SQLException {
        return shiftTradeRepository.findAllActive();
    }

    public ShiftTrade requestTrade(long shiftId, long requesterId, Long targetId) throws SQLException {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new IllegalArgumentException("Shift not found"));
        
        List<AssignmentRow> rows = assignmentRepository.findRowsForPeriod(shift.getPeriodId());
        boolean assigned = rows.stream().anyMatch(r -> r.shiftId == shiftId && r.employeeId == requesterId);
        if (!assigned) {
            throw new IllegalArgumentException("Employee is not assigned to this shift");
        }
        
        ShiftTrade trade = new ShiftTrade();
        trade.setShiftId(shiftId);
        trade.setRequesterEmployeeId(requesterId);
        trade.setTargetEmployeeId(targetId);
        trade.setStatus("PENDING");
        
        long id = shiftTradeRepository.insert(trade);
        trade.setId(id);
        return trade;
    }

    public void approveTrade(long tradeId, long accepterId) throws SQLException {
        ShiftTrade trade = shiftTradeRepository.findById(tradeId)
                .orElseThrow(() -> new IllegalArgumentException("Trade request not found"));
        if (!"PENDING".equalsIgnoreCase(trade.getStatus())) {
            throw new IllegalArgumentException("Trade is not pending");
        }
        if (trade.getTargetEmployeeId() != null && trade.getTargetEmployeeId() != accepterId) {
            throw new IllegalArgumentException("You are not the targeted recipient for this trade");
        }
        if (trade.getRequesterEmployeeId() == accepterId) {
            throw new IllegalArgumentException("You cannot trade with yourself");
        }

        Shift shift = shiftRepository.findById(trade.getShiftId())
                .orElseThrow(() -> new IllegalArgumentException("Shift not found"));
        
        // Validate accepter compatibility
        List<AssignmentRow> accepterAssignments = assignmentRepository.findRowsForPeriod(shift.getPeriodId());
        boolean hasOverlap = false;
        for (AssignmentRow row : accepterAssignments) {
            if (row.employeeId == accepterId) {
                if (row.shiftDate.equals(DateUtil.parseDate(shift.getShiftDate()))) {
                    if (DateUtil.timesOverlap(
                            row.startTime,
                            row.endTime,
                            DateUtil.parseTime(shift.getStartTime()),
                            DateUtil.parseTime(shift.getEndTime())
                    )) {
                        hasOverlap = true;
                        break;
                    }
                }
            }
        }
        if (hasOverlap) {
            throw new IllegalArgumentException("Accepter has an overlapping shift on this day");
        }
        
        // Check time off
        List<TimeOffRequest> timeOffs = timeOffRequestRepository.findByPeriod(shift.getShiftDate(), shift.getShiftDate());
        boolean hasTimeOff = timeOffs.stream().anyMatch(to -> to.getEmployeeId() == accepterId);
        if (hasTimeOff) {
            throw new IllegalArgumentException("Accepter has approved time-off on this date");
        }

        // Reassign
        long requesterId = trade.getRequesterEmployeeId();
        List<Assignment> currentAssigns = assignmentRepository.findByPeriodId(shift.getPeriodId()).getOrDefault(shift.getId(), List.of());
        Assignment targetAssign = currentAssigns.stream()
                .filter(a -> a.getEmployeeId() == requesterId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Requester is no longer assigned to this shift"));
        
        assignmentRepository.delete(targetAssign.getId());
        assignmentRepository.insert(shift.getId(), accepterId);
        
        // Complete trade status
        shiftTradeRepository.updateStatus(tradeId, "APPROVED");
    }
}
