package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import com.northstar.claims.dao.ClaimDAO;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.model.Claim;
import com.northstar.claims.util.DatabaseBootstrap;

/** Exercises the CLAIM gateway reads and workflow updates against fresh seed data. */
public class ClaimDAOTest {

    private final ClaimDAO dao = new ClaimDAO();

    @Before
    public void seed() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        ConnectionPool.getInstance().closeAll();
        DatabaseBootstrap.bootstrap(true);
    }

    @AfterClass
    public static void releasePool() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @Test
    public void findByIdMapsEveryColumn() throws Exception {
        Claim claim = dao.findById(1);
        assertEquals(1, claim.getClaimId());
        assertEquals("CLM-00001", claim.getClaimNumber());
        assertEquals(1, claim.getPolicyId());
        assertEquals("Claimant 1", claim.getClaimantName());
        assertEquals("2019-01-15", claim.getLossDate());
        assertEquals("2019-03-15", claim.getReportedDate());
        assertEquals("FIRE", claim.getLossType());
        assertEquals("Seeded claim 1", claim.getDescription());
        assertEquals("OPEN", claim.getStatus());
        assertEquals(1001.0, claim.getReserveAmount(), 0.0);
        assertEquals("adjuster1", claim.getAssignedAdjuster());
        assertEquals("supervisor", claim.getCreatedBy());
        assertEquals("2019-03-15", claim.getCreatedDate());
    }

    @Test
    public void findByIdReturnsNullForUnknownClaim() throws Exception {
        assertNull(dao.findById(99999));
    }

    @Test
    public void findAllReturnsSeededClaimsInIdOrder() throws Exception {
        List claims = dao.findAll();
        assertEquals(120, claims.size());
        assertEquals(120, dao.count());
        for (int i = 0; i < claims.size(); i++) {
            assertEquals(i + 1, ((Claim) claims.get(i)).getClaimId());
        }
    }

    @Test
    public void findByStatusReturnsOnlyMatchingClaims() throws Exception {
        List claims = dao.findByStatus("INVESTIGATING");
        assertEquals(24, claims.size());
        for (int i = 0; i < claims.size(); i++) {
            assertEquals("INVESTIGATING", ((Claim) claims.get(i)).getStatus());
        }
        assertTrue(dao.findByStatus("ARCHIVED").isEmpty());
    }

    @Test
    public void searchMatchesDescriptionFragment() throws Exception {
        List claims = dao.search("claim 11", null);
        assertEquals(11, claims.size());
        assertEquals(11, dao.search("claim 11", "").size());
        assertTrue(dao.search("no such description", null).isEmpty());
    }

    @Test
    public void searchAppliesOptionalStatusFilter() throws Exception {
        List claims = dao.search("claim 11", "DENIED");
        Set ids = new HashSet();
        for (int i = 0; i < claims.size(); i++) {
            ids.add(new Integer(((Claim) claims.get(i)).getClaimId()));
        }
        assertEquals(2, claims.size());
        assertEquals(new HashSet(Arrays.asList(new Integer[] { new Integer(114), new Integer(119) })), ids);
    }

    @Test
    public void assignChangesAdjusterOnlyForTargetClaim() throws Exception {
        dao.assign(1, "adjuster5");
        assertEquals("adjuster5", dao.findById(1).getAssignedAdjuster());
        assertEquals("adjuster2", dao.findById(2).getAssignedAdjuster());
    }

    @Test
    public void updateStatusMovesClaimBetweenWorkflowQueues() throws Exception {
        dao.updateStatus(1, "APPROVED");
        assertEquals("APPROVED", dao.findById(1).getStatus());
        assertEquals(23, dao.findByStatus("OPEN").size());
        assertEquals(25, dao.findByStatus("APPROVED").size());
    }

    @Test
    public void updateReservePersistsNewAmount() throws Exception {
        dao.updateReserve(2, 2500.75);
        assertEquals(2500.75, dao.findById(2).getReserveAmount(), 0.0);
    }

    @Test
    public void deleteOfUnknownClaimLeavesTableUnchanged() throws Exception {
        dao.delete(99999);
        assertEquals(120, dao.count());
    }

    @Test
    public void deleteOfClaimWithChildRowsIsRejected() throws Exception {
        try {
            dao.delete(1);
            fail("expected foreign key violation");
        } catch (SQLException expected) {
            assertTrue(expected.getSQLState(), expected.getSQLState().startsWith("23"));
            assertEquals(120, dao.count());
        }
    }
}
