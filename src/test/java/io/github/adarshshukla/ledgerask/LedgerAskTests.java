package io.github.adarshshukla.ledgerask;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClock.class)
class LedgerAskTests {

    @Autowired
    MockMvc mvc;
    @Autowired
    HikariDataSource dataSource;

    @Test
    void demoCustomerCanLogInAndWrongPasswordCannot() throws Exception {
        mvc.perform(formLogin().user("asha").password("asha-demo")).andExpect(authenticated().withUsername("asha"));
        mvc.perform(formLogin().user("asha").password("wrong")).andExpect(unauthenticated());
    }

    /** Every pooled connection can close at once, for example after the computer sleeps. */
    @Test
    void customersCanStillLogInAfterAllDatabaseConnectionsClose() throws Exception {
        for (int i = 0; i < 5; i++) {
            dataSource.getHikariPoolMXBean().softEvictConnections();
            Thread.sleep(200);
        }
        mvc.perform(formLogin().user("asha").password("asha-demo")).andExpect(authenticated().withUsername("asha"));
    }

    @Test
    void apiNeedsLogin() throws Exception {
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is my balance?\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void askNeedsCsrfToken() throws Exception {
        mvc.perform(post("/api/ask").with(user("asha")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is my balance?\"}")).andExpect(status().isForbidden());
    }

    @Test
    void totalsFoodSpendingForLastMonthOnly() throws Exception {
        // February: 450.50 + 2310.25. January's 540.00 and March's 615.00 must not count.
        ask("asha", "How much did I spend on food last month?").andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("You spent ₹2,760.75 from 1 Feb 2026 to 28 Feb 2026."))
                .andExpect(jsonPath("$.mode").value("demo"))
                .andExpect(jsonPath("$.lookups[0].name").value("totalSpent"));
    }

    @Test
    void listsPaymentsAboveAnAmountToOneMerchant() throws Exception {
        ask("asha", "Show payments above ₹5,000 to Amazon").andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("9 Feb 2026  Amazon  ₹7,999.00"));
    }

    @Test
    void customersOnlySeeTheirOwnData() throws Exception {
        ask("ravi", "Show payments to Amazon")
                .andExpect(jsonPath("$.answer").value("7 Feb 2026  Amazon  ₹15,999.00"));
        ask("ravi", "What is my balance?").andExpect(jsonPath("$.answer").value("Savings: ₹12,040.00"));
        ask("asha", "What is my balance?").andExpect(jsonPath("$.answer").value("Savings: ₹84,250.75"));
        mvc.perform(get("/api/transactions").with(user("ravi"))).andExpect(jsonPath("$.matches").value(2));
    }

    @Test
    void restFiltersWorkAndTreatInputAsPlainText() throws Exception {
        mvc.perform(get("/api/transactions?category=FOOD&from=2026-02-01&to=2026-02-28").with(user("asha")))
                .andExpect(jsonPath("$.matches").value(2))
                .andExpect(jsonPath("$.transactions[*].category", everyItem(is("FOOD"))));
        mvc.perform(get("/api/transactions").param("merchant", "%").with(user("asha")))
                .andExpect(jsonPath("$.matches").value(0));
        mvc.perform(get("/api/transactions").param("merchant", "' or '1'='1").with(user("asha")))
                .andExpect(jsonPath("$.matches").value(0));
    }

    @Test
    void rejectsBadInput() throws Exception {
        ask("asha", " ").andExpect(status().isBadRequest());
        ask("asha", "x".repeat(301)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/transactions?from=2026-03-01&to=2026-02-01").with(user("asha")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/transactions?category=PETS").with(user("asha"))).andExpect(status().isBadRequest());
    }

    @Test
    void everyQuestionIsAuditedForThatCustomerOnly() throws Exception {
        ask("ravi", "How much did I spend on food last month?");
        mvc.perform(get("/api/audit").with(user("ravi")))
                .andExpect(jsonPath("$[0].question").value("How much did I spend on food last month?"))
                .andExpect(jsonPath("$[0].outcome").value("ANSWERED"))
                .andExpect(jsonPath("$[0].lookups", containsString("category=FOOD")));
        ask("asha", "What is my balance?");
        mvc.perform(get("/api/audit").with(user("asha")))
                .andExpect(jsonPath("$[*].lookups", everyItem(not(containsString("980.00")))));
        mvc.perform(get("/api/audit").with(user("nobody"))).andExpect(jsonPath("$", hasSize(0)));
    }

    private ResultActions ask(String username, String question) throws Exception {
        return mvc.perform(post("/api/ask").with(user(username)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + question + "\"}"));
    }
}
