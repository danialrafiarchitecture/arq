package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ConstraintFailureTest {
    @Test fun onlyKnownGrammarErrorsCanRelaxSchema() {
        assertTrue(ConstraintFailure.recoverable(IllegalStateException("Status Code: 13: ParserTooComplex")))
        assertTrue(ConstraintFailure.recoverable(RuntimeException("wrapped",Exception("token doesn't satisfy the grammar"))))
        assertFalse(ConstraintFailure.recoverable(OutOfMemoryError("GPU allocation failed")))
        assertFalse(ConstraintFailure.recoverable(IllegalArgumentException("Unknown account")))
        assertFalse(ConstraintFailure.recoverable(Exception("ParserTooComplex",java.util.concurrent.CancellationException("stop"))))
    }
}
