package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoomSeatUpdateRequest(
		@NotNull UUID participationId,
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		@NotNull RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}
}
