package app.takedock.observer;

import static org.junit.Assert.*;
import org.junit.Test;

public final class QuietSessionTest {
    private static final class Fake implements QuietSession.Policy {
        boolean permission = true;
        boolean active;
        boolean fail;
        int activations;
        int releases;
        @Override public boolean permitted() { return permission; }
        @Override public void activate() {
            activations++;
            active = true;
            if (fail) throw new SecurityException();
        }
        @Override public boolean active() { return active; }
        @Override public void release() { releases++; active = false; }
    }

    private final Fake phone = new Fake();
    private final QuietSession session = new QuietSession(phone);

    @Test public void foregroundBeforeRecordingNeedsLiveDesktopAndClearsOnExit() {
        assertEquals("ready", session.update(false, true, 10));
        assertFalse(session.needsDesktop());
        assertEquals("waiting", session.update(true, false, 20));
        assertFalse(phone.active);
        assertTrue(session.needsDesktop());
        assertEquals("active", session.update(true, true, 30));
        assertEquals("active", session.update(true, true, 5030));
        assertEquals(1, phone.activations);
        assertEquals("ready", session.update(false, false, 5050));
        assertFalse(phone.active);
        assertEquals("ready", session.update(false, true, 5051));
        assertEquals("waiting", session.update(true, false, 5052));
    }

    @Test public void disconnectExpiresAndLateReplyCannotReopenClosedSession() {
        session.update(true, true, 100);
        assertEquals("active", session.update(true, false, 99 + QuietSession.LEASE_MS));
        assertEquals("waiting", session.update(true, false, 100 + QuietSession.LEASE_MS));
        assertFalse(phone.active);
        session.update(true, true, 101 + QuietSession.LEASE_MS);
        assertTrue(phone.active);
        session.close();
        assertFalse(phone.active);
        assertEquals("unavailable", session.update(true, true, 50000));
        assertFalse(phone.active);
    }

    @Test public void noPermissionNeverWritesAndGrantRecoversOrphan() {
        phone.permission = false;
        assertEquals("permission", session.update(true, true, 1));
        assertEquals(0, phone.activations + phone.releases);
        phone.permission = true;
        phone.active = true;
        assertEquals("waiting", session.update(true, false, 2));
        assertFalse(phone.active);
        assertEquals("active", session.update(true, true, 3));
        phone.permission = false;
        assertEquals("permission", session.update(true, false, 4));
        phone.permission = true;
        assertEquals("ready", session.update(false, false, 5));
        assertFalse(phone.active);
    }

    @Test public void respectsManualSnoozeAndCleansUpPartialActivation() {
        session.update(true, true, 10);
        phone.active = false;
        assertEquals("limited", session.update(true, true, 20));
        assertEquals(1, phone.activations);
        session.update(false, false, 30);
        phone.fail = true;
        assertEquals("unavailable", session.update(true, true, 40));
        session.close();
        assertFalse(phone.active);
    }
}
