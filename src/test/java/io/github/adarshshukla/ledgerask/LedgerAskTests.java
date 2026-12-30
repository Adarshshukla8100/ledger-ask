package io.github.adarshshukla.ledgerask;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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
    void addsUpSpendingByCategoryForOneMonth() throws Exception {
        // No month given means the last full one, February. The salary received is not spending.
        mvc.perform(get("/api/spending").with(user("asha"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-02"))
                .andExpect(jsonPath("$.latest").value("2026-03"))
                .andExpect(jsonPath("$.categories[*].category", contains("RENT", "SHOPPING", "FOOD", "TRAVEL")))
                .andExpect(jsonPath("$.categories[*].total", contains(18000.00, 9298.00, 2760.75, 1845.00)));
        mvc.perform(get("/api/spending?month=2026-01").with(user("asha")))
                .andExpect(jsonPath("$.categories[*].total", contains(2499.00, 540.00)));
        mvc.perform(get("/api/spending").with(user("ravi")))
                .andExpect(jsonPath("$.categories[*].total", contains(15999.00, 980.00)));
        mvc.perform(get("/api/spending?month=2020-01").with(user("asha")))
                .andExpect(jsonPath("$.categories", hasSize(0)));
        mvc.perform(get("/api/spending?month=soon").with(user("asha"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/spending")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginPageIsPublicButTheAppIsNot() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(forwardedUrl("/login.html"));
        for (var file : List.of("/login.html", "/login.js", "/style.css")) {
            mvc.perform(get(file)).andExpect(status().isOk());
        }
        mvc.perform(get("/").accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").with(user("asha"))).andExpect(jsonPath("$.username").value("asha"));
        mvc.perform(formLogin().user("asha").password("wrong")).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void apiDocsListTheEndpointsButNeedLogin() throws Exception {
        mvc.perform(get("/v3/api-docs").accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/v3/api-docs").with(user("asha"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("LedgerAsk API"))
                .andExpect(jsonPath("$.paths.keys()", containsInAnyOrder("/api/ask", "/api/me", "/api/accounts",
                        "/api/transactions", "/api/transactions.csv", "/api/totals", "/api/spending", "/api/audit")))
                // The customer comes from the login, so it must never be offered as a parameter.
                .andExpect(jsonPath("$.paths['/api/accounts'].get.parameters").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html").with(user("asha"))).andExpect(status().isOk());
    }

    @Test
    void healthIsPublicButDetailsNeedLogin() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/health").with(user("asha")))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(content().string(not(containsString("path"))));
        mvc.perform(get("/actuator/env").with(user("asha"))).andExpect(status().isNotFound());
    }

    @Test
    void mcpNeedsAPasswordEvenWithABrowserSession() throws Exception {
        var request = """
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""";
        mvc.perform(mcp(request)).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
        mvc.perform(mcp(request).with(httpBasic("asha", "wrong"))).andExpect(status().isUnauthorized());
        var session = (MockHttpSession) mvc.perform(formLogin().user("asha").password("asha-demo")).andReturn()
                .getRequest().getSession();
        mvc.perform(mcp(request).session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void mcpOffersOnlyTheThreeReadOnlyLookups() throws Exception {
        mvc.perform(mcp("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""").with(httpBasic("asha", "asha-demo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.tools[*].name",
                        containsInAnyOrder("accountBalances", "totalSpent", "findTransactions")))
                .andExpect(jsonPath("$.result.tools[*].annotations.readOnlyHint", everyItem(is(true))))
                // No tool may let the AI say whose money to look at.
                .andExpect(content().string(not(containsString("username"))));
    }

    @Test
    void mcpAnswersForTheLoggedInCustomerAndIsAudited() throws Exception {
        callTool("asha", "totalSpent", "{\"from\":\"2026-02-01\",\"to\":\"2026-02-28\",\"category\":\"FOOD\"}")
                .andExpect(jsonPath("$.result.content[0].text").value("2760.75"));
        callTool("ravi", "accountBalances", "{}")
                .andExpect(jsonPath("$.result.content[0].text", containsString("12040.00")))
                .andExpect(jsonPath("$.result.content[0].text", containsString("ravi")))
                .andExpect(jsonPath("$.result.content[0].text", not(containsString("84250.75"))));
        mvc.perform(get("/api/audit").with(user("ravi")))
                .andExpect(jsonPath("$[0].mode").value("mcp"))
                .andExpect(jsonPath("$[0].lookups", containsString("accountBalances")));
        callTool("asha", "findTransactions", "{\"from\":\"2026-03-01\",\"to\":\"2026-02-01\"}")
                .andExpect(jsonPath("$.result.isError").value(true));
        mvc.perform(get("/api/audit").with(user("asha"))).andExpect(jsonPath("$[0].outcome").value("FAILED"));
    }

    @Test
    void totalsCoverOnlyTheDatesAndCustomerAsked() throws Exception {
        var february = "?from=2026-02-01&to=2026-02-28";
        mvc.perform(get("/api/totals" + february).with(user("asha")))
                .andExpect(jsonPath("$.in").value(65000.00)).andExpect(jsonPath("$.out").value(31903.75));
        mvc.perform(get("/api/totals" + february + "&category=FOOD").with(user("asha")))
                .andExpect(jsonPath("$.in").value(0.00)).andExpect(jsonPath("$.out").value(2760.75));
        mvc.perform(get("/api/totals").with(user("nobody"))).andExpect(jsonPath("$.out").value(0.00));
        mvc.perform(get("/api/totals")).andExpect(status().isUnauthorized());
    }

    @Test
    void downloadsTheMatchingTransactionsAsCsv() throws Exception {
        mvc.perform(get("/api/transactions.csv?from=2026-02-01&to=2026-02-28&category=FOOD").with(user("asha")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("transactions.csv")))
                .andExpect(content().string("""
                        Date,Merchant,Category,Direction,Amount
                        2026-02-14,"Big Bazaar",FOOD,DEBIT,2310.25
                        2026-02-04,"Swiggy",FOOD,DEBIT,450.50
                        """.replace("\n", "\r\n")));
        mvc.perform(get("/api/transactions.csv")).andExpect(status().isUnauthorized());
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

    private ResultActions callTool(String username, String tool, String arguments) throws Exception {
        return mvc.perform(mcp("""
                {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"%s","arguments":%s}}"""
                .formatted(tool, arguments)).with(httpBasic(username, username + "-demo"))).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder mcp(String json) {
        return post("/mcp").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM).content(json);
    }

    private ResultActions ask(String username, String question) throws Exception {
        return mvc.perform(post("/api/ask").with(user(username)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + question + "\"}"));
    }
}
