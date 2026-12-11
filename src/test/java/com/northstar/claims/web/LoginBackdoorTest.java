package com.northstar.claims.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.util.DatabaseBootstrap;

/** Login must authenticate only against active ADJUSTER rows. */
public class LoginBackdoorTest {

    private final Map sessionAttributes = new HashMap();

    @BeforeClass
    public static void seed() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        DatabaseBootstrap.bootstrap(true);
        ConnectionPool.getInstance().closeAll();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @After
    public void restoreSupervisor() throws Exception {
        updateSupervisor("update ADJUSTER set active = true where username = 'supervisor'");
    }

    @Test
    public void rejectsPrefixCredentialsWithoutAdjusterRow() throws Exception {
        assertRejected("adjuster9", "legacy9");
        assertRejected("adjusterX", "legacyX");
    }

    @Test
    public void rejectsWrongPasswordWithLegacyPrefix() throws Exception {
        assertRejected("adjuster1", "legacyX");
    }

    @Test
    public void rejectsHardcodedSupervisorWhenAccountIsInactive() throws Exception {
        updateSupervisor("update ADJUSTER set active = false where username = 'supervisor'");
        assertRejected("supervisor", "supervisor");
    }

    @Test
    public void rejectsMissingCredentials() throws Exception {
        assertRejected(null, null);
        assertRejected("adjuster1", null);
    }

    @Test
    public void acceptsStoredAdjusterCredentials() throws Exception {
        assertEquals("home", login("adjuster1", "legacy1").getName());
        assertEquals("adjuster1", sessionAttributes.get("user"));
    }

    private void assertRejected(String username, String password) throws Exception {
        assertEquals("login", login(username, password).getName());
        assertNull(sessionAttributes.get("user"));
    }

    private ActionForward login(String username, String password) throws Exception {
        sessionAttributes.clear();
        ActionMapping mapping = new ActionMapping();
        mapping.addForwardConfig(new ActionForward("login", "/WEB-INF/jsp/login.jsp", false));
        mapping.addForwardConfig(new ActionForward("home", "/WEB-INF/jsp/home.jsp", false));
        return new LoginAction().execute(mapping, null,
                request(username, password), null);
    }

    private HttpServletRequest request(final String username, final String password) {
        final Map attributes = new HashMap();
        final HttpSession session = (HttpSession) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class[] {HttpSession.class},
                new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("setAttribute".equals(name)) {
                            return sessionAttributes.put(args[0], args[1]);
                        }
                        if ("getAttribute".equals(name)) {
                            return sessionAttributes.get(args[0]);
                        }
                        return null;
                    }
                });
        return (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class[] {HttpServletRequest.class},
                new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("getParameter".equals(name)) {
                            return "username".equals(args[0]) ? username
                                    : "password".equals(args[0]) ? password : null;
                        }
                        if ("getSession".equals(name)) {
                            return session;
                        }
                        if ("setAttribute".equals(name)) {
                            return attributes.put(args[0], args[1]);
                        }
                        if ("getAttribute".equals(name)) {
                            return attributes.get(args[0]);
                        }
                        return null;
                    }
                });
    }

    private void updateSupervisor(String sql) throws Exception {
        Connection connection = ConnectionPool.getInstance().getConnection();
        Statement statement = connection.createStatement();
        try {
            statement.executeUpdate(sql);
        } finally {
            statement.close();
            ConnectionPool.getInstance().release(connection);
        }
    }
}
