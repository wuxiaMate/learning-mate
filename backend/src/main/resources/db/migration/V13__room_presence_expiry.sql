CREATE INDEX ix_room_participations_expiry ON room_participations (left_at, joined_at);
