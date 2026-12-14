package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import com.northstar.claims.dao.AdjusterDAO;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.model.Adjuster;

/** Exercises adjuster lookup and the operator login check. */
public class AdjusterDaoTest {

    private final AdjusterDAO dao = new AdjusterDAO();

    @Before
    public void seed() throws Exception {
        TestDatabase.reset();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    private void deactivate(int adjusterId) throws Exception {
        Connection connection = ConnectionPool.getInstance().getConnection();
        Statement statement = connection.createStatement();
        try {
            statement.executeUpdate(
                    "update ADJUSTER set active = false where adjuster_id = " + adjusterId);
        } finally {
            statement.close();
            ConnectionPool.getInstance().release(connection);
        }
    }

    @Test
    public void authenticateReturnsAdjusterForMatchingCredentials() throws Exception {
        Adjuster adjuster = dao.authenticate("supervisor", "supervisor");
        assertEquals(6, adjuster.getAdjusterId());
        assertEquals("supervisor", adjuster.getUsername());
        assertEquals("Sam Taylor", adjuster.getFullName());
        assertEquals("ALL", adjuster.getRegion());
        assertTrue(adjuster.isActive());
    }

    @Test
    public void authenticateRejectsWrongPassword() throws Exception {
        assertNull(dao.authenticate("adjuster1", "legacy2"));
    }

    @Test
    public void authenticateRejectsUnknownUser() throws Exception {
        assertNull(dao.authenticate("nobody", "legacy1"));
    }

    @Test
    public void authenticateIsCaseSensitive() throws Exception {
        assertNull(dao.authenticate("ADJUSTER1", "legacy1"));
        assertNull(dao.authenticate("adjuster1", "LEGACY1"));
    }

    @Test
    public void authenticateDoesNotInterpretSqlInCredentials() throws Exception {
        assertNull(dao.authenticate("supervisor", "' or '1'='1"));
        assertNull(dao.authenticate("' or '1'='1' --", "x"));
    }

    @Test
    public void authenticateRejectsInactiveAdjuster() throws Exception {
        assertEquals(5, dao.authenticate("adjuster5", "legacy5").getAdjusterId());
        deactivate(5);
        assertNull(dao.authenticate("adjuster5", "legacy5"));
        assertFalse(dao.findById(5).isActive());
    }

    @Test
    public void findActiveOrdersByFullNameAndSkipsInactiveAdjusters() throws Exception {
        List active = dao.findActive();
        assertEquals(6, active.size());
        assertEquals("Alex Morgan", ((Adjuster) active.get(0)).getFullName());
        assertEquals("Sam Taylor", ((Adjuster) active.get(5)).getFullName());
        for (int i = 1; i < active.size(); i++) {
            String previous = ((Adjuster) active.get(i - 1)).getFullName();
            String current = ((Adjuster) active.get(i)).getFullName();
            assertTrue(previous.compareTo(current) < 0);
        }
        deactivate(1);
        active = dao.findActive();
        assertEquals(5, active.size());
        assertEquals("Bailey Reed", ((Adjuster) active.get(0)).getFullName());
    }

    @Test
    public void findByIdMapsEveryColumn() throws Exception {
        Adjuster adjuster = dao.findById(2);
        assertEquals(2, adjuster.getAdjusterId());
        assertEquals("adjuster2", adjuster.getUsername());
        assertEquals("legacy2", adjuster.getPassword());
        assertEquals("Bailey Reed", adjuster.getFullName());
        assertEquals("SOUTH", adjuster.getRegion());
        assertTrue(adjuster.isActive());
    }

    @Test
    public void findByIdReturnsNullForUnknownAdjuster() throws Exception {
        assertNull(dao.findById(99));
    }

    @Test
    public void findAllReturnsEveryAdjusterInIdOrder() throws Exception {
        List rows = dao.findAll();
        assertEquals(6, rows.size());
        assertEquals(dao.count(), rows.size());
        for (int i = 0; i < rows.size(); i++) {
            assertEquals(i + 1, ((Adjuster) rows.get(i)).getAdjusterId());
        }
    }

    @Test
    public void deleteRemovesAdjusterAndBlocksLogin() throws Exception {
        dao.delete(4);
        assertNull(dao.findById(4));
        assertEquals(5, dao.count());
        assertNull(dao.authenticate("adjuster4", "legacy4"));
    }
}
