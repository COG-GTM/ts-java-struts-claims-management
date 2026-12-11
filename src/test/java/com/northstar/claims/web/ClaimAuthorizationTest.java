package com.northstar.claims.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import com.northstar.claims.dao.ClaimDAO;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.PaymentDAO;
import com.northstar.claims.dao.SettlementDAO;
import com.northstar.claims.model.Claim;
import com.northstar.claims.util.DatabaseBootstrap;

/** Verifies that claim actions only act on claims the signed-in operator may handle. */
public class ClaimAuthorizationTest {

    private static final String[] FORWARDS = { "home", "login", "denied",
            "error", "workbenchView", "workbenchList", "notes",
            "reserveHistory", "statusHistory", "settlement",
            "settlementDetail", "payment", "paymentDetail", "remittance" };

    @BeforeClass
    public static void seed() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        ConnectionPool.getInstance().closeAll();
        DatabaseBootstrap.bootstrap(true);
    }

    @AfterClass
    public static void releasePool() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @Test
    public void assignedAdjusterAndSupervisorCanViewClaim() throws Exception {
        assertEquals("workbenchView", call(new WorkbenchViewAction(),
                login("adjuster1", "legacy1"), "GET", "claimId", "1").forward);
        assertEquals("workbenchView", call(new WorkbenchViewAction(),
                login("supervisor", "supervisor"), "GET", "claimId", "1").forward);
    }

    @Test
    public void adjusterCannotReadAnotherAdjustersClaim() throws Exception {
        HttpSession other = login("adjuster2", "legacy2");
        Action[] readers = { new WorkbenchViewAction(), new WorkbenchNoteAction(),
                new WorkbenchNoteHistoryAction(), new WorkbenchReserveHistoryAction(),
                new WorkbenchStatusHistoryAction(), new SettlementCalculateAction(),
                new SettlementDetailAction(), new PaymentHistoryAction(),
                new PaymentRemittanceAction() };
        for (int i = 0; i < readers.length; i++) {
            assertDenied(call(readers[i], other, "GET", "claimId", "1"));
        }
        assertDenied(call(new PaymentDetailAction(), other, "GET", "paymentId", "1"));
    }

    @Test
    public void adjusterCannotChangeAnotherAdjustersClaim() throws Exception {
        HttpSession other = login("adjuster2", "legacy2");
        int settlementId = new SettlementDAO().findByClaim(1).getSettlementId();
        assertDenied(call(new WorkbenchReserveAction(), other, "POST",
                "claimId", "1", "reserveAmount", "1"));
        assertDenied(call(new WorkbenchStatusAction(), other, "POST",
                "claimId", "1", "status", "CLOSED"));
        assertDenied(call(new WorkbenchAssignAction(), other, "POST",
                "claimId", "1", "adjuster", "adjuster2"));
        assertDenied(call(new SettlementSaveAction(), other, "POST",
                "claimId", "1", "coveredAmount", "900"));
        Claim claim = new ClaimDAO().findById(1);
        assertEquals("adjuster1", claim.getAssignedAdjuster());
        assertEquals("OPEN", claim.getStatus());
        assertEquals(1001.0, claim.getReserveAmount(), 0.0);
        assertEquals(settlementId, new SettlementDAO().findByClaim(1).getSettlementId());
    }

    @Test
    public void quotedValuesCannotRewriteAnotherClaim() throws Exception {
        HttpSession owner = login("adjuster2", "legacy2");
        call(new WorkbenchStatusAction(), owner, "POST", "claimId", "2",
                "status", "CLOSED' where claim_id = 1 --");
        call(new WorkbenchAssignAction(), owner, "POST", "claimId", "2",
                "adjuster", "adjuster2' where claim_id = 1 --");
        Claim claim = new ClaimDAO().findById(1);
        assertEquals("OPEN", claim.getStatus());
        assertEquals("adjuster1", claim.getAssignedAdjuster());
    }

    @Test
    public void adjusterCannotIssuePaymentOnAnotherAdjustersClaim() throws Exception {
        int before = new PaymentDAO().findByClaim(3).size();
        assertDenied(call(new PaymentIssueAction(), login("adjuster2", "legacy2"),
                "POST", "claimId", "3", "payeeName", "Mallory",
                "amount", "100", "paymentMethod", "CHECK"));
        assertEquals(before, new PaymentDAO().findByClaim(3).size());
    }

    @Test
    public void paymentIssueValidatesFieldsServerSide() throws Exception {
        HttpSession owner = login("adjuster3", "legacy3");
        HttpSession supervisor = login("supervisor", "supervisor");
        int before = new PaymentDAO().count();
        Result get = call(new PaymentIssueAction(), owner, "GET", "claimId", "3",
                "payeeName", "Claimant 3", "amount", "100", "paymentMethod", "CHECK");
        assertEquals("error", get.forward);
        assertEquals(HttpServletResponse.SC_METHOD_NOT_ALLOWED, get.status);
        String[] amounts = { "0", "-50", "abc", "", "NaN", "Infinity", "1e12", "503.01", "0.004" };
        for (int i = 0; i < amounts.length; i++) {
            assertRejected(call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                    "payeeName", "Claimant 3", "amount", amounts[i], "paymentMethod", "CHECK"));
        }
        assertRejected(call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                "payeeName", " ", "amount", "100", "paymentMethod", "CHECK"));
        assertRejected(call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                "amount", "100", "paymentMethod", "CHECK"));
        assertRejected(call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                "payeeName", "Claimant 3", "amount", "100", "paymentMethod", "CRYPTO"));
        assertRejected(call(new PaymentIssueAction(), supervisor, "POST", "claimId", "9999",
                "payeeName", "Claimant", "amount", "100", "paymentMethod", "CHECK"));
        assertEquals(before, new PaymentDAO().count());

        Result issued = call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                "payeeName", "Claimant 3", "amount", "500", "paymentMethod", "check");
        assertEquals("payment", issued.forward);
        assertEquals(before + 1, new PaymentDAO().count());
        assertRejected(call(new PaymentIssueAction(), supervisor, "POST", "claimId", "3",
                "payeeName", "Claimant 3", "amount", "3.01", "paymentMethod", "CHECK"));
        assertEquals(before + 1, new PaymentDAO().count());
        assertEquals("payment", call(new PaymentIssueAction(), owner, "POST", "claimId", "3",
                "payeeName", "Claimant 3", "amount", "3.004", "paymentMethod", "CHECK").forward);
        assertEquals(503.0, new PaymentDAO().totalIssued(3) - 500.0, 0.0);
    }

    @Test
    public void workbenchListOnlyShowsAssignedClaims() throws Exception {
        List all = (List) call(new WorkbenchListAction(),
                login("supervisor", "supervisor"), "GET").attributes.get("claims");
        String[] adjusters = { "adjuster1", "adjuster2" };
        for (int a = 0; a < adjusters.length; a++) {
            List claims = (List) call(new WorkbenchListAction(),
                    login(adjusters[a], "legacy"), "GET").attributes.get("claims");
            for (int i = 0; i < claims.size(); i++) {
                assertEquals(adjusters[a], ((Claim) claims.get(i)).getAssignedAdjuster());
            }
        }
        List other = (List) call(new WorkbenchListAction(),
                login("adjuster2", "legacy2"), "GET").attributes.get("claims");
        assertTrue(other.size() < all.size());
    }

    private static void assertDenied(Result result) {
        assertEquals("denied", result.forward);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, result.status);
    }

    private static void assertRejected(Result result) {
        assertEquals("error", result.forward);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, result.status);
    }

    private static HttpSession login(String username, String password) throws Exception {
        HttpSession session = session();
        call(new LoginAction(), session, "POST", "username", username, "password", password);
        return session;
    }

    private static Result call(Action action, HttpSession session, String method,
            String... parameters) throws Exception {
        Map<String, String> values = new HashMap<String, String>();
        for (int i = 0; i < parameters.length; i += 2) {
            values.put(parameters[i], parameters[i + 1]);
        }
        Result result = new Result();
        ActionMapping mapping = new ActionMapping();
        for (int i = 0; i < FORWARDS.length; i++) {
            mapping.addForwardConfig(new ActionForward(FORWARDS[i], "/" + FORWARDS[i], false));
        }
        ActionForward forward = action.execute(mapping, null,
                request(session, method, values, result.attributes), response(result));
        result.forward = forward == null ? null : forward.getName();
        return result;
    }

    private static HttpSession session() {
        final Map<String, Object> attributes = new HashMap<String, Object>();
        return (HttpSession) Proxy.newProxyInstance(
                ClaimAuthorizationTest.class.getClassLoader(),
                new Class[] { HttpSession.class }, new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if (method.getName().equals("getAttribute")) {
                            return attributes.get(args[0]);
                        }
                        if (method.getName().equals("setAttribute")) {
                            attributes.put((String) args[0], args[1]);
                        }
                        return null;
                    }
                });
    }

    private static HttpServletRequest request(final HttpSession session,
            final String httpMethod, final Map<String, String> parameters,
            final Map<String, Object> attributes) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                ClaimAuthorizationTest.class.getClassLoader(),
                new Class[] { HttpServletRequest.class }, new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if (name.equals("getSession")) {
                            return session;
                        }
                        if (name.equals("getMethod")) {
                            return httpMethod;
                        }
                        if (name.equals("getParameter")) {
                            return parameters.get(args[0]);
                        }
                        if (name.equals("getAttribute")) {
                            return attributes.get(args[0]);
                        }
                        if (name.equals("setAttribute")) {
                            attributes.put((String) args[0], args[1]);
                        }
                        return null;
                    }
                });
    }

    private static HttpServletResponse response(final Result result) {
        return (HttpServletResponse) Proxy.newProxyInstance(
                ClaimAuthorizationTest.class.getClassLoader(),
                new Class[] { HttpServletResponse.class }, new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if (method.getName().equals("setStatus")
                                || method.getName().equals("sendError")) {
                            result.status = ((Integer) args[0]).intValue();
                        }
                        return null;
                    }
                });
    }

    private static class Result {
        private final Map<String, Object> attributes = new HashMap<String, Object>();
        private String forward;
        private int status = HttpServletResponse.SC_OK;
    }
}
