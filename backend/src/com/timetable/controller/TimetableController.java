package com.timetable.controller;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.timetable.model.TimetableEntry;
import com.timetable.model.ValidationException;
import com.timetable.service.TimetableService;
import com.timetable.util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * REST HTTP handler for all {@code /api/timetables} endpoints.
 */
public class TimetableController implements HttpHandler {

    private static final String BASE_PATH = "/api/timetables";
    private static final Set<String> FILTER_FIELDS = Set.of("teacher", "subject", "room", "section", "day");

    private final TimetableService service;

    public TimetableController(TimetableService service) {
        this.service = service;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());

        String method = exchange.getRequestMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        String rawPath = exchange.getRequestURI().getRawPath();
        String subPath = rawPath.startsWith(BASE_PATH) ? rawPath.substring(BASE_PATH.length()) : rawPath;
        if (subPath.endsWith("/") && subPath.length() > 1) {
            subPath = subPath.substring(0, subPath.length() - 1);
        }
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());

        try {
            route(exchange, method, subPath, query);
        } catch (ValidationException ex) {
            sendJson(exchange, 400, Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            sendJson(exchange, 400, Map.of("message", ex.getMessage()));
        } catch (Exception ex) {
            ex.printStackTrace();
            sendJson(exchange, 500, Map.of("message", "Internal server error."));
        }
    }

    private void route(HttpExchange exchange, String method, String subPath, Map<String, String> query) throws IOException {
        if (subPath.isEmpty() || "/".equals(subPath)) {
            if ("GET".equals(method)) {
                sendJson(exchange, 200, toMapList(service.getAllTimetables()));
                return;
            }
            if ("POST".equals(method)) {
                TimetableEntry input = TimetableEntry.fromMap(readJsonObject(exchange));
                sendJson(exchange, 200, service.addTimetable(input).toMap());
                return;
            }
        }

        if ("/all".equals(subPath) && "DELETE".equals(method)) {
            int removed = service.clearAll();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", "Cleared " + removed + " entries");
            body.put("removed", removed);
            sendJson(exchange, 200, body);
            return;
        }

        if ("/seed".equals(subPath) && "POST".equals(method)) {
            sendJson(exchange, 200, toMapList(service.seedSampleData()));
            return;
        }

        if ("/import".equals(subPath) && "POST".equals(method)) {
            List<Object> rawList = JsonUtil.parseArray(readBody(exchange));
            List<TimetableEntry> entries = new ArrayList<>(rawList.size());
            for (Object item : rawList) {
                if (!(item instanceof Map<?, ?> map)) {
                    throw new ValidationException("Each imported item must be a JSON object.");
                }
                @SuppressWarnings("unchecked")
                TimetableEntry entry = TimetableEntry.fromMap((Map<String, Object>) map);
                entries.add(entry);
            }
            sendJson(exchange, 200, toMapList(service.bulkImport(entries)));
            return;
        }

        if ("/export/csv".equals(subPath) && "GET".equals(method)) {
            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Disposition", "attachment; filename=\"timetable-export.csv\"");
            sendText(exchange, 200, "text/csv; charset=utf-8", service.exportCsv());
            return;
        }

        if ("/stats".equals(subPath) && "GET".equals(method)) {
            sendJson(exchange, 200, service.getStats());
            return;
        }

        if ("/analytics".equals(subPath) && "GET".equals(method)) {
            sendJson(exchange, 200, service.getAnalytics());
            return;
        }

        if ("/activity".equals(subPath) && "GET".equals(method)) {
            int limit = parseIntOrDefault(query.get("limit"), 15);
            sendJson(exchange, 200, service.getRecentActivity(limit));
            return;
        }

        if ("/db-info".equals(subPath) && "GET".equals(method)) {
            sendJson(exchange, 200, service.getDatabaseInfo());
            return;
        }

        if ("/conflicts".equals(subPath) && "GET".equals(method)) {
            sendJson(exchange, 200, service.conflictSummary());
            return;
        }

        if ("/check-conflicts".equals(subPath) && "POST".equals(method)) {
            Long excludeId = parseLongOrNull(query.get("excludeId"));
            TimetableEntry candidate = TimetableEntry.fromMap(readJsonObject(exchange));
            List<Map<String, Object>> warnings = service.previewConflicts(candidate, excludeId);
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("hasConflicts", !warnings.isEmpty());
            res.put("warnings", warnings);
            sendJson(exchange, 200, res);
            return;
        }

        if (subPath.startsWith("/conflicts/suggestions/") && "GET".equals(method)) {
            String rawId = subPath.substring("/conflicts/suggestions/".length());
            long entryId = parseLongRequired(rawId, "Invalid entry ID.");
            sendJson(exchange, 200, service.suggestFreeSlots(entryId));
            return;
        }

        if (subPath.startsWith("/conflicts/") && "PATCH".equals(method)) {
            String encodedKey = subPath.substring("/conflicts/".length());
            String key = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
            Map<String, Object> body = readJsonObject(exchange);
            String status = JsonUtil.asString(body.get("status"));
            String note = JsonUtil.asString(body.get("resolutionNote"));
            sendJson(exchange, 200, service.updateConflictStatus(key, status, note == null ? "" : note));
            return;
        }

        if ("/weekly".equals(subPath) && "GET".equals(method)) {
            sendJson(exchange, 200, service.weeklyIndex());
            return;
        }

        if ("/search".equals(subPath) && "GET".equals(method)) {
            String q = query.getOrDefault("q", "");
            String sortBy = query.getOrDefault("sortBy", "schedule");
            String order = query.getOrDefault("order", "asc");
            sendJson(exchange, 200, toMapList(service.searchAndSort(q, sortBy, order)));
            return;
        }

        if (subPath.startsWith("/time/") && "GET".equals(method)) {
            String startTime = URLDecoder.decode(subPath.substring("/time/".length()), StandardCharsets.UTF_8);
            sendJson(exchange, 200, toMapList(service.findByStartTimeBinarySearch(startTime)));
            return;
        }

        if (subPath.startsWith("/filter/") && "GET".equals(method)) {
            String rest = subPath.substring("/filter/".length());
            int slash = rest.indexOf('/');
            if (slash > 0) {
                String field = URLDecoder.decode(rest.substring(0, slash), StandardCharsets.UTF_8);
                String value = URLDecoder.decode(rest.substring(slash + 1), StandardCharsets.UTF_8);
                if (!FILTER_FIELDS.contains(field)) {
                    sendJson(exchange, 400, Map.of("message", "Use teacher, subject, room, section, or day"));
                    return;
                }
                sendJson(exchange, 200, toMapList(service.filterTimetables(field, value)));
                return;
            }
        }

        if (subPath.endsWith("/reschedule") && "POST".equals(method)) {
            String rawId = subPath.substring(1, subPath.length() - "/reschedule".length());
            long id = parseLongRequired(rawId, "Invalid entry ID.");
            Map<String, Object> body = readJsonObject(exchange);
            TimetableEntry updated = service.rescheduleEntry(
                    id,
                    JsonUtil.asString(body.get("day")),
                    JsonUtil.asString(body.get("startTime")),
                    JsonUtil.asString(body.get("endTime")),
                    JsonUtil.asString(body.get("room"))
            );
            sendJson(exchange, 200, updated.toMap());
            return;
        }

        if (subPath.startsWith("/") && subPath.indexOf('/', 1) == -1) {
            String rawId = subPath.substring(1);
            if ("GET".equals(method)) {
                long id = parseLongRequired(rawId, "Invalid entry ID.");
                TimetableEntry entry = service.findByIdBinarySearch(id);
                if (entry == null) {
                    sendJson(exchange, 404, Map.of("message", "Timetable entry not found."));
                } else {
                    sendJson(exchange, 200, entry.toMap());
                }
                return;
            }
            if ("PUT".equals(method)) {
                long id = parseLongRequired(rawId, "Invalid entry ID.");
                TimetableEntry updated = TimetableEntry.fromMap(readJsonObject(exchange));
                sendJson(exchange, 200, service.updateTimetable(id, updated).toMap());
                return;
            }
            if ("DELETE".equals(method)) {
                long id = parseLongRequired(rawId, "Invalid entry ID.");
                if (service.deleteTimetable(id)) {
                    sendJson(exchange, 200, Map.of("message", "Deleted successfully"));
                } else {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                }
                return;
            }
        }

        sendJson(exchange, 404, Map.of("message", "Endpoint not found."));
    }

    private static List<Map<String, Object>> toMapList(List<TimetableEntry> list) {
        List<Map<String, Object>> result = new ArrayList<>(list.size());
        for (TimetableEntry entry : list) {
            result.add(entry.toMap());
        }
        return result;
    }

    private static void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, Object> readJsonObject(HttpExchange exchange) throws IOException {
        return JsonUtil.parseObject(readBody(exchange));
    }

    private static void sendJson(HttpExchange exchange, int status, Object payload) throws IOException {
        sendText(exchange, status, "application/json; charset=utf-8", JsonUtil.toJson(payload));
    }

    private static void sendText(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return map;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static int parseIntOrDefault(String value, int fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Long parseLongOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long parseLongRequired(String value, String message) {
        Long parsed = parseLongOrNull(value);
        if (parsed == null) {
            throw new ValidationException(message);
        }
        return parsed;
    }
}
