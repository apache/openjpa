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
package org.apache.openjpa.persistence.lockmgr;

import java.util.Arrays;

import jakarta.persistence.LockModeType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test JPA 2.0 LockMode type permutation behaviors with "mixed" lock manager.
 */
class TestMixedLockManagerFindPermutation extends SequencedActionsTest {
    @BeforeEach
    public void setUp() {
        setUp(LockEmployee.class, "openjpa.LockManager", "mixed");
        commonSetUp();
    }

    /* ======== Thread 1 : Read Lock ============*/
    @Test
    void findReadRead() {
        commonFindTest(
                "testFind(Read,Commit/Read,Commit)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(Read,Commit/Read,Rollback)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findReadWrite() {
        commonFindTest(
                "testFind(Read,Commit/Write,Commit)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(Read,Commit/Write,Rollback)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findReadPessimisticRead() {
        commonFindTest(
                "testFind(Read,Commit/PessimisticRead,Commit)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Read,Commit/PessimisticRead,Rollback)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findReadPessimisticWrite() {
        commonFindTest(
                "testFind(Read,Commit/PessimisticWrite,Commit)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Read,Commit/PessimisticWrite,Rollback)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findReadPessimisticForceInc() {
        commonFindTest(
                "testFind(Read,Commit/PessimisticForceInc,Commit)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Read,Commit/PessimisticForceInc,Rollback)",
                LockModeType.READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.RollbackTx,
                1,
                null);
    }

    /* ======== Thread 1 : Write Lock ============*/
    @Test
    void findWriteRead() {
        commonFindTest(
                "testFind(Write,Commit/Read,Commit)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(Write,Commit/Read,Rollback)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findWriteWrite() {
        commonFindTest(
                "testFind(Write,Commit/Write,Commit)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(Write,Commit/Write,Rollback)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findWritePessimisticRead() {
        commonFindTest(
                "testFind(Write,Commit/PessimisticRead,Commit)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Write,Commit/PessimisticRead,Rollback)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findWritePessimisticWrite() {
        commonFindTest(
                "testFind(Write,Commit/PessimisticWrite,Commit)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Write,Commit/PessimisticWrite,Rollback)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findWritePessimisticForceInc() {
        commonFindTest(
                "testFind(Write,Commit/PessimisticForceInc,Commit)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(Write,Commit/PessimisticForceInc,Rollback)",
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.RollbackTx,
                1,
                null);
    }

    /* ======== Thread 1 : PessimisticRead Lock ============*/
    @Test
    void findPessimisticReadRead() {
        commonFindTest(
                "testFind(PessimisticRead,Commit/Read,Commit)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimisticRead,Commit/Read,Rollback)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimisticReadWrite() {
        commonFindTest(
                "testFind(PessimisticRead,Commit/Write,Commit)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimisticRead,Commit/Write,Rollback)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimisticReadPessimisticRead() {
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticRead,Commit)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticRead,Rollback)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimisticReadPessimisticWrite() {
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticWrite,Commit)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticWrite,Rollback)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimisticReadPessimisticForceInc() {
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticForceInc,Commit)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimisticRead,Commit/PessimisticForceInc,Rollback)",
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.RollbackTx,
                0,
                null);
    }

    /* ======== Thread 1 : Pessimsitic Write Lock ============*/
    @Test
    void findPessimsiticWriteRead() {
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/Read,Commit)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/Read,Rollback)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimsiticWriteWrite() {
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/Write,Commit)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/Write,Rollback)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimsiticWritePessimisticRead() {
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticRead,Commit)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticRead,Rollback)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimsiticWritePessimisticWrite() {
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticWrite,Commit)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticWrite,Rollback)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimsiticWritePessimisticForceInc() {
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticForceInc,Commit)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticWrite,Commit/PessimisticForceInc,Rollback)",
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.RollbackTx,
                0,
                null);
    }

    /* ======== Thread 1 : Pessimsitic Force Increment Lock ============*/
    @Test
    void findPessimsiticForceIncRead() {
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/Read,Commit)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/Read,Rollback)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.READ,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimsiticForceIncWrite() {
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/Write,Commit)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.CommitTx,
                1,
                ExpectingOptimisticLockExClass);
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/Write,Rollback)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.WRITE,
                Act.RollbackTx,
                1,
                null);
    }

    @Test
    void findPessimsiticForceIncPessimisticRead() {
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticRead,Commit)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticRead,Rollback)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_READ,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimsiticForceIncPessimisticWrite() {
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticWrite,Commit)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticWrite,Rollback)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_WRITE,
                Act.RollbackTx,
                0,
                null);
    }

    @Test
    void findPessimsiticForceIncPessimisticForceInc() {
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticForceInc,Commit)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null);
        commonFindTest(
                "testFind(PessimsiticForceInc,Commit/PessimisticForceInc,Rollback)",
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.CommitTx,
                1,
                null,
                LockModeType.PESSIMISTIC_FORCE_INCREMENT,
                Act.RollbackTx,
                0,
                null);
    }

    private void commonFindTest(
            String testName,
            LockModeType t1Lock,
            Act t1IsCommit,
            int t1VersionInc,
            Class<?>[] t1Exceptions,
            LockModeType t2Lock,
            Act t2IsCommit,
            int t2VersionInc,
            Class<?>[] t2Exceptions) {
        String[] parameters = new String[] {
            "Thread 1: lock= " + t1Lock + ", isCommit= " + t1IsCommit + ", versionInc= +"
                    + t1VersionInc + ", expectedEx= "
                    + Arrays.toString(t1Exceptions),
            "Thread 2: lock= " + t2Lock + ", isCommit= " + t2IsCommit + ", versionInc= +"
                    + t2VersionInc + ", expectedEx= "
                    + Arrays.toString(t2Exceptions)
        };

        Object[][] threadMain = {
            {Act.CreateEm},
            {Act.Find},
            {Act.SaveVersion},
            {Act.TestEmployee, 1, Default_FirstName},
            {Act.CloseEm},
            {Act.Sleep, 100},
            {Act.CreateEm},
            {Act.StartTx},
            {Act.FindWithLock, 1, t1Lock},
            {Act.SaveVersion},
            {Act.TestException},
            {Act.NewThread, 1},
            {Act.StartThread, 1},
            {Act.Wait},
            {Act.UpdateEmployee},
            {t1IsCommit},
            {Act.Notify, 1},
            {Act.Find},
            {Act.WaitAllChildren},
            {Act.Find},
            {Act.TestEmployee, 1, null, t1VersionInc},
            {Act.TestException, 0, t1Exceptions},
            {Act.TestException, 1, t2Exceptions},
            {Act.CloseEm}
        };

        Object[][] thread1 = {
            {Act.CreateEm},
            {Act.StartTx},
            {Act.FindWithLock, 1, t2Lock},
            {Act.SaveVersion},
            {Act.TestException},
            {Act.Notify, 0},
            {Act.Wait},
            {Act.Sleep, 2000}, // sleep for at least 2 sec so that the entity name updated with timestamp
            // in each of the 2 threads are different.
            {Act.UpdateEmployee},
            {t2IsCommit},
            {Act.Sleep, 1000},
            {Act.Find},
            {Act.TestEmployee, 1, null, t2VersionInc},
            {Act.CloseEm}
        };
        launchActionSequence(testName, parameters, threadMain, thread1);
    }
}
