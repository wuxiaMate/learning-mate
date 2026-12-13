package com.wuxiamate.user.service;

import java.sql.SQLException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class AccountLifecycleTransaction {
	private static final int MAX_ATTEMPTS = 6;
	private static final int MYSQL_DEADLOCK = 1213;
	private static final int MYSQL_NOWAIT = 3572;

	private final TransactionTemplate transaction;

	<T> T run(Supplier<T> work) {
		boolean independent = !TransactionSynchronizationManager.isActualTransactionActive();
		for (int attempt = 1; ; attempt++) {
			try {
				return transaction.execute(status -> work.get());
			} catch (DataAccessException failure) {
				if (!independent || attempt >= MAX_ATTEMPTS || !retryableLockFailure(failure)) throw failure;
				LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(50L * attempt));
			}
		}
	}

	private static boolean retryableLockFailure(DataAccessException failure) {
		return failure.getMostSpecificCause() instanceof SQLException sql
				&& (sql.getErrorCode() == MYSQL_DEADLOCK || sql.getErrorCode() == MYSQL_NOWAIT);
	}
}
