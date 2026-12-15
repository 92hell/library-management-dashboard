package com.helmifr.library.loan;

import com.helmifr.library.common.ConflictException;
import com.helmifr.library.fine.FineDtos.LoanFine;
import com.helmifr.library.fine.FineService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Builds LoanResponses, adding what needs a lookup: queue position, whether it can be renewed, late
 * fee. A list is looked up as a whole (a fixed number of queries, however many loans it has).
 */
@Component
@RequiredArgsConstructor
class LoanViews {

    private final LoanRepository loans;
    private final LoanPolicy policy;
    private final FineService fines;
    private final Clock clock;

    LoanResponse of(Loan loan) {
        return ofAll(List.of(loan)).get(0);
    }

    List<LoanResponse> ofAll(List<Loan> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now(clock);
        Map<Long, Integer> positions = queuePositions(booksOf(list, LoanStatus.WAITLISTED));
        Set<Long> activeBooks = booksOf(list, LoanStatus.ACTIVE);
        Set<Long> waitedFor = activeBooks.isEmpty() ? Set.of() : new HashSet<>(loans.booksSomeoneIsWaitingFor(activeBooks));
        Map<Long, LoanFine> fees = fines.onLoans(list, today);
        return list.stream()
                .map(loan -> LoanResponse.from(loan, today,
                        loan.getStatus() == LoanStatus.WAITLISTED ? positions.get(loan.getId()) : null,
                        loan.getStatus() == LoanStatus.ACTIVE && whyNotRenewable(loan, today, waitedFor::contains) == null,
                        fees.get(loan.getId())))
                .toList();
    }

    /** Why a loan cannot be renewed (the refusal to throw), or null if it can. */
    ConflictException whyNotRenewable(Loan loan, LocalDate today) {
        return whyNotRenewable(loan, today, loans::anyoneWaitingFor);
    }

    private ConflictException whyNotRenewable(Loan loan, LocalDate today, Predicate<Long> someoneWaitingForBook) {
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            return new ConflictException("Only books on loan can be renewed.");
        }
        if (loan.isOverdue(today)) {
            return new ConflictException("Overdue loans cannot be renewed; please return the book.");
        }
        if (loan.getMember().cardExpiredOn(today)) {
            return new ConflictException("The library card has expired; renew it at the desk before renewing loans.");
        }
        if (loan.getRenewalCount() >= policy.maxRenewals()) {
            return new ConflictException("This loan has already been renewed the maximum number of times.");
        }
        if (someoneWaitingForBook.test(loan.getBook().getId())) {
            return new ConflictException("Someone is waiting for this book, so it cannot be renewed.");
        }
        return null;
    }

    private static Set<Long> booksOf(List<Loan> list, LoanStatus status) {
        return list.stream().filter(l -> l.getStatus() == status).map(l -> l.getBook().getId()).collect(Collectors.toSet());
    }

    /** loanId -> place in its book's queue (1 = next in line), for the queues of these books. */
    private Map<Long, Integer> queuePositions(Set<Long> bookIds) {
        Map<Long, Integer> positions = new HashMap<>();
        if (bookIds.isEmpty()) {
            return positions;
        }
        Long book = null;
        int place = 0;
        for (Object[] row : loans.findQueues(bookIds)) {
            if (!row[1].equals(book)) {
                book = (Long) row[1];
                place = 0;
            }
            positions.put((Long) row[0], ++place);
        }
        return positions;
    }
}
