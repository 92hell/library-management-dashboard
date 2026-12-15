package com.helmifr.library.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.helmifr.library.account.UserAccount;
import com.helmifr.library.book.Book;
import com.helmifr.library.fine.Fine;
import com.helmifr.library.fine.FinePayment;
import com.helmifr.library.fine.FinePaymentRepository;
import com.helmifr.library.fine.FineRepository;
import com.helmifr.library.member.Member;
import com.helmifr.library.support.Api;
import com.helmifr.library.support.IntegrationTest;
import com.helmifr.library.support.TestData;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * Lists of loans and fines are built with a fixed number of queries, however many rows they show:
 * queue positions, "can it be renewed", late fees and fee payments are looked up for the whole page
 * at once, not once per row.
 */
@IntegrationTest
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@DisplayName("Lists of loans and fines: queries do not grow with the number of rows")
class ListQueryCountTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired Api api;
    @Autowired TestData data;
    @Autowired LoanRepository loans;
    @Autowired FineRepository fines;
    @Autowired FinePaymentRepository payments;
    @Autowired EntityManager entityManager;
    @Autowired EntityManagerFactory entityManagerFactory;
    UserAccount librarian;
    UserAccount customer;
    Member waiter;
    int rows;

    @BeforeEach
    void setUp() {
        librarian = data.librarian("Lina");
        customer = data.customer("Siti");
        waiter = data.member("Waiting Reader");
    }

    /**
     * Adds {@code count} sets of rows for the customer: a book on loan that someone is waiting for, a
     * place in a queue, and a late return with a part-paid fee.
     */
    private void addRows(int count) {
        Member member = customer.getMember();
        for (int i = 0; i < count; i++) {
            int n = ++rows;
            Book wanted = data.book("Wanted " + n);
            data.activeLoan(wanted, member, TODAY.minusDays(3), TODAY.plusDays(11));
            Loan someoneElse = data.loan(wanted, waiter, LoanStatus.WAITLISTED, null, null, null);
            someoneElse.setRequestedAt(Instant.now());
            loans.save(someoneElse);

            Book queued = data.book("Queued " + n);
            data.activeLoan(queued, waiter, TODAY.minusDays(3), TODAY.plusDays(11));
            Loan inQueue = data.loan(queued, member, LoanStatus.WAITLISTED, null, null, null);
            inQueue.setRequestedAt(Instant.now());
            loans.save(inQueue);

            Loan late = data.loan(data.book("Late " + n), member, LoanStatus.RETURNED, TODAY.minusDays(30),
                    TODAY.minusDays(16), TODAY.minusDays(10));
            Fine fine = new Fine();
            fine.setLoan(late);
            fine.setMember(member);
            fine.setAmount(6000);
            fine.setDaysLate(6);
            fine.setPaidAmount(1000);
            fine = fines.save(fine);
            FinePayment payment = new FinePayment();
            payment.setFine(fine);
            payment.setAmount(1000);
            payment.setPaidAt(Instant.now());
            payment.setRecordedBy("lina");
            payments.save(payment);
        }
        entityManager.flush();
    }

    /** SQL statements run to answer {@code url} for {@code who}, on a cold persistence context. */
    private long statementsFor(UserAccount who, String url) throws Exception {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        api.as(who).get(url).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/api/borrowed-books?size=100", "/api/my/loans", "/api/fines?size=100", "/api/my/fines"})
    @DisplayName("the same number of queries for 2 rows of each kind as for 6")
    void queriesDoNotGrowWithRows(String url) throws Exception {
        UserAccount who = url.startsWith("/api/my/") ? customer : librarian;
        addRows(2);
        long fewRows = statementsFor(who, url);
        addRows(4);
        long manyRows = statementsFor(who, url);

        assertThat(manyRows).as("statements for 6 rows of each kind vs 2 (%s)", url).isEqualTo(fewRows);
    }

    @org.junit.jupiter.api.Test
    @DisplayName("the batched list shows the same queue positions, renewability and fees as before")
    void sameAnswers() throws Exception {
        addRows(2);
        entityManager.clear();
        api.as(customer).get("/api/my/loans")
                .andExpect(jsonPath("$[?(@.status == 'WAITLISTED')].queuePosition").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(1))))
                .andExpect(jsonPath("$[?(@.status == 'ACTIVE')].canRenew").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(false))))
                .andExpect(jsonPath("$[?(@.status == 'RETURNED')].fine.outstanding").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(5000))));
        api.as(customer).get("/api/my/fines")
                .andExpect(jsonPath("$.fines[*].payments.length()").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(1))));
    }
}
