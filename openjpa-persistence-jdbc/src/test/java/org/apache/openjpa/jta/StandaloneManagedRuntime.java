/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.openjpa.jta;

import java.util.ArrayList;
import java.util.List;

import jakarta.transaction.RollbackException;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.Transaction;
import jakarta.transaction.TransactionManager;

import javax.transaction.xa.XAResource;

import org.apache.openjpa.ee.AbstractManagedRuntime;

/**
 * A managed runtime with its own single threaded transaction manager. Unlike
 * {@link JTAManagedRuntime}, there is no transaction unless one was begun, and
 * a rollback does not call the synchronizations before the completion, as JTA
 * requires. The transaction manager enlists no resources, so the brokers have
 * to commit their connections themselves.
 */
public class StandaloneManagedRuntime extends AbstractManagedRuntime implements TransactionManager {
    private StandaloneTransaction current;
    private Throwable rollbackCause;

    @Override
    public TransactionManager getTransactionManager() {
        return this;
    }

    @Override
    public void setRollbackOnly(Throwable cause) {
        rollbackCause = cause;
        setRollbackOnly();
    }

    @Override
    public Throwable getRollbackCause() {
        return rollbackCause;
    }

    @Override
    public void begin() {
        if (current != null) {
            throw new IllegalStateException("Transaction is active");
        }
        rollbackCause = null;
        current = new StandaloneTransaction();
    }

    @Override
    public void commit() throws RollbackException {
        active().commit();
    }

    @Override
    public void rollback() {
        active().rollback();
    }

    @Override
    public void setRollbackOnly() {
        active().setRollbackOnly();
    }

    @Override
    public int getStatus() {
        return current == null ? Status.STATUS_NO_TRANSACTION : current.getStatus();
    }

    @Override
    public Transaction getTransaction() {
        return current;
    }

    @Override
    public Transaction suspend() {
        Transaction suspended = current;
        current = null;
        return suspended;
    }

    @Override
    public void resume(Transaction transaction) {
        current = (StandaloneTransaction) transaction;
    }

    @Override
    public void setTransactionTimeout(int seconds) {
        throw new UnsupportedOperationException();
    }

    private StandaloneTransaction active() {
        if (current == null) {
            throw new IllegalStateException("No transaction");
        }
        return current;
    }

    private class StandaloneTransaction implements Transaction {
        private final List<Synchronization> synchs = new ArrayList<>();
        private int status = Status.STATUS_ACTIVE;

        @Override
        public void commit() throws RollbackException {
            RuntimeException failure = null;
            for (int i = 0; i < synchs.size() && status == Status.STATUS_ACTIVE; i++) {
                try {
                    synchs.get(i).beforeCompletion();
                } catch (RuntimeException re) {
                    failure = re;
                    status = Status.STATUS_MARKED_ROLLBACK;
                }
            }
            if (status == Status.STATUS_ACTIVE) {
                complete(Status.STATUS_COMMITTED);
                return;
            }
            complete(Status.STATUS_ROLLEDBACK);
            RollbackException re = new RollbackException();
            re.initCause(failure);
            throw re;
        }

        @Override
        public void rollback() {
            complete(Status.STATUS_ROLLEDBACK);
        }

        private void complete(int result) {
            status = result;
            try {
                for (Synchronization synch : synchs) {
                    synch.afterCompletion(result);
                }
            } finally {
                current = null;
            }
        }

        @Override
        public void setRollbackOnly() {
            status = Status.STATUS_MARKED_ROLLBACK;
        }

        @Override
        public int getStatus() {
            return status;
        }

        @Override
        public void registerSynchronization(Synchronization synch) {
            synchs.add(synch);
        }

        @Override
        public boolean enlistResource(XAResource resource) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean delistResource(XAResource resource, int flag) {
            throw new UnsupportedOperationException();
        }
    }
}
