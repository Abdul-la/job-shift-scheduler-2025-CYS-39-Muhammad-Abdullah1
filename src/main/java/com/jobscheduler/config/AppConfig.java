package com.jobscheduler.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class AppConfig {
    private final int serverPort;
    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;

    private AppConfig(int serverPort, String dbUrl, String dbUser, String dbPassword) {
        this.serverPort = serverPort;
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
    }

    public static AppConfig load() throws IOException {
        Properties properties = new Properties();

        try (InputStream stream = AppConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (stream != null) {
                properties.load(stream);
            }
        }

        Path external = Path.of(System.getProperty("user.dir"), "application.properties");
        if (Files.isRegularFile(external)) {
            try (InputStream stream = Files.newInputStream(external)) {
                properties.load(stream);
            }
        }

        applyEnvOverrides(properties);

        String password = properties.getProperty("db.password", "");
        if (password.isEmpty()) {
            throw new IOException(
                    "db.password is empty. Set it in src/main/resources/application.properties, "
                            + "or create application.properties in the folder where you run the JAR, "
                            + "or set the DB_PASSWORD environment variable, then rebuild if using only the JAR classpath.");
        }

        return new AppConfig(
                Integer.parseInt(properties.getProperty("server.port", "8080")),
                properties.getProperty("db.url"),
                properties.getProperty("db.user"),
                password
        );
    }

    private static void applyEnvOverrides(Properties properties) {
        overrideFromEnv(properties, "server.port", "SERVER_PORT");
        overrideFromEnv(properties, "db.url", "DB_URL");
        overrideFromEnv(properties, "db.user", "DB_USER");
        overrideFromEnv(properties, "db.password", "DB_PASSWORD");
    }

    private static void overrideFromEnv(Properties properties, String key, String envName) {
        String value = System.getenv(envName);
        if (value != null && !value.isBlank()) {
            properties.setProperty(key, value.trim());
        }
    }

    public int getServerPort() {
        return serverPort;
    }

    public String getDbUrl() {
        return dbUrl;
    }

    public String getDbUser() {
        return dbUser;
    }

    public String getDbPassword() {
        return dbPassword;
    }
}
