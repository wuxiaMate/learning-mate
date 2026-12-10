package com.wuxiamate.plan.dto.response;

import java.time.LocalDate;
import java.util.List;

/** 저장된 반복 규칙과 다른 계획에 겹쳐 건너뛴 날짜 */
public record PlanSeriesSaveResponse(PlanSeriesResponse series, List<LocalDate> skippedDates) {
}
