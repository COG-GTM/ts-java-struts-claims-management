package com.northstar.claims.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.junit.Test;

public class LoginActionTest {

    @Test
    public void successfulLoginRotatesTheSession() throws Exception {
        final Map<String, Object> fixedAttributes = new HashMap<String, Object>();
        final boolean[] fixedInvalidated = new boolean[1];
        final HttpSession fixed = session(fixedAttributes, fixedInvalidated);
        final Map<String, Object> freshAttributes = new HashMap<String, Object>();
        final HttpSession fresh = session(freshAttributes, new boolean[1]);
        HttpServletRequest request = proxy(HttpServletRequest.class,
                new InvocationHandler() {
                    public Object invoke(Object p, Method m, Object[] a) {
                        String name = m.getName();
                        if ("getParameter".equals(name)) {
                            return "supervisor";
                        }
                        if ("getSession".equals(name)) {
                            boolean create = a == null || (Boolean) a[0];
                            if (!fixedInvalidated[0]) {
                                return fixed;
                            }
                            return create ? fresh : null;
                        }
                        return null;
                    }
                });
        ActionMapping mapping = new ActionMapping();
        mapping.addForwardConfig(new ActionForward("home", "/home.jsp", false));

        ActionForward forward = new LoginAction().execute(mapping, null,
                request, null);

        assertEquals("home", forward.getName());
        assertTrue(fixedInvalidated[0]);
        assertNull(fixedAttributes.get("user"));
        assertNotSame(fixed, fresh);
        assertEquals("supervisor", freshAttributes.get("user"));
    }

    private static HttpSession session(final Map<String, Object> attributes,
            final boolean[] invalidated) {
        return proxy(HttpSession.class, new InvocationHandler() {
            public Object invoke(Object p, Method m, Object[] a) {
                String name = m.getName();
                if ("invalidate".equals(name)) {
                    invalidated[0] = true;
                } else if ("setAttribute".equals(name)) {
                    attributes.put((String) a[0], a[1]);
                } else if ("getAttribute".equals(name)) {
                    return attributes.get(a[0]);
                }
                return null;
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(LoginActionTest.class.getClassLoader(),
                new Class<?>[] {type}, handler);
    }
}
