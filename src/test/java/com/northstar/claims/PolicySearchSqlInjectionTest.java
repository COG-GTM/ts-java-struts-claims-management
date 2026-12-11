package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.PolicyDAO;
import com.northstar.claims.model.Policy;
import com.northstar.claims.util.DatabaseBootstrap;
import com.northstar.claims.web.PolicySearchAction;

/** Policy search must treat the line of business as data, never as SQL. */
public class PolicySearchSqlInjectionTest {

    private static final String TAUTOLOGY = "AUTO' or '1'='1";

    private static final String UNION_ADJUSTER = "AUTO' UNION SELECT adjuster_id, username, password, "
            + "full_name, region, DATE '2000-01-01', DATE '2000-01-01', 0E0, 0E0, 0E0, 'X' FROM ADJUSTER --";

    @BeforeClass
    public static void seed() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        DatabaseBootstrap.bootstrap(true);
        ConnectionPool.getInstance().closeAll();
    }

    @AfterClass
    public static void releasePooledConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @Test
    public void findByLineStillReturnsMatchingPolicies() throws Exception {
        List policies = new PolicyDAO().findByLine("AUTO");
        assertEquals(11, policies.size());
        for (Iterator it = policies.iterator(); it.hasNext();) {
            assertEquals("AUTO", ((Policy) it.next()).getLineOfBusiness());
        }
    }

    @Test
    public void findByLineDoesNotEvaluateQuoteTautology() throws Exception {
        assertEquals(0, new PolicyDAO().findByLine(TAUTOLOGY).size());
    }

    @Test
    public void findByLineDoesNotEvaluateUnionSelect() throws Exception {
        List policies = new PolicyDAO().findByLine(UNION_ADJUSTER);
        assertEquals(0, policies.size());
    }

    @Test
    public void policySearchActionDoesNotExposeAdjusterRows() throws Exception {
        Map control = new HashMap();
        new PolicySearchAction().execute(mapping(), null, request("AUTO", control), null);
        assertEquals(11, ((List) control.get("policies")).size());

        new PolicyDAO().findByLine(UNION_ADJUSTER);
        Map attributes = new HashMap();
        new PolicySearchAction().execute(mapping(), null, request(UNION_ADJUSTER, attributes), null);
        List policies = (List) attributes.get("policies");
        assertEquals(0, policies.size());
        for (Iterator it = policies.iterator(); it.hasNext();) {
            assertFalse(((Policy) it.next()).getPolicyNumber().startsWith("adjuster"));
        }
    }

    private static ActionMapping mapping() {
        ActionMapping mapping = new ActionMapping();
        mapping.addForwardConfig(new ActionForward("policySearch", "/WEB-INF/jsp/policy/search.jsp", false));
        return mapping;
    }

    private static HttpServletRequest request(final String line, final Map attributes) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                PolicySearchSqlInjectionTest.class.getClassLoader(),
                new Class[] { HttpServletRequest.class },
                new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("getParameter".equals(name)) {
                            return "lineOfBusiness".equals(args[0]) ? line : null;
                        }
                        if ("setAttribute".equals(name)) {
                            attributes.put(args[0], args[1]);
                        } else if ("getAttribute".equals(name)) {
                            return attributes.get(args[0]);
                        }
                        return null;
                    }
                });
    }
}
