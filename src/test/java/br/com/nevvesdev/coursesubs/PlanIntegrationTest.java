package br.com.nevvesdev.coursesubs;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PlanIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveListarOsPlanosOrdenadosPorPrecoSemExigirLogin() throws Exception {
        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("MONTHLY"))
                .andExpect(jsonPath("$[0].priceCents").value(2990))
                .andExpect(jsonPath("$[1].code").value("ANNUAL"))
                .andExpect(jsonPath("$[1].priceCents").value(29990));
    }
}