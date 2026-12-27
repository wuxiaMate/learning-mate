package com.wuxiamate.global.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    UNSUPPORTED_PROVIDER(HttpStatus.BAD_REQUEST, "지원하지 않는 로그인 제공자예요."),
    INVALID_OAUTH_STATE(HttpStatus.BAD_REQUEST, "로그인을 처음부터 다시 시도해 주세요."),
    WITHDRAWAL_ACCOUNT_MISMATCH(HttpStatus.CONFLICT, "탈퇴하려는 소셜 계정으로 인증해 주세요."),
    UNLINK_FAILED(HttpStatus.BAD_GATEWAY, "소셜 연결을 해제하지 못했어요. 다시 시도해 주세요."),
    OAUTH_FAILED(HttpStatus.UNAUTHORIZED, "소셜 로그인에 실패했어요. 처음부터 다시 시도해 주세요."),
    OAUTH_PROVIDER_ERROR(HttpStatus.BAD_GATEWAY, "소셜 로그인 제공자에 연결할 수 없어요."),
    OAUTH_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "이 소셜 로그인을 아직 사용할 수 없어요."),
    SIGNUP_SESSION_EXPIRED(HttpStatus.BAD_REQUEST, "가입 시간이 만료됐어요. 로그인부터 다시 해 주세요."),
    SOCIAL_ACCOUNT_ALREADY_LINKED(HttpStatus.CONFLICT, "이미 가입된 계정이에요. 다시 로그인해 주세요."),
    RECOVERY_SESSION_EXPIRED(HttpStatus.BAD_REQUEST, "복구할 수 있는 시간이 지났어요. 로그인부터 다시 해 주세요."),
    TERMS_AGREEMENT_REQUIRED(HttpStatus.BAD_REQUEST, "약관 동의부터 해 주세요."),
    REQUIRED_TERMS_NOT_AGREED(HttpStatus.BAD_REQUEST, "필수 항목에 모두 동의해 주세요."),
    RECONSENT_REQUIRED(HttpStatus.FORBIDDEN, "개정된 필수 약관을 확인해 주세요."),
    TERMS_VERSION_OUTDATED(HttpStatus.CONFLICT, "약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요."),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    NICKNAME_TAKEN(HttpStatus.CONFLICT, "이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없어요."),
    SUBJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "과목을 찾을 수 없어요."),
    SUBJECT_NAME_TAKEN(HttpStatus.CONFLICT, "같은 이름의 과목이 있어요."),
    SUBJECT_LIMIT(HttpStatus.UNPROCESSABLE_CONTENT, "과목이 너무 많아요."),
    PUBLIC_DATA_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "시험 일정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."),
    EXAM_NOT_FOUND(HttpStatus.NOT_FOUND, "시험을 찾을 수 없어요."),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "일정을 찾을 수 없어요."),
    PLAN_NOT_FOUND(HttpStatus.NOT_FOUND, "계획을 찾을 수 없어요."),
    PLAN_SERIES_NOT_FOUND(HttpStatus.NOT_FOUND, "반복 계획을 찾을 수 없어요."),
    PLAN_OVERLAP(HttpStatus.CONFLICT, "이 시간에 다른 계획이 있어요."),
    PLAN_OCCURRENCE_PROTECTED(HttpStatus.CONFLICT, "지난 반복 계획이나 이미 수련한 계획은 삭제할 수 없어요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없는 주소예요."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청이에요."),
    ROOM_HOST_TRANSFER_REQUIRED(HttpStatus.CONFLICT, "방을 그만두려면 먼저 다른 멤버에게 방장을 넘겨 주세요."),
    ROOM_HOST_REQUIRED(HttpStatus.FORBIDDEN, "방장만 할 수 있어요."),
    ROOM_REPLY_DELETE_FORBIDDEN(HttpStatus.FORBIDDEN, "답변 작성자와 방장만 삭제할 수 있어요."),
    ROOM_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "방 멤버를 찾을 수 없어요."),
    ROOM_CLOSED(HttpStatus.CONFLICT, "이미 닫힌 수련방이에요."),
    ROOM_CAPACITY_BELOW_MEMBERS(HttpStatus.CONFLICT, "현재 멤버 수보다 정원을 줄일 수 없어요."),
    ROOM_FULL(HttpStatus.CONFLICT, "방 정원이 모두 찼어요."),
    ROOM_ALREADY_PRESENT(HttpStatus.CONFLICT, "입장 상태를 확인하지 못했어요. 방을 다시 열어 주세요."),
    ROOM_NICKNAME_INVALID(HttpStatus.BAD_REQUEST, "닉네임은 2~12자로 방 규칙에 맞게 적어 주세요."),
    ROOM_NICKNAME_TAKEN(HttpStatus.CONFLICT, "이 방에 같은 닉네임이 있어요."),
    ROOM_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN, "비밀번호가 맞지 않아요."),
    ROOM_PASSWORD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "1분 뒤에 비밀번호를 다시 입력해 주세요."),
    ROOM_VIDEO_CONSENT_REQUIRED(HttpStatus.BAD_REQUEST, "이 방에서 카메라 영상 공유에 동의해 주세요."),
    APPEARANCE_LOCKED(HttpStatus.CONFLICT, "아직 오르지 못한 경지의 외형이에요."),
    QUEST_NOT_COMPLETED(HttpStatus.CONFLICT, "아직 퀘스트를 다 채우지 못했어요"),
    QUEST_EXPIRED(HttpStatus.CONFLICT, "퀘스트 기간이나 목록이 바뀌었어요. 다시 확인해 주세요."),
    QUEST_NOT_SELECTED(HttpStatus.NOT_FOUND, "선정된 퀘스트가 아니에요."),
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "수련을 찾을 수 없어요."),
    SESSION_ON_OTHER_DEVICE(HttpStatus.CONFLICT, "다른 기기에서 수련 중이에요."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤에 다시 물어봐 주세요."),
    SESSION_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 진행 중인 수련이 있어요."),
    SESSION_REWARD_NOT_FOUND(HttpStatus.NOT_FOUND, "저장된 수련 보상을 찾을 수 없어요."),
    SESSION_REWARD_NOT_READY(HttpStatus.CONFLICT, "수련 결과가 아직 확정되지 않았어요."),
    SESSION_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 수련이에요."),
    INVALID_EVENT_TIME(HttpStatus.BAD_REQUEST, "수련 이벤트 시각을 확인해 주세요."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "다른 곳에서 바뀌었어요. 새로 불러온 뒤 다시 시도해 주세요."),
    STUDY_SLOTS_PASSED(HttpStatus.BAD_REQUEST, "고른 시간이 모두 지났거나 시험일 이후예요. 다른 시간을 골라 주세요."),
    STUDY_PDF_FAILED(HttpStatus.BAD_GATEWAY, "PDF를 만들지 못했어요. 잠시 후 다시 시도해 주세요."),
    STUDY_AGENT_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "오늘 학습 에이전트 요청을 모두 썼어요. 내일 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
