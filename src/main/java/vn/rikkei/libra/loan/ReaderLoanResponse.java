package vn.rikkei.libra.loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record ReaderLoanResponse(Long id, Long bookId, String bookTitle, LocalDate borrowedAt,
        LocalDate dueDate, LocalDate returnedAt, Integer renewCount, String status,
        long overdueDays, long lateFee) {
    public static ReaderLoanResponse from(Loan loan, LocalDate today) {
        String status = loan.getReturnedAt() != null ? "RETURNED"
                : loan.getDueDate().isBefore(today) ? "OVERDUE" : "ACTIVE";
        long days = switch (status) {
            case "OVERDUE" -> ChronoUnit.DAYS.between(loan.getDueDate(), today);
            case "RETURNED" -> Math.max(0, ChronoUnit.DAYS.between(loan.getDueDate(), loan.getReturnedAt()));
            default -> 0;
        };
        return new ReaderLoanResponse(loan.getId(), loan.getBook().getId(), loan.getBook().getTitle(),
                loan.getBorrowedAt(), loan.getDueDate(), loan.getReturnedAt(), loan.getRenewCount(), status,
                days, days * 5000);
    }
}
