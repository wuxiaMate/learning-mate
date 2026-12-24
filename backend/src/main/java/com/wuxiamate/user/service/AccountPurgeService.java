package com.wuxiamate.user.service;

import java.time.Instant;
import java.util.UUID;

public interface AccountPurgeService {

	void purge(UUID userId);

	boolean purgeWithdrawn(UUID userId, Instant withdrawnAt);
}
