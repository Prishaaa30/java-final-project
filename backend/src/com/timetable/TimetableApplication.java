package com.timetable;

import com.sun.net.httpserver.HttpServer;
import com.timetable.controller.TimetableController;
import com.timetable.repository.RepositoryFactory;
import com.timetable.repository.TimetableDataStore;
import com.timetable.service.TimetableService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

/**
 * Entry point for the pure Java 21 Timetable Conflict Detector backend server.
 */
public class TimetableApplication {

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        Path dataDir = resolveDataDir();

        TimetableDataStore repository = RepositoryFactory.create(dataDir);
        TimetableService service = new TimetableService(repository);
        TimetableController controller = new TimetableController(service);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/timetables", controller);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();

        System.out.println("Timetable Java backend running on http://localhost:" + port
                + " [" + repository.getDatabaseEngineName() + "]");
    }

    private static int resolvePort() {
        String env = System.getenv("PORT");
        if (env != null && !env.isBlank()) {
            try {
                return Integer.parseInt(env.trim());
            } catch (NumberFormatException ignored) {
                // Fall back to default port when PORT is invalid.
            }
        }
        return 8080;
    }

    public static Path resolveDataDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (Files.isDirectory(cwd.resolve("src")) && !Files.isDirectory(cwd.resolve("backend"))) {
            return cwd.resolve("data");
        }
        return cwd.resolve("backend").resolve("data");
    }
}
