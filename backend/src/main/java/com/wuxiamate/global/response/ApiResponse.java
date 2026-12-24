package com.wuxiamate.global.response;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ApiResponse<T>(boolean success, T data, ErrorBody error) {
	
	public static <T> ApiResponse<T> ok(T data){
		return new ApiResponse<>(true, data, null);
	}
	
	public record ErrorBody(String code, String message, @JsonInclude(JsonInclude.Include.NON_NULL) Object details) {

		public ErrorBody(String code, String message) {
			this(code, message, null);
		}
	}
}
