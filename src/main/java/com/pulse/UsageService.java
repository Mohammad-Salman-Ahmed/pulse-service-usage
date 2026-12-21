package com.pulse;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class UsageService {
    public record Reading(LocalDate date, String service, String region, long requests, long errors,
                          @JsonProperty("p95_ms") Integer p95Ms,
                          @JsonProperty("cost_usd") BigDecimal costUsd) {}

    public record Snapshot(List<Reading> rows, List<String> notes) {}
    private record Key(LocalDate date, String service, String region) {}

    private final Snapshot snapshot;

    public UsageService(ObjectMapper mapper) throws IOException {
        var file = new ClassPathResource("static/service-usage.json");
        try (var input = file.getInputStream()) {
            snapshot = clean(Arrays.asList(mapper.readValue(input, Reading[].class)));
        }
    }

    public Snapshot find(String service, LocalDate from, LocalDate to) {
        var filtered = snapshot.rows().stream()
                .filter(r -> service == null || service.isBlank() || r.service().equalsIgnoreCase(service))
                .filter(r -> from == null || !r.date().isBefore(from))
                .filter(r -> to == null || !r.date().isAfter(to))
                .toList();
        return new Snapshot(filtered, snapshot.notes());
    }

    static Snapshot clean(List<Reading> input) {
        Map<Key, Reading> seen = new LinkedHashMap<>();
        List<String> notes = new ArrayList<>();
        List<Reading> sorted = new ArrayList<>(input);
        // If two labels collide, prefer the original lowercase label regardless of file order.
        sorted.sort(Comparator.comparing(r -> !r.service().equals(normalize(r.service()))));
        for (Reading r : sorted) {
            String name = normalize(r.service());
            Key key = new Key(r.date(), name, r.region());
            Reading prior = seen.putIfAbsent(key, r);
            if (prior != null) {
                String issue = prior.equals(r) ? "duplicate removed" : "conflicting row excluded (" + r.service() + ")";
                notes.add(r.date() + " " + name + " " + r.region() + " — " + issue);
            }
        }

        List<Reading> rows = new ArrayList<>();
        Set<LocalDate> dates = new TreeSet<>();
        Map<String, Set<LocalDate>> coverage = new TreeMap<>();
        for (Reading r : seen.values()) {
            String name = normalize(r.service());
            String label = r.date() + " " + name + " " + r.region() + " — ";
            BigDecimal cost = r.costUsd();
            if (cost == null || cost.signum() < 0) {
                notes.add(label + "unverified cost excluded from spend");
                cost = null;
            }
            if (r.p95Ms() == null) {
                notes.add(label + "missing p95 omitted from peak");
            }
            rows.add(new Reading(r.date(), name, r.region(), r.requests(), r.errors(), r.p95Ms(), cost));
            dates.add(r.date());
            coverage.computeIfAbsent(name, ignored -> new HashSet<>()).add(r.date());
        }
        for (String name : coverage.keySet()) {
            for (LocalDate date : dates) {
                if (!coverage.get(name).contains(date)) {
                    notes.add(date + " " + name + " — no reading, no estimate");
                }
            }
        }
        Collections.sort(notes);
        return new Snapshot(List.copyOf(rows), List.copyOf(notes));
    }

    private static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
