package com.jobscheduler;

import com.jobscheduler.api.ApiHandler;
import com.jobscheduler.api.StaticFileHandler;
import com.jobscheduler.config.AppConfig;
import com.jobscheduler.config.Database;
import com.jobscheduler.repository.AssignmentRepository;
import com.jobscheduler.repository.EmployeeRepository;
import com.jobscheduler.repository.SchedulePeriodRepository;
import com.jobscheduler.repository.ShiftRepository;
import com.jobscheduler.repository.ShiftTemplateRepository;
import com.jobscheduler.repository.TimeOffRequestRepository;
import com.jobscheduler.repository.ShiftTradeRepository;
import com.jobscheduler.service.ConflictService;
import com.jobscheduler.service.DashboardService;
import com.jobscheduler.service.EmployeeService;
import com.jobscheduler.service.ScheduleService;
import com.jobscheduler.service.ShiftTemplateService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

public final class Main {
    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) throws IOException {
        AppConfig config = AppConfig.load();
        Database database = new Database(config);

        EmployeeRepository employeeRepository = new EmployeeRepository(database.getDataSource());
        ShiftTemplateRepository templateRepository = new ShiftTemplateRepository(database.getDataSource());
        SchedulePeriodRepository periodRepository = new SchedulePeriodRepository(database.getDataSource());
        ShiftRepository shiftRepository = new ShiftRepository(database.getDataSource());
        AssignmentRepository assignmentRepository = new AssignmentRepository(database.getDataSource());
        TimeOffRequestRepository timeOffRequestRepository = new TimeOffRequestRepository(database.getDataSource());
        ShiftTradeRepository shiftTradeRepository = new ShiftTradeRepository(database.getDataSource());

        ConflictService conflictService = new ConflictService(assignmentRepository, shiftRepository, timeOffRequestRepository, periodRepository);
        EmployeeService employeeService = new EmployeeService(employeeRepository);
        ShiftTemplateService templateService = new ShiftTemplateService(templateRepository);
        ScheduleService scheduleService = new ScheduleService(
                periodRepository, shiftRepository, assignmentRepository, templateRepository, conflictService, timeOffRequestRepository, shiftTradeRepository);
        DashboardService dashboardService = new DashboardService(
                employeeRepository, templateRepository, periodRepository, shiftRepository, conflictService);

        Path frontendRoot = resolveFrontendRoot();
        HttpServer server = HttpServer.create(new InetSocketAddress(config.getServerPort()), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/api", new ApiHandler(
                dashboardService, employeeService, templateService, scheduleService));
        server.createContext("/", new StaticFileHandler(frontendRoot));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            database.close();
        }));

        server.start();
        LOGGER.info(() -> "Shift scheduler running at http://localhost:" + config.getServerPort());
        if (frontendRoot != null) {
            LOGGER.info(() -> "Frontend (disk): " + frontendRoot.toAbsolutePath());
        } else {
            LOGGER.info(() -> "Frontend: bundled in JAR (webroot/)");
        }
    }

    static Path resolveFrontendRoot() throws IOException {
        Path cwd = Path.of("frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(cwd)) {
            return cwd;
        }

        try {
            Path jar = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).normalize();
            if (Files.isRegularFile(jar)) {
                Path besideJar = jar.getParent().resolve("frontend");
                if (Files.isDirectory(besideJar)) {
                    return besideJar;
                }
                Path projectFrontend = jar.getParent().getParent().resolve("frontend");
                if (Files.isDirectory(projectFrontend)) {
                    return projectFrontend;
                }
            }
        } catch (URISyntaxException ex) {
            LOGGER.fine(() -> "Could not resolve JAR location: " + ex.getMessage());
        }

        if (Main.class.getClassLoader().getResource("webroot/index.html") != null) {
            return null;
        }

        throw new IOException(
                "frontend/ not found. Run from project root, or rebuild with mvn package (embeds webroot in JAR).");
    }
}
