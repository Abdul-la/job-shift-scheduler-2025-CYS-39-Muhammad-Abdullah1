package com.jobscheduler.api;

import com.jobscheduler.model.Assignment;
import com.jobscheduler.model.Employee;
import com.jobscheduler.model.Shift;
import com.jobscheduler.model.ShiftTemplate;
import com.jobscheduler.model.TimeOffRequest;
import com.jobscheduler.model.ShiftTrade;
import com.jobscheduler.service.DashboardService;
import com.jobscheduler.service.EmployeeService;
import com.jobscheduler.service.ScheduleService;
import com.jobscheduler.service.ShiftTemplateService;
import com.jobscheduler.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ApiHandler implements HttpHandler {
    private static final Pattern EMPLOYEE_ID = Pattern.compile("^/employees/(\\d+)$");
    private static final Pattern TEMPLATE_ID = Pattern.compile("^/templates/(\\d+)$");
    private static final Pattern SHIFT_ID = Pattern.compile("^/shifts/(\\d+)$");
    private static final Pattern ASSIGNMENT_ID = Pattern.compile("^/assignments/(\\d+)$");
    private static final Pattern TIMEOFF_ID = Pattern.compile("^/employees/time-off/(\\d+)$");

    private final DashboardService dashboardService;
    private final EmployeeService employeeService;
    private final ShiftTemplateService templateService;
    private final ScheduleService scheduleService;

    public ApiHandler(
            DashboardService dashboardService,
            EmployeeService employeeService,
            ShiftTemplateService templateService,
            ScheduleService scheduleService
    ) {
        this.dashboardService = dashboardService;
        this.employeeService = employeeService;
        this.templateService = templateService;
        this.scheduleService = scheduleService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        HttpResponses.addCors(exchange);
        String method = exchange.getRequestMethod();
        String path = contextRelativePath(exchange);

        if ("OPTIONS".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        try {
            if ("/health".equals(path) && "GET".equalsIgnoreCase(method)) {
                HttpResponses.sendJson(exchange, 200, Map.of("status", "ok"));
                return;
            }
            if ("/dashboard".equals(path) && "GET".equalsIgnoreCase(method)) {
                HttpResponses.sendJson(exchange, 200, dashboardService.getSummary());
                return;
            }
            if ("/schedule/week".equals(path) && "GET".equalsIgnoreCase(method)) {
                String weekStart = queryParam(exchange, "start");
                HttpResponses.sendJson(exchange, 200, scheduleService.getWeek(weekStart, employeeService));
                return;
            }
            if ("/schedule/publish".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long periodId = ((Number) body.get("periodId")).longValue();
                HttpResponses.sendJson(exchange, 200, scheduleService.publish(periodId));
                return;
            }
            if ("/schedule/unpublish".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long periodId = ((Number) body.get("periodId")).longValue();
                HttpResponses.sendJson(exchange, 200, scheduleService.unpublish(periodId));
                return;
            }
            if ("/schedule/generate".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long periodId = ((Number) body.get("periodId")).longValue();
                scheduleService.generateWeekFromTemplates(periodId);
                HttpResponses.sendJson(exchange, 200, Map.of("ok", true));
                return;
            }
            if ("/schedule/auto-assign".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long periodId = ((Number) body.get("periodId")).longValue();
                HttpResponses.sendJson(exchange, 200, scheduleService.autoAssign(periodId, employeeService));
                return;
            }
            if ("/employees".equals(path)) {
                if ("GET".equalsIgnoreCase(method)) {
                    boolean activeOnly = !"false".equalsIgnoreCase(queryParam(exchange, "activeOnly"));
                    HttpResponses.sendJson(exchange, 200, employeeService.list(activeOnly));
                    return;
                }
                if ("POST".equalsIgnoreCase(method)) {
                    Employee employee = JsonUtil.fromJson(HttpResponses.readBody(exchange), Employee.class);
                    HttpResponses.sendJson(exchange, 201, employeeService.create(employee));
                    return;
                }
            }
            Matcher employeeMatcher = EMPLOYEE_ID.matcher(path);
            if (employeeMatcher.matches()) {
                long id = Long.parseLong(employeeMatcher.group(1));
                if ("PUT".equalsIgnoreCase(method)) {
                    Employee employee = JsonUtil.fromJson(HttpResponses.readBody(exchange), Employee.class);
                    HttpResponses.sendJson(exchange, 200, employeeService.update(id, employee));
                    return;
                }
                if ("DELETE".equalsIgnoreCase(method)) {
                    employeeService.delete(id);
                    HttpResponses.sendNoContent(exchange);
                    return;
                }
            }
            if ("/templates".equals(path)) {
                if ("GET".equalsIgnoreCase(method)) {
                    HttpResponses.sendJson(exchange, 200, templateService.list());
                    return;
                }
                if ("POST".equalsIgnoreCase(method)) {
                    ShiftTemplate template = JsonUtil.fromJson(HttpResponses.readBody(exchange), ShiftTemplate.class);
                    HttpResponses.sendJson(exchange, 201, templateService.create(template));
                    return;
                }
            }
            Matcher templateMatcher = TEMPLATE_ID.matcher(path);
            if (templateMatcher.matches()) {
                long id = Long.parseLong(templateMatcher.group(1));
                if ("PUT".equalsIgnoreCase(method)) {
                    ShiftTemplate template = JsonUtil.fromJson(HttpResponses.readBody(exchange), ShiftTemplate.class);
                    HttpResponses.sendJson(exchange, 200, templateService.update(id, template));
                    return;
                }
                if ("DELETE".equalsIgnoreCase(method)) {
                    templateService.delete(id);
                    HttpResponses.sendNoContent(exchange);
                    return;
                }
            }
            if ("/shifts".equals(path) && "POST".equalsIgnoreCase(method)) {
                Shift shift = JsonUtil.fromJson(HttpResponses.readBody(exchange), Shift.class);
                HttpResponses.sendJson(exchange, 201, scheduleService.addShift(shift));
                return;
            }
            if ("/shifts/from-template".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long periodId = ((Number) body.get("periodId")).longValue();
                long templateId = ((Number) body.get("templateId")).longValue();
                String shiftDate = (String) body.get("shiftDate");
                HttpResponses.sendJson(exchange, 201, scheduleService.addShiftFromTemplate(periodId, templateId, shiftDate));
                return;
            }
            Matcher shiftMatcher = SHIFT_ID.matcher(path);
            if (shiftMatcher.matches() && "DELETE".equalsIgnoreCase(method)) {
                scheduleService.deleteShift(Long.parseLong(shiftMatcher.group(1)));
                HttpResponses.sendNoContent(exchange);
                return;
            }
            if ("/assignments".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long shiftId = ((Number) body.get("shiftId")).longValue();
                long employeeId = ((Number) body.get("employeeId")).longValue();
                Assignment assignment = scheduleService.assign(shiftId, employeeId);
                HttpResponses.sendJson(exchange, 201, assignment);
                return;
            }
            Matcher assignmentMatcher = ASSIGNMENT_ID.matcher(path);
            if (assignmentMatcher.matches() && "DELETE".equalsIgnoreCase(method)) {
                scheduleService.unassign(Long.parseLong(assignmentMatcher.group(1)));
                HttpResponses.sendNoContent(exchange);
                return;
            }
            if ("/employees/time-off".equals(path)) {
                if ("GET".equalsIgnoreCase(method)) {
                    HttpResponses.sendJson(exchange, 200, scheduleService.listTimeOffRequests());
                    return;
                }
                if ("POST".equalsIgnoreCase(method)) {
                    TimeOffRequest req = JsonUtil.fromJson(HttpResponses.readBody(exchange), TimeOffRequest.class);
                    HttpResponses.sendJson(exchange, 201, scheduleService.addTimeOffRequest(req));
                    return;
                }
            }
            Matcher timeOffMatcher = TIMEOFF_ID.matcher(path);
            if (timeOffMatcher.matches() && "DELETE".equalsIgnoreCase(method)) {
                long id = Long.parseLong(timeOffMatcher.group(1));
                scheduleService.deleteTimeOffRequest(id);
                HttpResponses.sendNoContent(exchange);
                return;
            }
            if ("/shifts/trades".equals(path)) {
                if ("GET".equalsIgnoreCase(method)) {
                    HttpResponses.sendJson(exchange, 200, scheduleService.getActiveTrades());
                    return;
                }
                if ("POST".equalsIgnoreCase(method)) {
                    Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                    long shiftId = ((Number) body.get("shiftId")).longValue();
                    long requesterEmployeeId = ((Number) body.get("requesterEmployeeId")).longValue();
                    Number targetNum = (Number) body.get("targetEmployeeId");
                    Long targetEmployeeId = targetNum != null ? targetNum.longValue() : null;
                    HttpResponses.sendJson(exchange, 201, scheduleService.requestTrade(shiftId, requesterEmployeeId, targetEmployeeId));
                    return;
                }
            }
            if ("/shifts/trades/approve".equals(path) && "POST".equalsIgnoreCase(method)) {
                Map<?, ?> body = JsonUtil.fromJson(HttpResponses.readBody(exchange), Map.class);
                long tradeId = ((Number) body.get("tradeId")).longValue();
                long accepterEmployeeId = ((Number) body.get("accepterEmployeeId")).longValue();
                scheduleService.approveTrade(tradeId, accepterEmployeeId);
                HttpResponses.sendJson(exchange, 200, Map.of("ok", true));
                return;
            }

            HttpResponses.sendError(exchange, 404, "Not found");
        } catch (IllegalArgumentException ex) {
            HttpResponses.sendError(exchange, 400, ex.getMessage());
        } catch (SQLException ex) {
            HttpResponses.sendError(exchange, 500, "Database error: " + ex.getMessage());
        } catch (Exception ex) {
            HttpResponses.sendError(exchange, 500, ex.getMessage());
        }
    }

    /** JDK HttpServer passes the full URI path; strip the context prefix (e.g. /api). */
    private static String contextRelativePath(HttpExchange exchange) {
        String path = exchange.getRequestURI().getPath();
        String context = exchange.getHttpContext().getPath();
        if (context != null && !context.isEmpty() && path.startsWith(context)) {
            path = path.substring(context.length());
        }
        return path.isEmpty() ? "/" : path;
    }

    private static String queryParam(HttpExchange exchange, String name) {
        URI uri = exchange.getRequestURI();
        if (uri.getQuery() == null) {
            return null;
        }
        Map<String, String> params = new HashMap<>();
        for (String pair : uri.getQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2) {
                params.put(
                        URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                );
            }
        }
        return params.get(name);
    }
}
