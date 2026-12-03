package vn.rikkei.libra;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryFeaturesTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;

    @Test
    void bookKeywordFindsAuthorIgnoringCase() throws Exception {
        mvc.perform(get("/api/books").param("keyword", "hAwKiNg"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test @Transactional
    void borrowDueDateIsFourteenDaysAndCanRenew() throws Exception {
        MvcResult borrowed = mvc.perform(post("/api/loans").contentType("application/json")
                .content("{\"bookId\":1,\"readerEmail\":\"test@example.com\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.dueDate").value(java.time.LocalDate.now().plusDays(14).toString())).andReturn();
        long id = mapper.readTree(borrowed.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/loans/" + id + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(java.time.LocalDate.now().plusDays(21).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));
    }

    @Test @Transactional
    void returnIncreasesAvailableCopies() throws Exception {
        int before = jdbc.queryForObject("select available_copies from books where id=1", Integer.class);
        MvcResult borrowed = mvc.perform(post("/api/loans").contentType("application/json")
                .content("{\"bookId\":1,\"readerEmail\":\"return@example.com\"}"))
                .andExpect(status().isCreated()).andReturn();
        long loanId = mapper.readTree(borrowed.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/loans/" + loanId + "/return")).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(before, jdbc.queryForObject("select available_copies from books where id=1", Integer.class));
    }

    @Test @Transactional
    void readerWithoutLoansGetsEmptyListAndAiValidationDoesNotCallLlm() throws Exception {
        mvc.perform(get("/api/readers/nobody@example.com/loans")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/api/ai/recommendations").contentType("application/json").content("{\"query\":\"  \",\"limit\":2}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }
}
