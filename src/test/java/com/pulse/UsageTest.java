package com.pulse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UsageTest {
    @Autowired MockMvc mvc;
    @Autowired UsageService service;

    @Test
    void snapshotDoesNotDoubleCountTraffic() {
        var data = service.find(null, null, null);
        assertEquals(239, data.rows().size());
        assertEquals(6, data.notes().size());
        assertEquals(44229319L, data.rows().stream().mapToLong(UsageService.Reading::requests).sum());
        assertEquals(2, data.rows().stream().filter(r -> r.p95Ms() == null).count());
    }

    @Test
    void prefersCanonicalLabelEvenWhenItComesLast() {
        LocalDate date = LocalDate.of(2026, 10, 19);
        var first = new UsageService.Reading(date, "Payments", "east", 99, 2, 200, BigDecimal.ONE);
        var normal = new UsageService.Reading(date, "payments", "east", 10, 1, 100, BigDecimal.ONE);
        var cleaned = UsageService.clean(List.of(first, normal, normal));
        assertEquals(List.of(normal), cleaned.rows());
        assertEquals(2, cleaned.notes().size());
    }

    @Test
    void invalidCostDoesNotRemoveTraffic() throws Exception {
        mvc.perform(get("/api/usage?service=search&from=2026-10-09&to=2026-10-09"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].requests").value(273809))
                .andExpect(jsonPath("$.rows[0].cost_usd").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.rows[0].p95_ms").value(248));
    }

    @Test
    void rejectsBadDates() throws Exception {
        mvc.perform(get("/api/usage?from=2026-10-09&to=2026-10-08")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/usage?from=2026-02-30")).andExpect(status().isBadRequest());
    }
}
