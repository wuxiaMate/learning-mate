package com.wuxiamate.user.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.terms.TermsType;
import com.wuxiamate.user.entity.UserTermsAgreement;

@Mapper
public interface UserTermsAgreementDao {

	List<UserTermsAgreement> findAllByUserIdOrderByDecidedAtAsc(@Param("userId") UUID userId);

	Optional<UserTermsAgreement> findFirstByUserIdAndTermsTypeOrderByDecidedAtDescIdDesc(
			@Param("userId") UUID userId, @Param("termsType") TermsType termsType);

	int insert(UserTermsAgreement agreement);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
