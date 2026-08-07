package com.portfolio.ledger.adapter.in.web;

import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;
import com.portfolio.ledger.domain.exception.InvalidAmountScaleException;
import com.portfolio.ledger.domain.exception.SameAccountTransferException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.TransactionException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.SocketTimeoutException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.Set;

/** Maps domain and validation failures to RFC 7807 Problem Details responses. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /** Guards against pathological or cyclic cause chains while classifying failures. */
    private static final int MAX_CAUSE_DEPTH = 20;

    @ExceptionHandler(AccountNotFoundException.class)
    public ProblemDetail handleAccountNotFound(AccountNotFoundException ex) {
        return problemDetail(HttpStatus.NOT_FOUND, "account-not-found", ex.getMessage());
    }

    @ExceptionHandler(InsufficientBalanceException.class)
    public ProblemDetail handleInsufficientBalance(InsufficientBalanceException ex) {
        return problemDetail(HttpStatus.UNPROCESSABLE_ENTITY, "insufficient-balance", ex.getMessage());
    }

    @ExceptionHandler(CurrencyMismatchException.class)
    public ProblemDetail handleCurrencyMismatch(CurrencyMismatchException ex) {
        return problemDetail(HttpStatus.UNPROCESSABLE_ENTITY, "currency-mismatch", ex.getMessage());
    }

    /**
     * Bean Validation only checks that the amount is greater than zero, not that its
     * scale fits the currency, so this is the first place 10.005 USD can be refused.
     * 422 rather than 400: the body parsed and is well formed, it is the value that the
     * domain will not accept.
     */
    @ExceptionHandler(InvalidAmountScaleException.class)
    public ProblemDetail handleInvalidAmountScale(InvalidAmountScaleException ex) {
        return problemDetail(HttpStatus.UNPROCESSABLE_ENTITY, "invalid-amount-scale", ex.getMessage());
    }

    @ExceptionHandler(SameAccountTransferException.class)
    public ProblemDetail handleSameAccountTransfer(SameAccountTransferException ex) {
        return problemDetail(HttpStatus.UNPROCESSABLE_ENTITY, "same-account-transfer", ex.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLocking(OptimisticLockingFailureException ex) {
        return problemDetail(HttpStatus.CONFLICT, "concurrent-modification",
                "the account was modified concurrently, retry the request");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        return problemDetail(HttpStatus.BAD_REQUEST, "invalid-request", ex.getMessage());
    }

    /**
     * Any failure from the data layer. Keeps the RFC 7807 contract intact for
     * infrastructure errors too — otherwise a database problem is the one case
     * where clients get Spring's default error body instead of problem+json,
     * precisely when things are already going wrong.
     *
     * A lost database surfaces as more than one exception type depending on pool
     * state: CannotCreateTransactionException when no live connection can be
     * acquired, JpaSystemException when a checked-out connection dies mid-query.
     * Enumerating those types is brittle, so the cause chain is inspected instead
     * and only genuine connectivity failures become a retryable 503. Anything else
     * (a constraint violation, say) stays a 500 — calling it "database
     * unavailable" would send whoever debugs it down the wrong path.
     *
     * OptimisticLockingFailureException is also a DataAccessException but keeps
     * its own 409 handler: Spring resolves to the handler closest in the exception
     * hierarchy, not by declaration order.
     */
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<ProblemDetail> handleDataLayerFailure(Exception ex) {
        if (isConnectivityFailure(ex)) {
            ProblemDetail problem = problemDetail(HttpStatus.SERVICE_UNAVAILABLE, "database-unavailable",
                    "the service is temporarily unable to reach its database, retry shortly");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header(HttpHeaders.RETRY_AFTER, "5")
                    .body(problem);
        }
        ProblemDetail problem = problemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "data-access-error",
                "the request could not be completed due to a data access failure");
        return ResponseEntity.internalServerError().body(problem);
    }

    /**
     * SQLState class "08" is the SQL standard's connection-exception family.
     * PostgreSQL reports a server that is going away under class "57" instead
     * (operator intervention), which is what a graceful `pg_ctl stop` produces:
     * the backend actively terminates live connections rather than letting them
     * time out. Both mean "the database is unavailable", not "the request was
     * wrong", so both are retryable.
     */
    private static final Set<String> UNAVAILABLE_SQL_STATES = Set.of(
            "57P01", // admin_shutdown: terminating connection due to administrator command
            "57P02", // crash_shutdown
            "57P03"  // cannot_connect_now: server is starting up or shutting down
    );

    private static boolean isConnectivityFailure(Throwable throwable) {
        Throwable cause = throwable;
        for (int depth = 0; cause != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (cause instanceof SQLTransientConnectionException || cause instanceof SocketTimeoutException) {
                return true;
            }
            // Hibernate could not commit or roll back over JDBC. If the transaction
            // cannot even be undone the connection is unusable, whatever the driver
            // called it — and the original failure is already lost, replaced by this
            // one, so no SQLState survives to inspect.
            if (cause instanceof org.hibernate.TransactionException && cause.getCause() instanceof SQLException) {
                return true;
            }
            if (cause instanceof SQLException sqlException) {
                String sqlState = sqlException.getSQLState();
                if (sqlState != null && (sqlState.startsWith("08") || UNAVAILABLE_SQL_STATES.contains(sqlState))) {
                    return true;
                }
            }
            Throwable next = cause.getCause();
            cause = (next == cause) ? null : next;
        }
        return false;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                    HttpHeaders headers, HttpStatusCode status,
                                                                    WebRequest request) {
        ProblemDetail problem = problemDetail(HttpStatus.BAD_REQUEST, "validation-failed", "request validation failed");
        problem.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::toString)
                .toList());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    private ProblemDetail problemDetail(HttpStatus status, String type, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(java.net.URI.create("https://ledger.portfolio.dev/problems/" + type));
        problem.setTitle(status.getReasonPhrase());
        return problem;
    }
}
