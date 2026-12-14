package com.northstar.claims;

import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.util.DatabaseBootstrap;

/** Recreates the deterministic HSQLDB test file shared by the DAO tests. */
final class TestDatabase {

    private TestDatabase() {
    }

    /**
     * Drops pooled connections before reseeding, because the bootstrap shuts
     * the database down and would otherwise leave stale connections behind.
     */
    static void reset() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        ConnectionPool.getInstance().closeAll();
        DatabaseBootstrap.bootstrap(true);
    }
}
