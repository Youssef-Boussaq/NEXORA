package com.nexora.app.core.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EventTest {

    @Test
    public void getContentIfNotHandled_returnsContentOnlyOnce() {
        Event<String> event = new Event<>("saved");
        assertEquals("saved", event.getContentIfNotHandled());
        assertNull(event.getContentIfNotHandled());
        assertEquals("saved", event.peekContent());
    }

    @Test
    public void result_successAndFailure() {
        Result<Integer> ok = Result.success(3);
        assertTrue(ok.isSuccess());
        assertEquals(Integer.valueOf(3), ok.getValue());

        Result<Integer> failed = Result.failure(new IllegalStateException("boom"));
        assertFalse(failed.isSuccess());
        assertNull(failed.getValue());
        assertEquals("boom", failed.getError().getMessage());
    }
}
