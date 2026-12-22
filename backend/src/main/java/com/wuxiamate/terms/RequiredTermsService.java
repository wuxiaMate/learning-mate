package com.wuxiamate.terms;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dao.UserTermsAgreementDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.dto.UserTermsAgreement;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RequiredTermsService {
	private final TermsCatalog termsCatalog;
	private final UserTermsAgreementDao userTermsAgreementDao;
	private final UserDao userDao;
	private final AppTime appTime;

	public String requiredVersions() {
		return termsCatalog.items().stream().filter(TermsCatalog.Item::required)
				.map(item -> item.type() + "=" + item.version()).collect(java.util.stream.Collectors.joining(","));
	}

	public List<TermsCatalog.Item> pending(UUID id) {
		var history = userTermsAgreementDao.findAllByUserIdOrderByDecidedAtAsc(id);
		return termsCatalog.items().stream().filter(TermsCatalog.Item::required)
				.filter(item -> history.stream().noneMatch(row -> row.isAgreed()
						&& row.getTermsType() == item.type() && item.version().equals(row.getTermsVersion())))
				.toList();
	}

	@Transactional
	public void accept(UUID id, SignupTermsRequest request) {
		var user = userDao.findByIdForUpdate(id).filter(u -> u.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		var missing = pending(id);
		if (missing.isEmpty()) return;
		var submitted = request.agreements();
		if (submitted.size() != missing.size()) throw new BusinessException(ErrorCode.TERMS_VERSION_OUTDATED);
		var now = appTime.now();
		for (var item : missing) {
			var choice = submitted.stream().filter(a -> a.type() == item.type() && item.version().equals(a.version()))
					.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.TERMS_VERSION_OUTDATED));
			if (!choice.agreed()) throw new BusinessException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
			userTermsAgreementDao.insert(UserTermsAgreement.record(user, new TermsDecision(item.type(), item.version(), true, now)));
		}
	}
}
