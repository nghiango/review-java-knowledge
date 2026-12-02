package lab.jpahibernate.locking;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Lock failures are expected outcomes, not server errors: tell the client what to do next.
@RestControllerAdvice
public class InventoryConflictAdvice {

    // Someone else changed the item since the client read it: reload and decide again.
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail staleVersion(OptimisticLockingFailureException conflict) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.CONFLICT,
                        "The item was changed by another request. Reload it and try again.");
        problem.setTitle("Stale version");
        return problem;
    }

    // NOWAIT found the row locked: nothing changed, the same request may simply be retried.
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ProblemDetail rowBusy(PessimisticLockingFailureException busy) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.CONFLICT,
                        "The item is being updated by another request. Try again shortly.");
        problem.setTitle("Item busy");
        return problem;
    }
}
