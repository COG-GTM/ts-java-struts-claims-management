package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.sql.SQLException;
import java.util.List;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.PaymentDAO;
import com.northstar.claims.model.Payment;

/** Exercises payment issuance and payment history persistence. */
public class PaymentDaoTest {

    private final PaymentDAO dao = new PaymentDAO();

    @Before
    public void seed() throws Exception {
        TestDatabase.reset();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    private Payment payment(int paymentId, int claimId, double amount) {
        Payment value = new Payment();
        value.setPaymentId(paymentId);
        value.setClaimId(claimId);
        value.setSettlementId(claimId);
        value.setPayeeName("Payee " + paymentId);
        value.setAmount(amount);
        value.setPaymentMethod("EFT");
        value.setCheckNumber("EFT-" + paymentId);
        value.setIssuedDate("2019-04-01");
        value.setStatus("PENDING");
        return value;
    }

    @Test
    public void findByIdMapsEveryColumn() throws Exception {
        Payment value = dao.findById(2);
        assertEquals(2, value.getPaymentId());
        assertEquals(2, value.getClaimId());
        assertEquals(2, value.getSettlementId());
        assertEquals("Claimant 2", value.getPayeeName());
        assertEquals(250.0, value.getAmount(), 0.0);
        assertEquals("CHECK", value.getPaymentMethod());
        assertEquals("CHK-00002", value.getCheckNumber());
        assertEquals("2019-03-15", value.getIssuedDate());
        assertEquals("ISSUED", value.getStatus());
    }

    @Test
    public void findByIdReturnsNullForUnknownPayment() throws Exception {
        assertNull(dao.findById(99999));
    }

    @Test
    public void findAllReturnsEveryPaymentInIdOrder() throws Exception {
        List rows = dao.findAll();
        assertEquals(60, rows.size());
        assertEquals(dao.count(), rows.size());
        assertEquals(1, ((Payment) rows.get(0)).getPaymentId());
        assertEquals(60, ((Payment) rows.get(59)).getPaymentId());
    }

    @Test
    public void findByClaimReturnsOnlyThatClaimsPayments() throws Exception {
        List rows = dao.findByClaim(2);
        assertEquals(1, rows.size());
        assertEquals(2, ((Payment) rows.get(0)).getClaimId());
    }

    @Test
    public void findByClaimReturnsEmptyListWhenNothingWasPaid() throws Exception {
        assertTrue(dao.findByClaim(100).isEmpty());
    }

    @Test
    public void totalIssuedIsZeroWhenClaimHasNoPayments() throws Exception {
        assertEquals(0.0, dao.totalIssued(100), 0.0);
    }

    @Test
    public void insertPersistsEveryColumn() throws Exception {
        dao.insert(payment(500, 100, 321.45));
        Payment stored = dao.findById(500);
        assertEquals(100, stored.getClaimId());
        assertEquals(100, stored.getSettlementId());
        assertEquals("Payee 500", stored.getPayeeName());
        assertEquals(321.45, stored.getAmount(), 0.0);
        assertEquals("EFT", stored.getPaymentMethod());
        assertEquals("EFT-500", stored.getCheckNumber());
        assertEquals("2019-04-01", stored.getIssuedDate());
        assertEquals("PENDING", stored.getStatus());
        assertEquals(61, dao.count());
    }

    @Test
    public void totalIssuedSumsEveryPaymentForTheClaim() throws Exception {
        assertEquals(250.0, dao.totalIssued(2), 0.0);
        dao.insert(payment(501, 2, 125.5));
        assertEquals(375.5, dao.totalIssued(2), 0.0);
        List rows = dao.findByClaim(2);
        assertEquals(2, rows.size());
        assertEquals(2, ((Payment) rows.get(0)).getPaymentId());
        assertEquals(501, ((Payment) rows.get(1)).getPaymentId());
    }

    @Test
    public void insertRejectsDuplicatePaymentId() throws Exception {
        try {
            dao.insert(payment(1, 100, 10));
            fail("Expected duplicate primary key to be rejected");
        } catch (SQLException expected) {
            assertEquals(1, dao.findById(1).getClaimId());
        }
        assertEquals(60, dao.count());
    }

    @Test
    public void insertRejectsPaymentForUnknownClaim() throws Exception {
        try {
            dao.insert(payment(502, 99999, 10));
            fail("Expected the claim foreign key to be enforced");
        } catch (SQLException expected) {
            assertNull(dao.findById(502));
        }
    }

    @Test
    public void deleteRemovesPaymentAndReducesClaimTotal() throws Exception {
        dao.delete(2);
        assertNull(dao.findById(2));
        assertEquals(59, dao.count());
        assertEquals(0.0, dao.totalIssued(2), 0.0);
    }
}
